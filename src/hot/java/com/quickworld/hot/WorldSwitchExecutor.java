package com.quickworld.hot;

import com.quickworld.shell.QuickWorldHubCompat;
import com.mojang.serialization.Dynamic;
import com.quickworld.shell.QuickWorldBridge;
import net.minecraft.class_1132;
import net.minecraft.class_1267;
import net.minecraft.class_1928;
import net.minecraft.class_1934;
import net.minecraft.class_1940;
import net.minecraft.class_1959;
import net.minecraft.class_1992;
import net.minecraft.class_2246;
import net.minecraft.class_2248;
import net.minecraft.class_2378;
import net.minecraft.class_2487;
import net.minecraft.class_2509;
import net.minecraft.class_2561;
import net.minecraft.class_2794;
import net.minecraft.class_2897;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_3222;
import net.minecraft.class_3229;
import net.minecraft.class_3232;
import net.minecraft.class_3754;
import net.minecraft.class_424;
import net.minecraft.class_442;
import net.minecraft.class_5284;
import net.minecraft.class_5285;
import net.minecraft.class_5317;
import net.minecraft.class_5321;
import net.minecraft.class_5359;
import net.minecraft.class_5455;
import net.minecraft.class_6880;
import net.minecraft.class_7145;
import net.minecraft.class_7699;
import net.minecraft.class_7701;
import net.minecraft.class_7712;
import net.minecraft.class_7723;
import net.minecraft.class_7923;
import net.minecraft.class_7924;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Executes instant physical Host-only transitions into:
 * 1) Pre-generated standby worlds from StandbyPoolManager,
 * 2) Direct fast-spawn IntegratedServerLoader.createAndStart fallback, or
 * 3) Previously retained QuickWorld history saves (rollback).
 */
public final class WorldSwitchExecutor {
    public record LanRestoreState(int port, class_1934 gameMode, boolean allowCommands) {}

    private static volatile boolean switching = false;
    private static volatile String activeFolderName = null;
    private static volatile boolean pendingNewWorldSafeSpawn = false;
    private static volatile LanRestoreState pendingLanRestore = null;

    private WorldSwitchExecutor() {}

    public static boolean consumePendingNewWorldSafeSpawn() {
        boolean val = pendingNewWorldSafeSpawn;
        pendingNewWorldSafeSpawn = false;
        return val;
    }

    public static LanRestoreState consumePendingLanRestore() {
        LanRestoreState val = pendingLanRestore;
        pendingLanRestore = null;
        return val;
    }

    public static String getActiveFolderName() {
        try {
            class_310 mc = class_310.method_1551();
            if (mc != null && mc.method_1576() != null) {
                return mc.method_1576().method_27050(net.minecraft.class_5218.field_24188).getParent().getFileName().toString();
            }
        } catch (Throwable ignored) {}
        return activeFolderName;
    }

    public static boolean isSwitching() {
        return switching;
    }

