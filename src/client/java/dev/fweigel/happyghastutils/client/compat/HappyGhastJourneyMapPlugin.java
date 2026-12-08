package dev.fweigel.happyghastutils.client.compat;

import dev.fweigel.happyghastutils.HappyGhastUtils;
import dev.fweigel.happyghastutils.client.GhastAutopilot;
import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.client.IClientPlugin;
import journeymap.api.v2.common.JourneyMapPlugin;
import journeymap.api.v2.common.event.FullscreenEventRegistry;
import journeymap.api.v2.common.waypoint.Waypoint;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Official JourneyMap API v2 plugin (soft dependency).
 *
 * <p>JourneyMap discovers this class via the {@code journeymap} entrypoint in
 * {@code fabric.mod.json} — it is <b>never referenced from our own code</b> (see {@link JourneyMapAccessor}, which uses
 * reflection). That keeps the mod loadable when JourneyMap is absent.</p>
 *
 * <p>Provides two integrations for issue #1:</p>
 * <ol>
 *   <li>Waypoint readout for the navigation screen ({@link #snapshotWaypoints()}).</li>
 *   <li>Right-click popup entries on the fullscreen map: on a waypoint
 *   ("Set Ghast autopilot destination") and on empty map ("Fly Ghast here").</li>
 * </ol>
 */
@JourneyMapPlugin(apiVersion = "2.0.0")
public class HappyGhastJourneyMapPlugin implements IClientPlugin {

    public static final String MOD_ID = "happyghastutils";

    private static volatile IClientAPI api;

    @Override
    public void initialize(final IClientAPI jmClientApi) {
        api = jmClientApi;

        // Right-click on a waypoint -> fly there.
        FullscreenEventRegistry.WAYPOINT_POPUP_MENU_EVENT.subscribe(MOD_ID, event -> {
            try {
                Waypoint wp = event.getWaypoint();
                if (wp == null) {
                    return;
                }
                int x = wp.getX();
                int y = wp.getY();
                int z = wp.getZ();
                event.getPopupMenu().addMenuItem("Set Ghast autopilot destination",
                        blockPos -> startAutopilot(x, y, z));
            } catch (LinkageError | RuntimeException e) {
                HappyGhastUtils.LOGGER.warn("JourneyMap waypoint popup failed: {}", e.toString());
            }
        });

        // Right-click on empty map -> fly to cursor block.
        FullscreenEventRegistry.FULLSCREEN_POPUP_MENU_EVENT.subscribe(MOD_ID, event -> {
            try {
                event.getPopupMenu().addMenuItem("Fly Ghast here",
                        blockPos -> startAutopilot(blockPos.getX(), blockPos.getY(), blockPos.getZ()));
            } catch (LinkageError | RuntimeException e) {
                HappyGhastUtils.LOGGER.warn("JourneyMap fullscreen popup failed: {}", e.toString());
            }
        });

        HappyGhastUtils.LOGGER.info("JourneyMap integration active (waypoint readout + fullscreen popup).");
    }

    @Override
    public String getModId() {
        return MOD_ID;
    }

    /** Called reflectively by {@link JourneyMapAccessor}; do not call directly. */
    public static boolean hasApi() {
        return api != null;
    }

    /**
     * Copy of all stored waypoints for the navigation screen.
     * Called reflectively so callers never link JM types.
     */
    public static List<WaypointDestination> snapshotWaypoints() {
        IClientAPI current = api;
        if (current == null) {
            return Collections.emptyList();
        }
        List<? extends Waypoint> waypoints;
        try {
            waypoints = current.getAllWaypoints();
        } catch (LinkageError | RuntimeException e) {
            HappyGhastUtils.LOGGER.debug("JourneyMap getAllWaypoints failed: {}", e.toString());
            return Collections.emptyList();
        }
        List<WaypointDestination> out = new ArrayList<>(waypoints.size());
        for (Waypoint wp : waypoints) {
            try {
                int x = wp.getX();
                int y = wp.getY();
                int z = wp.getZ();
                String name = wp.getName();
                if (name == null || name.isBlank()) {
                    name = x + ", " + y + ", " + z;
                }
                String dim = wp.getPrimaryDimension();
                out.add(new WaypointDestination(name, x, y, z, dim != null ? dim : "", "JourneyMap"));
            } catch (LinkageError | RuntimeException e) {
                HappyGhastUtils.LOGGER.debug("Skipping unreadable JourneyMap waypoint: {}", e.toString());
            }
        }
        return out;
    }

    private static void startAutopilot(int x, int y, int z) {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.player.getVehicle() instanceof HappyGhast ghast) {
                GhastAutopilot.start(x, y, z, ghast);
            }
        } catch (LinkageError | RuntimeException e) {
            HappyGhastUtils.LOGGER.warn("Could not start autopilot from JourneyMap: {}", e.toString());
        }
    }
}
