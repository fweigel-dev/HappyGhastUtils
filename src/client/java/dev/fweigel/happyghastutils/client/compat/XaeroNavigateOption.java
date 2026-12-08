package dev.fweigel.happyghastutils.client.compat;

import dev.fweigel.happyghastutils.client.GhastAutopilot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import xaero.hud.minimap.world.MinimapWorld;
import xaero.map.gui.IRightClickableElement;
import xaero.map.gui.dropdown.rightclick.RightClickOption;
import xaero.map.mods.SupportMods;
import xaero.map.mods.gui.Waypoint;

/**
 * "Autopilot here" entry in the right-click menu of a waypoint on Xaero's World Map.
 * Only loaded when Xaero's World Map is installed (see {@link XaeroMixinPlugin}).
 */
public final class XaeroNavigateOption extends RightClickOption {

    private final int x;
    private final int y;
    private final int z;

    private XaeroNavigateOption(String name, int index, IRightClickableElement target, Waypoint waypoint) {
        super(name, index, target);
        this.x = waypoint.getX();
        this.y = waypoint.getY();
        this.z = waypoint.getZ();
    }

    public static XaeroNavigateOption create(int index, IRightClickableElement target, Waypoint waypoint) {
        Minecraft mc = Minecraft.getInstance();
        boolean riding = mc.player != null && mc.player.getVehicle() instanceof HappyGhast;
        boolean otherDim = isOtherDimension(mc);
        String key = otherDim ? "happyghastutils.xaero.navigate.other_dim"
                : !riding ? "happyghastutils.xaero.navigate.not_riding"
                : "happyghastutils.xaero.navigate";
        XaeroNavigateOption option = new XaeroNavigateOption(key, index, target, waypoint);
        option.setActive(riding && !otherDim);
        return option;
    }

    /** The map can show another dimension's waypoints. Flying to those coordinates here makes no sense. */
    private static boolean isOtherDimension(Minecraft mc) {
        try {
            if (mc.level == null || SupportMods.xaeroMinimap == null) return false;
            MinimapWorld shown = SupportMods.xaeroMinimap.getMapWaypointWorld();
            ResourceKey<Level> dim = shown != null ? shown.getDimId() : null;
            return dim != null && !dim.equals(mc.level.dimension());
        } catch (LinkageError | RuntimeException e) {
            return false;
        }
    }

    @Override
    public void onAction(Screen screen) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || !(player.getVehicle() instanceof HappyGhast ghast)) return;
        GhastAutopilot.start(x, y, z, ghast);
        mc.setScreenAndShow(null);
    }
}