    public static void triggerQuickNewWorld() {
        class_310 mc = class_310.method_1551();
        if (mc == null) return;
        if (!QuickWorldBridge.isClientPhysicalHost()) {
            denyNonHost(mc);
            return;
        }
        if (!QuickWorldHubCompat.isEnabled(QuickWorldBridge.MOD_ID) || switching) return;

        switching = true;
        QuickWorldConfig cfg = QuickWorldConfig.get();
        String prevFolder = getActiveFolderName();
        Path savesDir = StandbyPoolManager.get().getSavesDir();

        // Ensure current world is also tracked if it wasn't yet
        if (prevFolder != null && !prevFolder.startsWith("_qw_standby_")) {
            WorldHistoryManager.get().recordVisit(prevFolder, prevFolder, cfg.worldPreset, cfg.seed, savesDir, prevFolder);
        }

        int seq = cfg.nextWorldSeq++;
        cfg.save();
        String baseName = cfg.worldPrefix + "_" + String.format("%03d", seq);
        String folderName = allocateUniqueFolder(savesDir, baseName);
        String displayName = baseName;

        // Detect if player is currently inside an Incremental World ("增量世界") -> keep generating Incremental Worlds!
        String effectivePreset = isCurrentWorldIncremental(mc) ? "cninc:incremental" : cfg.worldPreset;

        // 1. Try claiming an already pre-warmed standby save first (skip for custom incremental world preset!)
        String claimed = "cninc:incremental".equals(effectivePreset)
                ? null
                : StandbyPoolManager.get().claimReadyStandbyWorld(displayName, folderName);
        if (claimed != null) {
            StandbyPoolManager.get().wakeUp();
        }
        pendingNewWorldSafeSpawn = true;

        String msg = claimed != null
                ? "§b[备用池秒开] 正在载入预生成世界: " + displayName
                : ("cninc:incremental".equals(effectivePreset)
                        ? "§6[增量世界] 正在极速创建全新增量世界: " + displayName
                        : "§e[极速创世] 正在生成全新世界: " + displayName);
        executeWorldTransition(mc, displayName, msg, () -> {
            activeFolderName = folderName;
            WorldHistoryManager.get().recordVisit(folderName, displayName, effectivePreset, cfg.seed, savesDir, folderName);
            if (claimed != null && Files.isDirectory(savesDir.resolve(claimed))) {
                mc.method_41735().method_54618(claimed, () -> mc.method_1507(new class_442()));
            } else {
                launchDirectCreateAndStart(mc, cfg, folderName, displayName, effectivePreset);
            }
        });
    }

