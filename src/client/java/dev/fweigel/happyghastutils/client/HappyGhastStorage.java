package dev.fweigel.happyghastutils.client;

import dev.fweigel.happyghastutils.HappyGhastUtils;
import dev.fweigel.mobutils.core.client.sound.SoundVolumes;
import dev.fweigel.mobutils.core.client.storage.WorldScopedStorage;
import net.minecraft.client.Minecraft;

public class HappyGhastStorage {

    private static final WorldScopedStorage<SaveData> STORAGE =
            new WorldScopedStorage<>("happyghastutils", SaveData.class, HappyGhastUtils.LOGGER);

    private static class SaveData {
        // Only read, to move old per-world volumes into the shared table. No longer written.
        Float ghastVolume;
        Float ghastlingVolume;
        Boolean hydrationIndicatorEnabled;
        Boolean babyTimerEnabled;
        Boolean navigationHudEnabled;
    }

    public static void loadForWorld(Minecraft client) {
        STORAGE.loadForWorld(client).ifPresentOrElse(data -> {
            boolean migrated = migrateVolume(data.ghastVolume, HappyGhastConfig.GHAST_VOLUME_KEY)
                    | migrateVolume(data.ghastlingVolume, HappyGhastConfig.GHASTLING_VOLUME_KEY);
            HappyGhastConfig.setHydrationIndicatorEnabled(data.hydrationIndicatorEnabled == null || data.hydrationIndicatorEnabled);
            HappyGhastConfig.setBabyTimerEnabled(data.babyTimerEnabled == null || data.babyTimerEnabled);
            HappyGhastConfig.setNavigationHudEnabled(data.navigationHudEnabled == null || data.navigationHudEnabled);
            if (migrated) save();
        }, HappyGhastConfig::reset);
    }

    /**
     * Older versions saved the volumes per world. Carry such a value over once, unless the shared
     * table already has one (set by SoundUtils or an earlier migration).
     */
    private static boolean migrateVolume(Float legacy, String key) {
        if (legacy == null) return false;
        if (!SoundVolumes.isChanged(key) && Math.abs(legacy - 1.0f) > 0.001f) {
            SoundVolumes.set(key, legacy);
        }
        return true;
    }

    public static void save() {
        SaveData data = new SaveData();
        data.hydrationIndicatorEnabled = HappyGhastConfig.isHydrationIndicatorEnabled();
        data.babyTimerEnabled = HappyGhastConfig.isBabyTimerEnabled();
        data.navigationHudEnabled = HappyGhastConfig.isNavigationHudEnabled();
        STORAGE.save(data);
    }
}
