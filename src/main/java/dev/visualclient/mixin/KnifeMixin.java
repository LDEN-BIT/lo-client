package dev.visualclient.mixin;

import dev.visualclient.Knives;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ItemModelResolver.class)
public abstract class KnifeMixin {
    // CS Knives: while the module is on, swords are drawn with a knife model instead.
    @ModifyVariable(method = "appendItemLayers", at = @At("HEAD"), argsOnly = true, require = 0)
    private ItemStack loclient$knife(ItemStack stack) {
        return Knives.apply(stack);
    }
}