    private static boolean isCurrentWorldIncremental(class_310 mc) {
        try {
            class_1132 isrv = mc.method_1576();
            if (isrv == null) return false;
            Object ow = isrv.method_30002();
            if (ow == null) return false;
            net.minecraft.class_3218 sw = (net.minecraft.class_3218) ow;
            class_2794 gen = sw.method_14178().method_12129();
            return gen != null && "com.cninc.shell.IncChunkGenerator".equals(gen.getClass().getName());
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void triggerRollbackToLatest() {
        class_310 mc = class_310.method_1551();
        if (mc == null) return;
        if (!QuickWorldBridge.isClientPhysicalHost()) {
            denyNonHost(mc);
            return;
        }
        Path savesDir = StandbyPoolManager.get().getSavesDir();
        String cur = getActiveFolderName();
        WorldHistoryManager.HistoryEntry target = WorldHistoryManager.get().findRollbackTarget(savesDir, cur);
        if (target == null) {
            if (mc.field_1724 != null) {
                mc.field_1724.method_7353(class_2561.method_43470("§e[秒开新世界] 暂无可回溯的历史存档！"), false);
            }
            return;
        }
        triggerSwitchToExistingSave(target.folderName, target.displayName);
    }

    public static void triggerSwitchToExistingSave(String targetFolder, String displayName) {
        class_310 mc = class_310.method_1551();
        if (mc == null || targetFolder == null || targetFolder.isBlank()) return;
        if (!QuickWorldBridge.isClientPhysicalHost()) {
            denyNonHost(mc);
            return;
        }
        Path savesDir = StandbyPoolManager.get().getSavesDir();
        if (!Files.isDirectory(savesDir.resolve(targetFolder)) || switching) return;

        switching = true;
        executeWorldTransition(mc, displayName, "§d[存档回溯] 正在返回历史存档: " + displayName, () -> {
            activeFolderName = targetFolder;
            mc.method_41735().method_54618(targetFolder, () -> mc.method_1507(new class_442()));
        });
    }

    private static void executeWorldTransition(class_310 mc, String targetDisplayName, String loadingMsg, Runnable launcher) {
        Runnable switchAction = () -> {
            try {
                if (mc.field_1687 != null) {
                    boolean single = mc.method_1496();
                    mc.field_1687.method_8525(); // ClientWorld.disconnect() MUST run before mc.disconnect so IntegratedServer actually stops!
                    if (single) {
                        mc.method_18096(new class_424(class_2561.method_43470(loadingMsg)));
                    } else {
                        mc.method_18099();
                    }
                }
                launcher.run();
            } catch (Throwable t) {
                t.printStackTrace(System.err);
                mc.method_1507(new class_442());
            } finally {
                switching = false;
            }
        };

        class_1132 isrv = mc.method_1576();
        if (isrv != null && isrv.method_3860()) {
            int port = isrv.method_3756() > 0 ? isrv.method_3756() : 25565;
            class_1934 gm = isrv.method_3761() != null ? isrv.method_3761() : isrv.method_3790();
            boolean cheats = isrv.method_3760().method_14579();
            pendingLanRestore = new LanRestoreState(port, gm, cheats);

            List<class_3222> guests = new ArrayList<>();
            for (class_3222 sp : isrv.method_3760().method_14571()) {
                if (sp != null && (isrv.method_3816() || !isrv.method_19466(sp.method_7334()))) {
                    guests.add(sp);
                }
            }
            if (!guests.isEmpty()) {
                isrv.execute(() -> {
                    for (class_3222 guest : guests) {
                        QuickWorldBridge.sendToClient(guest, "lan_follow", targetDisplayName);
                    }
                });
                // Give Netty 140ms to flush the S2C follow signal to FRP/LAN friends before closing server
                CompletableFuture.runAsync(
                        () -> mc.execute(switchAction),
                        CompletableFuture.delayedExecutor(140L, TimeUnit.MILLISECONDS)
                );
                return;
            }
        } else {
            pendingLanRestore = null;
        }
        mc.execute(switchAction);
    }

    private static void launchDirectCreateAndStart(class_310 mc, QuickWorldConfig cfg, String folderName, String displayName, String effectivePreset) {
        class_7699 features = class_7699.method_45398(class_7701.field_40177);
        if (cfg.featBundle) features = features.method_45404(class_7699.method_45398(class_7701.field_40178));
        if (cfg.featUpdate121) features = features.method_45404(class_7699.method_45398(class_7701.field_46779));
        if (cfg.featTradeRebalance) features = features.method_45404(class_7699.method_45398(class_7701.field_45142));

        class_7712 dataCfg = new class_7712(class_5359.field_25393, features);

        class_1934 gm = switch (cfg.gameMode) {
            case "creative" -> class_1934.field_9220;
            case "spectator" -> class_1934.field_9219;
            case "adventure" -> class_1934.field_9216;
            default -> class_1934.field_9215;
        };
        boolean hardcore = "hardcore".equalsIgnoreCase(cfg.gameMode);
        class_1267 diff = switch (cfg.difficulty) {
            case "peaceful" -> class_1267.field_5801;
            case "easy" -> class_1267.field_5805;
            case "hard" -> class_1267.field_5807;
            default -> class_1267.field_5802;
        };

        class_2487 rulesNbt = new class_2487();
        for (Map.Entry<String, String> e : cfg.buildGameRulesMap().entrySet()) {
            rulesNbt.method_10582(e.getKey(), e.getValue());
        }
        class_1928 gameRules = new class_1928(new Dynamic<>(class_2509.field_11560, rulesNbt));
        class_1940 levelInfo = new class_1940(displayName, gm, hardcore, diff, cfg.allowCommands, gameRules, dataCfg);

        OptionalLong parsedSeed = (cfg.seed == null || cfg.seed.isBlank())
                ? OptionalLong.empty()
                : class_5285.method_46720(cfg.seed.trim());
        long seedVal = parsedSeed.orElseGet(class_5285::method_46721);
        class_5285 genOpts = new class_5285(seedVal, cfg.generateStructures, cfg.bonusChest);

        mc.method_41735().method_41895(
                folderName,
                levelInfo,
                genOpts,
                reg -> buildDimensions(reg, cfg, effectivePreset),
                new class_442()
        );
    }

    private static class_7723 buildDimensions(class_5455 reg, QuickWorldConfig cfg, String effectivePreset) {
        class_2378<class_7145> presets = reg.method_30530(class_7924.field_41250);
        if ("cninc:incremental".equals(effectivePreset)) {
            class_5321<class_7145> incKey = class_5321.method_29179(class_7924.field_41250, new class_2960("cninc", "incremental"));
            Optional<class_6880.class_6883<class_7145>> incEntry = presets.method_40264(incKey);
            if (incEntry.isPresent()) {
                return incEntry.get().comp_349().method_45546();
            }
        }
        class_5321<class_7145> key = switch (effectivePreset) {
            case "flat" -> class_5317.field_25054;
            case "large_biomes" -> class_5317.field_35756;
            case "amplified" -> class_5317.field_35757;
            case "single_biome_surface" -> class_5317.field_25056;
            case "debug_all_block_states" -> class_5317.field_25059;
            default -> class_5317.field_25050;
        };

        class_7145 preset = presets.method_40290(key).comp_349();
        class_7723 dims = preset.method_45546();

        if ("single_biome_surface".equals(cfg.worldPreset) && cfg.singleBiomeId != null) {
            try {
                class_2378<class_1959> biomeReg = reg.method_30530(class_7924.field_41236);
                class_5321<class_1959> bKey = class_5321.method_29179(class_7924.field_41236, new class_2960(cfg.singleBiomeId.trim()));
                Optional<class_6880.class_6883<class_1959>> bEntry = biomeReg.method_40264(bKey);
                if (bEntry.isPresent()) {
                    class_2378<class_5284> settingsReg = reg.method_30530(class_7924.field_41243);
                    class_6880<class_5284> owSettings = settingsReg.method_40290(class_5284.field_26355);
                    class_2794 gen = new class_3754(new class_1992(bEntry.get()), owSettings);
                    dims = dims.method_45522(reg, gen);
                }
            } catch (Throwable ignored) {}
        } else if ("flat".equals(cfg.worldPreset) && cfg.flatLayersSpec != null && !cfg.flatLayersSpec.isBlank()) {
            try {
                List<class_3229> layers = parseFlatLayers(cfg.flatLayersSpec);
                if (!layers.isEmpty()) {
                    class_2378<class_1959> biomeReg = reg.method_30530(class_7924.field_41236);
                    class_5321<class_1959> bKey = class_5321.method_29179(class_7924.field_41236, new class_2960(cfg.flatBiomeId.trim()));
                    class_6880<class_1959> flatBiome = biomeReg.method_40264(bKey)
                            .<class_6880<class_1959>>map(h -> h)
                            .orElseGet(() -> class_3232.method_46726(biomeReg.method_46771()));
                    class_3232 baseFlat = class_3232.method_14309(
                            biomeReg.method_46771(),
                            reg.method_30530(class_7924.field_41248).method_46771(),
                            reg.method_30530(class_7924.field_41245).method_46771()
                    );
                    class_3232 customFlat = baseFlat.method_46727(layers, Optional.empty(), flatBiome);
                    dims = dims.method_45522(reg, new class_2897(customFlat));
                }
            } catch (Throwable ignored) {}
        }
        return dims;
    }

    private static List<class_3229> parseFlatLayers(String raw) {
        List<class_3229> out = new ArrayList<>();
        for (String part : raw.split(",")) {
            String p = part.trim();
            if (p.isEmpty()) continue;
            int count = 1;
            String blockStr = p;
            int star = p.indexOf('*');
            if (star > 0) {
                try {
                    count = Math.max(1, Math.min(256, Integer.parseInt(p.substring(0, star).trim())));
                    blockStr = p.substring(star + 1).trim();
                } catch (NumberFormatException ignored) {}
            }
            if (!blockStr.contains(":")) blockStr = "minecraft:" + blockStr;
            class_2248 block = class_7923.field_41175.method_10223(new class_2960(blockStr));
            if (block != null && block != class_2246.field_10124) {
                out.add(new class_3229(count, block));
            }
        }
        return out;
    }

    private static String allocateUniqueFolder(Path savesDir, String base) {
        String candidate = base;
        int n = 1;
        while (savesDir != null && Files.exists(savesDir.resolve(candidate))) {
            candidate = base + "_" + (++n);
        }
        return candidate;
    }

    private static void denyNonHost(class_310 mc) {
        if (mc != null && mc.field_1724 != null) {
            mc.field_1724.method_7353(class_2561.method_43470("§c[秒开新世界] 本模组仅限物理房主本人使用，客机（含 OP）无权操作！"), false);
        }
    }
}
