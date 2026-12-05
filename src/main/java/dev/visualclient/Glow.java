package dev.visualclient;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;

/** Which entities get a glow outline on your screen (client-side only, others do not see it). */
public final class Glow {
    private Glow() {}

    public static boolean wants(Entity e) {
        Config c = Config.get();
        if (c.entityGlow == 0 && !c.itemHighlight) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || e == mc.player) return false;
        if (c.itemHighlight && e instanceof ItemEntity) return e.distanceTo(mc.player) < 48f;
        if (c.entityGlow == 0 || !(e instanceof LivingEntity)) return false;
        return switch (c.entityGlow) {
            case 1 -> e instanceof Player;
            case 2 -> !(e instanceof Player);
            default -> true;
        };
    }

    public static int color(Entity e) {
        return e instanceof ItemEntity ? 0xFFD54F : (Config.get().glowColor & 0xFFFFFF);
    }
}
