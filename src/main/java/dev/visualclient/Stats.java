package dev.visualclient;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Combat information, read from what your own client already knows (hits you land, hits you take,
 * what you are looking at). Nothing here changes gameplay or sends anything to the server.
 */
public final class Stats {
    public static int combo;
    public static long lastHitMs, lastHurtMs, confirmMs;
    public static double lastDamage, totalDamage;
    public static LivingEntity target;
    public static long targetMs;

    // FPS history for the menu graph: one sample per second
    public static final int[] FPS = new int[60];
    public static int fpsHead;
    private static long lastFpsMs;
    private static LivingEntity watch;

    private static LivingEntity pending;
    private static int pendingTicks;
    private static float pendingHealth;
    private static boolean wasAttackDown;
    private static int prevHurt;

    private Stats() {}

    private static void reset() {
        combo = 0;
        target = null;
        pending = null;
        wasAttackDown = false;
        prevHurt = 0;
    }

    public static boolean inCombat() {
        long now = System.currentTimeMillis();
        return now - Math.max(lastHitMs, lastHurtMs) < 15_000L && Math.max(lastHitMs, lastHurtMs) > 0;
    }

    public static int combatSeconds() {
        return (int) ((System.currentTimeMillis() - Math.max(lastHitMs, lastHurtMs)) / 1000L);
    }

    public static void tick(Minecraft mc) {
        Player p = mc.player;
        if (p == null || mc.level == null) {
            reset();
            return;
        }
        long now = System.currentTimeMillis();

        if (now - lastFpsMs >= 1000L) {
            lastFpsMs = now;
            FPS[fpsHead] = mc.getFps();
            fpsHead = (fpsHead + 1) % FPS.length;
        }

        // What you are looking at becomes your target.
        if (mc.crosshairPickEntity instanceof LivingEntity looked && looked != p) {
            target = looked;
            targetMs = now;
        }

        // A swing at something you are looking at: wait a few ticks to see if it really got hurt.
        boolean down = mc.options.keyAttack.isDown();
        if (down && !wasAttackDown && mc.screen == null
                && mc.crosshairPickEntity instanceof LivingEntity le && p.distanceTo(le) <= 6.5f) {
            pending = le;
            pendingTicks = 0;
            pendingHealth = le.getHealth();
        }
        wasAttackDown = down;

        if (pending != null) {
            pendingTicks++;
            if (pending.isRemoved() || pendingTicks > 8) {
                pending = null;
            } else if (pending.hurtTime > 0) {
                combo++;
                watch = pending;
                Fx.hit(mc, pending);
                lastHitMs = now;
                confirmMs = now;
                double dealt = pendingHealth - pending.getHealth();
                if (dealt > 0) {
                    lastDamage = dealt;
                    totalDamage += dealt;
                }
                pending = null;
            }
        }

        // Getting hit breaks your combo.
        if (p.hurtTime > 0 && prevHurt == 0) {
            combo = 0;
            lastHurtMs = now;
        }
        prevHurt = p.hurtTime;
        if (combo > 0 && now - lastHitMs > 3000L) combo = 0;

        if (watch != null) {
            if (watch.isDeadOrDying() || watch.isRemoved()) {
                if (now - lastHitMs < 3000L) Fx.kill(mc, watch);
                watch = null;
            } else if (now - lastHitMs > 3000L) {
                watch = null;
            }
        }
        Fx.drift(mc);

        if (target != null && (target.isRemoved() || now - targetMs > 6000L)) target = null;
    }
}
