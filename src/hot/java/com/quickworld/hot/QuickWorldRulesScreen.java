package com.quickworld.hot;

import net.minecraft.class_2561;
import net.minecraft.class_332;
import net.minecraft.class_339;
import net.minecraft.class_437;

import java.util.ArrayList;
import java.util.List;

/**
 * Sub-screen B: Complete GameRules + Experimental FeatureFlags,
 * organized inside a browser-style vertically scrollable viewport with a draggable right-hand scrollbar!
 */
public class QuickWorldRulesScreen extends class_437 {
    private static final int ROW_H = 22;
    private static final int ROW_STEP = 25;
    private static final int SCROLLBAR_W = 8;

    private static final class ScrollItem {
        final class_339 widget;
        final int relY;
        ScrollItem(class_339 w, int relY) { this.widget = w; this.relY = relY; }
    }

    private final class_437 parent;
    private long openedAtMs = System.currentTimeMillis();
    private final List<ScrollItem> scrollItems = new ArrayList<>();

    private double targetScrollY = 0.0;
    private double visualScrollY = 0.0;
    private long lastFrameMs = System.currentTimeMillis();
    private boolean draggingScrollbar = false;
    private double dragThumbOffsetY = 0.0;

    private int left, top, panelW, panelH;
    private int vpLeft, vpW, vpTop, vpBottom, totalContentH, maxScrollY;

    public QuickWorldRulesScreen(class_437 parent) {
        super(class_2561.method_43470("秒开新世界 · 游戏规则与特性设置"));
        this.parent = parent;
    }

    private void syncAndSave() {
        QuickWorldConfig.get().save();
        StandbyPoolManager.get().invalidateStaleStandbys();
    }

    private void addBoolRow(int relY, int x, int w, String label, int col, java.util.function.BooleanSupplier sup, Runnable toggle) {
        scrollItems.add(new ScrollItem(new PixelCheckbox(x, 0, w, ROW_H, label, col, sup, () -> { toggle.run(); syncAndSave(); }), relY));
    }

    private void addSliderRow(int relY, int x, int w, PixelSlider slider) {
        int bw = 18;
        scrollItems.add(new ScrollItem(new PixelButton(x, 0, bw, ROW_H, "-", PixelButton.THEME_SLATE, -1, false,
                () -> slider.nudgeSteps(-1, true)), relY));
        scrollItems.add(new ScrollItem(slider, relY));
        scrollItems.add(new ScrollItem(new PixelButton(x + w - bw, 0, bw, ROW_H, "+", PixelButton.THEME_SLATE, -1, false,
                () -> slider.nudgeSteps(1, true)), relY));
    }

