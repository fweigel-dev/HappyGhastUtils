package dev.fweigel.happyghastutils.client.compat;

import dev.fweigel.happyghastutils.HappyGhastUtils;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads JourneyMap waypoints via the official API v2 ({@code IClientAPI#getAllWaypoints()}).
 *
 * <p>All calls go through reflection so this class never links against JourneyMap types.
 * The actual {@code IClientAPI} instance is captured by {@link HappyGhastJourneyMapPlugin},
 * which JourneyMap loads itself (soft dependency — this mod works fine without JM).</p>
 */
public final class JourneyMapAccessor {

    private JourneyMapAccessor() {}

    public static boolean isAvailable() {
        if (!FabricLoader.getInstance().isModLoaded("journeymap")) {
            return false;
        }
        try {
            Class<?> plugin = Class.forName(
                    "dev.fweigel.happyghastutils.client.compat.HappyGhastJourneyMapPlugin");
            Method hasApi = plugin.getMethod("hasApi");
            return Boolean.TRUE.equals(hasApi.invoke(null));
        } catch (ReflectiveOperationException | LinkageError e) {
            return false;
        }
    }

    public static List<WaypointDestination> getWaypoints(Minecraft mc) {
        List<WaypointDestination> out = new ArrayList<>();
        try {
            Class<?> plugin = Class.forName(
                    "dev.fweigel.happyghastutils.client.compat.HappyGhastJourneyMapPlugin");
            Method snapshot = plugin.getMethod("snapshotWaypoints");
            Object result = snapshot.invoke(null);
            if (!(result instanceof List<?> list)) {
                return out;
            }
            String currentDim = currentDimensionId(mc);
            for (Object wp : list) {
                if (wp instanceof WaypointDestination dest) {
                    out.add(dest);
                }
            }
            // Sort: current-dimension waypoints first, then by name.
            out.sort((a, b) -> {
                boolean aCur = a.dimension().equals(currentDim);
                boolean bCur = b.dimension().equals(currentDim);
                if (aCur != bCur) {
                    return aCur ? -1 : 1;
                }
                return a.name().compareToIgnoreCase(b.name());
            });
        } catch (ReflectiveOperationException | LinkageError e) {
            HappyGhastUtils.LOGGER.debug("JourneyMap not readable: {}", e.toString());
        }
        return out;
    }

    private static String currentDimensionId(Minecraft mc) {
        try {
            if (mc.level != null) {
                return mc.level.dimension().identifier().toString();
            }
        } catch (LinkageError | RuntimeException e) {
            HappyGhastUtils.LOGGER.debug("Could not resolve dimension: {}", e.toString());
        }
        return "";
    }
}
