package com.orbital;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Settings and saved player data, stored in config/orbital.json */
public class OrbitalData {
    public record Loc(String dimension, double x, double y, double z) {}

    public Map<String, Boolean> flags = new LinkedHashMap<>();
    public Map<String, Integer> numbers = new LinkedHashMap<>();
    public Set<String> immortalPlayers = new HashSet<>();
    public Map<String, Loc> stations = new LinkedHashMap<>();
    public Map<String, Loc> destinations = new HashMap<>();
    public Map<String, Set<String>> ties = new HashMap<>();

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("orbital.json");
    }

    public static OrbitalData load() {
        OrbitalData data = null;
        try {
            if (Files.exists(file())) data = GSON.fromJson(Files.readString(file()), OrbitalData.class);
        } catch (Exception e) {
            System.err.println("[Orbital] Could not read config, using defaults: " + e.getMessage());
            // keep the broken file so the user can fix it
            try {
                Files.copy(file(), file().resolveSibling("orbital.json.broken"),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
            }
        }
        if (data == null) data = new OrbitalData();
        data.addDefaults();
        data.save();
        return data;
    }

    private void addDefaults() {
        flags.putIfAbsent("immortality", true);              // master switch for immortality
        flags.putIfAbsent("immortalityTotemConsumed", false);
        flags.putIfAbsent("infinityAll", false);             // nothing ever breaks
        flags.putIfAbsent("blockDamage", true);              // stab destroys blocks

        numbers.putIfAbsent("nukeRings", 6);
        numbers.putIfAbsent("nukeTntPerRing", 8);
        numbers.putIfAbsent("nukeHeight", 30);
        numbers.putIfAbsent("stabRadius", 2);
        numbers.putIfAbsent("wardens", 3);
        numbers.putIfAbsent("wolves", 5);
        numbers.putIfAbsent("killRadius", 4);
        numbers.putIfAbsent("thornsDamage", 3);
        numbers.putIfAbsent("thornsInterval", 20);           // ticks (20 = 1 second)
        numbers.putIfAbsent("thornsHits", 15);
    }

    public void save() {
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), GSON.toJson(this));
        } catch (IOException e) {
            System.err.println("[Orbital] Could not save config: " + e.getMessage());
        }
    }

    public boolean flag(String key) {
        return flags.getOrDefault(key, false);
    }

    /** Clamped so a typo cannot freeze the server. */
    public int number(String key) {
        return Math.max(0, Math.min(maxFor(key), numbers.getOrDefault(key, 0)));
    }

    public static int maxFor(String key) {
        return switch (key) {
            case "nukeRings" -> 15;
            case "nukeTntPerRing" -> 24;
            case "nukeHeight" -> 100;
            case "stabRadius" -> 8;
            case "wardens" -> 20;
            case "wolves" -> 50;
            case "killRadius" -> 32;
            default -> 1000;
        };
    }
}
