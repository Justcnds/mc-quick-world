package com.quickworld.shell;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.class_2168;
import net.minecraft.class_2170;
import net.minecraft.class_2561;
import net.minecraft.class_304;
import net.minecraft.class_310;
import net.minecraft.class_3222;
import net.minecraft.class_3675;
import net.minecraft.server.MinecraftServer;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Static Fabric Shell for quickworld ("秒开新世界 · 备用世界池").
 * Strictly physical Host-only across commands, hotkeys, menus, and background pool!
 */
public class QuickWorldShellMod implements ModInitializer, ClientModInitializer {
    private static boolean mainInit = false;
    private static boolean clientInit = false;
    private static int autoWatchTicks = 0;
    private static long lastKnownHotMtime = 0L;

    @Override
    public void onInitialize() {
        if (mainInit) return;
        mainInit = true;

        QuickWorldHubCompat.registerMain();

        CommandRegistrationCallback.EVENT.register((dispatcher, reg, env) -> {
            registerRoot(dispatcher, "quickworld");
            registerRoot(dispatcher, "qw");
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> server.execute(() -> {
            if (!QuickWorldBridge.isServerPhysicalHost(server, handler.field_14140)) return;
            QuickWorldHotEngine e = QuickWorldBridge.getEngine();
            if (e != null) e.onPlayerJoin(handler.field_14140);
        }));

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            checkAutoHotReload(server);
            if (!QuickWorldHubCompat.isEnabled(QuickWorldBridge.MOD_ID)) return;
            QuickWorldHotEngine e = QuickWorldBridge.getEngine();
            if (e != null) e.onServerTick(server);
        });

        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            if (!QuickWorldHubCompat.isEnabled(QuickWorldBridge.MOD_ID)) {
                QuickWorldHotEngine e = QuickWorldBridge.getEngine();
                if (e != null) e.forceCleanupOnDisable(server);
            }
        });

        ServerPlayNetworking.registerGlobalReceiver(QuickWorldBridge.C2S_ACTION, (server, player, handler, buf, sender) -> {
            String type = buf.method_19772();
            String payload = buf.method_19772();
            server.execute(() -> {
                if (!QuickWorldBridge.isServerPhysicalHost(server, player)) {
                    if (player != null) {
                        player.method_7353(class_2561.method_43470("§c[秒开新世界] 仅限物理房主本人可用（OP 亦无权操作）！"), false);
                    }
                    return;
                }
                QuickWorldHotEngine e = QuickWorldBridge.getEngine();
                if (e != null) e.onReceiveClientPacket(player, type, payload);
            });
        });

        ensureHotEngineLoaded("shell-main-init");
    }

    @Override
    public void onInitializeClient() {
        if (clientInit) return;
        clientInit = true;

        QuickWorldBridge.KEY_QUICK_NEW = KeyBindingHelper.registerKeyBinding(new class_304(
                "key.quickworld.quick_new", class_3675.class_307.field_1668, GLFW.GLFW_KEY_N, "category.quickworld"));
        QuickWorldBridge.KEY_ROLLBACK = KeyBindingHelper.registerKeyBinding(new class_304(
                "key.quickworld.rollback", class_3675.class_307.field_1668, GLFW.GLFW_KEY_B, "category.quickworld"));
        QuickWorldBridge.KEY_CONFIG = KeyBindingHelper.registerKeyBinding(new class_304(
                "key.quickworld.config", class_3675.class_307.field_1668, GLFW.GLFW_KEY_I, "category.quickworld"));

        QuickWorldHubCompat.registerClient();

        ClientPlayNetworking.registerGlobalReceiver(QuickWorldBridge.S2C_PACKET, (client, handler, buf, sender) -> {
            String type = buf.method_19772();
            String payload = buf.method_19772();
            client.execute(() -> {
                QuickWorldHotEngine e = QuickWorldBridge.getEngine();
                if (e != null) e.onClientReceivePacket(type, payload);
            });
        });

        ClientPlayNetworking.registerGlobalReceiver(QuickWorldBridge.S2C_RELOAD, (client, handler, buf, sender) ->
                client.execute(() -> {
                    String path = resolveHotJarPath();
                    if (path != null) QuickWorldBridge.loadHotJar(path, "s2c:/qw reload");
                    QuickWorldHotEngine e = QuickWorldBridge.getEngine();
                    if (e != null) e.onClientReload();
                }));

        HudRenderCallback.EVENT.register((ctx, delta) -> {
            if (!QuickWorldHubCompat.isEnabled(QuickWorldBridge.MOD_ID) || !QuickWorldBridge.isClientPhysicalHost()) return;
            QuickWorldHotEngine e = QuickWorldBridge.getEngine();
            if (e != null) e.onHudRender(ctx, delta);
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client == null) return;
            QuickWorldHotEngine e = QuickWorldBridge.getEngine();
            if (e != null) e.onClientTick();
        });

        ensureHotEngineLoaded("shell-client-init");
    }

    private static void registerRoot(CommandDispatcher<class_2168> dispatcher, String name) {
        dispatcher.register(class_2170.method_9247(name)
                .executes(ctx -> forwardCmd(ctx, ""))
                .then(class_2170.method_9247("reload").executes(QuickWorldShellMod::reloadHotCommand))
                .then(class_2170.method_9244("args", StringArgumentType.greedyString())
                        .executes(ctx -> {
                            String raw = StringArgumentType.getString(ctx, "args");
                            if ("reload".equalsIgnoreCase(raw.trim())) {
                                return reloadHotCommand(ctx);
                            }
                            return forwardCmd(ctx, raw);
                        })));
    }

    private static int forwardCmd(CommandContext<class_2168> ctx, String raw) {
        try {
            class_3222 sp = ctx.getSource().method_44023();
            MinecraftServer server = ctx.getSource().method_9211();
            if (!QuickWorldBridge.isServerPhysicalHost(server, sp)) {
                ctx.getSource().method_9213(class_2561.method_43470("§c[秒开新世界] 仅限物理房主本人可用（OP 亦无权使用）！"));
                return 0;
            }
        } catch (Throwable ignored) {
            return 0;
        }
        QuickWorldHotEngine e = QuickWorldBridge.getEngine();
        if (e == null) {
            ctx.getSource().method_9213(class_2561.method_43470("§c[QuickWorld] Hot engine not loaded!"));
            return 0;
        }
        return e.onCommand(ctx, raw);
    }

    private static void checkAutoHotReload(MinecraftServer server) {
        if (++autoWatchTicks % 20 != 0) return;
        File devHot = new File("E:\\cursorProject\\mc-quick-world\\build\\libs\\mc-quick-world-hot.jar");
        if (!devHot.isFile()) return;
        long mtime = devHot.lastModified();
        if (lastKnownHotMtime == 0L) {
            lastKnownHotMtime = mtime;
            return;
        }
        if (mtime > lastKnownHotMtime + 500L) {
            lastKnownHotMtime = mtime;
            if (QuickWorldBridge.loadHotJar(devHot.getAbsolutePath(), "auto-watch") && server != null && server.method_3760() != null) {
                for (class_3222 p : server.method_3760().method_14571()) {
                    if (QuickWorldBridge.isServerPhysicalHost(server, p)) {
                        QuickWorldBridge.sendReloadSignal(p);
                        QuickWorldHotEngine e = QuickWorldBridge.getEngine();
                        if (e != null) e.onPlayerJoin(p);
                    }
                }
            }
        }
    }

    private static int reloadHotCommand(CommandContext<class_2168> ctx) {
        class_3222 sp = ctx.getSource().method_44023();
        MinecraftServer server = ctx.getSource().method_9211();
        if (sp != null && !QuickWorldBridge.isServerPhysicalHost(server, sp)) {
            ctx.getSource().method_9213(class_2561.method_43470("§c[秒开新世界] 仅限物理房主本人可执行（OP 无权）！"));
            return 0;
        }
        String path = resolveHotJarPath();
        if (path == null) {
            ctx.getSource().method_9213(class_2561.method_43470("§c[秒开新世界] 找不到热加载 JAR"));
            return 0;
        }
        if (QuickWorldBridge.loadHotJar(path, "command:/qw reload")) {
            for (class_3222 p : server.method_3760().method_14571()) {
                if (QuickWorldBridge.isServerPhysicalHost(server, p)) {
                    QuickWorldBridge.sendReloadSignal(p);
                    QuickWorldHotEngine e = QuickWorldBridge.getEngine();
                    if (e != null) e.onPlayerJoin(p);
                }
            }
            ctx.getSource().method_9226(() -> class_2561.method_43470("§a[秒开新世界] 热加载成功！(无需重启游戏)"), false);
            return 1;
        }
        return 0;
    }

    private static synchronized void ensureHotEngineLoaded(String reason) {
        if (QuickWorldBridge.getEngine() != null) return;
        String path = resolveHotJarPath();
        if (path != null) QuickWorldBridge.loadHotJar(path, reason);
    }

    private static String resolveHotJarPath() {
        String existing = QuickWorldBridge.getLastHotJarPath();
        if (existing != null && new File(existing).isFile()) return existing;
        String devPath = "E:\\cursorProject\\mc-quick-world\\build\\libs\\mc-quick-world-hot.jar";
        if (new File(devPath).isFile()) return devPath;
        Path cfgJar = FabricLoader.getInstance().getConfigDir().resolve("mc-quick-world").resolve("hot.jar");
        try {
            if (!Files.isRegularFile(cfgJar)) {
                try (InputStream in = QuickWorldShellMod.class.getResourceAsStream("/hot-bundle/mc-quick-world-hot.jar")) {
                    if (in != null) {
                        Files.createDirectories(cfgJar.getParent());
                        Files.copy(in, cfgJar, StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
            if (Files.isRegularFile(cfgJar)) return cfgJar.toAbsolutePath().toString();
        } catch (Throwable ignored) {}
        return null;
    }
}
