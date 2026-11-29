package dev.visualclient.mixin;

import dev.visualclient.Config;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Custom weather: only changes what you see on your own screen. */
@Mixin(Level.class)
public abstract class LevelMixin {
    @Inject(method = "getRainLevel", at = @At("HEAD"), cancellable = true, require = 0)
    private void loclient$rain(float partialTick, CallbackInfoReturnable<Float> cir) {
        int w = Config.get().weather;
        if (w == 0 || !((Level) (Object) this).isClientSide()) return;
        cir.setReturnValue(w == 1 ? 0f : 1f);
    }

    @Inject(method = "getThunderLevel", at = @At("HEAD"), cancellable = true, require = 0)
    private void loclient$thunder(float partialTick, CallbackInfoReturnable<Float> cir) {
        int w = Config.get().weather;
        if (w == 0 || !((Level) (Object) this).isClientSide()) return;
        cir.setReturnValue(w == 3 ? 1f : 0f);
    }
}
