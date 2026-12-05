package dev.visualclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Type a player's name to look like them, and change what other players look like. */
public class SkinScreen extends Screen {
    private final Screen parent;
    private EditBox selfBox, playerBox, becomesBox;
    private int px, py, pw, ph, listY;
    private final List<String> rowKeys = new ArrayList<>();

    public SkinScreen(Screen parent) {
        super(Component.literal("Skins"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        Config c = Config.get();
        pw = Math.min(this.width - 16, 360);
        ph = Math.min(this.height - 16, 260);
        px = (this.width - pw) / 2;
        py = (this.height - ph) / 2;

        selfBox = new EditBox(this.font, px + 14, py + 46, pw - 28, 18, Component.literal("Your skin"));
        selfBox.setHint(Component.literal("A player's name"));
        selfBox.setMaxLength(16);
        selfBox.setValue(c.skinSelf == null ? "" : c.skinSelf);
        selfBox.setResponder(s -> c.skinSelf = s.trim());
        addRenderableWidget(selfBox);

        int half = (pw - 28 - 8) / 2;
        playerBox = new EditBox(this.font, px + 14, py + 94, half, 18, Component.literal("Player"));
        playerBox.setHint(Component.literal("Player to change"));
        playerBox.setMaxLength(16);
        addRenderableWidget(playerBox);
        becomesBox = new EditBox(this.font, px + 14 + half + 8, py + 94, half, 18, Component.literal("Looks like"));
        becomesBox.setHint(Component.literal("Looks like..."));
        becomesBox.setMaxLength(16);
        addRenderableWidget(becomesBox);

        addRenderableWidget(Button.builder(Component.literal("Add"), b -> {
            String p = playerBox.getValue().trim(), t = becomesBox.getValue().trim();
            if (!p.isEmpty() && !t.isEmpty()) {
                c.skinMap.put(p.toLowerCase(Locale.ROOT), t);
                playerBox.setValue("");
                becomesBox.setValue("");
                Config.save();
            }
        }).bounds(px + 14, py + 118, 60, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
                .bounds(px + pw - 14 - 80, py + ph - 30, 80, 20).build());
        listY = py + 150;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int mx = (int) event.x(), my = (int) event.y();
        if (event.button() == 0 && my >= listY && my < listY + rowKeys.size() * 14 && mx >= px + 14 && mx < px + pw - 14) {
            int index = (my - listY) / 14;
            if (index < rowKeys.size()) {
                Config.get().skinMap.remove(rowKeys.get(index));
                Config.save();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        Config c = Config.get();
        int accent = Hud.accent(c);
        g.fill(0, 0, this.width, this.height, 0x99000000);
        UI.roundRect(g, px, py, pw, ph, 14, 0xF40C0C10);
        UI.roundRing(g, px, py, pw, ph, 14, 0x26FFFFFF);
        g.drawString(this.font, "Skins", px + 14, py + 14, 0xFFFFFFFF, false);
        g.drawString(this.font, "Works for players who are on your current server.", px + 14, py + 26, 0xFF7C7C88, false);
        g.drawString(this.font, "Your skin", px + 14, py + 36, 0xFF8888A0, false);
        g.drawString(this.font, "Change another player's skin", px + 14, py + 84, 0xFF8888A0, false);

        rowKeys.clear();
        int y = listY;
        for (Map.Entry<String, String> e : c.skinMap.entrySet()) {
            if (y > py + ph - 40) break;
            rowKeys.add(e.getKey());
            UI.roundRect(g, px + 14, y, pw - 28, 12, 6, 0x10FFFFFF);
            g.drawString(this.font, e.getKey() + "  ->  " + e.getValue(), px + 22, y + 2, 0xFFE0E0E8, false);
            g.drawString(this.font, "x", px + pw - 24, y + 2, 0xFFFF8888, false);
            y += 14;
        }
        if (rowKeys.isEmpty()) {
            g.drawString(this.font, "No other players changed. Click a row later to remove it.", px + 14, listY + 2, 0xFF6C6C78, false);
        }
    }

    @Override
    public void removed() {
        Config.save();
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }
}
