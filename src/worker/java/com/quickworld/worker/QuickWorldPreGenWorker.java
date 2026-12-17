package com.quickworld.worker;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.authlib.yggdrasil.YggdrasilAuthenticationService;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.Lifecycle;
import net.minecraft.class_1267;
import net.minecraft.class_155;
import net.minecraft.class_156;
import net.minecraft.class_1923;
import net.minecraft.class_1928;
import net.minecraft.class_1934;
import net.minecraft.class_1940;
import net.minecraft.class_1959;
import net.minecraft.class_1992;
import net.minecraft.class_2170;
import net.minecraft.class_2246;
import net.minecraft.class_2248;
import net.minecraft.class_2338;
import net.minecraft.class_2378;
import net.minecraft.class_2487;
import net.minecraft.class_2509;
import net.minecraft.class_2794;
import net.minecraft.class_2897;
import net.minecraft.class_2960;
import net.minecraft.class_2966;
import net.minecraft.class_31;
import net.minecraft.class_32;
import net.minecraft.class_3215;
import net.minecraft.class_3218;
import net.minecraft.class_3229;
import net.minecraft.class_3230;
import net.minecraft.class_3232;
import net.minecraft.class_3283;
import net.minecraft.class_3286;
import net.minecraft.class_3324;
import net.minecraft.class_3551;
import net.minecraft.class_3738;
import net.minecraft.class_3754;
import net.minecraft.class_3902;
import net.minecraft.class_3949;
import net.minecraft.class_3950;
import net.minecraft.class_5219;
import net.minecraft.class_5284;
import net.minecraft.class_5285;
import net.minecraft.class_5317;
import net.minecraft.class_5321;
import net.minecraft.class_5359;
import net.minecraft.class_5455;
import net.minecraft.class_6396;
import net.minecraft.class_6880;
import net.minecraft.class_6904;
import net.minecraft.class_7145;
import net.minecraft.class_7237;
import net.minecraft.class_7497;
import net.minecraft.class_7699;
import net.minecraft.class_7701;
import net.minecraft.class_7712;
import net.minecraft.class_7723;
import net.minecraft.class_7923;
import net.minecraft.class_7924;
import net.minecraft.server.MinecraftServer;

import java.io.File;
import java.io.IOException;
import java.net.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Isolated low-priority headless world pre-generator process.
 * Runs in its own OS IDLE-priority JVM (-Xmx640m) with zero gameplay mods or rendering,
 * generating level.dat + spawn-radius chunks cleanly into saves/<folder> so the host can
 * swap into the world with zero recording stutter.
 */
public final class QuickWorldPreGenWorker {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static final class Spec {
        public String savesDir;
        public String folderName;
        public String displayName;
        public String fingerprint;
        public String gameMode = "survival";
        public String difficulty = "normal";
        public boolean difficultyLocked = false;
        public boolean allowCommands = true;
        public String worldPreset = "normal";
        public String seed = "";
        public boolean generateStructures = true;
        public boolean bonusChest = false;
        public String singleBiomeId = "minecraft:plains";
        public String flatLayersSpec = "minecraft:bedrock,2*minecraft:dirt,minecraft:grass_block";
        public String flatBiomeId = "minecraft:plains";
        public boolean featUpdate121 = false;
        public boolean featBundle = false;
        public boolean featTradeRebalance = false;
        public Map<String, String> gameRules = new LinkedHashMap<>();
        public int pregenSpawnRadius = 4;
        public int pacingMs = 45;
    }

    public static final class ReadyMarker {
        public String folderName;
        public String displayName;
        public String fingerprint;
        public long seed;
        public int pregenRadius;
        public long readyAtMs;
    }

