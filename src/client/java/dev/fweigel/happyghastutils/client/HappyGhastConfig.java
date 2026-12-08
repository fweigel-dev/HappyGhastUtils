package dev.fweigel.happyghastutils.client;

import dev.fweigel.mobutils.core.client.sound.SoundVolumes;

public class HappyGhastConfig {
    /** Volumes live in the shared fweigel-util-lib table, so SoundUtils and this mod always agree. */
    public static final String GHAST_VOLUME_KEY = "minecraft:entity.happy_ghast";
    public static final String GHASTLING_VOLUME_KEY = "minecraft:entity.ghastling";

    private static boolean hydrationIndicatorEnabled = true;
    private static boolean babyTimerEnabled = true;
    private static boolean navigationHudEnabled = true;

    public static float getGhastVolume() {
        return SoundVolumes.get(GHAST_VOLUME_KEY);
    }

    public static void setGhastVolume(float v) {
        SoundVolumes.set(GHAST_VOLUME_KEY, v);
    }

    public static float getGhastlingVolume() {
        return SoundVolumes.get(GHASTLING_VOLUME_KEY);
    }

    public static void setGhastlingVolume(float v) {
        SoundVolumes.set(GHASTLING_VOLUME_KEY, v);
    }

    public static boolean isHydrationIndicatorEnabled() {
        return hydrationIndicatorEnabled;
    }

    public static void setHydrationIndicatorEnabled(boolean enabled) {
        hydrationIndicatorEnabled = enabled;
    }

    public static void toggleHydrationIndicator() {
        hydrationIndicatorEnabled = !hydrationIndicatorEnabled;
    }

    public static boolean isBabyTimerEnabled() {
        return babyTimerEnabled;
    }

    public static void setBabyTimerEnabled(boolean enabled) {
        babyTimerEnabled = enabled;
    }

    public static void toggleBabyTimer() {
        babyTimerEnabled = !babyTimerEnabled;
    }

    public static boolean isNavigationHudEnabled() {
        return navigationHudEnabled;
    }

    public static void setNavigationHudEnabled(boolean enabled) {
        navigationHudEnabled = enabled;
    }

    public static void toggleNavigationHud() {
        navigationHudEnabled = !navigationHudEnabled;
    }

    public static void reset() {
        hydrationIndicatorEnabled = true;
        babyTimerEnabled = true;
        navigationHudEnabled = true;
    }
}
