package dev.fweigel.happyghastutils.client.compat;

import dev.fweigel.happyghastutils.HappyGhastUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceKey;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads the waypoints of the current world and dimension from Xaero's Minimap.
 * Xaero's World Map shows the minimap's waypoints, so this covers both mods.
 *
 * <p>Xaero has no public API, so this uses reflection (no compile dependency). Path, as of
 * Minimap 26.x: {@code HudSession.getCurrentSession().getSession(BuiltInHudModules.MINIMAP)
 * .getWorldManager().getCurrentWorld().getIterableWaypointSets()}. If any step is missing,
 * {@link MapWaypointService} falls back to reading Xaero's waypoint files.</p>
 */
public final class XaeroWaypointProvider {

    private static final String HUD_SESSION = "xaero.hud.HudSession";
    private static final String BUILT_IN_MODULES = "xaero.hud.minimap.BuiltInHudModules";
    private static final String HUD_MODULE = "xaero.hud.module.HudModule";

    private XaeroWaypointProvider() {}

    public static boolean isAvailable() {
        try {
            Class.forName(HUD_SESSION);
            Class.forName(BUILT_IN_MODULES);
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }

    public static List<WaypointDestination> getWaypoints(Minecraft mc) {
        List<WaypointDestination> out = new ArrayList<>();
        try {
            Object hudSession = Class.forName(HUD_SESSION).getMethod("getCurrentSession").invoke(null);
            if (hudSession == null) return out;

            Object minimapModule = Class.forName(BUILT_IN_MODULES).getField("MINIMAP").get(null);
            Method getSession = hudSession.getClass().getMethod("getSession", Class.forName(HUD_MODULE));
            Object minimapSession = getSession.invoke(hudSession, minimapModule);
            if (minimapSession == null) return out;

            Object worldManager = invoke(minimapSession, "getWorldManager");
            Object world = worldManager != null ? invoke(worldManager, "getCurrentWorld") : null;
            if (world == null) return out;

            String dimension = dimensionOf(world);
            Object sets = invoke(world, "getIterableWaypointSets");
            if (!(sets instanceof Iterable<?> setList)) return out;

            for (Object set : setList) {
                if (!(invoke(set, "getWaypoints") instanceof Iterable<?> waypoints)) continue;
                for (Object wp : waypoints) {
                    WaypointDestination dest = toDestination(wp, dimension);
                    if (dest != null) out.add(dest);
                }
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            HappyGhastUtils.LOGGER.debug("Xaero reflection failed: {}", e.toString());
        }
        return out;
    }

    private static String dimensionOf(Object world) {
        try {
            if (invoke(world, "getDimId") instanceof ResourceKey<?> key) {
                return key.identifier().toString();
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {
        }
        return "";
    }

    private static WaypointDestination toDestination(Object wp, String dimension) {
        try {
            int x = ((Number) invoke(wp, "getX")).intValue();
            int y = ((Number) invoke(wp, "getY")).intValue();
            int z = ((Number) invoke(wp, "getZ")).intValue();
            // getLocalizedName turns built-in names like "gui.xaero_deathpoint" into readable text.
            Object name = invoke(wp, "getLocalizedName");
            String label = name instanceof String s && !s.isBlank() ? s : x + ", " + y + ", " + z;
            return new WaypointDestination(label, x, y, z, dimension, "Xaero");
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            return null;
        }
    }

    private static Object invoke(Object target, String name) throws ReflectiveOperationException {
        return target.getClass().getMethod(name).invoke(target);
    }
}
