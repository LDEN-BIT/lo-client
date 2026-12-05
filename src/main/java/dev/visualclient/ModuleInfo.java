package dev.visualclient;

import java.util.HashMap;
import java.util.Map;

/** One-line descriptions shown under each module in the Lo Client menu. */
final class ModuleInfo {
    private static final Map<String, String> M = new HashMap<>();

    static {
        M.put("Move HUD elements", "Drag every HUD element where you want it.");
        M.put("Reset positions", "Put every HUD element back in its default spot.");
        M.put("HUD", "Show or hide the whole HUD.");
        M.put("Keystrokes", "Your movement keys, live on screen.");
        M.put("FPS", "Frames per second.");
        M.put("Coordinates", "Your XYZ position.");
        M.put("Facing", "The direction you are looking.");
        M.put("Ping", "Your latency to the server.");
        M.put("Clock", "The time on your computer.");
        M.put("Biome", "The biome you are standing in.");
        M.put("Light level", "The light level where you stand.");
        M.put("CPS", "Clicks per second, left and right.");
        M.put("Armor durability", "How worn your armor and held item are.");
        M.put("Potion effects", "Active effects with their timers.");
        M.put("Compass", "A compass strip along the top.");
        M.put("Sprint / sneak", "Shows when you sprint or sneak.");
        M.put("Classic menu", "Open the older tabbed settings screen.");
        M.put("Rainbow accent", "Slowly cycle the accent color.");
        M.put("Theme color", "The accent color used across Lo Client.");
        M.put("HUD text color", "The color of the text on your HUD.");
        M.put("Panel color", "The background color of HUD panels.");
        M.put("Panel opacity", "How see-through HUD panels are.");
        M.put("Crosshair", "Pick a crosshair style.");
        M.put("Crosshair color", "The color of your crosshair.");
        M.put("Crosshair on target", "The color when you aim at something.");
        M.put("Sakura loading screen", "Cherry blossoms while loading a world.");
        M.put("Hover sounds", "A soft tick when you hover buttons.");
        M.put("Custom click sound", "Lo Client's click instead of the vanilla one.");
        M.put("Font", "The font used for all game text.");
        M.put("CS Knives", "Swords are drawn as knives in their material's color.");
        M.put("Knife style", "Tactical blade or curved karambit.");
        M.put("Knife material", "Match the sword, pick one, or roll a random one.");
        M.put("Reroll random material", "Roll a new random material for each knife.");
        M.put("Knife animation", "A flip when you pull out a knife, or press the inspect key.");
        M.put("Inspect knife key", "Play the knife flip on demand.");
        M.put("Knife glint", "Always show the enchant glint on knives.");
        M.put("Skin changer", "Turn into any player who is on your server.");
        M.put("Hit effects", "A burst of sparks when you hit something.");
        M.put("Kill effect", "A flourish when something you hit dies.");
        M.put("Drift particles", "Soft particles floating around you.");
        M.put("Fullbright", "See in the dark by raising brightness.");
        M.put("Weather", "Force clear, rain or thunder on your screen.");
        M.put("Entity glow", "Outline players or mobs on your screen.");
        M.put("Glow color", "The color of the glow outline.");
        M.put("Highlight dropped items", "Outline items lying on the ground.");
        M.put("Durability percent tooltip", "Show item durability as a percentage.");
        M.put("Sky tint", "Tint the sky with your own color.");
        M.put("Sky color", "The color used for the sky tint.");
        M.put("Sky strength", "How strong the sky tint is.");
        M.put("Cloud tint", "Tint the clouds with your own color.");
        M.put("Cloud color", "The color used for the cloud tint.");
        M.put("Star field boost", "A fuller night sky of stars.");
        M.put("Block outline color", "Recolor the outline of the block you look at.");
        M.put("Outline color", "The color of the block outline.");
        M.put("Particles", "Thin out particles for more FPS.");
        M.put("Freelook", "Look around without turning your character.");
        M.put("Freelook third person", "See your whole character while free looking.");
        M.put("Freecam", "Fly the camera while you stand still.");
        M.put("Freecam speed", "How fast the free camera flies.");
        M.put("Zoom strength", "How far the zoom key zooms in.");
        M.put("Third-person distance", "How far back the third-person camera sits.");
        M.put("Show waypoints", "Show your saved waypoints in the world.");
        M.put("New waypoint here", "Save a waypoint where you stand.");
        M.put("Export settings", "Copy all settings so you can share them.");
        M.put("Import settings", "Paste settings you copied.");
        M.put("Reset all settings", "Put every setting back to its default.");
        M.put("Buddy", "A small mob that follows you around.");
        M.put("Buddy size", "How big your buddy is.");
        M.put("Combat HUD", "Show combat information on screen.");
        M.put("Combo counter", "Hits in a row without being hit.");
        M.put("Combat timer", "Time since your last fight.");
        M.put("Totem counter", "Totems of Undying in your inventory.");
        M.put("Arrow counter", "Arrows in your inventory.");
        M.put("Attack range", "Distance to what you are aiming at.");
        M.put("Damage tracker", "Damage you deal to your targets.");
        M.put("Target HUD", "Name and health of your target.");
        M.put("Hit confirmation", "A marker on your crosshair when a hit lands.");
        M.put("HUD layout editor key", "Open the HUD layout editor.");
        M.put("Next HUD corner key", "Move the HUD to the next corner.");
        M.put("Clear all module keys", "Remove every key you have set.");
    }

    private ModuleInfo() {}

    static String desc(String label) {
        String d = M.get(label);
        if (d != null) return d;
        if (label.endsWith(" key")) return "Click it, then press the key you want.";
        if (label.startsWith("Mob:")) return "Pick which mob follows you.";
        if (label.startsWith("Your skin:")) return "Type the name of the player you want to look like.";
        if (label.startsWith("Other players:")) return "Change what other players look like to you.";
        if (label.startsWith("Name:")) return "Give your buddy a name.";
        if (label.startsWith("Profile ")) return "A slot for your saved settings.";
        return "";
    }
}
