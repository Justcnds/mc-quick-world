package com.quickworld.shell;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.class_2540;
import net.minecraft.class_2960;
import net.minecraft.class_304;
import net.minecraft.class_310;
import net.minecraft.class_3222;
import net.minecraft.server.MinecraftServer;

import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Static KnotClassLoader bridge, dynamic keybinds, strict physical-Host checks,
 * and child-first hot loader for quickworld ("秒开新世界").
 */
public final class QuickWorldBridge {
    public static final String MOD_ID = "quickworld";
    public static final class_2960 C2S_ACTION = new class_2960(MOD_ID, "c2s_action");
    public static final class_2960 S2C_PACKET = new class_2960(MOD_ID, "s2c_packet");
    public static final class_2960 S2C_RELOAD = new class_2960(MOD_ID, "s2c_reload");

    public static class_304 KEY_QUICK_NEW;
    public static class_304 KEY_ROLLBACK;
    public static class_304 KEY_CONFIG;

    private static volatile QuickWorldHotEngine ENGINE;
    private static volatile ChildFirstHotLoader ACTIVE_LOADER;
    private static volatile String LAST_HOT_JAR_PATH;

    private QuickWorldBridge() {}

    public static QuickWorldHotEngine getEngine() {
        return ENGINE;
    }

    public static String getLastHotJarPath() {
        return LAST_HOT_JAR_PATH;
    }

    public static String getQuickNewKeyLabel() {
        return readKeyLabel(KEY_QUICK_NEW, "N");
    }

    public static String getRollbackKeyLabel() {
        return readKeyLabel(KEY_ROLLBACK, "B");
    }

    public static String getConfigKeyLabel() {
        return readKeyLabel(KEY_CONFIG, "I");
    }

    private static String readKeyLabel(class_304 kb, String fallback) {
        if (kb == null) return fallback;
        try {
            return kb.method_16007().getString();
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    /**
     * Strict physical Host check on client:
     * - Outside a world (title screen / ModMenu): allowed locally.
     * - Inside a world: ONLY allowed when this client owns the IntegratedServer (isInSingleplayer + non-null IntegratedServer).
     *   Multiplayer servers & LAN guests (even with OP level 4) return false.
     */
    public static boolean isClientPhysicalHost() {
        try {
            class_310 mc = class_310.method_1551();
            if (mc == null) return false;
            if (mc.field_1687 == null && mc.method_1562() == null) return true;
            return mc.method_1542() && mc.method_1576() != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Strict physical Host check on server:
     * ONLY integrated server host profile passes. Dedicated servers and non-host LAN guests (even OPs!) fail.
     */
    public static boolean isServerPhysicalHost(MinecraftServer server, class_3222 sp) {
        if (server == null || sp == null) return false;
        if (server.method_3816()) return false; // isDedicated() -> strictly reject Dedicated Servers! (method_3860 is isRemote = LAN open)
        return server.method_19466(sp.method_7334()); // isHost(GameProfile)
    }

    public static int getFastSpawnRadius(MinecraftServer server) {
        try {
            if (!QuickWorldHubCompat.isEnabled(MOD_ID)) return -1;
            QuickWorldHotEngine e = ENGINE;
            if (e == null) return -1;
            return e.getFastSpawnRadius(server);
        } catch (Throwable ignored) {
            return -1;
        }
    }

    public static void sendToServer(String type, String payload) {
        if (!ClientPlayNetworking.canSend(C2S_ACTION)) return;
        class_2540 buf = PacketByteBufs.create();
        buf.method_10814(type);
        buf.method_10814(payload != null ? payload : "");
        ClientPlayNetworking.send(C2S_ACTION, buf);
    }

    public static void sendToClient(class_3222 player, String type, String payload) {
        if (player == null) return;
        class_2540 buf = PacketByteBufs.create();
        buf.method_10814(type);
        buf.method_10814(payload != null ? payload : "");
        ServerPlayNetworking.send(player, S2C_PACKET, buf);
    }

    public static void sendReloadSignal(class_3222 player) {
        if (player == null) return;
        ServerPlayNetworking.send(player, S2C_RELOAD, PacketByteBufs.create());
    }

    public static synchronized boolean loadHotJar(String jarPath, String reason) {
        if (jarPath == null || jarPath.isBlank()) return false;
        File src = new File(jarPath);
        if (!src.isFile()) return false;
        try {
            Path tempDir = Path.of(System.getProperty("java.io.tmpdir"), "quickworld-hot-cache");
            Files.createDirectories(tempDir);
            Path tempJar = tempDir.resolve("hot-" + System.currentTimeMillis() + ".jar");
            Files.copy(src.toPath(), tempJar, StandardCopyOption.REPLACE_EXISTING);

            QuickWorldHotEngine prev = ENGINE;
            ChildFirstHotLoader prevLoader = ACTIVE_LOADER;

            ChildFirstHotLoader nextLoader = new ChildFirstHotLoader(new URL[]{tempJar.toUri().toURL()}, QuickWorldBridge.class.getClassLoader());
            Class<?> implClass = Class.forName("com.quickworld.hot.HotEngineImpl", true, nextLoader);
            QuickWorldHotEngine nextEngine = (QuickWorldHotEngine) implClass.getDeclaredConstructor().newInstance();

            if (prev != null) {
                try { prev.shutdown(); } catch (Throwable t) { t.printStackTrace(System.err); }
            }
            ENGINE = nextEngine;
            ACTIVE_LOADER = nextLoader;
            LAST_HOT_JAR_PATH = src.getAbsolutePath();
            nextEngine.onInit();

            if (prevLoader != null) {
                try { prevLoader.close(); } catch (Throwable ignored) {}
            }
            System.out.println("[QuickWorld] Loaded hot JAR (" + reason + ") from " + src.getAbsolutePath());
            return true;
        } catch (Throwable t) {
            System.err.println("[QuickWorld] Failed loading hot JAR (" + reason + "): " + t);
            t.printStackTrace(System.err);
            return false;
        }
    }

    public static final class ChildFirstHotLoader extends URLClassLoader {
        private final ClassLoader platformLoader = ClassLoader.getPlatformClassLoader();
        private final ClassLoader systemLoader = ClassLoader.getSystemClassLoader();

        ChildFirstHotLoader(URL[] urls, ClassLoader parent) {
            super("QuickWorldHotLoader", urls, parent);
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            synchronized (getClassLoadingLock(name)) {
                Class<?> c = findLoadedClass(name);
                if (c != null) {
                    if (resolve) resolveClass(c);
                    return c;
                }
                if (name.startsWith("com.quickworld.hot.")) {
                    try {
                        c = findClass(name);
                        if (resolve) resolveClass(c);
                        return c;
                    } catch (ClassNotFoundException ignored) {}
                }
                ClassLoader parent = getParent();
                if (parent != null) {
                    try {
                        c = parent.loadClass(name);
                        if (resolve) resolveClass(c);
                        return c;
                    } catch (ClassNotFoundException ignored) {}
                }
                try {
                    c = platformLoader.loadClass(name);
                    if (resolve) resolveClass(c);
                    return c;
                } catch (ClassNotFoundException ignored) {}
                c = systemLoader.loadClass(name);
                if (resolve) resolveClass(c);
                return c;
            }
        }
    }
}
