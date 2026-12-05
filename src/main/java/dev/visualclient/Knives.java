package dev.visualclient;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;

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

    private Knives() {}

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
