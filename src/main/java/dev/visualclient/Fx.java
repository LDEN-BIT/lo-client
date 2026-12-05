package dev.visualclient;

import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.LivingEntity;

import java.util.Random;

/** Small client-side particle effects. They only exist on your screen. */
public final class Fx {
    private static final Random R = new Random();

    private Fx() {}

    public static void hit(Minecraft mc, LivingEntity e) {
        if (!Config.get().hitEffects || mc.level == null) return;
        double x = e.getX(), y = e.getY() + e.getBbHeight() * 0.6, z = e.getZ();
        for (int i = 0; i < 10; i++) {
            mc.level.addParticle(ParticleTypes.CRIT, x, y, z,
                    (R.nextDouble() - 0.5) * 0.6, R.nextDouble() * 0.5, (R.nextDouble() - 0.5) * 0.6);
        }
    }

    public static void kill(Minecraft mc, LivingEntity e) {
        if (!Config.get().killEffect || mc.level == null) return;
        double x = e.getX(), y = e.getY() + e.getBbHeight() * 0.5, z = e.getZ();
        for (int i = 0; i < 24; i++) {
            mc.level.addParticle(ParticleTypes.TOTEM_OF_UNDYING, x, y, z,
                    (R.nextDouble() - 0.5) * 0.8, R.nextDouble() * 0.7, (R.nextDouble() - 0.5) * 0.8);
        }
    }

    public static void drift(Minecraft mc) {
        if (!Config.get().drift || mc.player == null || mc.level == null) return;
        if (mc.player.tickCount % 3 != 0) return;
        double a = R.nextDouble() * Math.PI * 2, r = 2 + R.nextDouble() * 5;
        mc.level.addParticle(ParticleTypes.END_ROD,
                mc.player.getX() + Math.cos(a) * r, mc.player.getY() + R.nextDouble() * 3, mc.player.getZ() + Math.sin(a) * r,
                0, 0.01 + R.nextDouble() * 0.01, 0);
    }
}
