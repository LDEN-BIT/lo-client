package dev.visualclient.mixin;

import dev.visualclient.Freelook;
import dev.visualclient.Glow;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public class EntityMixin {
    // While freelook is held, mouse movement turns the camera instead of the player.
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true, require = 0)
    private void visualclient$turn(double yaw, double pitch, CallbackInfo ci) {
        if (Freelook.active && (Object) this == Minecraft.getInstance().player) {
            Freelook.turn(yaw, pitch);
            ci.cancel();
        }
    }

    // The outline color of glowing entities.
    @Inject(method = "getTeamColor", at = @At("RETURN"), cancellable = true, require = 0)
    private void loclient$teamColor(CallbackInfoReturnable<Integer> cir) {
        Entity self = (Entity) (Object) this;
        if (Glow.wants(self)) cir.setReturnValue(Glow.color(self));
    }
}
