package dev.visualclient.mixin;

import com.mojang.blaze3d.platform.Window;
import dev.visualclient.GuiScaleCap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Window.class)
public abstract class WindowMixin {
    // While the Lo Client menu is open, the GUI scale is capped (see GuiScaleCap).
    @Inject(method = "calculateScale", at = @At("RETURN"), cancellable = true, require = 0)
    private void loclient$cap(int guiScale, boolean forceUnicode, CallbackInfoReturnable<Integer> cir) {
        int cap = GuiScaleCap.cap;
        if (cap > 0 && cir.getReturnValueI() > cap) cir.setReturnValue(cap);
    }
}
