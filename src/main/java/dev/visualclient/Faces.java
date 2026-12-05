package dev.visualclient;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.resources.SkinManager;
import net.minecraft.world.entity.player.PlayerSkin;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** Draws the face of your own skin (in a world it uses your player; in the menus it asks the skin manager). */
public final class Faces {
    private static PlayerSkin menuSkin;
    private static long lastTry;

    private Faces() {}

    private static PlayerSkin skin(Minecraft mc) {
        if (mc.player != null) return mc.player.getSkin();
        long now = System.currentTimeMillis();
        if (menuSkin == null && now - lastTry > 3000L) {
            lastTry = now;
            try {
                SkinManager sm = mc.getSkinManager();
                GameProfile gp = new GameProfile(mc.getUser().getProfileId(), mc.getUser().getName());
                // Find the skin lookup by its shape (one GameProfile in, a skin or a future out), so it
                // works whatever the method is called in this version.
                for (Method m : SkinManager.class.getMethods()) {
                    if (m.getParameterCount() != 1 || m.getParameterTypes()[0] != GameProfile.class) continue;
                    Class<?> r = m.getReturnType();
                    if (r == PlayerSkin.class) {
                        menuSkin = (PlayerSkin) m.invoke(sm, gp);
                        break;
                    }
                    if (CompletableFuture.class.isAssignableFrom(r)) {
                        Object res = m.invoke(sm, gp);
                        if (res instanceof CompletableFuture<?> f) {
                            f.thenAccept(o -> {
                                if (o instanceof Optional<?> opt && opt.isPresent() && opt.get() instanceof PlayerSkin s) {
                                    menuSkin = s;
                                }
                            });
                        }
                        break;
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        return menuSkin;
    }

    /** Draws your face; returns false (and draws nothing) when no skin is available yet. */
    public static boolean draw(GuiGraphics g, Minecraft mc, int x, int y, int size) {
        PlayerSkin s = skin(mc);
        if (s == null) return false;
        PlayerFaceRenderer.draw(g, s, x, y, size);
        return true;
    }
}