    @Override
    protected void method_25426() {
        super.method_25426();
        QuickWorldConfig cfg = QuickWorldConfig.get();

        panelW = Math.min(410, this.field_22789 - 16);
        panelH = Math.min(266, this.field_22790 - 16);
        left = (this.field_22789 - panelW) / 2;
        top = (this.field_22790 - panelH) / 2;

        vpLeft = left + 14;
        vpTop = top + 46;
        vpBottom = top + panelH - 40;
        vpW = panelW - 28 - SCROLLBAR_W - 4;

        scrollItems.clear();
        int colW = (vpW - 8) / 2;
        int col2X = vpLeft + colW + 8;
        int relY = 0;

        // 10 Independent GameRule Checkboxes (5 rows x 2 columns)
        addBoolRow(relY, vpLeft, colW, "死亡不掉落 (keepInventory)", 0x10B981,
                () -> QuickWorldConfig.get().ruleKeepInventory, () -> cfg.ruleKeepInventory = !cfg.ruleKeepInventory);
        addBoolRow(relY, col2X, colW, "昼夜更替 (doDaylightCycle)", 0xF59E0B,
                () -> QuickWorldConfig.get().ruleDoDaylightCycle, () -> cfg.ruleDoDaylightCycle = !cfg.ruleDoDaylightCycle);
        relY += ROW_STEP;

        addBoolRow(relY, vpLeft, colW, "天气变化 (doWeatherCycle)", 0x38BDF8,
                () -> QuickWorldConfig.get().ruleDoWeatherCycle, () -> cfg.ruleDoWeatherCycle = !cfg.ruleDoWeatherCycle);
        addBoolRow(relY, col2X, colW, "生物自然生成 (doMobSpawning)", 0x10B981,
                () -> QuickWorldConfig.get().ruleDoMobSpawning, () -> cfg.ruleDoMobSpawning = !cfg.ruleDoMobSpawning);
        relY += ROW_STEP;

        addBoolRow(relY, vpLeft, colW, "生物破坏地形 (mobGriefing)", 0xEF4444,
                () -> QuickWorldConfig.get().ruleMobGriefing, () -> cfg.ruleMobGriefing = !cfg.ruleMobGriefing);
        addBoolRow(relY, col2X, colW, "火焰蔓延 (doFireTick)", 0xEF4444,
                () -> QuickWorldConfig.get().ruleDoFireTick, () -> cfg.ruleDoFireTick = !cfg.ruleDoFireTick);
        relY += ROW_STEP;

        addBoolRow(relY, vpLeft, colW, "自然回血 (naturalRegeneration)", 0x10B981,
                () -> QuickWorldConfig.get().ruleNaturalRegeneration, () -> cfg.ruleNaturalRegeneration = !cfg.ruleNaturalRegeneration);
        addBoolRow(relY, col2X, colW, "允许玩家 PVP (pvp)", 0xEF4444,
                () -> QuickWorldConfig.get().rulePvp, () -> cfg.rulePvp = !cfg.rulePvp);
        relY += ROW_STEP;

        addBoolRow(relY, vpLeft, colW, "死亡后立即重生 (ImmediateRespawn)", 0xA855F7,
                () -> QuickWorldConfig.get().ruleDoImmediateRespawn, () -> cfg.ruleDoImmediateRespawn = !cfg.ruleDoImmediateRespawn);
        addBoolRow(relY, col2X, colW, "简化调试 F3 信息 (reducedDebugInfo)", 0x64748B,
                () -> QuickWorldConfig.get().ruleReducedDebugInfo, () -> cfg.ruleReducedDebugInfo = !cfg.ruleReducedDebugInfo);
        relY += ROW_STEP + 4;

        // 3 Numeric GameRule Sliders (0..100, 0..100, 0..32)
        int innerX = vpLeft + 21;
        int innerW = vpW - 42;
        addSliderRow(relY, vpLeft, vpW, new PixelSlider(
                innerX, 0, innerW, ROW_H,
                "随机刻速度 (randomTickSpeed)", 0.0, 100.0, 1.0, cfg.ruleRandomTickSpeed,
                PixelButton.THEME_AMETHYST, v -> String.format("%d (0~100)", Math.round(v)),
                v -> cfg.ruleRandomTickSpeed = (int) Math.round(v), this::syncAndSave
        ));
        relY += ROW_STEP;

        addSliderRow(relY, vpLeft, vpW, new PixelSlider(
                innerX, 0, innerW, ROW_H,
                "入睡跳过夜晚比例 (%)", 0.0, 100.0, 5.0, cfg.rulePlayersSleepingPct,
                PixelButton.THEME_GOLD, v -> String.format("%d%% (0~100%%)", Math.round(v)),
                v -> cfg.rulePlayersSleepingPct = (int) Math.round(v), this::syncAndSave
        ));
        relY += ROW_STEP;

        addSliderRow(relY, vpLeft, vpW, new PixelSlider(
                innerX, 0, innerW, ROW_H,
                "世界重生保护半径 (spawnRadius)", 0.0, 32.0, 1.0, cfg.ruleSpawnRadius,
                PixelButton.THEME_EMERALD, v -> String.format("%d 格 (0~32)", Math.round(v)),
                v -> cfg.ruleSpawnRadius = (int) Math.round(v), this::syncAndSave
        ));
        relY += ROW_STEP + 6;

        // 3 Experimental Built-in Datapacks (FeatureFlags)
        int w3 = (vpW - 12) / 3;
        addBoolRow(relY, vpLeft, w3, "实验: 1.21 更新内容", 0xA855F7,
                () -> QuickWorldConfig.get().featUpdate121, () -> cfg.featUpdate121 = !cfg.featUpdate121);
        addBoolRow(relY, vpLeft + w3 + 6, w3, "实验: 收纳袋 (Bundle)", 0xA855F7,
                () -> QuickWorldConfig.get().featBundle, () -> cfg.featBundle = !cfg.featBundle);
        addBoolRow(relY, vpLeft + (w3 + 6) * 2, w3, "实验: 村民交易平衡", 0xA855F7,
                () -> QuickWorldConfig.get().featTradeRebalance, () -> cfg.featTradeRebalance = !cfg.featTradeRebalance);
        relY += ROW_H;

        totalContentH = relY;
        int vpH = Math.max(40, vpBottom - vpTop);
        maxScrollY = Math.max(0, totalContentH - vpH);
        targetScrollY = Math.max(0.0, Math.min(maxScrollY, targetScrollY));
        visualScrollY = Math.max(0.0, Math.min(maxScrollY, visualScrollY));
        syncScrollItemY();

        // Fixed footer bar
        int footY = top + panelH - 32;
        int fw = (panelW - 34) / 2;
        this.method_37063(new PixelButton(left + 14, footY, fw, 20, "恢复默认规则与特性", PixelButton.THEME_CRIMSON, -1, false, () -> {
            cfg.resetDefaults();
            StandbyPoolManager.get().invalidateStaleStandbys();
            if (this.field_22787 != null) this.field_22787.method_1507(new QuickWorldRulesScreen(this.parent));
        }));
        this.method_37063(new PixelButton(left + 20 + fw, footY, fw, 20, "< 返回主配置台", PixelButton.THEME_EMERALD, -1, true, this::method_25419));
    }

