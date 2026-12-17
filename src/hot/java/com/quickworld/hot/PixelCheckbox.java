package com.quickworld.hot;

import net.minecraft.class_2561;
import net.minecraft.class_310;
import net.minecraft.class_327;
import net.minecraft.class_332;
import net.minecraft.class_4185;

import java.util.function.BooleanSupplier;

public class PixelCheckbox extends class_4185 {
    private final BooleanSupplier checkedSupplier;
    private final int checkColor;
    private float hoverAnim = 0f;
    private long lastMs = System.currentTimeMillis();

    public PixelCheckbox(
            int x, int y, int w, int h,
            String label, int checkColor,
            BooleanSupplier checkedSupplier,
            Runnable onToggle
    ) {
        super(x, y, w, h, class_2561.method_43470(label), b -> onToggle.run(), class_4185.field_40754);
        this.checkedSupplier = checkedSupplier;
        this.checkColor = checkColor;
    }

    @Override
    protected void method_48579(class_332 ctx, int mouseX, int mouseY, float delta) {
        long now = System.currentTimeMillis();
        float dt = Math.min(0.1f, Math.max(0.001f, (now - lastMs) / 1000f));
        lastMs = now;

        boolean checked = checkedSupplier.getAsBoolean();
        boolean hovered = this.method_25367() && this.field_22763;
        hoverAnim += ((hovered ? 1f : 0f) - hoverAnim) * Math.min(1f, dt * 14f);

        int x = this.method_46426();
        int y = this.method_46427();
        int w = this.field_22758;
        int h = this.field_22759;

        int bgAlpha = checked ? 0x48 : 0x2A;
        if (hovered) bgAlpha += 0x20;
        ctx.method_25294(x, y, x + w, y + h, (bgAlpha << 24) | (checked ? (checkColor & 0x3F3F3F) : 0x0F172A));

        int rimCol = checked
                ? ((0x99 << 24) | (checkColor & 0xFFFFFF))
                : ((hovered ? 0x88 : 0x44) << 24) | 0x64748B;
        ctx.method_49601(x, y, w, h, rimCol);

        int boxSize = 12;
        int bx = x + 6;
        int by = y + (h - boxSize) / 2;
        ctx.method_25294(bx, by, bx + boxSize, by + boxSize, 0xFF0A0F18);
        ctx.method_49601(bx, by, boxSize, boxSize, checked ? (0xFF000000 | checkColor) : 0xFF64748B);

        if (checked) {
            ctx.method_25294(bx + 2, by + 2, bx + boxSize - 2, by + boxSize - 2, (0x38 << 24) | (checkColor & 0xFFFFFF));
            int col = 0xFF000000 | checkColor;
            ctx.method_25294(bx + 2, by + 6, bx + 4, by + 8, col);
            ctx.method_25294(bx + 4, by + 8, bx + 6, by + 10, col);
            ctx.method_25294(bx + 6, by + 6, bx + 8, by + 8, col);
            ctx.method_25294(bx + 8, by + 4, bx + 10, by + 6, col);
        }

        class_327 tr = class_310.method_1551().field_1772;
        String label = this.method_25369().getString();
        int textCol = checked ? 0xFFFFFFFF : (hovered ? 0xFFE2E8F0 : 0xFF94A3B8);
        ctx.method_25303(tr, label, bx + boxSize + 6, y + (h - 8) / 2, textCol);
    }
}
