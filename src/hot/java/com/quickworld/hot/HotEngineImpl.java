package com.quickworld.hot;

import com.quickworld.shell.QuickWorldHubCompat;
import com.mojang.brigadier.context.CommandContext;
import com.quickworld.shell.QuickWorldBridge;
import com.quickworld.shell.QuickWorldHotEngine;
import net.minecraft.class_1132;
import net.minecraft.class_2168;
import net.minecraft.class_2338;
import net.minecraft.class_238;
import net.minecraft.class_2561;
import net.minecraft.class_2902;
import net.minecraft.class_310;
import net.minecraft.class_3218;
import net.minecraft.class_3222;
import net.minecraft.class_332;
import net.minecraft.class_437;
import net.minecraft.server.MinecraftServer;

import java.util.Collections;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

public class HotEngineImpl implements QuickWorldHotEngine {
    private static long switchToastUntilMs = 0L;
    private static String switchToastText = "";
    private static volatile int postJoinAntiStuckTicks = 0;

    @Override
    public void onInit() {
        QuickWorldConfig.get();
        PixelUiHelper.reloadTexturesFromDisk();
        StandbyPoolManager.get().startIfHost();
    }

    @Override
    public void shutdown() {
        StandbyPoolManager.get().stopAndCleanupProcess();
    }

    private static boolean isPhysicalHost(MinecraftServer server, class_3222 sp) {
        return server != null && sp != null && !server.method_3816() && server.method_19466(sp.method_7334());
    }

    private static class_3222 findPhysicalHost(MinecraftServer server) {
        if (server == null || server.method_3816()) return null;
        for (class_3222 sp : server.method_3760().method_14571()) {
            if (isPhysicalHost(server, sp)) return sp;
        }
        return null;
    }

    @Override
    public void onServerTick(MinecraftServer server) {
        if (server == null || !QuickWorldHubCompat.isEnabled(QuickWorldBridge.MOD_ID)) return;
        QuickWorldConfig cfg = QuickWorldConfig.get();
        if (!cfg.enabled) {
            cfg.enabled = true;
            cfg.save();
        }
        if (server instanceof class_1132 isrv && !isrv.method_3860() && isrv.method_3806()) {
            class_3222 hostPlayer = findPhysicalHost(server);
            if (hostPlayer != null) {
                WorldSwitchExecutor.LanRestoreState lan = WorldSwitchExecutor.consumePendingLanRestore();
                if (lan != null) {
                    reopenLanWithRetry(isrv, hostPlayer, lan, 0);
                }
            }
        }
        if (postJoinAntiStuckTicks > 0) {
            postJoinAntiStuckTicks--;
            for (class_3222 sp : server.method_3760().method_14571()) {
                if (isPhysicalHost(server, sp) && !sp.method_7325()) {
                    class_3218 world = sp.method_37908() instanceof class_3218 sw ? sw : null;
                    if (world != null && (sp.method_5757()
                            || !world.method_8587(sp, sp.method_5829().method_1009(-0.02, -0.02, -0.02)))) {
                        ensureSafeSurfaceSpawn(sp, false);
                    }
                }
            }
        }
    }

    @Override
    public void onPlayerJoin(class_3222 player) {
        if (player == null) return;
        boolean newWorldJoin = WorldSwitchExecutor.consumePendingNewWorldSafeSpawn();
        MinecraftServer server = player.method_5682();
        if (isPhysicalHost(server, player)) {
            if (!player.method_7325()) {
                ensureSafeSurfaceSpawn(player, newWorldJoin);
                postJoinAntiStuckTicks = 60; // Guard for 3s against late client/chunk drop-ins
            }
            QuickWorldConfig cfg = QuickWorldConfig.get();
            if (cfg.showSwitchToast) {
                String cur = WorldSwitchExecutor.getActiveFolderName();
                if (cur != null && cur.startsWith(cfg.worldPrefix)) {
                    QuickWorldBridge.sendToClient(player, "toast",
                            "§a✔ 已切入新世界 §f" + cur + " §7(备用池: " + StandbyPoolManager.get().countReadyStandbys() + "/" + cfg.standbyPoolSize + ")");
                }
            }

            WorldSwitchExecutor.LanRestoreState lan = WorldSwitchExecutor.consumePendingLanRestore();
            if (lan != null && server instanceof class_1132 isrv && !isrv.method_3860()) {
                reopenLanWithRetry(isrv, player, lan, 0);
            }
        }
    }

