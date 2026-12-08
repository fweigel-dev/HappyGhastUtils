package dev.fweigel.happyghastutils.client.compat;

import dev.fweigel.happyghastutils.HappyGhastUtils;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Aggregates waypoint destinations from every supported map mod.
 *
 * <p>Order: JourneyMap live API → Xaero live (reflection) → disk fallback
 * (JourneyMap JSON + Xaero TXT). Everything is best-effort: any provider may return
 * an empty list when its mod is absent, and failures never propagate.</p>
 */
public final class MapWaypointService {

    private MapWaypointService() {}

    public static boolean hasAnyProvider(Minecraft mc) {
        return !getDestinations(mc).isEmpty();
    }

    public static List<WaypointDestination> getDestinations(Minecraft mc) {
        Map<String, WaypointDestination> merged = new LinkedHashMap<>();
        safeAdd(merged, readJourneyMap(mc));
        safeAdd(merged, readXaero(mc));

        if (merged.isEmpty()) {
            // Disk fallback only when live providers found nothing (mods absent or worlds not loaded yet).
            for (WaypointDestination dest : WaypointFileFallback.readAll(mc)) {
                if (merged.size() >= 200) {
                    break;
                }
                merged.putIfAbsent(key(dest), dest);
            }
        }

        String currentDim = currentDimensionId(mc);
        List<WaypointDestination> sorted = new ArrayList<>(merged.values());
        sorted.sort((a, b) -> {
            boolean aCur = !currentDim.isEmpty() && a.dimension().equals(currentDim);
            boolean bCur = !currentDim.isEmpty() && b.dimension().equals(currentDim);
            if (aCur != bCur) {
                return aCur ? -1 : 1;
            }
            int bySource = a.source().compareToIgnoreCase(b.source());
            if (bySource != 0) {
                return bySource;
            }
            return a.name().compareToIgnoreCase(b.name());
        });
        return sorted;
    }

    public static List<String> describeProviders(Minecraft mc) {
        List<String> active = new ArrayList<>();
        if (JourneyMapAccessor.isAvailable()) {
            active.add("JourneyMap");
        }
        boolean xaeroMod = FabricLoader.getInstance().isModLoaded("xaerominimap")
                || FabricLoader.getInstance().isModLoaded("xaeroworldmap")
                || XaeroWaypointProvider.isAvailable();
        if (xaeroMod) {
            active.add("Xaero");
        }
        if (active.isEmpty() && !WaypointFileFallback.readAll(mc).isEmpty()) {
            active.add("files");
        }
        return active;
    }

    private static List<WaypointDestination> readJourneyMap(Minecraft mc) {
        try {
            return JourneyMapAccessor.getWaypoints(mc);
        } catch (LinkageError | RuntimeException e) {
            HappyGhastUtils.LOGGER.debug("JourneyMap provider failed: {}", e.toString());
            return List.of();
        }
    }

    private static List<WaypointDestination> readXaero(Minecraft mc) {
        try {
            return XaeroWaypointProvider.getWaypoints(mc);
        } catch (LinkageError | RuntimeException e) {
            HappyGhastUtils.LOGGER.debug("Xaero provider failed: {}", e.toString());
            return List.of();
        }
    }

    private static void safeAdd(Map<String, WaypointDestination> merged, List<WaypointDestination> list) {
        for (WaypointDestination dest : list) {
            if (merged.size() >= 200) {
                return;
            }
            merged.putIfAbsent(key(dest), dest);
        }
    }

    private static String key(WaypointDestination d) {
        return d.source() + "|" + d.name() + "|" + d.x() + "|" + d.y() + "|" + d.z();
    }

    private static String currentDimensionId(Minecraft mc) {
        try {
            if (mc != null && mc.level != null) {
                return mc.level.dimension().identifier().toString();
            }
        } catch (LinkageError | RuntimeException e) {
            HappyGhastUtils.LOGGER.debug("Could not resolve dimension: {}", e.toString());
        }
        return "";
    }
}
