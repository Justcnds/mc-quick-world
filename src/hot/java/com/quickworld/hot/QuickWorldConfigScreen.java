package com.quickworld.hot;

import com.quickworld.shell.QuickWorldHubCompat;
import com.quickworld.shell.QuickWorldBridge;
import net.minecraft.class_2561;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_342;
import net.minecraft.class_437;

/**
 * Primary configuration screen for QuickWorld ("秒开新世界 · 备用世界池").
 * Clean layered layout: Master switch (F9 synced), World Name, Mode, Difficulty,
 * 3 dedicated sub-screens, and immediate action triggers.
 */
public class QuickWorldConfigScreen extends class_437 {
    private final class_437 parent;
    private long openedAtMs = System.currentTimeMillis();
    private class_342 prefixBox;

    public QuickWorldConfigScreen(class_437 parent) {
        super(class_2561.method_43470("秒开新世界 · 创世配置台"));
        this.parent = parent;
    }

    private void syncAndSave() {
        QuickWorldConfig cfg = QuickWorldConfig.get();
        cfg.save();
        StandbyPoolManager.get().invalidateStaleStandbys();
    }

    private void rebuild() {
        if (this.field_22787 != null) {
            QuickWorldConfigScreen next = new QuickWorldConfigScreen(this.parent);
            next.openedAtMs = this.openedAtMs;
            this.field_22787.method_1507(next);
        }
    }

