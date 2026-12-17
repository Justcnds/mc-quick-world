package com.quickworld.hot;

import com.quickworld.shell.QuickWorldBridge;
import net.minecraft.class_2561;
import net.minecraft.class_332;
import net.minecraft.class_437;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

/**
 * Sub-screen C: Zero-Lag Background Standby Pool Optimization + Rolling History Retention (default keep 3) + Host Rollback List.
 */
public class QuickWorldPoolScreen extends class_437 {
    private static final SimpleDateFormat TIME_FMT = new SimpleDateFormat("HH:mm:ss");

    private final class_437 parent;
    private long openedAtMs = System.currentTimeMillis();

    public QuickWorldPoolScreen(class_437 parent) {
        super(class_2561.method_43470("秒开新世界 · 备用池优化与历史回溯"));
        this.parent = parent;
    }

    private void syncAndSave() {
        QuickWorldConfig.get().save();
    }

    private void rebuild() {
        if (this.field_22787 != null) {
            QuickWorldPoolScreen next = new QuickWorldPoolScreen(this.parent);
            next.openedAtMs = this.openedAtMs;
            this.field_22787.method_1507(next);
        }
    }

    private void addSliderWithNudge(int x, int y, int w, int h, PixelSlider slider) {
        int bw = 18;
        this.method_37063(new PixelButton(x, y, bw, h, "-", PixelButton.THEME_SLATE, -1, false,
                () -> slider.nudgeSteps(-1, true)));
        this.method_37063(slider);
        this.method_37063(new PixelButton(x + w - bw, y, bw, h, "+", PixelButton.THEME_SLATE, -1, false,
                () -> slider.nudgeSteps(1, true)));
    }

    @Override
    protected void method_25426() {
        super.method_25426();
        QuickWorldConfig cfg = QuickWorldConfig.get();

        int panelW = Math.min(416, this.field_22789 - 16);
        int panelH = Math.min(268, this.field_22790 - 16);
        int left = (this.field_22789 - panelW) / 2;
        int top = (this.field_22790 - panelH) / 2;
        int colW = (panelW - 34) / 2;
        int col2X = left + 20 + colW;

        // Top toggles
        this.method_37063(new PixelCheckbox(
                left + 14, top + 40, colW, 19,
                "后台 IDLE 进程提前预热区块", 0x10B981,
                () -> QuickWorldConfig.get().enableBackgroundPreGen,
                () -> { cfg.enableBackgroundPreGen = !cfg.enableBackgroundPreGen; syncAndSave(); }
        ));
        this.method_37063(new PixelCheckbox(
                col2X, top + 40, colW, 19,
                "极速进图 (缩减441区块等待)", 0x38BDF8,
                () -> QuickWorldConfig.get().fastSpawnLoad,
                () -> { cfg.fastSpawnLoad = !cfg.fastSpawnLoad; syncAndSave(); }
        ));

        // 4 Sliders
        int slX = left + 14;
        int slW = panelW - 28;
        int innerX = slX + 21;
        int innerW = slW - 42;

        addSliderWithNudge(slX, top + 63, slW, 19, new PixelSlider(
                innerX, top + 63, innerW, 19,
                "备用世界池数量", 1.0, 5.0, 1.0, cfg.standbyPoolSize,
                PixelButton.THEME_GOLD, v -> String.format("%d 个 (1~5)", Math.round(v)),
                v -> cfg.standbyPoolSize = (int) Math.round(v), this::syncAndSave
        ));
        addSliderWithNudge(slX, top + 85, slW, 19, new PixelSlider(
                innerX, top + 85, innerW, 19,
                "后台预生成区块半径", 1.0, 10.0, 1.0, cfg.pregenSpawnRadius,
                PixelButton.THEME_EMERALD, v -> {
                    int r = (int) Math.round(v);
                    int s = 2 * r + 1;
                    return String.format("%d 格 (%dx%d=%d区块)", r, s, s, s * s);
                },
                v -> cfg.pregenSpawnRadius = (int) Math.round(v),
                () -> { syncAndSave(); StandbyPoolManager.get().invalidateStaleStandbys(); }
        ));
        addSliderWithNudge(slX, top + 107, slW, 19, new PixelSlider(
                innerX, top + 107, innerW, 19,
                "进图等待区块半径 (原版=10)", 0.0, 10.0, 1.0, cfg.fastSpawnWaitRadius,
                PixelButton.THEME_AMETHYST, v -> {
                    int r = (int) Math.round(v);
                    if (r <= 0) return "0 格 (极速仅等待1区块)";
                    int s = 2 * r + 1;
                    return String.format("%d 格 (%d区块)", r, s * s);
                },
                v -> cfg.fastSpawnWaitRadius = (int) Math.round(v), this::syncAndSave
        ));
        addSliderWithNudge(slX, top + 129, slW, 19, new PixelSlider(
                innerX, top + 129, innerW, 19,
                "旧世界最多保留最新局数", 1.0, 20.0, 1.0, cfg.keepLastN,
                PixelButton.THEME_CRIMSON, v -> String.format("保留最近 %d 局", Math.round(v)),
                v -> cfg.keepLastN = (int) Math.round(v), this::syncAndSave
        ));

        // Pacing mode & Retention policy
        this.method_37063(new PixelButton(
                left + 14, top + 153, colW, 19,
                "性能策略: " + pacingLabel(cfg.workerPacingMode),
                PixelButton.THEME_SLATE, -1, false,
                () -> {
                    cfg.workerPacingMode = (cfg.workerPacingMode + 1) % 3;
                    syncAndSave();
                    rebuild();
                }
        ));
        this.method_37063(new PixelButton(
                col2X, top + 153, colW, 19,
                "旧档清理: " + retentionLabel(cfg.retentionMode, cfg.keepLastN),
                PixelButton.THEME_SLATE, -1, false,
                () -> {
                    cfg.retentionMode = switch (cfg.retentionMode) {
                        case "keep_last_n" -> "keep_all";
                        case "keep_all" -> "keep_current_only";
                        default -> "keep_last_n";
                    };
                    syncAndSave();
                    rebuild();
                }
        ));

        // Recent Retained Saves (up to 3 quick buttons shown cleanly)
        List<WorldHistoryManager.HistoryEntry> hist = WorldHistoryManager.get().getRecentEntries(StandbyPoolManager.get().getSavesDir());
        String curActive = WorldSwitchExecutor.getActiveFolderName();
        int histY = top + 188;
        int w3 = (panelW - 36) / 3;
        int shown = 0;
        for (int i = 0; i < hist.size() && shown < 3; i++) {
            WorldHistoryManager.HistoryEntry he = hist.get(i);
            boolean isCur = curActive != null && curActive.equals(he.folderName);
            String tm = TIME_FMT.format(new Date(he.createdAtMs));
            String btnLbl = (isCur ? "§a[当前] " : "回 ") + trim(he.displayName, 9) + " " + tm.substring(0, 5);
            PixelButton hb = new PixelButton(
                    left + 14 + shown * (w3 + 4), histY, w3, 19,
                    btnLbl,
                    isCur ? PixelButton.THEME_EMERALD : PixelButton.THEME_AMETHYST,
                    isCur ? -1 : PixelUiHelper.ICON_ROLLBACK,
                    false,
                    () -> {
                        this.method_25419();
                        WorldSwitchExecutor.triggerSwitchToExistingSave(he.folderName, he.displayName);
                    }
            );
            hb.field_22763 = !isCur;
            this.method_37063(hb);
            shown++;
        }

        // Bottom Bar
        int footY = top + panelH - 31;
        this.method_37063(new PixelButton(
                left + 14, footY, colW, 20,
                "清空并重建备用世界池",
                PixelButton.THEME_CRIMSON, -1, false,
                () -> {
                    StandbyPoolManager.get().invalidateStaleStandbys();
                    rebuild();
                }
        ));
        this.method_37063(new PixelButton(
                col2X, footY, colW, 20,
                "< 返回主配置台",
                PixelButton.THEME_EMERALD, -1, true,
                this::method_25419
        ));
    }

