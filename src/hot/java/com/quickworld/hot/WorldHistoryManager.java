package com.quickworld.hot;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Tracks recently created/entered QuickWorld saves and enforces the configured
 * rolling retention policy (keep_all | keep_last_n [default 3] | keep_current_only).
 * Never deletes active worlds or worlds outside the managed QuickWorld history list!
 */
public final class WorldHistoryManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir()
            .resolve("mc-quick-world").resolve("history.json");

    public static final class HistoryEntry {
        public String folderName;
        public String displayName;
        public String worldPreset;
        public String seedText;
        public long createdAtMs;
    }

    private static final WorldHistoryManager INSTANCE = new WorldHistoryManager();

    public static WorldHistoryManager get() {
        return INSTANCE;
    }

    private final List<HistoryEntry> entries = new ArrayList<>();

    private WorldHistoryManager() {
        load();
    }

    private synchronized void load() {
        entries.clear();
        try {
            if (Files.isRegularFile(FILE)) {
                String json = Files.readString(FILE, StandardCharsets.UTF_8);
                Type t = new TypeToken<List<HistoryEntry>>() {}.getType();
                List<HistoryEntry> list = GSON.fromJson(json, t);
                if (list != null) entries.addAll(list);
            }
        } catch (Throwable ignored) {}
    }

    private synchronized void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(entries), StandardCharsets.UTF_8);
        } catch (Throwable ignored) {}
    }

    public synchronized void recordVisit(String folderName, String displayName, String preset, String seedText, Path savesDir, String currentActiveFolder) {
        if (folderName == null || folderName.isBlank()) return;
        entries.removeIf(e -> folderName.equals(e.folderName));
        HistoryEntry entry = new HistoryEntry();
        entry.folderName = folderName;
        entry.displayName = displayName != null ? displayName : folderName;
        entry.worldPreset = preset != null ? preset : "normal";
        entry.seedText = seedText != null ? seedText : "";
        entry.createdAtMs = System.currentTimeMillis();
        entries.add(0, entry); // newest first
        pruneOld(savesDir, currentActiveFolder);
        save();
    }

    public synchronized void pruneOld(Path savesDir, String currentActiveFolder) {
        QuickWorldConfig cfg = QuickWorldConfig.get();
        if ("keep_all".equals(cfg.retentionMode)) {
            pruneMissingFromDisk(savesDir);
            save();
            return;
        }
        int keepCount = "keep_current_only".equals(cfg.retentionMode) ? 1 : Math.max(1, cfg.keepLastN);

        // First drop entries whose folders no longer exist
        pruneMissingFromDisk(savesDir);

        if (entries.size() > keepCount) {
            List<HistoryEntry> removed = new ArrayList<>();
            for (int i = keepCount; i < entries.size(); i++) {
                HistoryEntry candidate = entries.get(i);
                if (currentActiveFolder != null && currentActiveFolder.equals(candidate.folderName)) {
                    continue;
                }
                if (savesDir != null) {
                    deleteRecursively(savesDir.resolve(candidate.folderName));
                }
                removed.add(candidate);
            }
            entries.removeAll(removed);
        }
        save();
    }

    private void pruneMissingFromDisk(Path savesDir) {
        if (savesDir == null) return;
        entries.removeIf(e -> !Files.isDirectory(savesDir.resolve(e.folderName)));
    }

    public synchronized List<HistoryEntry> getRecentEntries(Path savesDir) {
        pruneMissingFromDisk(savesDir);
        return new ArrayList<>(entries);
    }

    public synchronized HistoryEntry findRollbackTarget(Path savesDir, String currentFolder) {
        pruneMissingFromDisk(savesDir);
        for (HistoryEntry e : entries) {
            if (currentFolder != null && currentFolder.equals(e.folderName)) continue;
            if (savesDir == null || Files.isDirectory(savesDir.resolve(e.folderName))) {
                return e;
            }
        }
        return null;
    }

    private static void deleteRecursively(Path dir) {
        if (dir == null || !Files.exists(dir)) return;
        try {
            Files.walk(dir)
                    .sorted((a, b) -> b.compareTo(a))
                    .forEach(p -> {
                        try { Files.deleteIfExists(p); } catch (IOException ignored) {}
                    });
        } catch (IOException ignored) {}
    }
}