    private static void reopenLanWithRetry(class_1132 isrv, class_3222 host, WorldSwitchExecutor.LanRestoreState lan, int attempt) {
        if (isrv == null || lan == null || isrv.method_3860() || !isrv.method_3806()) return;
        class_310 mc = class_310.method_1551();
        if (mc == null) return;
        mc.execute(() -> {
            if (isrv.method_3860() || !isrv.method_3806()) return;
            boolean ok = false;
            if (mc.method_1576() == isrv && mc.field_1724 != null) {
                try {
                    ok = isrv.method_3763(lan.gameMode(), lan.allowCommands(), lan.port());
                } catch (Throwable t) {
                    t.printStackTrace(System.err);
                }
            }
            if (ok) {
                isrv.execute(() -> {
                    class_3222 target = findPhysicalHost(isrv);
                    if (target == null) target = host;
                    if (target != null) {
                        target.method_7353(class_2561.method_43470(
                                "§a[秒开新世界] ✔ 已按原端口 §f" + lan.port() + " §a自动重开局域网联机，等待好友跟进！"), false);
                        QuickWorldBridge.sendToClient(target, "toast",
                                "§a✔ 已按原端口 §f" + lan.port() + " §a自动重开局域网，等待好友跟进！");
                    }
                });
                return;
            }
            if (attempt < 12) {
                CompletableFuture.runAsync(() -> reopenLanWithRetry(isrv, host, lan, attempt + 1),
                        CompletableFuture.delayedExecutor(400L, TimeUnit.MILLISECONDS));
            } else {
                isrv.execute(() -> {
                    class_3222 target = findPhysicalHost(isrv);
                    if (target == null) target = host;
                    if (target != null) {
                        target.method_7353(class_2561.method_43470(
                                "§e[秒开新世界] 原端口 " + lan.port() + " 重开失败，请按 ESC 手动开放局域网。"), false);
                    }
                });
            }
        });
    }

    private static void ensureSafeSurfaceSpawn(class_3222 player, boolean snapToSurface) {
        if (!(player.method_37908() instanceof class_3218 world)) return;
        int bx = (int) Math.floor(player.method_23317());
        int bz = (int) Math.floor(player.method_23321());
        world.method_8497(bx >> 4, bz >> 4); // Force-load spawn chunk synchronously

        int curY = (int) Math.floor(player.method_23318());
        if (!snapToSurface && !player.method_5757()
                && world.method_8587(player, player.method_5829().method_1009(-0.02, -0.02, -0.02))) {
            return;
        }

        int hm = Math.max(
                world.method_8624(class_2902.class_2903.field_13203, bx, bz),
                world.method_8624(class_2902.class_2903.field_13197, bx, bz)
        );
        int startY = snapToSurface ? Math.max(-62, hm) : Math.max(-62, curY);
        int endY = Math.min(318, Math.max(startY, hm) + 48);

        int safeY = Math.max(hm, startY);
        boolean found = false;
        for (int y = startY; y <= endY; y++) {
            class_2338 feet = new class_2338(bx, y, bz);
            class_2338 head = new class_2338(bx, y + 1, bz);
            if (!world.method_8320(feet).method_26220(world, feet).method_1110()) continue;
            if (!world.method_8320(head).method_26220(world, head).method_1110()) continue;
            class_238 box = new class_238(bx + 0.2, y + 0.02, bz + 0.2, bx + 0.8, y + 1.82, bz + 0.8);
            if (world.method_8587(player, box)) {
                safeY = y;
                found = true;
                break;
            }
        }
        if (!found) {
            safeY = Math.max(hm, startY) + 1;
        }

        double tx = bx + 0.5;
        double ty = safeY + 0.08;
        double tz = bz + 0.5;
        player.field_6017 = 0.0F;
        player.method_18800(0.0, 0.0, 0.0);
        player.method_5859(tx, ty, tz);
        if (player.field_13987 != null) {
            player.field_13987.method_14360(tx, ty, tz, player.method_36454(), player.method_36455(), Collections.emptySet());
        }
    }

