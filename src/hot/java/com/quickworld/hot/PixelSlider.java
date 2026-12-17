package com.quickworld.hot;

import net.minecraft.class_2561;
import net.minecraft.class_310;
import net.minecraft.class_327;
import net.minecraft.class_332;
import net.minecraft.class_339;
import net.minecraft.class_6382;

import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;

public class PixelSlider extends class_339 {
    private final String title;
    private final double min;
    private final double max;
    private final double step;
    private final int theme;
    private final DoubleFunction<String> valueFormatter;
    private final DoubleConsumer onChange;
    private final Runnable onCommit;

    private double value;
    private boolean dragging = false;
    private float hoverAnim = 0f;
    private long lastMs = System.currentTimeMillis();

    public PixelSlider(
            int x, int y, int w, int h,
            String title, double min, double max, double step, double initial,
            int theme, DoubleFunction<String> valueFormatter,
            DoubleConsumer onChange, Runnable onCommit
    ) {
        super(x, y, w, h, class_2561.method_43470(title));
        this.title = title;
        this.min = min;
        this.max = Math.max(min + 0.0001, max);
        this.step = Math.max(0.0001, step);
        this.theme = theme;
        this.valueFormatter = valueFormatter;
        this.onChange = onChange;
        this.onCommit = onCommit;
        this.value = clampSnap(initial);
    }

    public void nudgeSteps(int deltaSteps, boolean commit) {
        setValue(value + deltaSteps * step, commit);
    }

    public void setValue(double raw, boolean commit) {
        double next = clampSnap(raw);
        if (Math.abs(next - this.value) > 1e-6) {
            this.value = next;
            if (onChange != null) onChange.accept(this.value);
        }
        if (commit && onCommit != null) onCommit.run();
    }

    private double clampSnap(double raw) {
        double c = Math.max(min, Math.min(max, raw));
        double snapped = min + Math.round((c - min) / step) * step;
        return Math.max(min, Math.min(max, snapped));
    }

    private void updateFromMouseX(double mouseX) {
        int pad = 5;
        double span = Math.max(1.0, this.field_22758 - pad * 2);
        double norm = (mouseX - (this.method_46426() + pad)) / span;
        norm = Math.max(0.0, Math.min(1.0, norm));
        setValue(min + norm * (max - min), false);
    }

    @Override
    public void method_25348(double mouseX, double mouseY) {
        dragging = true;
        updateFromMouseX(mouseX);
    }

    @Override
    protected void method_25349(double mouseX, double mouseY, double dx, double dy) {
        if (dragging) updateFromMouseX(mouseX);
    }

    @Override
    public void method_25357(double mouseX, double mouseY) {
        if (dragging) {
            dragging = false;
            updateFromMouseX(mouseX);
            if (onCommit != null) onCommit.run();
        }
    }

    @Override
    public boolean method_25401(double mouseX, double mouseY, double hAmt, double vAmt) {
        if (this.field_22763 && this.method_25367()) {
            int dir = vAmt > 0 ? 1 : (vAmt < 0 ? -1 : 0);
            if (dir != 0) {
                nudgeSteps(dir, true);
                return true;
            }
        }
        return false;
    }

    @Override
    protected void method_48579(class_332 ctx, int mouseX, int mouseY, float delta) {
        long now = System.currentTimeMillis();
        float dt = Math.min(0.1f, Math.max(0.001f, (now - lastMs) / 1000f));
        lastMs = now;

        boolean activeHover = (this.method_25367() || dragging) && this.field_22763;
        hoverAnim += ((activeHover ? 1f : 0f) - hoverAnim) * Math.min(1f, dt * 14f);

        int x = this.method_46426();
        int y = this.method_46427();
        int w = this.field_22758;
        int h = this.field_22759;

        int accent = switch (theme) {
            case PixelButton.THEME_GOLD -> 0xFFF59E0B;
            case PixelButton.THEME_EMERALD -> 0xFF10B981;
            case PixelButton.THEME_CRIMSON -> 0xFFEF4444;
            case PixelButton.THEME_AMETHYST -> 0xFFA855F7;
            default -> 0xFF64748B;
        };
        int accentHi = switch (theme) {
            case PixelButton.THEME_GOLD -> 0xFFFDE68A;
            case PixelButton.THEME_EMERALD -> 0xFF6EE7B7;
            case PixelButton.THEME_CRIMSON -> 0xFFFCA5A5;
            case PixelButton.THEME_AMETHYST -> 0xFFD8B4FE;
            default -> 0xFF94A3B8;
        };

        ctx.method_25294(x, y, x + w, y + h, 0xE60B1019);
        int rimAlpha = 0x55 + (int) (hoverAnim * 0x88);
        ctx.method_49601(x, y, w, h, (rimAlpha << 24) | (accent & 0xFFFFFF));

        double frac = Math.max(0.0, Math.min(1.0, (value - min) / (max - min)));
        int innerW = Math.max(0, w - 4);
        int fillW = (int) Math.round(innerW * frac);
        if (fillW > 0) {
            ctx.method_25294(x + 2, y + 2, x + 2 + fillW, y + h - 2, (0x66 << 24) | (accent & 0xFFFFFF));
            ctx.method_25294(x + 2, y + 2, x + 2 + fillW, y + 4, (0x99 << 24) | (accentHi & 0xFFFFFF));
        }

        int thumbW = 6;
        int trackSpan = Math.max(1, w - 4 - thumbW);
        int thumbX = x + 2 + (int) Math.round(trackSpan * frac);
        ctx.method_25294(thumbX, y + 1, thumbX + thumbW, y + h - 1, accentHi);
        ctx.method_25294(thumbX + 1, y + 2, thumbX + thumbW - 1, y + h - 2, accent);

        class_327 tr = class_310.method_1551().field_1772;
        String text = title + ": §e" + valueFormatter.apply(value);
        int tw = tr.method_1727(text);
        ctx.method_25303(tr, text, x + (w - tw) / 2, y + (h - 8) / 2, activeHover ? 0xFFFFFFFF : 0xFFE2E8F0);
    }

    @Override
    protected void method_47399(class_6382 builder) {}
}
