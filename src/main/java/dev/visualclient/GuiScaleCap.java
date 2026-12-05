package dev.visualclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/**
 * The Lo Client menu is laid out for a screen about 640 x 360 GUI pixels. On large monitors the
 * game's Auto GUI scale makes the screen much smaller than that (for example 427 x 240 at 1440p),
 * so while the menu is open the GUI scale is capped to keep everything readable and in place.
 * It goes back to your normal scale as soon as you leave the menu.
 */
public final class GuiScaleCap {
    /** 0 = no cap. Read by WindowMixin. */
    public static int cap = 0;
    private static boolean broken = false;

    private GuiScaleCap() {}

    /** Called from the menu's init(). Returns true when the screen was resized (so init runs again). */
    public static boolean want(Minecraft mc) {
        if (broken) return false;
        int desired = Math.max(1, (int) Math.floor(Math.min(mc.getWindow().getWidth() / 640.0, mc.getWindow().getHeight() / 360.0)));
        if (cap == desired) return false;
        cap = desired;
        if (mc.getWindow().getGuiScale() <= desired) return false;
        mc.resizeDisplay();
        if (mc.getWindow().getGuiScale() > desired) { // the cap did not take effect: carry on as normal
            broken = true;
            cap = 0;
            return false;
        }
        return true;
    }

    private static boolean keep(Screen s) {
        return s instanceof LoMenuScreen || s instanceof ColorPickerScreen
                || s instanceof BuddyScreen || s instanceof SkinScreen;
    }

    /** Every tick: once the menu (and its sub-screens) are closed, restore the normal GUI scale. */
    public static void tick(Minecraft mc) {
        if (cap != 0 && !keep(mc.screen)) {
            cap = 0;
            mc.resizeDisplay();
        }
    }
}
