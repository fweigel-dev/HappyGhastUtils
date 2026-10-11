package dev.fweigel.happyghastutils.client;

import dev.fweigel.happyghastutils.client.ui.HappyGhastScreen;
import dev.fweigel.mobutils.core.client.compat.FweigelModMenuBase;

public class HappyGhastUtilsModMenu extends FweigelModMenuBase {
    public HappyGhastUtilsModMenu() {
        super(HappyGhastScreen::new);
    }
}
