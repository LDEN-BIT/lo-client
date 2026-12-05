package dev.visualclient;

import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;

import java.util.List;

/**
 * CS Knives: swords are drawn as knives on your screen, colored by material (or a chosen/random
 * one), optionally with the enchant glint. Nothing changes in the real item or on the server.
 */
public final class Knives {
    public static final String[] MATERIALS = {"wood", "stone", "iron", "gold", "diamond", "netherite", "copper"};
    private static final String[] STYLES = {"tactical", "karambit"};
    private static final String[][] PREFIX = {
            {"wooden_", "0"}, {"stone_", "1"}, {"iron_", "2"}, {"golden_", "3"},
            {"diamond_", "4"}, {"netherite_", "5"}, {"copper_", "6"}};
    private static final Identifier[][] IDS = new Identifier[STYLES.length][MATERIALS.length];

    // Flip animation: the item definitions pick one of 12 models from custom_model_data[0].
    private static final int FRAMES = 12;
    private static final long FRAME_MS = 70L;
    private static long animStart = 0L;
    private static ItemStack lastHeld = ItemStack.EMPTY;

    private Knives() {}

    /** Plays the flip now (also used by the inspect key). */
    public static void play() {
        animStart = System.currentTimeMillis();
    }

    private static int frame() {
        if (animStart == 0L) return 0;
        int f = (int) ((System.currentTimeMillis() - animStart) / FRAME_MS) + 1;
        return f > FRAMES ? 0 : f;
    }

    /** Every tick: pulling out a knife plays the flip. */
    public static void tick(Minecraft mc) {
        Config c = Config.get();
        if (mc.player == null || !c.knives || !c.knifeAnim) {
            lastHeld = ItemStack.EMPTY;
            return;
        }
        ItemStack held = mc.player.getMainHandItem();
        if (held != lastHeld) {
            if (wants(held)) play();
            lastHeld = held;
        }
    }

    public static boolean wants(ItemStack stack) {
        return Config.get().knives && !stack.isEmpty() && stack.is(ItemTags.SWORDS);
    }

    /** The stack to draw instead of the real one: a copy that points at a knife model. */
    public static ItemStack apply(ItemStack stack) {
        if (!wants(stack)) return stack;
        Config c = Config.get();
        ItemStack copy = stack.copy();
        copy.set(DataComponents.ITEM_MODEL, id(c.knifeStyle, material(c, stack)));
        if (c.knifeGlint) copy.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, Boolean.TRUE);
        if (c.knifeAnim) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && stack == mc.player.getMainHandItem()) {
                int f = frame();
                if (f > 0) {
                    copy.set(DataComponents.CUSTOM_MODEL_DATA,
                            new CustomModelData(List.of((float) f), List.of(), List.of(), List.of()));
                }
            }
        }
        return copy;
    }

    private static int material(Config c, ItemStack stack) {
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        int auto = 2;
        for (String[] p : PREFIX) {
            if (path.startsWith(p[0])) auto = Integer.parseInt(p[1]);
        }
        int m = c.knifeMaterial;
        if (m == 0) return auto;                       // Auto: matches the sword
        if (m <= MATERIALS.length) return m - 1;       // a fixed material
        return Math.floorMod(path.hashCode() * 31 + c.knifeSeed * 7919, MATERIALS.length); // Random
    }

    private static Identifier id(int style, int material) {
        int s = Math.max(0, Math.min(STYLES.length - 1, style));
        if (IDS[s][material] == null) {
            IDS[s][material] = Identifier.fromNamespaceAndPath(VisualClient.MOD_ID,
                    "knife_" + STYLES[s] + "_" + MATERIALS[material]);
        }
        return IDS[s][material];
    }
}
