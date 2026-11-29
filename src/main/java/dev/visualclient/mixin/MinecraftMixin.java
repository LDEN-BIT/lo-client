package dev.visualclient.mixin;

import dev.visualclient.Glow;
import dev.visualclient.LoMultiplayerScreen;
import dev.visualclient.VisualTitleScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.Entity;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public class MinecraftMixin {
    // Swaps the vanilla title screen for the VisualClient one.
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true, require = 0)
    private Screen visualclient$title(Screen screen) {
        if (screen != null && screen.getClass() == TitleScreen.class) {
            return new VisualTitleScreen();
        }
        // Leaving a server (and other places) opens the vanilla server list: show ours instead.
        if (screen != null && screen.getClass() == JoinMultiplayerScreen.class) {
            return new LoMultiplayerScreen(new VisualTitleScreen());
        }
        return screen;
    }

    // Entity glow / dropped item highlight: ask the renderer to outline these entities.
    @Inject(method = "shouldEntityAppearGlowing", at = @At("RETURN"), cancellable = true, require = 0)
    private void loclient$glow(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && Glow.wants(entity)) cir.setReturnValue(true);
    }
}
