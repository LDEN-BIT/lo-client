package dev.visualclient;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * The Lo Client menu: a sidebar, a Home dashboard, and module pages made of cards
 * (name, one-line description, switch). Opens with the settings key or from the main menu.
 */
public class LoMenuScreen extends Screen {
    private record Nav(String title, int tab, String section) {}

    private static final Nav[] NAV = {
            new Nav("Home", -1, null),
            new Nav("Combat", 8, "MODULES"),
            new Nav("Visuals", 2, null),
            new Nav("World", 4, null),
            new Nav("Player", 3, null),
            new Nav("Buddy", 7, null),
            new Nav("Knives", 9, null),
            new Nav("Skins", 10, null),
            new Nav("HUD", 0, null),
            new Nav("Keybinds", 6, "CLIENT"),
            new Nav("Profiles", 5, null),
            new Nav("Settings", 1, null),
    };
    private static final String[] TAB_NAMES = {"HUD", "Settings", "Visuals", "Player", "World", "Profiles",
            "Keybinds", "Buddy", "Combat", "Knives", "Skins"};
    private static final String[] CROSSHAIRS = {"Vanilla", "Dot", "Cross", "Circle"};
    private static final int[] MODULE_TABS = {8, 2, 4, 3, 7, 9, 10, 0};