    public static void main(String[] args) throws Exception {
        String specPath = null;
        for (int i = 0; i < args.length - 1; i++) {
            if ("--spec".equals(args[i])) {
                specPath = args[i + 1];
            }
        }
        if (specPath == null) {
            System.err.println("[QuickWorldWorker] Missing --spec <path>");
            System.exit(2);
            return;
        }

        Spec spec = GSON.fromJson(Files.readString(Path.of(specPath), StandardCharsets.UTF_8), Spec.class);
        if (spec == null || spec.savesDir == null || spec.folderName == null) {
            System.err.println("[QuickWorldWorker] Invalid spec JSON");
            System.exit(3);
            return;
        }

        try {
            Thread.currentThread().setPriority(Thread.MIN_PRIORITY);
        } catch (Throwable ignored) {}

        class_155.method_36208();
        class_2966.method_12851();
        class_156.method_29476();
        System.out.println("[QuickWorldWorker] Bootstrap initialized.");
        System.out.flush();

        Path savesPath = Path.of(spec.savesDir);
        Files.createDirectories(savesPath);

        class_32 storage = class_32.method_26999(savesPath);
        try (class_32.class_5143 session = storage.method_52236(spec.folderName)) {
            class_3283 packManager = class_3286.method_45285(session);

            class_7699 features = class_7699.method_45398(class_7701.field_40177);
            if (spec.featBundle) features = features.method_45404(class_7699.method_45398(class_7701.field_40178));
            if (spec.featUpdate121) features = features.method_45404(class_7699.method_45398(class_7701.field_46779));
            if (spec.featTradeRebalance) features = features.method_45404(class_7699.method_45398(class_7701.field_45142));

            class_7712 dataCfg = new class_7712(class_5359.field_25393, features);
            class_7237.class_7238 packs = new class_7237.class_7238(packManager, dataCfg, false, false);
            class_7237.class_6906 loadCfg = new class_7237.class_6906(packs, class_2170.class_5364.field_25421, 2);

            class_1934 gm = switch (spec.gameMode) {
                case "creative" -> class_1934.field_9220;
                case "spectator" -> class_1934.field_9219;
                case "adventure" -> class_1934.field_9216;
                default -> class_1934.field_9215;
            };
            boolean hardcore = "hardcore".equalsIgnoreCase(spec.gameMode);
            class_1267 diff = switch (spec.difficulty) {
                case "peaceful" -> class_1267.field_5801;
                case "easy" -> class_1267.field_5805;
                case "hard" -> class_1267.field_5807;
                default -> class_1267.field_5802;
            };

            class_2487 rulesNbt = new class_2487();
            if (spec.gameRules != null) {
                for (Map.Entry<String, String> e : spec.gameRules.entrySet()) {
                    rulesNbt.method_10582(e.getKey(), e.getValue());
                }
            }
            class_1928 gameRules = new class_1928(new Dynamic<>(class_2509.field_11560, rulesNbt));
            String worldName = (spec.displayName != null && !spec.displayName.isBlank()) ? spec.displayName : spec.folderName;
            class_1940 levelInfo = new class_1940(worldName, gm, hardcore, diff, spec.allowCommands, gameRules, dataCfg);

            long seedVal;
            OptionalLong parsedSeed = (spec.seed == null || spec.seed.isBlank())
                    ? OptionalLong.empty()
                    : class_5285.method_46720(spec.seed.trim());
            seedVal = parsedSeed.orElseGet(class_5285::method_46721);
            class_5285 genOpts = new class_5285(seedVal, spec.generateStructures, spec.bonusChest);

            class_6904 saveLoader = class_7237.method_42098(
                    loadCfg,
                    ctx -> {
                        class_5455.class_6890 reg = ctx.comp_989();
                        class_7723 dims = buildDimensions(reg, spec);
                        class_7723.class_7725 regHolder = dims.method_45518(
                                ctx.comp_990().method_30530(class_7924.field_41224)
                        );
                        class_31 props = new class_31(levelInfo, genOpts, regHolder.comp_1018(), Lifecycle.stable());
                        if (spec.difficultyLocked) {
                            props.method_186(true);
                        }
                        return new class_7237.class_7661<>(props, regHolder.method_45537());
                    },
                    (rm, dpManager, combinedReg, props) -> new class_6904(rm, dpManager, combinedReg, (class_5219) props),
                    class_156.method_18349(),
                    Runnable::run
            ).get();

            class_5455.class_6890 combined = saveLoader.comp_358().method_45926();
            class_5219 saveProps = saveLoader.comp_359();
            session.method_27425(combined, saveProps);

            Path apiTempDir = savesPath.resolve(spec.folderName).resolve(".qw_auth_tmp");
            class_7497 apiServices = class_7497.method_44143(new YggdrasilAuthenticationService(Proxy.NO_PROXY), apiTempDir.toFile());

            class_3950 noopListenerFactory = rad -> new class_3949() {
                @Override public void method_17669(class_1923 spawnPos) {}
                @Override public void method_17670(class_1923 pos, net.minecraft.class_2806 status) {}
                @Override public void method_17675() {}
                @Override public void method_17671() {}
            };

            CountDownLatch doneLatch = new CountDownLatch(1);
            MinecraftServer.method_29740(serverThread -> new PreGenServer(
                    serverThread, session, packManager, saveLoader, apiServices, noopListenerFactory, spec, doneLatch
            ));
            doneLatch.await(190_000L, TimeUnit.MILLISECONDS);
            deleteRecursively(apiTempDir);

            // Save clean readiness marker ONLY after shutdown() flushed all .mca chunks & closed resources
            ReadyMarker marker = new ReadyMarker();
            marker.folderName = spec.folderName;
            marker.displayName = worldName;
            marker.fingerprint = spec.fingerprint;
            marker.seed = seedVal;
            marker.pregenRadius = spec.pregenSpawnRadius;
            marker.readyAtMs = System.currentTimeMillis();
            Path markerPath = savesPath.resolve(spec.folderName).resolve(".qw_ready.json");
            Files.writeString(markerPath, GSON.toJson(marker), StandardCharsets.UTF_8);
            System.out.println("[QuickWorldWorker] Ready standby world: " + spec.folderName + " (seed=" + seedVal + ")");
        }
        System.exit(0);
    }