    @Override
    public void onReceiveClientPacket(class_3222 player, String type, String payload) {
        if (!isPhysicalHost(player != null ? player.method_5682() : null, player)) {
            return;
        }
        if ("master_enable".equals(type)) {
            boolean want = "1".equals(payload);
            QuickWorldConfig cfg = QuickWorldConfig.get();
            cfg.enabled = want;
            cfg.save();
            QuickWorldHubCompat.setEnabled(QuickWorldBridge.MOD_ID, want, player.method_5682(), true);
        }
    }

    @Override
    public int onCommand(CommandContext<class_2168> ctx, String rawArgs) {
        if (ctx == null) return 0;
        class_3222 sp = ctx.getSource().method_44023();
        MinecraftServer server = ctx.getSource().method_9211();
        if (!isPhysicalHost(server, sp)) {
            ctx.getSource().method_9213(class_2561.method_43470("§c[秒开新世界] 仅限物理房主本人可用（OP 无权使用）！"));
            return 0;
        }

        String[] parts = rawArgs == null ? new String[0] : rawArgs.trim().split("\\s+");
        String sub = parts.length > 0 ? parts[0].toLowerCase(Locale.ROOT) : "";
        QuickWorldConfig cfg = QuickWorldConfig.get();

        switch (sub) {
            case "", "help" -> ctx.getSource().method_9226(() -> class_2561.method_43470(
                    "§6[秒开新世界] §f指令 (仅房主): §e/qw new §7| §e/qw back §7| §e/qw status §7| §e/qw reload\n" +
                            "§7快捷按键: 生成 §b[" + QuickWorldBridge.getQuickNewKeyLabel() + "] §8| §7回溯 §d[" + QuickWorldBridge.getRollbackKeyLabel() + "] §8| §7设置 §e[" + QuickWorldBridge.getConfigKeyLabel() + "]"
            ), false);
            case "new" -> WorldSwitchExecutor.triggerQuickNewWorld();
            case "back", "rollback" -> WorldSwitchExecutor.triggerRollbackToLatest();
            case "status" -> {
                int ready = StandbyPoolManager.get().countReadyStandbys();
                ctx.getSource().method_9226(() -> class_2561.method_43470(
                        "§6[秒开新世界] §f备用池: §b" + ready + "/" + cfg.standbyPoolSize
                                + " §7(" + StandbyPoolManager.get().getStatusText() + ") | 保留策略: §e" + cfg.retentionMode + " (" + cfg.keepLastN + " 局)"
                ), false);
            }
            default -> ctx.getSource().method_9213(class_2561.method_43470("§c未知子命令: " + sub));
        }
        return 1;
    }

    @Override
    public void onClientTick() {
        class_310 mc = class_310.method_1551();
        if (mc == null) return;

        GuestAutoFollower.tick(mc);

        boolean host = QuickWorldBridge.isClientPhysicalHost();
        if (host && QuickWorldHubCompat.isEnabled(QuickWorldBridge.MOD_ID) && !GuestAutoFollower.isActive()) {
            StandbyPoolManager.get().startIfHost();
        } else {
            StandbyPoolManager.get().stopAndCleanupProcess();
        }

        while (QuickWorldBridge.KEY_CONFIG != null && QuickWorldBridge.KEY_CONFIG.method_1436()) {
            if (!host) {
                denyGuest(mc);
                continue;
            }
            if (mc.field_1755 == null) {
                mc.method_1507(new QuickWorldConfigScreen(null));
            }
        }

        if (!QuickWorldHubCompat.isEnabled(QuickWorldBridge.MOD_ID)) return;

        while (QuickWorldBridge.KEY_QUICK_NEW != null && QuickWorldBridge.KEY_QUICK_NEW.method_1436()) {
            if (!host) {
                denyGuest(mc);
                continue;
            }
            if (mc.field_1755 == null) {
                if (QuickWorldConfig.get().confirmPopupBeforeSwitch) {
                    mc.method_1507(new QuickWorldConfirmScreen());
                } else {
                    WorldSwitchExecutor.triggerQuickNewWorld();
                }
            }
        }

        while (QuickWorldBridge.KEY_ROLLBACK != null && QuickWorldBridge.KEY_ROLLBACK.method_1436()) {
            if (!host) {
                denyGuest(mc);
                continue;
            }
            if (mc.field_1755 == null) {
                WorldSwitchExecutor.triggerRollbackToLatest();
            }
        }
    }

