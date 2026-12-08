package dev.fweigel.happyghastutils.client.compat;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.fweigel.happyghastutils.HappyGhastUtils;
import dev.fweigel.mobutils.core.client.storage.WorldIdentifierResolver;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Disk fallback for map waypoints when the live APIs are unavailable.
 *
 * <ul>
 *   <li>JourneyMap: {@code journeymap/data/sp|mp/&lt;world&gt;/waypoints/*.json}
 *   (legacy/compat layout; 6.x primarily uses {@code WaypointData.dat}, which is why
 *   the live API in {@link JourneyMapAccessor} is the preferred path).</li>
 *   <li>Xaero's Minimap: {@code xaero/minimap/<world>/dim%<n>/mw$<set>.txt} (current) and
 *   {@code XaeroWaypoints/<world>/...} (legacy). Only the folder of the world you are in is read.
 *   Line format {@code waypoint:name:initials:x:y:z:color:disabled:...}.</li>
 * </ul>
 */
public final class WaypointFileFallback {

    private static final int MAX_FILES = 40;
    private static final int MAX_TOTAL = 200;

    private WaypointFileFallback() {}

    public static List<WaypointDestination> readAll(Minecraft mc) {
        List<WaypointDestination> out = new ArrayList<>();
        try {
            Path gameDir = FabricLoader.getInstance().getGameDir();
            readJourneyMapJson(gameDir.resolve("journeymap").resolve("data"), out);
            String worldId = mc != null ? WorldIdentifierResolver.resolve(mc) : null;
            if (worldId != null) {
                readXaeroTxt(currentWorldFolder(gameDir.resolve("xaero").resolve("minimap"), worldId), out);
                readXaeroTxt(currentWorldFolder(gameDir.resolve("XaeroWaypoints"), worldId), out);
            }
        } catch (RuntimeException e) {
            HappyGhastUtils.LOGGER.debug("Waypoint file fallback failed: {}", e.toString());
        }
        return out;
    }

    // ── JourneyMap JSON ──────────────────────────────────────────────────────

    private static void readJourneyMapJson(Path dataDir, List<WaypointDestination> out) {
        if (!Files.isDirectory(dataDir)) {
            return;
        }
        List<Path> files = new ArrayList<>();
        collect(dataDir, files, 4, (dir, name) -> {
            String lower = name.toLowerCase(Locale.ROOT);
            return lower.endsWith(".json") && dir.getFileName() != null
                    && dir.getFileName().toString().equalsIgnoreCase("waypoints");
        });
        for (Path file : files) {
            if (out.size() >= MAX_TOTAL) {
                return;
            }
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                JsonElement el = JsonParser.parseReader(reader);
                if (!el.isJsonObject()) {
                    continue;
                }
                JsonObject o = el.getAsJsonObject();
                if (o.has("enable") && !o.get("enable").getAsBoolean()) {
                    continue;
                }
                String name = o.has("name") ? o.get("name").getAsString() : null;
                int x = o.get("x").getAsInt();
                int y = o.get("y").getAsInt();
                int z = o.get("z").getAsInt();
                String dim = "";
                if (o.has("dimensions") && o.get("dimensions").isJsonArray()) {
                    JsonArray dims = o.getAsJsonArray("dimensions");
                    if (!dims.isEmpty()) {
                        dim = dims.get(0).getAsString();
                    }
                }
                if (name == null || name.isBlank()) {
                    name = x + ", " + y + ", " + z;
                }
                out.add(new WaypointDestination(name, x, y, z, dim, "JourneyMap"));
            } catch (IOException | RuntimeException e) {
                HappyGhastUtils.LOGGER.debug("Skipping {}: {}", file, e.toString());
            }
        }
    }

    // ── Xaero TXT ────────────────────────────────────────────────────────────

    private static void readXaeroTxt(Path root, List<WaypointDestination> out) {
        if (root == null || !Files.isDirectory(root)) {
            return;
        }
        List<Path> files = new ArrayList<>();
        // Current files are named after the waypoint set, e.g. "mw$default_1.txt".
        collect(root, files, 6, (dir, name) -> {
            String lower = name.toLowerCase(Locale.ROOT);
            return lower.equals("waypoints.txt") || (lower.startsWith("mw") && lower.endsWith(".txt"));
        });
        for (Path file : files) {
            if (out.size() >= MAX_TOTAL) {
                return;
            }
            String dim = dimensionFromPath(root, file);
            try {
                List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
                for (String line : lines) {
                    if (out.size() >= MAX_TOTAL) {
                        return;
                    }
                    WaypointDestination dest = parseXaeroLine(line, dim);
                    if (dest != null) {
                        out.add(dest);
                    }
                }
            } catch (IOException | RuntimeException e) {
                HappyGhastUtils.LOGGER.debug("Skipping {}: {}", file, e.toString());
            }
        }
    }

    /**
     * Finds the Xaero folder of the current world. Xaero keeps spaces and other characters in
     * folder names ("New World"), so both sides are cleaned the same way before comparing.
     */
    private static Path currentWorldFolder(Path root, String worldId) {
        if (!Files.isDirectory(root)) return null;
        String wanted = cleanName(worldId);
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(root, Files::isDirectory)) {
            for (Path dir : stream) {
                if (cleanName(dir.getFileName().toString()).equalsIgnoreCase(wanted)) return dir;
            }
        } catch (IOException e) {
            HappyGhastUtils.LOGGER.debug("Skipping dir {}: {}", root, e.toString());
        }
        return null;
    }

    private static String cleanName(String name) {
        return name.trim().replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    static WaypointDestination parseXaeroLine(String line, String dim) {
        if (line == null) {
            return null;
        }
        String t = line.strip();
        if (t.isEmpty() || t.startsWith("#")) {
            return null;
        }
        String lower = t.toLowerCase(Locale.ROOT);
        if (!lower.startsWith("waypoint:") && !lower.startsWith("xaero-waypoint:")) {
            return null;
        }
        // waypoint:name:initials:x:y:z:color:disabled:type:set:...
        String[] p = t.split(":", -1);
        if (p.length < 6) {
            return null;
        }
        try {
            String name = p[1].isBlank() ? p[3] + ", " + p[4] + ", " + p[5] : p[1];
            int x = Integer.parseInt(p[3].strip());
            int y = Integer.parseInt(p[4].strip());
            int z = Integer.parseInt(p[5].strip());
            return new WaypointDestination(name, x, y, z, dim != null ? dim : "", "Xaero");
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String dimensionFromPath(Path root, Path file) {
        try {
            Path rel = root.relativize(file.getParent());
            for (Path part : rel) {
                String s = part.toString();
                String low = s.toLowerCase(Locale.ROOT).replace("%", "");
                if (low.equals("dim0") || low.equals("dim 0") || low.equals("null")
                        || low.equals("overworld") || low.endsWith("overworld")) {
                    return "minecraft:overworld";
                }
                if (low.equals("dim-1") || low.equals("dim -1") || low.equals("the-nether")
                        || low.endsWith("the_nether") || low.endsWith("nether")) {
                    return "minecraft:the_nether";
                }
                if (low.equals("dim1") || low.equals("dim 1") || low.equals("the-end")
                        || low.endsWith("the_end") || low.endsWith("end")) {
                    return "minecraft:the_end";
                }
                if (s.contains(":")) {
                    return s;
                }
            }
        } catch (RuntimeException e) {
            HappyGhastUtils.LOGGER.debug("Dimension inference failed: {}", e.toString());
        }
        return "";
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    private interface NameFilter {
        boolean accept(Path dir, String fileName);
    }

    private static void collect(Path dir, List<Path> out, int depth, NameFilter filter) {
        if (depth < 0 || out.size() >= MAX_FILES * 4) {
            return;
        }
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir)) {
            for (Path child : stream) {
                if (out.size() >= MAX_FILES * 4) {
                    return;
                }
                if (Files.isDirectory(child)) {
                    collect(child, out, depth - 1, filter);
                } else if (filter.accept(dir, child.getFileName().toString())) {
                    out.add(child);
                    if (out.size() >= MAX_FILES) {
                        return;
                    }
                }
            }
        } catch (IOException e) {
            HappyGhastUtils.LOGGER.debug("Skipping dir {}: {}", dir, e.toString());
        }
    }
}
