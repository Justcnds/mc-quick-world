package com.quickworld.hot;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Complete configuration covering:
 * - Vanilla Create New World options (GameMode, Difficulty, Cheats, WorldPreset, Flat preset/layers,
 *   Single Biome, Seed, Structures, BonusChest, GameRules, FeatureFlags)
 * - Background Zero-Lag Standby Pool tuning & Host-only history retention (default N=3)
 */
public final class QuickWorldConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir()
            .resolve("mc-quick-world").resolve("config.json");

    // Master & Naming
    public boolean enabled = true;
    public String worldPrefix = "QuickWorld";
    public int nextWorldSeq = 1;
    public boolean confirmPopupBeforeSwitch = false;
    public boolean showSwitchToast = true;

    // Vanilla Tab 1: Game
    public String gameMode = "survival";      // survival | hardcore | creative | spectator
    public String difficulty = "normal";      // peaceful | easy | normal | hard
    public boolean difficultyLocked = false;
    public boolean allowCommands = true;

    // Vanilla Tab 2: World
    public String worldPreset = "normal";     // normal | flat | large_biomes | amplified | single_biome_surface | debug_all_block_states
    public String seed = "";                  // empty = fresh random seed per world
    public boolean generateStructures = true;
    public boolean bonusChest = false;
    public String singleBiomeId = "minecraft:plains";
    public String flatLayersSpec = "minecraft:bedrock,2*minecraft:dirt,minecraft:grass_block";
    public String flatBiomeId = "minecraft:plains";

    // Vanilla Tab 3: More -> Experimental FeatureFlags & GameRules
    public boolean featUpdate121 = false;
    public boolean featBundle = false;
    public boolean featTradeRebalance = false;

    public boolean ruleKeepInventory = false;
    public boolean ruleDoDaylightCycle = true;
    public boolean ruleDoWeatherCycle = true;
    public boolean ruleDoMobSpawning = true;
    public boolean ruleMobGriefing = true;
    public boolean ruleDoFireTick = true;
    public boolean ruleNaturalRegeneration = true;
    public boolean rulePvp = true;
    public boolean ruleDoImmediateRespawn = false;
    public boolean ruleReducedDebugInfo = false;
    public int ruleRandomTickSpeed = 3;         // 0 .. 100
    public int rulePlayersSleepingPct = 100;    // 0 .. 100
    public int ruleSpawnRadius = 10;            // 0 .. 32

    // Performance, Background Pre-Gen Pool & History Retention
    public int configVersion = 3;
    public boolean enableBackgroundPreGen = true;
    public int standbyPoolSize = 2;             // 1 .. 5
    public int pregenSpawnRadius = 2;           // 1 .. 10 chunks (default 2 = 25 prewarmed chunks)
    public boolean fastSpawnLoad = true;
    public int fastSpawnWaitRadius = 0;         // 0 .. 10 chunks (default 0 = 1-chunk ultra-fast entrance)
    public int workerPacingMode = 0;            // 0 = low-impact IDLE pacing (recommended), 1 = pause/menu only, 2 = fast prewarm
    public String retentionMode = "keep_last_n"; // keep_all | keep_last_n | keep_current_only
    public int keepLastN = 3;                   // 1 .. 20 (default 3)

    private static QuickWorldConfig INSTANCE;

    public static synchronized QuickWorldConfig get() {
        if (INSTANCE == null) {
            INSTANCE = load();
        }
        return INSTANCE;
    }

    public static synchronized QuickWorldConfig load() {
        try {
            if (Files.isRegularFile(FILE)) {
                String json = Files.readString(FILE, StandardCharsets.UTF_8);
                QuickWorldConfig loaded = GSON.fromJson(json, QuickWorldConfig.class);
                if (loaded != null) {
                    if (loaded.configVersion < 3) {
                        if (loaded.fastSpawnWaitRadius >= 1) loaded.fastSpawnWaitRadius = 0;
                        if (loaded.pregenSpawnRadius >= 4) loaded.pregenSpawnRadius = 2;
                        loaded.configVersion = 3;
                        loaded.save();
                    } else {
                        loaded.clamp();
                    }
                    return loaded;
                }
            }
        } catch (Throwable t) {
            t.printStackTrace(System.err);
        }
        QuickWorldConfig def = new QuickWorldConfig();
        def.save();
        return def;
    }

    public synchronized void save() {
        clamp();
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(this), StandardCharsets.UTF_8);
        } catch (Throwable t) {
            t.printStackTrace(System.err);
        }
    }

    public synchronized String toJson() {
        clamp();
        return GSON.toJson(this);
    }

    public synchronized void applyJson(String json) {
        if (json == null || json.isBlank()) return;
        try {
            QuickWorldConfig p = GSON.fromJson(json, QuickWorldConfig.class);
            if (p == null) return;
            this.enabled = p.enabled;
            this.worldPrefix = p.worldPrefix;
            this.nextWorldSeq = p.nextWorldSeq;
            this.confirmPopupBeforeSwitch = p.confirmPopupBeforeSwitch;
            this.showSwitchToast = p.showSwitchToast;
            this.gameMode = p.gameMode;
            this.difficulty = p.difficulty;
            this.difficultyLocked = p.difficultyLocked;
            this.allowCommands = p.allowCommands;
            this.worldPreset = p.worldPreset;
            this.seed = p.seed;
            this.generateStructures = p.generateStructures;
            this.bonusChest = p.bonusChest;
            this.singleBiomeId = p.singleBiomeId;
            this.flatLayersSpec = p.flatLayersSpec;
            this.flatBiomeId = p.flatBiomeId;
            this.featUpdate121 = p.featUpdate121;
            this.featBundle = p.featBundle;
            this.featTradeRebalance = p.featTradeRebalance;
            this.ruleKeepInventory = p.ruleKeepInventory;
            this.ruleDoDaylightCycle = p.ruleDoDaylightCycle;
            this.ruleDoWeatherCycle = p.ruleDoWeatherCycle;
            this.ruleDoMobSpawning = p.ruleDoMobSpawning;
            this.ruleMobGriefing = p.ruleMobGriefing;
            this.ruleDoFireTick = p.ruleDoFireTick;
            this.ruleNaturalRegeneration = p.ruleNaturalRegeneration;
            this.rulePvp = p.rulePvp;
            this.ruleDoImmediateRespawn = p.ruleDoImmediateRespawn;
            this.ruleReducedDebugInfo = p.ruleReducedDebugInfo;
            this.ruleRandomTickSpeed = p.ruleRandomTickSpeed;
            this.rulePlayersSleepingPct = p.rulePlayersSleepingPct;
            this.ruleSpawnRadius = p.ruleSpawnRadius;
            this.enableBackgroundPreGen = p.enableBackgroundPreGen;
            this.standbyPoolSize = p.standbyPoolSize;
            this.pregenSpawnRadius = p.pregenSpawnRadius;
            this.fastSpawnLoad = p.fastSpawnLoad;
            this.fastSpawnWaitRadius = p.fastSpawnWaitRadius;
            this.workerPacingMode = p.workerPacingMode;
            this.retentionMode = p.retentionMode;
            this.keepLastN = p.keepLastN;
            save();
        } catch (Throwable ignored) {}
    }

    public void clamp() {
        if (worldPrefix == null || worldPrefix.isBlank()) worldPrefix = "QuickWorld";
        worldPrefix = worldPrefix.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        if (worldPrefix.isEmpty()) worldPrefix = "QuickWorld";
        nextWorldSeq = Math.max(1, nextWorldSeq);

        if (seed == null) seed = "";
        if (singleBiomeId == null || singleBiomeId.isBlank()) singleBiomeId = "minecraft:plains";
        if (flatLayersSpec == null || flatLayersSpec.isBlank()) {
            flatLayersSpec = "minecraft:bedrock,2*minecraft:dirt,minecraft:grass_block";
        }
        if (flatBiomeId == null || flatBiomeId.isBlank()) flatBiomeId = "minecraft:plains";

        ruleRandomTickSpeed = Math.max(0, Math.min(100, ruleRandomTickSpeed));
        rulePlayersSleepingPct = Math.max(0, Math.min(100, rulePlayersSleepingPct));
        ruleSpawnRadius = Math.max(0, Math.min(32, ruleSpawnRadius));

        standbyPoolSize = Math.max(1, Math.min(5, standbyPoolSize));
        pregenSpawnRadius = Math.max(1, Math.min(10, pregenSpawnRadius));
        fastSpawnWaitRadius = Math.max(0, Math.min(10, fastSpawnWaitRadius));
        workerPacingMode = Math.max(0, Math.min(2, workerPacingMode));
        keepLastN = Math.max(1, Math.min(20, keepLastN));

        if (!"keep_all".equals(retentionMode) && !"keep_last_n".equals(retentionMode) && !"keep_current_only".equals(retentionMode)) {
            retentionMode = "keep_last_n";
        }
    }

    /**
     * Fingerprint for standby pool invalidation: ignores transient sequence counter and retention setting.
     */
    public synchronized String computeWorldFingerprint() {
        clamp();
        String base = String.join("|",
                gameMode, difficulty, String.valueOf(difficultyLocked), String.valueOf(allowCommands),
                worldPreset, seed.trim(), String.valueOf(generateStructures), String.valueOf(bonusChest),
                singleBiomeId, flatLayersSpec, flatBiomeId,
                String.valueOf(featUpdate121), String.valueOf(featBundle), String.valueOf(featTradeRebalance),
                String.valueOf(ruleKeepInventory), String.valueOf(ruleDoDaylightCycle),
                String.valueOf(ruleDoWeatherCycle), String.valueOf(ruleDoMobSpawning),
                String.valueOf(ruleMobGriefing), String.valueOf(ruleDoFireTick),
                String.valueOf(ruleNaturalRegeneration), String.valueOf(rulePvp),
                String.valueOf(ruleDoImmediateRespawn), String.valueOf(ruleReducedDebugInfo),
                String.valueOf(ruleRandomTickSpeed), String.valueOf(rulePlayersSleepingPct),
                String.valueOf(ruleSpawnRadius), String.valueOf(pregenSpawnRadius)
        );
        return Integer.toHexString(base.hashCode());
    }

    public Map<String, String> buildGameRulesMap() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("keepInventory", String.valueOf(ruleKeepInventory));
        m.put("doDaylightCycle", String.valueOf(ruleDoDaylightCycle));
        m.put("doWeatherCycle", String.valueOf(ruleDoWeatherCycle));
        m.put("doMobSpawning", String.valueOf(ruleDoMobSpawning));
        m.put("mobGriefing", String.valueOf(ruleMobGriefing));
        m.put("doFireTick", String.valueOf(ruleDoFireTick));
        m.put("naturalRegeneration", String.valueOf(ruleNaturalRegeneration));
        m.put("pvp", String.valueOf(rulePvp));
        m.put("doImmediateRespawn", String.valueOf(ruleDoImmediateRespawn));
        m.put("reducedDebugInfo", String.valueOf(ruleReducedDebugInfo));
        m.put("randomTickSpeed", String.valueOf(ruleRandomTickSpeed));
        m.put("playersSleepingPercentage", String.valueOf(rulePlayersSleepingPct));
        m.put("spawnRadius", String.valueOf(ruleSpawnRadius));
        return m;
    }

    public synchronized void resetDefaults() {
        QuickWorldConfig fresh = new QuickWorldConfig();
        fresh.nextWorldSeq = this.nextWorldSeq;
        this.applyJson(GSON.toJson(fresh));
    }
}