    @Override
    protected void method_25426() {
        super.method_25426();
        QuickWorldConfig cfg = QuickWorldConfig.get();

        int panelW = Math.min(410, this.field_22789 - 16);
        int panelH = Math.min(260, this.field_22790 - 16);
        int left = (this.field_22789 - panelW) / 2;
        int top = (this.field_22790 - panelH) / 2;

        // Unified Master Switch (strictly 2-way synced with F9 CnHubApi)
        boolean masterOn = QuickWorldHubCompat.isEnabled(QuickWorldBridge.MOD_ID);
        if (masterOn != cfg.enabled) {
            cfg.enabled = masterOn;
            cfg.save();
        }
        this.method_37063(new PixelButton(
                left + panelW - 128, top + 13, 114, 20,
                masterOn ? "总开关(F9联动): 开" : "总开关(F9联动): 关",
                masterOn ? PixelButton.THEME_EMERALD : PixelButton.THEME_CRIMSON,
                masterOn ? PixelUiHelper.ICON_CHECK : PixelUiHelper.ICON_CROSS,
                masterOn,
                () -> {
                    boolean next = !masterOn;
                    cfg.enabled = next;
                    cfg.save();
                    QuickWorldBridge.sendToServer("master_enable", next ? "1" : "0");
                    class_310 mc = class_310.method_1551();
                    if (mc != null) {
                        QuickWorldHubCompat.setEnabled(QuickWorldBridge.MOD_ID, next, mc.method_1576(), true);
                    }
                    rebuild();
                }
        ));

        int colW = (panelW - 34) / 2;
        int col2X = left + 20 + colW;

        // World Name Prefix TextField
        prefixBox = new class_342(this.field_22793, left + 14, top + 58, colW, 19, class_2561.method_43470("世界名称前缀"));
        prefixBox.method_1880(32);
        prefixBox.method_1852(cfg.worldPrefix);
        prefixBox.method_47404(class_2561.method_43470("世界名称前缀 (如 QuickWorld)"));
        prefixBox.method_1863(txt -> {
            cfg.worldPrefix = txt;
            cfg.save();
        });
        this.method_37063(prefixBox);

        // Quick GameMode Cycle
        this.method_37063(new PixelButton(
                col2X, top + 58, colW, 19,
                "游戏模式: " + formatGameMode(cfg.gameMode),
                "hardcore".equals(cfg.gameMode) ? PixelButton.THEME_CRIMSON
                        : ("creative".equals(cfg.gameMode) ? PixelButton.THEME_GOLD : PixelButton.THEME_EMERALD),
                PixelUiHelper.ICON_GLOBE, false,
                () -> {
                    cfg.gameMode = switch (cfg.gameMode) {
                        case "survival" -> "hardcore";
                        case "hardcore" -> "creative";
                        case "creative" -> "spectator";
                        default -> "survival";
                    };
                    syncAndSave();
                    rebuild();
                }
        ));

        // Difficulty & Allow Cheats
        this.method_37063(new PixelButton(
                left + 14, top + 82, colW, 19,
                "游戏难度: " + formatDifficulty(cfg.difficulty),
                "peaceful".equals(cfg.difficulty) ? PixelButton.THEME_EMERALD
                        : ("hard".equals(cfg.difficulty) ? PixelButton.THEME_CRIMSON : PixelButton.THEME_GOLD),
                -1, false,
                () -> {
                    cfg.difficulty = switch (cfg.difficulty) {
                        case "peaceful" -> "easy";
                        case "easy" -> "normal";
                        case "normal" -> "hard";
                        default -> "peaceful";
                    };
                    syncAndSave();
                    rebuild();
                }
        ));
        this.method_37063(new PixelCheckbox(
                col2X, top + 82, colW, 19,
                "锁定难度 (不可更改)", 0xF59E0B,
                () -> QuickWorldConfig.get().difficultyLocked,
                () -> { cfg.difficultyLocked = !cfg.difficultyLocked; syncAndSave(); }
        ));

        // Allow Commands & Popup Confirm & Toast
        int r3Y = top + 106;
        int w3 = (panelW - 36) / 3;
        this.method_37063(new PixelCheckbox(
                left + 14, r3Y, w3, 19,
                "允许作弊指令", 0x10B981,
                () -> QuickWorldConfig.get().allowCommands,
                () -> { cfg.allowCommands = !cfg.allowCommands; syncAndSave(); }
        ));
        this.method_37063(new PixelCheckbox(
                left + 18 + w3, r3Y, w3, 19,
                "切档前确认", 0x38BDF8,
                () -> QuickWorldConfig.get().confirmPopupBeforeSwitch,
                () -> { cfg.confirmPopupBeforeSwitch = !cfg.confirmPopupBeforeSwitch; cfg.save(); }
        ));
        this.method_37063(new PixelCheckbox(
                left + 22 + w3 * 2, r3Y, w3, 19,
                "切档轻提示", 0xA855F7,
                () -> QuickWorldConfig.get().showSwitchToast,
                () -> { cfg.showSwitchToast = !cfg.showSwitchToast; cfg.save(); }
        ));

        // 3 Secondary Sub-Menu Entry Buttons
        int subY1 = top + 140;
        int subY2 = top + 165;
        this.method_37063(new PixelButton(
                left + 14, subY1, colW, 21,
                "世界类型、种子与结构设置... >",
                PixelButton.THEME_AMETHYST, PixelUiHelper.ICON_GLOBE, false,
                () -> { if (this.field_22787 != null) this.field_22787.method_1507(new QuickWorldGenScreen(this)); }
        ));
        this.method_37063(new PixelButton(
                col2X, subY1, colW, 21,
                "游戏规则 (GameRules) 与特性... >",
                PixelButton.THEME_SLATE, PixelUiHelper.ICON_GEAR, false,
                () -> { if (this.field_22787 != null) this.field_22787.method_1507(new QuickWorldRulesScreen(this)); }
        ));

        int readyCnt = StandbyPoolManager.get().countReadyStandbys();
        this.method_37063(new PixelButton(
                left + 14, subY2, panelW - 28, 21,
                "备用世界池、防卡顿优化与近 " + cfg.keepLastN + " 局回溯 (就绪 " + readyCnt + "/" + cfg.standbyPoolSize + ")... >",
                PixelButton.THEME_GOLD, PixelUiHelper.ICON_POOL, false,
                () -> { if (this.field_22787 != null) this.field_22787.method_1507(new QuickWorldPoolScreen(this)); }
        ));

        // Bottom Main Actions
        int footY = top + panelH - 36;
        int fw = (panelW - 36) / 3;
        this.method_37063(new PixelButton(
                left + 14, footY, fw + 10, 22,
                "立即生成新世界 [" + QuickWorldBridge.getQuickNewKeyLabel() + "]",
                PixelButton.THEME_GOLD, PixelUiHelper.ICON_BOLT, true,
                () -> {
                    this.method_25419();
                    WorldSwitchExecutor.triggerQuickNewWorld();
                }
        ));
        this.method_37063(new PixelButton(
                left + 28 + fw, footY, fw - 2, 22,
                "回溯上局 [" + QuickWorldBridge.getRollbackKeyLabel() + "]",
                PixelButton.THEME_AMETHYST, PixelUiHelper.ICON_ROLLBACK, false,
                () -> {
                    this.method_25419();
                    WorldSwitchExecutor.triggerRollbackToLatest();
                }
        ));
        this.method_37063(new PixelButton(
                left + 30 + fw * 2, footY, fw - 6, 22,
                "完成关闭",
                PixelButton.THEME_EMERALD, -1, false,
                this::method_25419
        ));
    }