    private static String pacingLabel(int m) {
        return switch (m) {
            case 1 -> "§b仅暂停/主界面生成";
            case 2 -> "§e快速预热";
            default -> "§a极低占用防卡顿";
        };
    }

    private static String retentionLabel(String mode, int n) {
        return switch (mode) {
            case "keep_all" -> "§a全部保留不删";
            case "keep_current_only" -> "§c只留当前局";
            default -> "§e自动保留近 " + n + " 局";
        };
    }

    private static String trim(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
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

        int panelW = Math.min(416, this.field_22789 - 16);
        int panelH = Math.min(268, this.field_22790 - 16);
        int left = (this.field_22789 - panelW) / 2;
        int top = (this.field_22790 - panelH) / 2;

        PixelUiHelper.drawPanel(ctx, PixelUiHelper.PANEL_SLATE, left, top, panelW, panelH);
        PixelUiHelper.drawIcon(ctx, PixelUiHelper.ICON_POOL, left + 14, top + 12, 16);
        ctx.method_25303(this.field_22793,
                "§6§l备用世界池与近局回溯 §8| §e" + StandbyPoolManager.get().getStatusText(),
                left + 35, top + 14, 0xFFFFFF);
        ctx.method_25303(this.field_22793,
                "§7独立 OS 空闲优先级子进程隔离，录屏零抢帧；滑块与加减自由微调:",
                left + 14, top + 28, 0x94A3B8);

        ctx.method_25303(this.field_22793,
                "§d最近保留的历史存档 (仅物理房主可切回 · 快捷键 [" + QuickWorldBridge.getRollbackKeyLabel() + "]):",
                left + 14, top + 176, 0xE2E8F0);

        super.method_25394(ctx, mouseX, mouseY, delta);
        PixelUiHelper.popTransform(ctx);
    }

    @Override
    public boolean method_25421() {
        return false;
    }
}
