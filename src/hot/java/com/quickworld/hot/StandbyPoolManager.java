package com.quickworld.hot;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.quickworld.shell.QuickWorldBridge;
import com.quickworld.shell.QuickWorldShellMod;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.class_310;
import net.minecraft.server.MinecraftServer;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Manages the background OS IDLE-priority standby world pool (_qw_standby_*).
 * Strictly runs only for the physical Host and stays completely paused/off for remote/LAN guests.
 */
public final class StandbyPoolManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String STANDBY_PREFIX = "_qw_standby_";
    private static final StandbyPoolManager INSTANCE = new StandbyPoolManager();

    public static StandbyPoolManager get() {
        return INSTANCE;
    }

    private static final class WorkerSpec {
        String savesDir;
        String folderName;
        String displayName;
        String fingerprint;
        String gameMode;
        String difficulty;
        boolean difficultyLocked;
        boolean allowCommands;
        String worldPreset;
        String seed;
        boolean generateStructures;
        boolean bonusChest;
        String singleBiomeId;
        String flatLayersSpec;
        String flatBiomeId;
        boolean featUpdate121;
        boolean featBundle;
        boolean featTradeRebalance;
        Map<String, String> gameRules;
        int pregenSpawnRadius;
        int pacingMs;
    }

    public static final class StandbyEntry {
        public String folderName;
        public String displayName;
        public String fingerprint;
        public long seed;
        public int pregenRadius;
        public long readyAtMs;
    }

    private Thread pumpThread;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private volatile Process activeProcess = null;
    private volatile String statusText = "待命中";
    private volatile long lastCheckMs = 0L;

    private StandbyPoolManager() {}

    public synchronized void startIfHost() {
        if (!QuickWorldBridge.isClientPhysicalHost()) return;
        if (running.getAndSet(true)) return;
        pumpThread = new Thread(this::loop, "QuickWorld-StandbySupervisor");
        pumpThread.setDaemon(true);
        pumpThread.setPriority(Thread.MIN_PRIORITY);
        pumpThread.start();
    }

    public synchronized void stopAndCleanupProcess() {
        running.set(false);
        wakeUp();
        Process p = activeProcess;
        if (p != null) {
            killProcessTree(p);
            activeProcess = null;
        }
        statusText = "已停止";
    }

    private final Object sleepLock = new Object();

    public void wakeUp() {
        synchronized (sleepLock) {
            sleepLock.notifyAll();
        }
    }

    private static void killProcessTree(Process p) {
        if (p == null) return;
        try {
            p.descendants().forEach(ph -> {
                try { ph.destroyForcibly(); } catch (Throwable ignored) {}
            });
        } catch (Throwable ignored) {}
        try { p.destroyForcibly(); } catch (Throwable ignored) {}
    }

    public String getStatusText() {
        return statusText;
    }

    public Path getSavesDir() {
        try {
            class_310 mc = class_310.method_1551();
            if (mc != null && mc.method_1586() != null) {
                return mc.method_1586().method_19636();
            }
        } catch (Throwable ignored) {}
        return FabricLoader.getInstance().getGameDir().resolve("saves");
    }

    public synchronized List<StandbyEntry> listReadyStandbys(String expectedFingerprint) {
        List<StandbyEntry> list = new ArrayList<>();
        Path saves = getSavesDir();
        if (saves == null || !Files.isDirectory(saves)) return list;
        try (var stream = Files.list(saves)) {
            stream.filter(Files::isDirectory).forEach(dir -> {
                String name = dir.getFileName().toString();
                if (!name.startsWith(STANDBY_PREFIX)) return;
                Path marker = dir.resolve(".qw_ready.json");
                if (!Files.isRegularFile(marker)) return;
                if (Files.exists(dir.resolve("session.lock"))) {
                    // Check if locked; if leftover lock exists only trust after worker exit
                }
                try {
                    StandbyEntry se = GSON.fromJson(Files.readString(marker, StandardCharsets.UTF_8), StandbyEntry.class);
                    if (se != null && expectedFingerprint.equals(se.fingerprint)) {
                        list.add(se);
                    }
                } catch (Throwable ignored) {}
            });
        } catch (Throwable ignored) {}
        list.sort(Comparator.comparingLong(a -> a.readyAtMs));
        return list;
    }

    public synchronized int countReadyStandbys() {
        return listReadyStandbys(QuickWorldConfig.get().computeWorldFingerprint()).size();
    }

    /**
     * Atomically claims a pre-generated standby folder and renames it cleanly to the target world name.
     */
    public synchronized String claimReadyStandbyWorld(String targetDisplayName, String targetFolderName) {
        QuickWorldConfig cfg = QuickWorldConfig.get();
        List<StandbyEntry> ready = listReadyStandbys(cfg.computeWorldFingerprint());
        if (ready.isEmpty()) return null;

        Path saves = getSavesDir();
        for (StandbyEntry entry : ready) {
            Path src = saves.resolve(entry.folderName);
            Path dst = saves.resolve(targetFolderName);
            if (!Files.isDirectory(src)) continue;
            try {
                Files.deleteIfExists(src.resolve(".qw_ready.json"));
                Files.deleteIfExists(src.resolve(".qw_spec.json"));
                Files.move(src, dst, StandardCopyOption.REPLACE_EXISTING);
                return targetFolderName;
            } catch (Throwable t) {
                t.printStackTrace(System.err);
            }
        }
        return null;
    }

    public synchronized void invalidateStaleStandbys() {
        String fp = QuickWorldConfig.get().computeWorldFingerprint();
        Path saves = getSavesDir();
        if (saves == null || !Files.isDirectory(saves)) return;
        try (var stream = Files.list(saves)) {
            stream.filter(Files::isDirectory).forEach(dir -> {
                String name = dir.getFileName().toString();
                if (!name.startsWith(STANDBY_PREFIX)) return;
                Path marker = dir.resolve(".qw_ready.json");
                if (Files.isRegularFile(marker)) {
                    try {
                        StandbyEntry se = GSON.fromJson(Files.readString(marker, StandardCharsets.UTF_8), StandbyEntry.class);
                        if (se != null && fp.equals(se.fingerprint)) return;
                    } catch (Throwable ignored) {}
                }
                if (activeProcess == null) {
                    deleteRecursively(dir);
                }
            });
        } catch (Throwable ignored) {}
    }

    private void loop() {
        while (running.get()) {
            try {
                synchronized (sleepLock) {
                    sleepLock.wait(800L);
                }
                if (!running.get()) break;

                QuickWorldConfig cfg = QuickWorldConfig.get();
                if (!cfg.enabled || !cfg.enableBackgroundPreGen || !QuickWorldBridge.isClientPhysicalHost()) {
                    statusText = "后台预热已暂停";
                    continue;
                }

                // If workerPacingMode == 1 ("仅暂停或主界面生成"), pause while actively playing unpaused world!
                class_310 mc = class_310.method_1551();
                if (cfg.workerPacingMode == 1 && mc != null && mc.field_1687 != null && !mc.method_1493()) {
                    statusText = "游玩中自动让行 (暂停/主菜单恢复)";
                    continue;
                }

                String fp = cfg.computeWorldFingerprint();
                cleanupStaleExceptActive(fp);

                List<StandbyEntry> ready = listReadyStandbys(fp);
                if (ready.size() >= cfg.standbyPoolSize) {
                    statusText = "就绪 " + ready.size() + "/" + cfg.standbyPoolSize;
                    continue;
                }

                statusText = "后台预加载中 (" + ready.size() + "/" + cfg.standbyPoolSize + ")";
                runSingleWorkerGeneration(cfg, fp);
            } catch (InterruptedException ie) {
                break;
            } catch (Throwable t) {
                statusText = "预热等待重试";
                try { Thread.sleep(3000L); } catch (InterruptedException ignored) { break; }
            }
        }
    }

    private void cleanupStaleExceptActive(String expectedFp) {
        if (System.currentTimeMillis() - lastCheckMs < 5000L) return;
        lastCheckMs = System.currentTimeMillis();
        Path saves = getSavesDir();
        if (saves == null || !Files.isDirectory(saves)) return;
        try (var stream = Files.list(saves)) {
            stream.filter(Files::isDirectory).forEach(dir -> {
                String name = dir.getFileName().toString();
                if (!name.startsWith(STANDBY_PREFIX)) return;
                Path marker = dir.resolve(".qw_ready.json");
                if (Files.isRegularFile(marker)) {
                    try {
                        StandbyEntry se = GSON.fromJson(Files.readString(marker, StandardCharsets.UTF_8), StandbyEntry.class);
                        if (se != null && expectedFp.equals(se.fingerprint)) return;
                    } catch (Throwable ignored) {}
                }
                deleteRecursively(dir);
            });
        } catch (Throwable ignored) {}
    }

    private void runSingleWorkerGeneration(QuickWorldConfig cfg, String fp) {
        String workerJar = resolveWorkerJarPath();
        String cp = buildWorkerClasspath(workerJar);
        if (workerJar == null || cp == null) {
            statusText = "未找到预生成 Worker JAR";
            return;
        }

        Path saves = getSavesDir();
        String folderName = STANDBY_PREFIX + Long.toString(System.currentTimeMillis(), 36);
        Path specFile = saves.resolve(folderName).resolve(".qw_spec.json");
        try {
            Files.createDirectories(specFile.getParent());
            WorkerSpec ws = new WorkerSpec();
            ws.savesDir = saves.toAbsolutePath().toString();
            ws.folderName = folderName;
            ws.displayName = cfg.worldPrefix + "_Standby";
            ws.fingerprint = fp;
            ws.gameMode = cfg.gameMode;
            ws.difficulty = cfg.difficulty;
            ws.difficultyLocked = cfg.difficultyLocked;
            ws.allowCommands = cfg.allowCommands;
            ws.worldPreset = cfg.worldPreset;
            ws.seed = cfg.seed;
            ws.generateStructures = cfg.generateStructures;
            ws.bonusChest = cfg.bonusChest;
            ws.singleBiomeId = cfg.singleBiomeId;
            ws.flatLayersSpec = cfg.flatLayersSpec;
            ws.flatBiomeId = cfg.flatBiomeId;
            ws.featUpdate121 = cfg.featUpdate121;
            ws.featBundle = cfg.featBundle;
            ws.featTradeRebalance = cfg.featTradeRebalance;
            ws.gameRules = cfg.buildGameRulesMap();
            ws.pregenSpawnRadius = cfg.pregenSpawnRadius;
            ws.pacingMs = switch (cfg.workerPacingMode) {
                case 2 -> 2;
                case 1 -> 10;
                default -> 15; // Windows IDLE_PRIORITY_CLASS handles CPU yielding cleanly; finishes standby 2.5x faster
            };

            Files.writeString(specFile, GSON.toJson(ws), StandardCharsets.UTF_8);

            String javaExe = Path.of(System.getProperty("java.home"), "bin", "java.exe").toAbsolutePath().toString();
            if (!Files.isRegularFile(Path.of(javaExe))) javaExe = "java";

            Path workerRunDir = FabricLoader.getInstance().getConfigDir()
                    .resolve("mc-quick-world").resolve("worker-run");
            Files.createDirectories(workerRunDir);

            boolean isWindows = System.getProperty("os.name", "").toLowerCase().contains("win");
            ProcessBuilder pb = new ProcessBuilder(
                    javaExe, "-Xms128m", "-Xmx640m", "-XX:+UseSerialGC",
                    "com.quickworld.worker.QuickWorldPreGenWorker", "--spec", specFile.toAbsolutePath().toString()
            );
            pb.directory(workerRunDir.toFile());
            pb.environment().put("CLASSPATH", cp);
            pb.redirectErrorStream(true);
            Process proc = pb.start();
            activeProcess = proc;
            if (isWindows) {
                long pid = proc.pid();
                try {
                    new ProcessBuilder("powershell.exe", "-NoProfile", "-Command",
                            "try { (Get-Process -Id " + pid + " -ErrorAction Stop).PriorityClass = 'Idle' } catch {}")
                            .start();
                } catch (Throwable ignored) {}
            }
            try (InputStream is = proc.getInputStream()) {
                byte[] buf = new byte[1024];
                while (is.read(buf) != -1) {
                    if (!running.get()) {
                        killProcessTree(proc);
                        break;
                    }
                }
            }
            int code = proc.waitFor();
            activeProcess = null;
            if (code == 0 && Files.isRegularFile(saves.resolve(folderName).resolve(".qw_ready.json"))) {
                statusText = "就绪 " + countReadyStandbys() + "/" + cfg.standbyPoolSize;
            } else {
                deleteRecursively(saves.resolve(folderName));
            }
        } catch (Throwable t) {
            activeProcess = null;
            deleteRecursively(saves.resolve(folderName));
        }
    }

    private String resolveWorkerJarPath() {
        Path cfgWorker = FabricLoader.getInstance().getConfigDir().resolve("mc-quick-world").resolve("worker.jar");
        File devFile = new File("E:\\cursorProject\\mc-quick-world\\build\\libs\\mc-quick-world-worker.jar");
        try {
            Files.createDirectories(cfgWorker.getParent());
            if (devFile.isFile()) {
                if (!Files.isRegularFile(cfgWorker)
                        || Files.size(cfgWorker) != devFile.length()
                        || Files.getLastModifiedTime(cfgWorker).toMillis() < devFile.lastModified()) {
                    Files.copy(devFile.toPath(), cfgWorker, StandardCopyOption.REPLACE_EXISTING);
                }
                return cfgWorker.toAbsolutePath().toString();
            }
            if (!Files.isRegularFile(cfgWorker)) {
                try (InputStream in = QuickWorldShellMod.class.getResourceAsStream("/worker-bundle/mc-quick-world-worker.jar")) {
                    if (in != null) {
                        Files.copy(in, cfgWorker, StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
            if (Files.isRegularFile(cfgWorker)) return cfgWorker.toAbsolutePath().toString();
        } catch (Throwable ignored) {}
        return devFile.isFile() ? devFile.getAbsolutePath() : null;
    }

    private String buildWorkerClasspath(String workerJar) {
        if (workerJar == null) return null;
        try {
            List<String> entries = new ArrayList<>();
            entries.add(workerJar);
            String mcJar = Path.of(MinecraftServer.class.getProtectionDomain().getCodeSource().getLocation().toURI())
                    .toAbsolutePath().toString();
            entries.add(mcJar);

            String runtimeCp = System.getProperty("java.class.path", "");
            for (String p : runtimeCp.split(File.pathSeparator)) {
                if (p == null || p.isBlank()) continue;
                String low = p.toLowerCase();
                if (low.contains("fabric") || low.contains("sponge-mixin") || low.contains("processedmods") || low.contains("\\mods\\")) {
                    continue;
                }
                if (!entries.contains(p) && new File(p).exists()) {
                    entries.add(p);
                }
            }
            return String.join(File.pathSeparator, entries);
        } catch (Throwable t) {
            return null;
        }
    }

    private static void deleteRecursively(Path dir) {
        if (dir == null || !Files.exists(dir)) return;
        try {
            Files.walk(dir)
                    .sorted((a, b) -> b.compareTo(a))
                    .forEach(p -> { try { Files.deleteIfExists(p); } catch (IOException ignored) {} });
        } catch (IOException ignored) {}
    }
}