    private static String formatGameMode(String gm) {
        return switch (gm) {
            case "hardcore" -> "§c极限模式";
            case "creative" -> "§e创造模式";
            case "spectator" -> "§7旁观模式";
            default -> "§a生存模式";
        };
    }

    private static String formatDifficulty(String d) {
        return switch (d) {
            case "peaceful" -> "§a和平";
            case "easy" -> "§b简单";
            case "hard" -> "§c困难";
            default -> "§e普通";
        };
    }

    @Override
    public void method_25419() {
        if (this.field_22787 != null && this.parent != null) {
            this.field_22787.method_1507(this.parent);
        } else {
            super.method_25419();
        }
    }

    @Override
    public void method_25394(class_332 ctx, int mouseX, int mouseY, float delta) {
        this.method_25420(ctx, mouseX, mouseY, delta);
        PixelUiHelper.pushOpenTransform(ctx, openedAtMs, this.field_22789, this.field_22790);

        QuickWorldConfig cfg = QuickWorldConfig.get();
        int panelW = Math.min(410, this.field_22789 - 16);
        int panelH = Math.min(260, this.field_22790 - 16);
        int left = (this.field_22789 - panelW) / 2;
        int top = (this.field_22790 - panelH) / 2;

        boolean masterOn = QuickWorldHubCompat.isEnabled(QuickWorldBridge.MOD_ID);
        PixelUiHelper.drawPanel(ctx, masterOn ? PixelUiHelper.PANEL_GOLD : PixelUiHelper.PANEL_SLATE,
                left, top, panelW, panelH);

        PixelUiHelper.drawIcon(ctx, PixelUiHelper.ICON_GLOBE, left + 14, top + 13, 16);
        ctx.method_25303(this.field_22793, "§6§l秒开新世界 §7- 物理房主独占创世台", left + 35, top + 13, 0xFFFFFF);
        ctx.method_25303(this.field_22793,
                "§7设置: §e[" + QuickWorldBridge.getConfigKeyLabel() + "] §8| §7新世界: §b[" + QuickWorldBridge.getQuickNewKeyLabel() + "] §8| §7回溯: §d[" + QuickWorldBridge.getRollbackKeyLabel() + "]",
                left + 35, top + 26, 0xCBD5E1);

        ctx.method_25303(this.field_22793,
                "§b基础世界设置 §7(下一世界: §f" + cfg.worldPrefix + "_" + String.format("%03d", cfg.nextWorldSeq) + "§7)",
                left + 14, top + 44, 0xFFFFFF);
        ctx.method_25303(this.field_22793,
                "§d分类详细配置与备用世界池 §8(" + StandbyPoolManager.get().getStatusText() + ")",
                left + 14, top + 129, 0xCBD5E1);

        super.method_25394(ctx, mouseX, mouseY, delta);
        PixelUiHelper.popTransform(ctx);
    }

    @Override
    public boolean method_25421() {
        return false;
    }
}
