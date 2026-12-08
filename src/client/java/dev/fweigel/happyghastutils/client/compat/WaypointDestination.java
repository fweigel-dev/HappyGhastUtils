package dev.fweigel.happyghastutils.client.compat;

/**
 * A map waypoint from any supported source (JourneyMap, Xaero's Minimap/WorldMap),
 * usable as an autopilot destination. Intentionally free of third-party types so it
 * can be used without those mods installed.
 */
public record WaypointDestination(String name, int x, int y, int z, String dimension, String source) {

    public String shortLabel() {
        return name + " (" + x + ", " + y + ", " + z + ")";
    }

    public String fullLabel() {
        String dim = dimension != null && !dimension.isEmpty() ? dimension : "?";
        return name + " [" + source + "] " + x + ", " + y + ", " + z + " (" + dim + ")";
    }
}
