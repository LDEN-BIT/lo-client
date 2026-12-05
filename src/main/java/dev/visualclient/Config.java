package dev.visualclient;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** All settings, saved to config/visualclient.json. */
public class Config {
    // HUD elements
    public boolean hud = true;
    public boolean keystrokes = true;
    public boolean fps = true;
    public boolean coords = true;
    public boolean facing = true;
    public boolean ping = true;
    public boolean clock = false;
    public boolean biome = false;
    public boolean light = false;
    public boolean cps = true;
    public boolean armor = true;
    public boolean effects = true;
    public boolean compass = true;
    public boolean sprintIndicator = true;

    // Layout: -1 means "use the default spot for the chosen corner"
    public int corner = 0;
    public int panelX = -1, panelY = -1;
    public int keysX = -1, keysY = -1;
    public int compassX = -1, compassY = -1;

    // Theme (colors are RGB ints, e.g. 0x8F6BFF)
    public boolean rainbow = true;
    public int accentColor = 0x8F6BFF;
    public int hudTextColor = 0xFFFFFF;
    public int panelColor = 0x000000;
    public float bgOpacity = 0.56f;
    public boolean customMenu = true;   // no longer a setting: the custom main menu is always on
    public boolean sakura = true;       // cherry blossom background on the loading screens
    public boolean hoverSounds = true;
    public boolean customClick = true;  // Lo Client click sound instead of the vanilla button click  // soft tick when hovering buttons and modules

    // Crosshair: 0 vanilla, 1 dot, 2 cross, 3 circle
    public int crosshair = 0;
    public int crosshairColor = 0xFFFFFF;
    public int crosshairTargetColor = 0xFF5555;

    // World visuals
    public boolean skyTint = false;
    public int skyColor = 0x7A5CFF;
    public float skyStrength = 0.5f;
    public boolean cloudTint = false;
    public int cloudColor = 0xFF8AD8;
    public float particles = 1.0f;
    public float starBoost = 0.0f;      // 0 = vanilla stars
    public boolean outlineEnabled = false;
    public int outlineColor = 0x8F6BFF;

    // Module keys (id -> GLFW key code) and zoom module switch
    public java.util.Map<String, Integer> keys = new java.util.HashMap<>();
    public boolean zoomModule = true;

    // Combat information
    public boolean combatHud = false;
    public boolean combo = true, combatTimer = true, totems = true, arrows = true, reach = true, damageInfo = true;
    public boolean targetHud = false;
    public boolean hitConfirm = false;
    public int combatX = -1, combatY = -1, targetX = -1, targetY = -1;

    // World / inventory visuals (your own screen only)
    public int weather = 0;             // 0 default, 1 clear, 2 rain, 3 thunder
    public int entityGlow = 0;          // 0 off, 1 players, 2 mobs, 3 all living
    public int glowColor = 0xFF5555;
    public boolean itemHighlight = false;
    public boolean durabilityPct = false;

    // CS Knives
    public boolean knives = false;
    public int knifeStyle = 0;       // 0 tactical, 1 karambit
    public int knifeMaterial = 0;    // 0 auto (matches the sword), 1-7 fixed material, 8 random
    public int knifeSeed = 1;
    public boolean knifeGlint = true;
    public boolean knifeAnim = true;

    // Skin changer
    public boolean skinSwap = false;
    public String skinSelf = "";
    public java.util.Map<String, String> skinMap = new java.util.HashMap<>();

    // Visual effects
    public boolean hitEffects = false, killEffect = false, drift = false;

    // Settings menu style: 0 = classic (tabs), 1 = dropdown (collapsible sections)
    public int menuStyle = 0;

    // Font ("Default" = vanilla Minecraft font) and light
    public String font = "Default";
    public boolean fullbright = false;

    // Buddy: a small client-side mob that follows you
    public boolean buddyEnabled = false;
    public String buddyType = "minecraft:wolf";
    public String buddyName = "";
    public float buddyScale = 0.5f;

    // Camera
    public float zoom = 0.25f;
    public boolean freelook = true;
    public boolean freelookThirdPerson = true;
    public boolean freecam = true;
    public float freecamSpeed = 0.8f;
    public float thirdPersonDistance = 1.0f;

    // Waypoints (per server / singleplayer)
    public boolean showWaypoints = true;
    public Map<String, List<Waypoint>> waypoints = new HashMap<>();

    // Saved profiles ("1", "2", "3") as JSON snapshots
    public Map<String, String> profiles = new HashMap<>();

    public static class Waypoint {
        public String name;
        public double x, y, z;
        public int color;
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Config instance;

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("loclient.json");
    }

    private static Path oldPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("visualclient.json");
    }

    public static Config get() {
        if (instance == null) load();
        return instance;
    }

    public static void load() {
        try {
            Path p = Files.exists(path()) ? path() : oldPath(); // migrate old settings
            if (Files.exists(p)) {
                try (Reader r = Files.newBufferedReader(p)) {
                    instance = GSON.fromJson(r, Config.class);
                }
            }
        } catch (Exception e) {
            System.err.println("[VisualClient] Could not read config, using defaults: " + e);
        }
        if (instance == null) instance = new Config();
        if (instance.waypoints == null) instance.waypoints = new HashMap<>();
        if (instance.profiles == null) instance.profiles = new HashMap<>();
    }

    public static void save() {
        try (Writer w = Files.newBufferedWriter(path())) {
            GSON.toJson(get(), w);
        } catch (Exception e) {
            System.err.println("[VisualClient] Could not save config: " + e);
        }
    }

    public void resetPositions() {
        panelX = panelY = keysX = keysY = compassX = compassY = -1;
        combatX = combatY = targetX = targetY = -1;
    }

    // ---- Import / export / reset ----

    /** All settings as text (without waypoints and profile slots), for sharing. */
    public static String exportJson() {
        Config copy = GSON.fromJson(GSON.toJson(get()), Config.class);
        copy.waypoints = null;
        copy.profiles = null;
        return GSON.toJson(copy);
    }

    public static boolean importJson(String json) {
        try {
            Config p = GSON.fromJson(json, Config.class);
            if (p == null) return false;
            Config cur = get();
            p.waypoints = cur.waypoints;
            p.profiles = cur.profiles;
            if (p.keys == null) p.keys = new HashMap<>();
            instance = p;
            save();
            Modules.apply();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static void resetAll() {
        Config cur = get();
        Config fresh = new Config();
        fresh.waypoints = cur.waypoints;
        fresh.profiles = cur.profiles;
        instance = fresh;
        save();
        Modules.apply();
    }

    // ---- Profiles ----

    public static boolean hasProfile(int slot) {
        return get().profiles.containsKey(String.valueOf(slot));
    }

    public static void saveProfile(int slot) {
        Config cur = get();
        Config copy = GSON.fromJson(GSON.toJson(cur), Config.class);
        copy.waypoints = null;
        copy.profiles = null;
        cur.profiles.put(String.valueOf(slot), GSON.toJson(copy));
        save();
    }

    public static boolean loadProfile(int slot) {
        Config cur = get();
        String json = cur.profiles.get(String.valueOf(slot));
        if (json == null) return false;
        Config p = GSON.fromJson(json, Config.class);
        p.waypoints = cur.waypoints;
        p.profiles = cur.profiles;
        instance = p;
        save();
        return true;
    }
}
