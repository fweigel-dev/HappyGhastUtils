package dev.fweigel.happyghastutils.client.xaeromixin;

import dev.fweigel.happyghastutils.client.compat.XaeroNavigateOption;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xaero.map.gui.IRightClickableElement;
import xaero.map.gui.dropdown.rightclick.RightClickOption;
import xaero.map.mods.gui.Waypoint;
import xaero.map.mods.gui.WaypointReader;

import java.util.ArrayList;

/** Adds "Autopilot here" to the right-click menu of waypoints on Xaero's World Map. */
@Mixin(WaypointReader.class)
public abstract class XaeroWaypointMenuMixin {

    @Inject(method = "getRightClickOptions(Lxaero/map/mods/gui/Waypoint;Lxaero/map/gui/IRightClickableElement;)Ljava/util/ArrayList;",
            at = @At("RETURN"))
    private void happyghastutils$addAutopilot(Waypoint waypoint, IRightClickableElement target,
                                              CallbackInfoReturnable<ArrayList<RightClickOption>> cir) {
        ArrayList<RightClickOption> options = cir.getReturnValue();
        if (options != null) options.add(XaeroNavigateOption.create(options.size(), target, waypoint));
    }
}
