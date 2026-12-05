package dev.visualclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.PlayerSkin;

import java.util.Locale;

/**
 * Skin changer: you (or any other player) can look like a player who is on your current server.
 * Purely on your own screen; nothing is sent anywhere and nobody else sees the change.
 */
public final class SkinSwap {
    private SkinSwap() {}

    /** The skin to show for this player instead of their own, or null to leave it alone. */
    public static PlayerSkin override(AbstractClientPlayer player) {
        Config c = Config.get();
        if (!c.skinSwap) return null;
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null) return null;

        String name = player.getName().getString();
        String target = (mc.player != null && player == mc.player)
                ? c.skinSelf
                : c.skinMap.get(name.toLowerCase(Locale.ROOT));
        if (target == null || target.isBlank() || target.equalsIgnoreCase(name)) return null;

        PlayerInfo info = mc.getConnection().getPlayerInfo(target.trim());
        return info == null ? null : info.getSkin();
    }
}