    private static class_7723 buildDimensions(class_5455.class_6890 reg, Spec spec) {
        class_2378<class_7145> presets = reg.method_30530(class_7924.field_41250);
        class_5321<class_7145> key = switch (spec.worldPreset) {
            case "flat" -> class_5317.field_25054;
            case "large_biomes" -> class_5317.field_35756;
            case "amplified" -> class_5317.field_35757;
            case "single_biome_surface" -> class_5317.field_25056;
            case "debug_all_block_states" -> class_5317.field_25059;
            default -> class_5317.field_25050;
        };

        class_7145 preset = presets.method_40290(key).comp_349();
        class_7723 dims = preset.method_45546();

        if ("single_biome_surface".equals(spec.worldPreset) && spec.singleBiomeId != null) {
            try {
                class_2378<class_1959> biomeReg = reg.method_30530(class_7924.field_41236);
                class_5321<class_1959> bKey = class_5321.method_29179(class_7924.field_41236, new class_2960(spec.singleBiomeId.trim()));
                Optional<class_6880.class_6883<class_1959>> bEntry = biomeReg.method_40264(bKey);
                if (bEntry.isPresent()) {
                    class_2378<class_5284> settingsReg = reg.method_30530(class_7924.field_41243);
                    class_6880<class_5284> owSettings = settingsReg.method_40290(class_5284.field_26355);
                    class_2794 gen = new class_3754(new class_1992(bEntry.get()), owSettings);
                    dims = dims.method_45522(reg, gen);
                }
            } catch (Throwable t) {
                t.printStackTrace(System.err);
            }
        } else if ("flat".equals(spec.worldPreset) && spec.flatLayersSpec != null && !spec.flatLayersSpec.isBlank()) {
            try {
                List<class_3229> layers = parseFlatLayers(spec.flatLayersSpec);
                if (!layers.isEmpty()) {
                    class_2378<class_1959> biomeReg = reg.method_30530(class_7924.field_41236);
                    class_5321<class_1959> bKey = class_5321.method_29179(class_7924.field_41236, new class_2960(spec.flatBiomeId.trim()));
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
            } catch (Throwable t) {
                t.printStackTrace(System.err);
            }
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

    private static void deleteRecursively(Path dir) {
        if (dir == null || !Files.exists(dir)) return;
        try {
            Files.walk(dir)
                    .sorted((a, b) -> b.compareTo(a))
                    .forEach(p -> { try { Files.deleteIfExists(p); } catch (IOException ignored) {} });
        } catch (IOException ignored) {}
    }

    private static final class PreGenServer extends MinecraftServer {
        private final Spec spec;
        private final class_3950 localProgressFactory;
        private final CountDownLatch doneLatch;

        PreGenServer(
                Thread thread,
                class_32.class_5143 session,
                class_3283 packManager,
                class_6904 saveLoader,
                class_7497 apiServices,
                class_3950 progressFactory,
                Spec spec,
                CountDownLatch doneLatch
        ) {
            super(thread, session, packManager, saveLoader, Proxy.NO_PROXY, class_3551.method_15450(), apiServices, progressFactory);
            this.spec = spec;
            this.localProgressFactory = progressFactory;
            this.doneLatch = doneLatch;
            this.method_3846(new class_3324(this, saveLoader.comp_358(), this.field_24371, 1) {});
        }

        @Override
        public void method_3782() {
            try {
                super.method_3782();
            } finally {
                doneLatch.countDown();
            }
        }

        @Override
        protected boolean method_3823() {
            try {
                System.out.println("[QuickWorldWorker] PreGenServer setupServer starting...");
                System.out.flush();
                this.method_31400();
                class_3949 listener = this.localProgressFactory.create(Math.max(1, Math.min(10, spec.pregenSpawnRadius)));
                this.method_3786(listener);
                this.method_27731();

                class_3218 overworld = this.method_30002();
                System.out.println("[QuickWorldWorker] Overworld=" + overworld);
                System.out.flush();
                if (overworld != null) {
                    class_2338 spawn = overworld.method_43126();
                    class_1923 center = new class_1923(spawn);
                    class_3215 cm = overworld.method_14178();
                    int r = Math.max(1, Math.min(10, spec.pregenSpawnRadius));
                    int side = 2 * r + 1;
                    int needCount = side * side;
                    System.out.println("[QuickWorldWorker] Requesting spawn chunks center=" + center + " r=" + r + " need=" + needCount);
                    System.out.flush();
                    cm.method_17297(class_3230.field_14030, center, r + 1, class_3902.field_17274);

                    long deadline = System.currentTimeMillis() + 30_000L;
                    long lastLogMs = 0L;
                    while (cm.method_17301() < needCount && System.currentTimeMillis() < deadline) {
                        this.method_16208();
                        cm.method_12127(() -> true, false);
                        long now = System.currentTimeMillis();
                        if (now - lastLogMs >= 1000L) {
                            lastLogMs = now;
                            System.out.println("[QuickWorldWorker] progress loaded=" + cm.method_17301() + "/" + needCount);
                            System.out.flush();
                        }
                        if (spec.pacingMs > 0) {
                            try { Thread.sleep(Math.max(5, spec.pacingMs)); } catch (InterruptedException ignored) { break; }
                        }
                    }
                    listener.method_17671();
                    System.out.println("[QuickWorldWorker] Generated spawn chunks: " + cm.method_17301() + "/" + needCount);
                    System.out.flush();
                    this.method_3723(false, true, false);
                }
            } catch (Throwable t) {
                t.printStackTrace(System.err);
                System.err.flush();
                doneLatch.countDown();
            }
            this.method_3747(false); // stop(false) -> running=false so runServer() exits cleanly without throwing Failed to initialize server
            return true;
        }

        @Override
        public void method_16901(class_3738 task) {
            this.method_18858(task);
        }

        @Override
        public class_3738 method_16211(Runnable runnable) {
            return new class_3738(0, runnable);
        }

        @Override
        public boolean method_18856(class_3738 task) {
            return true;
        }

        @Override public int method_3798() { return 2; }
        @Override public int method_21714() { return 0; }
        @Override public boolean method_3732() { return false; }
        @Override public class_6396 method_3859(class_6396 d) { return d; }
        @Override public boolean method_3816() { return false; }
        @Override public int method_30612() { return 0; }
        @Override public boolean method_3759() { return false; }
        @Override public boolean method_3812() { return false; }
        @Override public boolean method_3860() { return false; }
        @Override public boolean method_9201() { return false; }
        @Override public boolean method_19466(com.mojang.authlib.GameProfile profile) { return false; }
    }
}