    private void syncScrollItemY() {
        int sc = (int) Math.round(visualScrollY);
        for (ScrollItem item : scrollItems) {
            item.widget.method_46419(vpTop + item.relY - sc);
        }
    }

    private int sbX() { return vpLeft + vpW + 4; }
    private int thumbH() {
        int vpH = Math.max(1, vpBottom - vpTop);
        return totalContentH <= vpH ? vpH : Math.max(22, (int) Math.round(vpH * (double) vpH / totalContentH));
    }
    private int thumbY() {
        int vpH = Math.max(1, vpBottom - vpTop);
        int th = thumbH();
        int span = Math.max(1, vpH - th);
        double frac = maxScrollY > 0 ? visualScrollY / maxScrollY : 0.0;
        return vpTop + (int) Math.round(span * frac);
    }

    private void scrollFromBarMouseY(double my) {
        int vpH = Math.max(1, vpBottom - vpTop);
        int th = thumbH();
        int span = Math.max(1, vpH - th);
        double frac = Math.max(0.0, Math.min(1.0, (my - dragThumbOffsetY - vpTop) / span));
        targetScrollY = frac * maxScrollY;
        visualScrollY = targetScrollY;
        syncScrollItemY();
    }

    @Override
    public boolean method_25401(double mx, double my, double h, double v) {
        if (mx >= vpLeft && mx <= vpLeft + vpW && my >= vpTop && my <= vpBottom) {
            for (ScrollItem si : scrollItems) {
                if (si.widget.method_25401(mx, my, h, v)) return true;
            }
        }
        if (maxScrollY > 0 && v != 0) {
            targetScrollY = Math.max(0.0, Math.min(maxScrollY, targetScrollY - v * 24.0));
            return true;
        }
        return super.method_25401(mx, my, h, v);
    }

    @Override
    public boolean method_25402(double mx, double my, int btn) {
        if (btn == 0 && maxScrollY > 0) {
            int sx = sbX();
            if (mx >= sx - 2 && mx <= sx + SCROLLBAR_W + 2 && my >= vpTop && my <= vpBottom) {
                int th = thumbH();
                int ty = thumbY();
                draggingScrollbar = true;
                if (my >= ty && my <= ty + th) dragThumbOffsetY = my - ty;
                else {
                    dragThumbOffsetY = th * 0.5;
                    scrollFromBarMouseY(my);
                }
                return true;
            }
        }
        if (mx >= vpLeft && mx <= vpLeft + vpW && my >= vpTop && my < vpBottom) {
            syncScrollItemY();
            for (ScrollItem si : scrollItems) {
                if (si.widget.method_25402(mx, my, btn)) return true;
            }
        }
        return super.method_25402(mx, my, btn);
    }