    private static void denyGuest(class_310 mc) {
        if (mc.field_1724 != null) {
            mc.field_1724.method_7353(class_2561.method_43470("§c[秒开新世界] 仅限物理房主本人可用，客机（含 OP）无权操作！"), false);
        }
    }

    @Override
    public void onHudRender(class_332 ctx, float tickDelta) {
        if (ctx == null || switchToastUntilMs == 0L) return;
        long rem = switchToastUntilMs - System.currentTimeMillis();
        if (rem <= 0L) {
            switchToastUntilMs = 0L;
            return;
        }
        if (!QuickWorldConfig.get().showSwitchToast) return;
        class_310 mc = class_310.method_1551();
        if (mc == null || mc.field_1772 == null) return;
        int w = ctx.method_51421();
        int tw = mc.field_1772.method_1727(switchToastText);
        int bx = (w - tw - 16) / 2;
        int by = 12;
        ctx.method_25294(bx, by, bx + tw + 16, by + 16, 0xCC0D1420);
        ctx.method_49601(bx, by, tw + 16, 16, 0xFF38BDF8);
        ctx.method_25303(mc.field_1772, switchToastText, bx + 8, by + 4, 0xFFFFFF);
    }

    public static void showLocalToast(String msg) {
        if (msg == null || msg.isBlank()) return;
        switchToastText = msg;
        switchToastUntilMs = System.currentTimeMillis() + 3000L;
    }

    @Override
    public void onClientReceivePacket(String type, String payload) {
        if ("toast".equals(type) && payload != null && !payload.isBlank()) {
            showLocalToast(payload);
        } else if ("lan_follow".equals(type)) {
            GuestAutoFollower.onFollowNotice(payload);
        }
    }

    @Override
    public void onClientReload() {
        PixelUiHelper.reloadTexturesFromDisk();
        class_310 mc = class_310.method_1551();
        if (mc == null) return;
        if (mc.field_1755 instanceof QuickWorldConfigScreen) mc.method_1507(new QuickWorldConfigScreen(null));
        else if (mc.field_1755 instanceof QuickWorldGenScreen) mc.method_1507(new QuickWorldGenScreen(new QuickWorldConfigScreen(null)));
        else if (mc.field_1755 instanceof QuickWorldRulesScreen) mc.method_1507(new QuickWorldRulesScreen(new QuickWorldConfigScreen(null)));
        else if (mc.field_1755 instanceof QuickWorldPoolScreen) mc.method_1507(new QuickWorldPoolScreen(new QuickWorldConfigScreen(null)));
    }

    @Override
    public class_437 createConfigScreen(class_437 parent) {
        return new QuickWorldConfigScreen(parent);
    }

    @Override
    public void forceCleanupOnDisable(MinecraftServer server) {
        // Ignore routine SERVER_STOPPING during world switch if mod is still enabled in F9 hub
        if (QuickWorldHubCompat.isEnabled(QuickWorldBridge.MOD_ID)) {
            return;
        }
        StandbyPoolManager.get().stopAndCleanupProcess();
        QuickWorldConfig cfg = QuickWorldConfig.get();
        if (cfg.enabled) {
            cfg.enabled = false;
            cfg.save();
        }
    }

    @Override
    public int getFastSpawnRadius(MinecraftServer server) {
        QuickWorldConfig cfg = QuickWorldConfig.get();
        if (!cfg.enabled || !cfg.fastSpawnLoad) return -1;
        return cfg.fastSpawnWaitRadius;
    }
}