    private static final int CARD_H = 36, PITCH = 42, SIDE_W = 128;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH);

    private static int navIndex = 0;
    private static String status = "";
    private static String query = "";
    private static boolean searchFocus = false;

    private enum Kind { TOGGLE, SLIDER, CYCLE, ACTION, COLOR }

    private static final class Item {
        Kind kind;
        String label, desc;
        int x, y, w, h;
        Supplier<Boolean> on;
        Supplier<String> text;
        IntSupplier color;
        GhostSlider slider;
        AbstractWidget widget;
        boolean skip;
        float min, max, hover;
        boolean over;
    }

    private record Entry(String label, int tab, Supplier<Boolean> get, Consumer<Boolean> set) {}

    private final Screen parent;
    private final List<Item> items = new ArrayList<>();
    private final List<Entry> dryList = new ArrayList<>();
    private final int[] tabTotal = new int[TAB_NAMES.length];
    private final int[] tabActive = new int[TAB_NAMES.length];
    private final boolean[] navOver = new boolean[NAV.length];
    private final int[] navY = new int[NAV.length];
    private final int[] sectionY = new int[NAV.length];
    private int rowH = 20;

    private int px, py, pw, ph, cx, cy, colW, viewH, contentRight;
    private int slot;
    private boolean rebuild, dry, filtering;
    private int dryTab, buildingTab;
    private long lastCount;
    private String waitingId;
    private EditBox searchBox;

    private float scroll = 0f, scrollTarget = 0f;
    private boolean draggingBar = false;
    private long openTime = 0L, lastFrame = 0L;

    public LoMenuScreen(Screen parent) {
        super(Component.literal("Lo Client"));
        this.parent = parent;
    }

    // -------------------------------------------------------------------- text

    private Component tx(String s, String font) {
        return Component.literal(s).withStyle(Style.EMPTY.withFont(
                new FontDescription.Resource(Identifier.fromNamespaceAndPath(VisualClient.MOD_ID, font))));
    }

    private int tw(String s) {
        return this.font.width(tx(s, "menu_text"));
    }

    private void text(GuiGraphics g, String s, int x, int y, int color) {
        g.drawString(this.font, tx(s, "menu_text"), x, y, color, false);
    }

    private void head(GuiGraphics g, String s, int x, int capTop, int color) {
        g.drawString(this.font, tx(s, "menu_head"), x, capTop + 3, color, false);
    }

    private String trimHead(String s, int maxWidth) {
        if (maxWidth <= 0) return "";
        if (this.font.width(tx(s, "menu_head")) <= maxWidth) return s;
        while (s.length() > 1 && this.font.width(tx(s + "...", "menu_head")) > maxWidth) s = s.substring(0, s.length() - 1);
        return s + "...";
    }

    private String trim(String s, int maxWidth) {
        if (maxWidth <= 0) return "";
        if (tw(s) <= maxWidth) return s;
        while (s.length() > 1 && tw(s + "...") > maxWidth) s = s.substring(0, s.length() - 1);
        return s + "...";
    }

    // ------------------------------------------------------------------ layout

    @Override
    protected void init() {
        if (GuiScaleCap.want(Minecraft.getInstance())) return; // the screen was resized; init runs again
        clearWidgets();
        items.clear();
        slot = 0;
        filtering = false;
        if (openTime == 0L) openTime = System.currentTimeMillis();
        Config c = Config.get();

        pw = Math.min(this.width - 12, 620);
        ph = Math.min(this.height - 12, 340);
        px = (this.width - pw) / 2;
        py = (this.height - ph) / 2;
        contentRight = px + pw - 18;
        cx = px + SIDE_W + 14;
        cy = py + 46;
        colW = (contentRight - cx - 8) / 2;
        viewH = ph - 46 - 22;
        rowH = ph >= 360 ? 20 : 16;
        refreshCounts();

        // Search box
        if (searchBox == null) {
            searchBox = new EditBox(this.font, 0, 0, 120, 18, Component.literal("Search"));
            searchBox.setMaxLength(32);
            searchBox.setHint(Component.literal("Search for a module"));
        }
        searchBox.setResponder(null);
        searchBox.setWidth(Math.max(80, Math.min(160, contentRight - cx - 230)));
        searchBox.setX(contentRight - searchBox.getWidth() - 20);
        searchBox.setY(py + 10);
        if (!searchBox.getValue().equalsIgnoreCase(query)) searchBox.setValue(query);
        searchBox.setResponder(s -> {
            String q = s.trim().toLowerCase(Locale.ROOT);
            if (!q.equals(query)) {
                query = q;
                scroll = 0f;
                scrollTarget = 0f;
                rebuild = true;
            }
        });
        addRenderableWidget(searchBox);
        if (searchFocus) {
            setFocused(searchBox);
            searchBox.setFocused(true);
        }

        // Sidebar
        int y = py + 46;
        for (int i = 0; i < NAV.length; i++) {
            if (NAV[i].section() != null) {
                sectionY[i] = y + 4;
                y += 18;
            }
            navY[i] = y;
            final int index = i;
            addRenderableWidget(UI.ghost(px + 8, y, SIDE_W - 14, rowH, () -> goTo(index)));
            y += rowH + 2;
        }
        addRenderableWidget(UI.ghost(px + pw - 24, py + 8, 16, 16, this::onClose));

        // Content
        if (!query.isEmpty()) {
            filtering = true;
            for (int t = 0; t < TAB_NAMES.length; t++) {
                buildingTab = t;
                buildTab(t, c);
            }
            filtering = false;
        } else if (navIndex == 0) {
            buildHome();
        } else {
            buildTab(NAV[navIndex].tab(), c);
        }
        scrollTarget = Mth.clamp(scrollTarget, 0f, maxScroll());
        scroll = Mth.clamp(scroll, 0f, maxScroll());
    }

    private void goTo(int index) {
        navIndex = index;
        scroll = 0f;
        scrollTarget = 0f;
        if (!query.isEmpty()) {
            query = "";
            searchBox.setValue("");
        }
        rebuild = true;
    }

    private void goToTab(int tab) {
        for (int i = 0; i < NAV.length; i++) {
            if (NAV[i].tab() == tab) {
                goTo(i);
                return;
            }
        }
    }

    /** Counts the switches on every page (without building any widgets). */
    private void refreshCounts() {
        Config c = Config.get();
        dry = true;
        java.util.Arrays.fill(tabTotal, 0);
        java.util.Arrays.fill(tabActive, 0);
        dryList.clear();
        for (int t = 0; t < TAB_NAMES.length; t++) {
            dryTab = t;
            buildTab(t, c);
        }
        dry = false;
        lastCount = System.currentTimeMillis();
    }

    private int totalModules() {
        int n = 0;
        for (int t : MODULE_TABS) n += tabTotal[t];
        return n;
    }

    private int activeModules() {
        int n = 0;
        for (int t : MODULE_TABS) n += tabActive[t];
        return n;
    }

    // ------------------------------------------------------------ Home widgets

    private int hx, hy, hw, mw;

    private List<Entry> activeEntries() {
        List<Entry> list = new ArrayList<>();
        for (int t : MODULE_TABS) {
            for (Entry e : dryList) {
                if (e.tab() == t && e.get().get()) list.add(e);
            }
        }
        return list;
    }

    private void buildHome() {
        hx = cx;
        hy = cy;
        hw = contentRight - cx;
        mw = hw * 62 / 100;

        // category cells (2 columns x 3 rows) inside the modules card
        int cellW = (mw - 82 - 8) / 2;
        for (int i = 0; i < MODULE_TABS.length; i++) {
            final int tab = MODULE_TABS[i];
            int x = hx + 80 + (i % 2) * (cellW + 4), y = hy + 60 + 24 + (i / 2) * 20;
            addRenderableWidget(UI.ghost(x, y, cellW, 20, () -> goToTab(tab)));
        }
        // active list rows
        int ax = hx + mw + 8;
        List<Entry> active = activeEntries();
        for (int i = 0; i < Math.min(5, active.size()); i++) {
            final Entry e = active.get(i);
            addRenderableWidget(UI.ghost(ax + 4, hy + 60 + 20 + i * 14, hw - mw - 8 - 8, 13, () -> {
                e.set().accept(!e.get().get());
                rebuild = true;
            }));
        }
        int bw = hw / 2 - 4;
        addRenderableWidget(UI.ghost(hx + bw - 60, hy + 178 + 34, 56, 16, () -> goToTab(5)));
        addRenderableWidget(UI.ghost(hx + hw - 70, hy + 178 + 34, 66, 16, () -> {
            if (Minecraft.getInstance().player != null) {
                Minecraft.getInstance().setScreen(new HudEditorScreen(this));
            } else {
                status = "Join a world first to edit the layout.";
            }
        }));
    }

    // ----------------------------------------------------------- tab contents

    private void buildTab(int t, Config c) {
        switch (t) {
            case 0 -> {
                action("Move HUD elements", "Edit layout", () -> {
                    if (Minecraft.getInstance().player != null) {
                        Minecraft.getInstance().setScreen(new HudEditorScreen(this));
                    } else {
                        status = "Join a world first to edit the layout.";
                    }
                });
                action("Reset positions", "Reset", () -> {
                    c.resetPositions();
                    Config.save();
                });
                toggle("HUD", () -> c.hud, v -> c.hud = v);
                toggle("Keystrokes", () -> c.keystrokes, v -> c.keystrokes = v);
                toggle("FPS", () -> c.fps, v -> c.fps = v);
                toggle("Coordinates", () -> c.coords, v -> c.coords = v);
                toggle("Facing", () -> c.facing, v -> c.facing = v);
                toggle("Ping", () -> c.ping, v -> c.ping = v);
                toggle("Clock", () -> c.clock, v -> c.clock = v);
                toggle("Biome", () -> c.biome, v -> c.biome = v);
                toggle("Light level", () -> c.light, v -> c.light = v);
                toggle("CPS", () -> c.cps, v -> c.cps = v);
                toggle("Armor durability", () -> c.armor, v -> c.armor = v);
                toggle("Potion effects", () -> c.effects, v -> c.effects = v);
                toggle("Compass", () -> c.compass, v -> c.compass = v);
                toggle("Sprint / sneak", () -> c.sprintIndicator, v -> c.sprintIndicator = v);
            }
            case 1 -> {
                action("Classic menu", "Open", () -> Minecraft.getInstance().setScreen(new SettingsScreen(this)));
                toggle("Rainbow accent", () -> c.rainbow, v -> c.rainbow = v);
                color("Theme color", () -> c.accentColor, v -> { c.accentColor = v; c.rainbow = false; }, null);
                color("HUD text color", () -> c.hudTextColor, v -> c.hudTextColor = v, null);
                color("Panel color", () -> c.panelColor, v -> c.panelColor = v, null);
                slider("Panel opacity", 0f, 1f, () -> c.bgOpacity, v -> c.bgOpacity = v);
                cycle("Crosshair", CROSSHAIRS, () -> c.crosshair, v -> c.crosshair = v);
                color("Crosshair color", () -> c.crosshairColor, v -> c.crosshairColor = v, null);
                color("Crosshair on target", () -> c.crosshairTargetColor, v -> c.crosshairTargetColor = v, null);
                toggle("Sakura loading screen", () -> c.sakura, v -> c.sakura = v);
                toggle("Hover sounds", () -> c.hoverSounds, v -> c.hoverSounds = v);
                toggle("Custom click sound", () -> c.customClick, v -> c.customClick = v);
                String[] fonts = LoFonts.names();
                cycle("Font", fonts, () -> Math.max(0, java.util.Arrays.asList(fonts).indexOf(c.font)), v -> {
                    c.font = fonts[v];
                    Config.save();
                    status = "Font: " + fonts[v];
                });
            }
            case 2 -> {
                toggle("Hit effects", () -> c.hitEffects, v -> c.hitEffects = v);
                toggle("Kill effect", () -> c.killEffect, v -> c.killEffect = v);
                toggle("Drift particles", () -> c.drift, v -> c.drift = v);
                toggle("Fullbright", () -> c.fullbright, v -> c.fullbright = v);
                cycle("Weather", new String[]{"Default", "Clear", "Rain", "Thunder"}, () -> c.weather, v -> c.weather = v);
                cycle("Entity glow", new String[]{"Off", "Players", "Mobs", "All"}, () -> c.entityGlow, v -> c.entityGlow = v);
                color("Glow color", () -> c.glowColor, v -> c.glowColor = v, null);
                toggle("Highlight dropped items", () -> c.itemHighlight, v -> c.itemHighlight = v);
                toggle("Durability percent tooltip", () -> c.durabilityPct, v -> c.durabilityPct = v);
                toggle("Sky tint", () -> c.skyTint, v -> c.skyTint = v);
                color("Sky color", () -> c.skyColor, v -> c.skyColor = v, null);
                slider("Sky strength", 0f, 1f, () -> c.skyStrength, v -> c.skyStrength = v);
                toggle("Cloud tint", () -> c.cloudTint, v -> c.cloudTint = v);
                color("Cloud color", () -> c.cloudColor, v -> c.cloudColor = v, null);
                slider("Star field boost", 0f, 1f, () -> c.starBoost, v -> c.starBoost = v);
                toggle("Block outline color", () -> c.outlineEnabled, v -> c.outlineEnabled = v);
                color("Outline color", () -> c.outlineColor, v -> c.outlineColor = v, null);
                slider("Particles", 0f, 1f, () -> c.particles, v -> c.particles = v);
            }
            case 3 -> {
                toggle("Freelook", () -> c.freelook, v -> c.freelook = v);
                toggle("Freelook third person", () -> c.freelookThirdPerson, v -> c.freelookThirdPerson = v);
                toggle("Freecam", () -> c.freecam, v -> c.freecam = v);
                slider("Freecam speed", 0.1f, 3f, () -> c.freecamSpeed, v -> c.freecamSpeed = v);
                slider("Zoom strength", 0.05f, 0.8f, () -> c.zoom, v -> c.zoom = v);
                slider("Third-person distance", 0.5f, 3f, () -> c.thirdPersonDistance, v -> c.thirdPersonDistance = v);
            }
            case 4 -> {
                toggle("Show waypoints", () -> c.showWaypoints, v -> c.showWaypoints = v);
                action("New waypoint here", "Add", () -> {
                    Waypoints.addHere(null);
                    rebuild = true;
                });
                List<Config.Waypoint> list = Waypoints.list();
                for (int i = 0; i < Math.min(list.size(), 40); i++) {
                    final Config.Waypoint w = list.get(i);
                    action(w.name + " (" + Math.round(w.x) + ", " + Math.round(w.z) + ")", "Remove", () -> {
                        Waypoints.remove(w.name);
                        rebuild = true;
                    });
                }
            }
            case 5 -> {
                action("Export settings", "Copy", () -> {
                    Minecraft.getInstance().keyboardHandler.setClipboard(Config.exportJson());
                    status = "Settings copied to your clipboard. Paste them anywhere to share.";
                });
                action("Import settings", "Paste", () -> {
                    boolean ok = Config.importJson(Minecraft.getInstance().keyboardHandler.getClipboard());
                    status = ok ? "Settings imported." : "The clipboard does not hold Lo Client settings.";
                    if (ok) rebuild = true;
                });
                action("Reset all settings", "Reset", () -> {
                    Config.resetAll();
                    status = "All settings were reset.";
                    rebuild = true;
                });
                for (int n = 1; n <= 3; n++) {
                    final int s = n;
                    action("Profile " + n, "Save", () -> {
                        Config.saveProfile(s);
                        rebuild = true;
                    });
                    action("Profile " + n + (Config.hasProfile(n) ? "" : " (empty)"), "Load", () -> {
                        if (Config.loadProfile(s)) rebuild = true;
                    });
                }
            }
            case 6 -> {
                moduleRow("HUD", "hud", () -> c.hud, v -> c.hud = v);
                moduleRow("Keystrokes", "keystrokes", () -> c.keystrokes, v -> c.keystrokes = v);
                moduleRow("Freelook", "freelook", () -> c.freelook, v -> c.freelook = v);
                moduleRow("Zoom", "zoom", () -> c.zoomModule, v -> c.zoomModule = v);
                moduleRow("Fullbright", "fullbright", () -> c.fullbright, v -> c.fullbright = v);
                moduleRow("Waypoints", "waypoint", () -> c.showWaypoints, v -> c.showWaypoints = v);
                moduleRow("Buddy", "buddy", () -> c.buddyEnabled, v -> c.buddyEnabled = v);
                moduleRow("Freecam", "freecam", () -> c.freecam, v -> c.freecam = v);
                keyItem("Inspect knife key", "inspect");
                keyItem("HUD layout editor key", "editor");
                keyItem("Next HUD corner key", "corner");
                action("Clear all module keys", "Clear", () -> {
                    Modules.clearAll();
                    status = "All module keys cleared.";
                });
            }
            case 8 -> {
                toggle("Combat HUD", () -> c.combatHud, v -> c.combatHud = v);
                toggle("Combo counter", () -> c.combo, v -> c.combo = v);
                toggle("Combat timer", () -> c.combatTimer, v -> c.combatTimer = v);
                toggle("Totem counter", () -> c.totems, v -> c.totems = v);
                toggle("Arrow counter", () -> c.arrows, v -> c.arrows = v);
                toggle("Attack range", () -> c.reach, v -> c.reach = v);
                toggle("Damage tracker", () -> c.damageInfo, v -> c.damageInfo = v);
                toggle("Target HUD", () -> c.targetHud, v -> c.targetHud = v);
                toggle("Hit confirmation", () -> c.hitConfirm, v -> c.hitConfirm = v);
            }
            case 7 -> {
                toggle("Buddy", () -> c.buddyEnabled, v -> c.buddyEnabled = v);
                action("Mob: " + Buddy.displayName(c.buddyType), "Choose", () ->
                        Minecraft.getInstance().setScreen(new BuddyScreen(this)));
                action("Name: " + (c.buddyName == null || c.buddyName.isBlank() ? "(none)" : c.buddyName), "Rename", () ->
                        Minecraft.getInstance().setScreen(new BuddyScreen(this)));
                slider("Buddy size", 0.2f, 1.5f, () -> c.buddyScale, v -> c.buddyScale = v);
            }
            case 9 -> {
                toggle("CS Knives", () -> c.knives, v -> c.knives = v);
                cycle("Knife style", new String[]{"Tactical", "Karambit"}, () -> c.knifeStyle, v -> c.knifeStyle = v);
                cycle("Knife material", new String[]{"Auto", "Wood", "Stone", "Iron", "Gold", "Diamond", "Netherite", "Copper", "Random"},
                        () -> c.knifeMaterial, v -> c.knifeMaterial = v);
                action("Reroll random material", "Reroll", () -> {
                    c.knifeSeed++;
                    status = "Rolled new random materials.";
                });
                toggle("Knife glint", () -> c.knifeGlint, v -> c.knifeGlint = v);
                toggle("Knife animation", () -> c.knifeAnim, v -> c.knifeAnim = v);
            }
            case 10 -> {
                toggle("Skin changer", () -> c.skinSwap, v -> c.skinSwap = v);
                action("Your skin: " + (c.skinSelf == null || c.skinSelf.isBlank() ? "(none)" : c.skinSelf), "Change", () ->
                        Minecraft.getInstance().setScreen(new SkinScreen(this)));
                action("Other players: " + c.skinMap.size(), "Edit", () ->
                        Minecraft.getInstance().setScreen(new SkinScreen(this)));
            }
            default -> {}
        }
    }

    // ------------------------------------------------------------ item helpers

    private int contentHeight() {
        return ((slot + 1) / 2) * PITCH;
    }

    private float maxScroll() {
        return Math.max(0, contentHeight() - viewH);
    }

    private Item next(Kind kind, String label) {
        Item it = new Item();
        it.kind = kind;
        it.label = label;
        if (dry || (filtering && !matches(label))) {
            it.skip = true;
            return it;
        }
        it.desc = ModuleInfo.desc(label);
        it.x = cx + (slot % 2) * (colW + 8);
        it.y = cy + (slot / 2) * PITCH;
        it.w = colW;
        it.h = CARD_H;
        slot++;
        items.add(it);
        return it;
    }

    private boolean matches(String label) {
        return label.toLowerCase(Locale.ROOT).contains(query)
                || TAB_NAMES[buildingTab].toLowerCase(Locale.ROOT).contains(query);
    }

    private void toggle(String label, Supplier<Boolean> get, Consumer<Boolean> set) {
        Item it = next(Kind.TOGGLE, label);
        if (dry) {
            tabTotal[dryTab]++;
            if (get.get()) tabActive[dryTab]++;
            dryList.add(new Entry(label, dryTab, get, set));
            return;
        }
        if (it.skip) return;
        it.on = get;
        it.widget = UI.ghost(it.x, it.y, it.w, it.h, () -> set.accept(!get.get()));
        addRenderableWidget(it.widget);
    }

    private void cycle(String label, String[] names, Supplier<Integer> get, Consumer<Integer> set) {
        Item it = next(Kind.CYCLE, label);
        if (it.skip) return;
        it.text = () -> names[get.get()];
        it.widget = UI.ghost(it.x, it.y, it.w, it.h, () -> set.accept((get.get() + 1) % names.length));
        addRenderableWidget(it.widget);
    }

    private void keyItem(String label, String id) {
        Item it = next(Kind.CYCLE, label);
        if (it.skip) return;
        it.text = () -> id.equals(waitingId) ? "Press a key..." : Modules.name(id);
        it.widget = UI.ghost(it.x, it.y, it.w, it.h, () -> waitingId = id);
        addRenderableWidget(it.widget);
    }

    private void moduleRow(String label, String id, Supplier<Boolean> get, Consumer<Boolean> set) {
        toggle(label, get, set);
        keyItem(label + " key", id);
    }

    private void slider(String label, float min, float max, Supplier<Float> get, Consumer<Float> set) {
        Item it = next(Kind.SLIDER, label);
        if (it.skip) return;
        it.min = min;
        it.max = max;
        it.slider = new GhostSlider(it.x, it.y, it.w, it.h, min, max, get.get(), set);
        it.widget = it.slider;
        addRenderableWidget(it.widget);
    }

    private void action(String label, String chip, Runnable run) {
        Item it = next(Kind.ACTION, label);
        if (it.skip) return;
        it.text = () -> chip;
        it.widget = UI.ghost(it.x, it.y, it.w, it.h, run);
        addRenderableWidget(it.widget);
    }

    private void color(String label, IntSupplier get, IntConsumer set, Runnable onDone) {
        Item it = next(Kind.COLOR, label);
        if (it.skip) return;
        it.color = get;
        it.widget = UI.ghost(it.x, it.y, it.w, it.h, () ->
                Minecraft.getInstance().setScreen(new ColorPickerScreen(this, label, get, set, onDone)));
        addRenderableWidget(it.widget);
    }

    // ------------------------------------------------------------------- input

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (maxScroll() > 0) {
            scrollTarget = Mth.clamp(scrollTarget - (float) scrollY * 30f, 0f, maxScroll());
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private int trackX() {
        return px + pw - 12;
    }

    private int thumbH() {
        return maxScroll() > 0 ? Math.max(18, (int) (viewH * (viewH / (float) contentHeight()))) : viewH;
    }

    private void dragBarTo(double my) {
        float max = maxScroll();
        float frac = ((float) my - cy - thumbH() / 2f) / Math.max(1f, (viewH - thumbH()));
        scrollTarget = Mth.clamp(frac * max, 0f, max);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 && maxScroll() > 0
                && UI.in((int) event.x(), (int) event.y(), trackX() - 3, cy, 12, viewH)) {
            draggingBar = true;
            dragBarTo(event.y());
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (draggingBar) {
            dragBarTo(event.y());
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        draggingBar = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (waitingId != null) {
            String id = waitingId;
            waitingId = null;
            int key = event.key();
            if (key == InputConstants.KEY_ESCAPE) return true;
            boolean clear = key == InputConstants.KEY_BACKSPACE || key == InputConstants.KEY_DELETE;
            Modules.set(id, clear ? -1 : key);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void removed() {
        Config.save();
    }

    @Override
    public void onClose() {
        status = "";
        waitingId = null;
        query = "";
        searchFocus = false;
        Minecraft.getInstance().setScreen(parent);
    }

    // --------------------------------------------------------------- rendering

    private static float hash(float s) {
        float v = (float) Math.sin(s) * 43758.5453f;
        return v - (float) Math.floor(v);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partialTick) {
        if (searchBox != null) searchFocus = searchBox.isFocused();
        if (rebuild) {
            rebuild = false;
            rebuildWidgets();
        }
        long now = System.currentTimeMillis();
        if (now - lastCount > 400L) refreshCounts();
        float dt = lastFrame == 0L ? 0.016f : Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;
        float ease = 1f - (float) Math.exp(-dt * 14f);

        float max = maxScroll();
        scrollTarget = Mth.clamp(scrollTarget, 0f, max);
        scroll += (scrollTarget - scroll) * (draggingBar ? 0.6f : ease);
        if (Math.abs(scrollTarget - scroll) < 0.05f) scroll = scrollTarget;

        int sOff = Math.round(scroll);
        for (Item it : items) {
            int y = it.y - sOff;
            it.widget.setY(y);
            it.widget.visible = y >= cy && y + it.h <= cy + viewH;
        }

        super.render(g, mx, my, partialTick); // vanilla background + the invisible widgets

        Config c = Config.get();
        int accent = Hud.accent(c);
        int rgb = accent & 0xFFFFFF;
        float open = Mth.clamp((now - openTime) / 260f, 0f, 1f);
        open = 1f - (1f - open) * (1f - open);

        g.fill(0, 0, this.width, this.height, ((int) (0x99 * open)) << 24);
        UI.roundRect(g, px, py, pw, ph, 14, 0xF40C0C10);
        UI.roundRing(g, px, py, pw, ph, 14, 0x26FFFFFF);
        g.fill(px + SIDE_W, py + 14, px + SIDE_W + 1, py + ph - 14, 0x16FFFFFF);

        drawSidebar(g, mx, my, accent);

        // Header
        boolean searching = !query.isEmpty();
        String title;
        String subtitle;
        if (searching) {
            title = "Search";
            subtitle = items.isEmpty() ? "Nothing matches your search." : items.size() + " results";
        } else if (navIndex == 0) {
            int hour = LocalTime.now().getHour();
            String part = hour < 12 ? "morning" : hour < 18 ? "afternoon" : "evening";
            title = "Good " + part + ", " + Minecraft.getInstance().getUser().getName();
            subtitle = "Everything at a glance";
        } else {
            title = NAV[navIndex].title();
            int tab = NAV[navIndex].tab();
            subtitle = switch (tab) {
                case 6 -> "Click a key box, then press the new key";
                case 5 -> "Save, load, share and reset your settings";
                case 1 -> "Theme, font and sounds";
                case 9 -> "Swords drawn as knives, on your screen only";
                case 10 -> "Look like any player on your server";
                default -> tabActive[tab] + " of " + tabTotal[tab] + " active";
            };
        }
        head(g, trimHead(title, searchBox.getX() - cx - 10), cx, py + 12, 0xFFFFFFFF);
        text(g, trim(subtitle, searchBox.getX() - cx - 10), cx, py + 30, 0xFF7C7C88);
        UI.roundRect(g, px + pw - 24, py + 8, 16, 16, 8, UI.in(mx, my, px + pw - 24, py + 8, 16, 16) ? 0x30FFFFFF : 0x14FFFFFF);
        text(g, "x", px + pw - 19, py + 12, 0xFFC8C8D0);

        if (navIndex == 0 && !searching) {
            drawHome(g, mx, my, accent, ease);
        } else {
            drawCards(g, mx, my, accent, ease, sOff);
            if (max > 0) {
                int trackX = trackX(), thumbH = thumbH();
                UI.roundRect(g, trackX, cy, 3, viewH, 1, 0x20FFFFFF);
                int thumbY = cy + (int) ((viewH - thumbH) * (scroll / max));
                boolean hover = draggingBar || UI.in(mx, my, trackX - 3, cy, 12, viewH);
                UI.roundRect(g, trackX, thumbY, 3, thumbH, 1, hover ? 0xFFFFFFFF : (0xCC000000 | rgb));
            }
        }

        if (!status.isEmpty()) {
            text(g, trim(status, contentRight - cx), cx, py + ph - 16, 0xFF8888A0);
        }
        searchBox.render(g, mx, my, partialTick); // last, so the panel does not cover it
    }

    private void drawSidebar(GuiGraphics g, int mx, int my, int accent) {
        int rgb = accent & 0xFFFFFF;
        text(g, "Lo Client", px + 14, py + 14, 0xFFFFFFFF);
        text(g, "Version " + VisualClient.VERSION, px + 14, py + 26, 0xFF6C6C78);

        for (int i = 0; i < NAV.length; i++) {
            if (NAV[i].section() != null) {
                text(g, NAV[i].section(), px + 14, sectionY[i], 0xFF5C5C68);
            }
            int x = px + 8, y = navY[i], w = SIDE_W - 14;
            boolean sel = navIndex == i && query.isEmpty();
            boolean hover = UI.in(mx, my, x, y, w, rowH);
            if (hover && !navOver[i]) UI.hoverSound();
            navOver[i] = hover;
            if (sel) {
                UI.roundRect(g, x, y, w, rowH, 8, 0x18FFFFFF);
                UI.roundRect(g, x + 2, y + rowH / 2 - 5, 2, 10, 1, 0xFF000000 | rgb);
            } else if (hover) {
                UI.roundRect(g, x, y, w, rowH, 8, 0x0CFFFFFF);
            }
            int ty = y + (rowH - 7) / 2;
            text(g, NAV[i].title(), x + 12, ty, sel ? 0xFFFFFFFF : 0xFF9A9AA6);
            int tab = NAV[i].tab();
            boolean isModule = false;
            for (int t : MODULE_TABS) if (t == tab) isModule = true;
            if (isModule && tabActive[tab] > 0) {
                String n = String.valueOf(tabActive[tab]);
                text(g, n, x + w - 8 - tw(n), ty, 0xFF6C6C78);
            }
        }

        // Profile chip at the bottom
        String name = Minecraft.getInstance().getUser().getName();
        int cy2 = py + ph - 30;
        int hue = Math.abs(name.hashCode()) % 360;
        if (!Faces.draw(g, Minecraft.getInstance(), px + 12, cy2, 20)) {
            UI.roundRect(g, px + 12, cy2, 20, 20, 6, 0xFF000000 | (Mth.hsvToRgb(hue / 360f, 0.45f, 0.7f) & 0xFFFFFF));
            String letter = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT);
            text(g, letter, px + 22 - tw(letter) / 2, cy2 + 7, 0xFFFFFFFF);
        }
        text(g, trim(name, SIDE_W - 50), px + 38, cy2 + 3, 0xFFD8D8DE);
        text(g, "Lo Client", px + 38, cy2 + 13, 0xFF6C6C78);
    }

    private void drawCards(GuiGraphics g, int mx, int my, int accent, float ease, int sOff) {
        int rgb = accent & 0xFFFFFF;
        g.enableScissor(cx - 2, cy, contentRight + 4, cy + viewH);
        for (Item it : items) {
            int iy = it.y - sOff;
            if (iy + it.h < cy || iy > cy + viewH) continue;
            boolean hoverNow = UI.in(mx, my, it.x, iy, it.w, it.h) && my >= cy && my < cy + viewH;
            if (hoverNow && !it.over) UI.hoverSound();
            it.over = hoverNow;
            it.hover += ((hoverNow ? 1f : 0f) - it.hover) * ease;
            boolean active = it.kind == Kind.TOGGLE && it.on.get();

            UI.roundRect(g, it.x, iy, it.w, it.h, 10, ((int) (0x0C + 0x0E * it.hover) << 24) | 0xFFFFFF);
            UI.roundRing(g, it.x, iy, it.w, it.h, 10, active ? (0xB0000000 | rgb) : 0x22FFFFFF);

            int right = 12; // space kept free on the right for the control
            switch (it.kind) {
                case TOGGLE -> right = 46;
                case CYCLE, ACTION -> right = Math.min(it.w / 2, tw(trimChip(it)) + 28);
                case COLOR -> right = 66;
                case SLIDER -> right = 12;
            }
            int textW = it.w - 12 - right;
            boolean hasDesc = it.desc != null && !it.desc.isEmpty();
            int ty = it.kind == Kind.SLIDER ? iy + 6 : (hasDesc ? iy + 8 : iy + 14);
            text(g, trim(it.label, textW), it.x + 12, ty, 0xFFFFFFFF);
            if (hasDesc && it.kind != Kind.SLIDER) {
                text(g, trim(it.desc, textW), it.x + 12, iy + 21, 0xFF7C7C88);
            }

            switch (it.kind) {
                case TOGGLE -> {
                    int sx = it.x + it.w - 38, sy = iy + (it.h - 15) / 2; // 28 x 15
                    boolean on = active;
                    int track = on ? (0xFF000000 | rgb) : 0xFF3A3A46;
                    UI.roundRect(g, sx, sy, 28, 15, 7, track);
                    UI.roundRing(g, sx, sy, 28, 15, 7, on ? 0x66FFFFFF : 0xFF6A6A7A);
                    int lum = (((track >> 16) & 255) * 299 + ((track >> 8) & 255) * 587 + (track & 255) * 114) / 1000;
                    int knob = lum > 140 ? 0xFF16161E : 0xFFFFFFFF;
                    UI.roundRect(g, on ? sx + 16 : sx + 3, sy + 2, 11, 11, 5, knob);
                }
                case SLIDER -> {
                    float frac = it.slider.frac();
                    float val = it.min + frac * (it.max - it.min);
                    String vs = String.format(Locale.ROOT, "%.2f", val);
                    text(g, vs, it.x + it.w - 12 - tw(vs), iy + 6, 0xFFAAAABB);
                    int tx = it.x + 12, trw = it.w - 24, ty2 = iy + it.h - 11;
                    UI.roundRect(g, tx, ty2, trw, 3, 1, 0xFF343440);
                    UI.roundRect(g, tx, ty2, Math.max(3, (int) (trw * frac)), 3, 1, 0xFF000000 | rgb);
                    int kx = tx + (int) (trw * frac);
                    UI.roundRect(g, kx - 4, ty2 - 3, 9, 9, 4, 0xFFFFFFFF);
                }
                case COLOR -> {
                    int col = it.color.getAsInt() & 0xFFFFFF;
                    UI.roundRect(g, it.x + it.w - 40, iy + (it.h - 16) / 2, 28, 16, 8, 0xFF000000 | col);
                    UI.roundRing(g, it.x + it.w - 40, iy + (it.h - 16) / 2, 28, 16, 8,
                            hoverNow ? 0xFFFFFFFF : 0x66FFFFFF);
                }
                case CYCLE, ACTION -> {
                    String chip = trimChip(it);
                    int cw = tw(chip) + 16;
                    int chx = it.x + it.w - cw - 10;
                    UI.roundRect(g, chx, iy + (it.h - 18) / 2, cw, 18, 9, ((int) (0x1C + 0x18 * it.hover) << 24) | 0xFFFFFF);
                    text(g, chip, chx + 8, iy + (it.h - 7) / 2, 0xFFE8E8F0);
                }
            }
        }
        g.disableScissor();
    }

    private String trimChip(Item it) {
        return trim(it.text.get(), it.w / 2 - 24);
    }

    // -------------------------------------------------------------------- Home

    private void card(GuiGraphics g, int x, int y, int w, int h) {
        UI.roundRect(g, x, y, w, h, 10, 0x0DFFFFFF);
        UI.roundRing(g, x, y, w, h, 10, 0x1EFFFFFF);
    }

    private void drawHome(GuiGraphics g, int mx, int my, int accent, float ease) {
        int rgb = accent & 0xFFFFFF;
        Minecraft mc = Minecraft.getInstance();
        hx = cx;
        hy = cy;
        hw = contentRight - cx;
        mw = hw * 62 / 100;

        // ---- Profile card
        card(g, hx, hy, hw, 52);
        String name = mc.getUser().getName();
        int hue = Math.abs(name.hashCode()) % 360;
        if (!Faces.draw(g, mc, hx + 10, hy + 10, 32)) {
            UI.roundRect(g, hx + 10, hy + 10, 32, 32, 8, 0xFF000000 | (Mth.hsvToRgb(hue / 360f, 0.45f, 0.7f) & 0xFFFFFF));
            String letter = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT);
            g.drawString(this.font, tx(letter, "menu_title_s"), hx + 26 - this.font.width(tx(letter, "menu_title_s")) / 2,
                    hy + 10 + 8, 0xFFFFFFFF, false);
        }
        text(g, name, hx + 52, hy + 10, 0xFFFFFFFF);
        String where = mc.level == null ? "In the main menu"
                : mc.getCurrentServer() != null ? "Playing on " + mc.getCurrentServer().name : "Playing singleplayer";
        text(g, trim(where + "  -  " + LocalDate.now().format(DATE), hw - 200), hx + 52, hy + 22, 0xFF8A8A96);
        long secs = (System.currentTimeMillis() - VisualClient.START) / 1000L;
        String session = secs < 60 ? "Session " + secs + "s" : "Session " + (secs / 60) + "m";
        int chipW = tw(session) + 14;
        UI.roundRect(g, hx + 52, hy + 34, chipW, 12, 6, 0x16FFFFFF);
        text(g, session, hx + 59, hy + 37, 0xFFB8B8C4);

        // FPS and a small graph
        String fps = String.valueOf(mc.getFps());
        Component fpsC = tx(fps, "menu_title_s");
        int fw = this.font.width(fpsC);
        g.drawString(this.font, fpsC, hx + hw - 14 - fw, hy + 8 + 4, 0xFFFFFFFF, false);
        text(g, "FPS", hx + hw - 14 - tw("FPS"), hy + 34, 0xFF6C6C78);
        int maxFps = 1;
        for (int v : Stats.FPS) maxFps = Math.max(maxFps, v);
        int gRight = hx + hw - 14 - fw - 18;
        for (int i = 0; i < Stats.FPS.length; i++) {
            int v = Stats.FPS[(Stats.fpsHead + i) % Stats.FPS.length];
            int hgt = Math.max(1, v * 16 / maxFps);
            int x = gRight - (Stats.FPS.length - i) * 2;
            if (x < hx + 270) continue;
            g.fill(x, hy + 42 - hgt, x + 1, hy + 42, 0x88000000 | rgb);
        }

        // ---- Modules card
        int my0 = hy + 60;
        card(g, hx, my0, mw, 110);
        text(g, "MODULES", hx + 10, my0 + 8, 0xFF5C5C68);
        int total = Math.max(1, totalModules()), act = activeModules();
        int rcx = hx + 38, rcy = my0 + 62;
        int dots = 48;
        int lit = Math.round(dots * act / (float) total);
        for (int i = 0; i < dots; i++) {
            double a = -Math.PI / 2 + i * Math.PI * 2 / dots;
            int dx = rcx + (int) Math.round(Math.cos(a) * 25), dy = rcy + (int) Math.round(Math.sin(a) * 25);
            g.fill(dx - 1, dy - 1, dx + 1, dy + 1, i < lit ? (0xFF000000 | rgb) : 0x26FFFFFF);
        }
        Component num = tx(String.valueOf(act), "menu_head");
        g.drawString(this.font, num, rcx - this.font.width(num) / 2, rcy - 8, 0xFFFFFFFF, false);
        String of = "of " + totalModules();
        text(g, of, rcx - tw(of) / 2, rcy + 5, 0xFF6C6C78);

        int cellW = (mw - 82 - 8) / 2;
        for (int i = 0; i < MODULE_TABS.length; i++) {
            int tab = MODULE_TABS[i];
            int x = hx + 80 + (i % 2) * (cellW + 4), y = my0 + 24 + (i / 2) * 20;
            boolean hover = UI.in(mx, my, x, y, cellW, 20);
            if (hover) UI.roundRect(g, x - 2, y - 2, cellW + 4, 22, 6, 0x0EFFFFFF);
            text(g, TAB_NAMES[tab], x, y, hover ? 0xFFFFFFFF : 0xFFD0D0D8);
            String cnt = tabActive[tab] + "/" + tabTotal[tab];
            text(g, cnt, x + cellW - tw(cnt), y, 0xFF6C6C78);
            UI.roundRect(g, x, y + 11, cellW, 3, 1, 0x1EFFFFFF);
            if (tabTotal[tab] > 0 && tabActive[tab] > 0) {
                UI.roundRect(g, x, y + 11, Math.max(3, cellW * tabActive[tab] / tabTotal[tab]), 3, 1, 0xFF000000 | rgb);
            }
        }

        // ---- Active card
        int ax = hx + mw + 8, aw = hw - mw - 8;
        card(g, ax, my0, aw, 110);
        text(g, "ACTIVE", ax + 10, my0 + 8, 0xFF5C5C68);
        String an = String.valueOf(act);
        text(g, an, ax + aw - 10 - tw(an), my0 + 8, 0xFF5C5C68);
        List<Entry> active = activeEntries();
        for (int i = 0; i < Math.min(5, active.size()); i++) {
            int y = my0 + 20 + i * 14;
            boolean hover = UI.in(mx, my, ax + 4, y, aw - 8, 13);
            if (hover) UI.roundRect(g, ax + 4, y - 1, aw - 8, 14, 5, 0x0EFFFFFF);
            text(g, trim(active.get(i).label(), aw - 54), ax + 12, y + 2, 0xFFD8D8DE);
            int sx = ax + aw - 34, sy = y + 1;
            UI.roundRect(g, sx, sy, 22, 11, 5, 0xFF000000 | rgb);
            int lum = (((rgb >> 16) & 255) * 299 + ((rgb >> 8) & 255) * 587 + (rgb & 255) * 114) / 1000;
            UI.roundRect(g, sx + 12, sy + 1, 9, 9, 4, lum > 140 ? 0xFF16161E : 0xFFFFFFFF);
        }
        if (active.isEmpty()) {
            text(g, "Nothing is on yet", ax + 12, my0 + 24, 0xFF6C6C78);
        }

        // ---- Bottom cards
        int by = hy + 178, bw = hw / 2 - 4;
        card(g, hx, by, bw, 54);
        text(g, "CONFIG PROFILES", hx + 10, by + 8, 0xFF5C5C68);
        int saved = 0;
        for (int n = 1; n <= 3; n++) if (Config.hasProfile(n)) saved++;
        text(g, "Standard", hx + 10, by + 20, 0xFFFFFFFF);
        text(g, saved + " saved  -  settings save automatically", hx + 10, by + 32, 0xFF6C6C78);
        boolean h1 = UI.in(mx, my, hx + bw - 60, by + 34, 56, 16);
        text(g, "Manage", hx + bw - 10 - tw("Manage"), by + 40, h1 ? 0xFFFFFFFF : 0xFFAAAABB);

        int hx2 = hx + bw + 8, bw2 = hw - bw - 8;
        card(g, hx2, by, bw2, 54);
        text(g, "HUD", hx2 + 10, by + 8, 0xFF5C5C68);
        text(g, tabActive[0] + " elements on", hx2 + 10, by + 20, 0xFFFFFFFF);
        text(g, "Drag them anywhere", hx2 + 10, by + 32, 0xFF6C6C78);
        boolean h2 = UI.in(mx, my, hx + hw - 70, by + 34, 66, 16);
        text(g, "Customize", hx + hw - 10 - tw("Customize"), by + 40, h2 ? 0xFFFFFFFF : 0xFFAAAABB);
    }
}