    @Override
    public boolean method_25403(double mx, double my, int btn, double dx, double dy) {
        if (draggingScrollbar && btn == 0 && maxScrollY > 0) {
            scrollFromBarMouseY(my);
            return true;
        }
        if (mx >= vpLeft && mx <= vpLeft + vpW && my >= vpTop && my < vpBottom) {
            for (ScrollItem si : scrollItems) {
                if (si.widget.method_25403(mx, my, btn, dx, dy)) return true;
            }
        }
        return super.method_25403(mx, my, btn, dx, dy);
    }

    @Override
    public boolean method_25406(double mx, double my, int btn) {
        if (btn == 0 && draggingScrollbar) {
            draggingScrollbar = false;
            return true;
        }
        for (ScrollItem si : scrollItems) {
            si.widget.method_25406(mx, my, btn);
        }
        return super.method_25406(mx, my, btn);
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
        long now = System.currentTimeMillis();
        float dt = Math.min(0.1f, Math.max(0.001f, (now - lastFrameMs) / 1000f));
        lastFrameMs = now;
        visualScrollY += (targetScrollY - visualScrollY) * Math.min(1.0, dt * 18.0);
        if (Math.abs(targetScrollY - visualScrollY) < 0.25) visualScrollY = targetScrollY;
        syncScrollItemY();

        this.method_25420(ctx, mouseX, mouseY, delta);
        PixelUiHelper.pushOpenTransform(ctx, openedAtMs, this.field_22789, this.field_22790);

        PixelUiHelper.drawPanel(ctx, PixelUiHelper.PANEL_SLATE, left, top, panelW, panelH);
        PixelUiHelper.drawIcon(ctx, PixelUiHelper.ICON_GEAR, left + 14, top + 13, 16);
        ctx.method_25303(this.field_22793, "§b§l游戏规则 (GameRules) 与实验性特性 §7(右侧滑块可滚轮浏览)", left + 35, top + 16, 0xFFFFFF);
        ctx.method_25303(this.field_22793, "§7所有规则将写入新建与后台预热世界中:", left + 14, top + 33, 0x94A3B8);

        boolean inVp = mouseX >= vpLeft && mouseX <= vpLeft + vpW && mouseY >= vpTop && mouseY < vpBottom;
        int emx = inVp ? mouseX : -9999;
        int emy = inVp ? mouseY : -9999;

        ctx.method_44379(vpLeft - 1, vpTop, vpLeft + vpW + 1, vpBottom);
        for (ScrollItem si : scrollItems) {
            int wy = si.widget.method_46427();
            if (wy + ROW_H < vpTop - 2 || wy > vpBottom + 2) continue;
            si.widget.method_25394(ctx, emx, emy, delta);
        }
        ctx.method_44380();

        if (maxScrollY > 0) {
            int sx = sbX();
            ctx.method_25294(sx, vpTop, sx + SCROLLBAR_W, vpBottom, 0xCC0A0F18);
            ctx.method_49601(sx, vpTop, SCROLLBAR_W, vpBottom - vpTop, 0x55475062);
            int ty = thumbY(), th = thumbH();
            boolean hov = draggingScrollbar || (mouseX >= sx - 2 && mouseX <= sx + SCROLLBAR_W + 2 && mouseY >= ty && mouseY <= ty + th);
            ctx.method_25294(sx + 1, ty, sx + SCROLLBAR_W - 1, ty + th, draggingScrollbar ? 0xFFFBBF24 : (hov ? 0xFFE2E8F0 : 0xFF94A3B8));
        }

        super.method_25394(ctx, mouseX, mouseY, delta);
        PixelUiHelper.popTransform(ctx);
    }

    @Override
    public boolean method_25421() {
        return false;
    }
}
