package com.quickworld.hot;

import com.quickworld.shell.QuickWorldBridge;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.class_1011;
import net.minecraft.class_1043;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_4587;

import java.io.File;
import java.io.FileInputStream;

public final class PixelUiHelper {
    public static final class_2960 ATLAS = new class_2960(QuickWorldBridge.MOD_ID, "textures/gui/ui_atlas.png");
    public static final int ATLAS_SIZE = 256;

    public static final int PANEL_GOLD = 0;
    public static final int PANEL_EMERALD = 48;
    public static final int PANEL_CRIMSON = 96;
    public static final int PANEL_AMETHYST = 144;
    public static final int PANEL_SLATE = 192;

    public static final int ICON_GLOBE = 0;
    public static final int ICON_BOLT = 1;
    public static final int ICON_CLOCK = 2;
    public static final int ICON_SHIELD = 3;
    public static final int ICON_GEAR = 4;
    public static final int ICON_CHECK = 5;
    public static final int ICON_CROSS = 6;
    public static final int ICON_ROLLBACK = 7;
    public static final int ICON_POOL = 8;

    private static volatile boolean diskLoaded = false;

    private PixelUiHelper() {}

    public static void reloadTexturesFromDisk() {
        class_310 mc = class_310.method_1551();
        if (mc == null || mc.method_1531() == null) return;
        if (!RenderSystem.isOnRenderThread()) {
            mc.execute(PixelUiHelper::reloadTexturesFromDisk);
            return;
        }
        diskLoaded = true;
        File f = new File("E:\\cursorProject\\mc-quick-world\\src\\shell\\resources\\assets\\quickworld\\textures\\gui\\ui_atlas.png");
        if (!f.isFile()) return;
        try (FileInputStream fis = new FileInputStream(f)) {
            class_1011 img = class_1011.method_4309(fis);
            mc.method_1531().method_4616(ATLAS, new class_1043(img));
        } catch (Throwable ignored) {}
    }

    private static void ensureLoaded() {
        if (!diskLoaded) reloadTexturesFromDisk();
    }

    public static void drawPanel(class_332 ctx, int uOffset, int x, int y, int w, int h) {
        ensureLoaded();
        if (w <= 0 || h <= 0) return;
        int b = Math.min(8, Math.min(w / 2, h / 2));
        int src = 48;
        int midW = Math.max(0, w - b * 2);
        int midH = Math.max(0, h - b * 2);
        int srcMid = src - b * 2;

        ctx.method_25293(ATLAS, x, y, b, b, uOffset, 0, b, b, ATLAS_SIZE, ATLAS_SIZE);
        ctx.method_25293(ATLAS, x + w - b, y, b, b, uOffset + src - b, 0, b, b, ATLAS_SIZE, ATLAS_SIZE);
        ctx.method_25293(ATLAS, x, y + h - b, b, b, uOffset, src - b, b, b, ATLAS_SIZE, ATLAS_SIZE);
        ctx.method_25293(ATLAS, x + w - b, y + h - b, b, b, uOffset + src - b, src - b, b, b, ATLAS_SIZE, ATLAS_SIZE);

        if (midW > 0) {
            ctx.method_25293(ATLAS, x + b, y, midW, b, uOffset + b, 0, srcMid, b, ATLAS_SIZE, ATLAS_SIZE);
            ctx.method_25293(ATLAS, x + b, y + h - b, midW, b, uOffset + b, src - b, srcMid, b, ATLAS_SIZE, ATLAS_SIZE);
        }
        if (midH > 0) {
            ctx.method_25293(ATLAS, x, y + b, b, midH, uOffset, b, b, srcMid, ATLAS_SIZE, ATLAS_SIZE);
            ctx.method_25293(ATLAS, x + w - b, y + b, b, midH, uOffset + src - b, b, b, srcMid, ATLAS_SIZE, ATLAS_SIZE);
        }
        if (midW > 0 && midH > 0) {
            ctx.method_25293(ATLAS, x + b, y + b, midW, midH, uOffset + b, b, srcMid, srcMid, ATLAS_SIZE, ATLAS_SIZE);
        }
    }

    public static void drawButtonFrame(class_332 ctx, int themeIdx, int stateIdx, int x, int y, int w, int h) {
        ensureLoaded();
        int u = themeIdx * 48;
        int v = 48 + stateIdx * 18;
        int bx = 4, by = 4;
        int midW = Math.max(0, w - bx * 2);
        int midH = Math.max(0, h - by * 2);

        ctx.method_25293(ATLAS, x, y, bx, by, u, v, bx, by, ATLAS_SIZE, ATLAS_SIZE);
        ctx.method_25293(ATLAS, x + w - bx, y, bx, by, u + 48 - bx, v, bx, by, ATLAS_SIZE, ATLAS_SIZE);
        ctx.method_25293(ATLAS, x, y + h - by, bx, by, u, v + 18 - by, bx, by, ATLAS_SIZE, ATLAS_SIZE);
        ctx.method_25293(ATLAS, x + w - bx, y + h - by, bx, by, u + 48 - bx, v + 18 - by, bx, by, ATLAS_SIZE, ATLAS_SIZE);

        if (midW > 0) {
            ctx.method_25293(ATLAS, x + bx, y, midW, by, u + bx, v, 48 - bx * 2, by, ATLAS_SIZE, ATLAS_SIZE);
            ctx.method_25293(ATLAS, x + bx, y + h - by, midW, by, u + bx, v + 18 - by, 48 - bx * 2, by, ATLAS_SIZE, ATLAS_SIZE);
        }
        if (midH > 0) {
            ctx.method_25293(ATLAS, x, y + by, bx, midH, u, v + by, bx, 18 - by * 2, ATLAS_SIZE, ATLAS_SIZE);
            ctx.method_25293(ATLAS, x + w - bx, y + by, bx, midH, u + 48 - bx, v + by, bx, 18 - by * 2, ATLAS_SIZE, ATLAS_SIZE);
        }
        if (midW > 0 && midH > 0) {
            ctx.method_25293(ATLAS, x + bx, y + by, midW, midH, u + bx, v + by, 48 - bx * 2, 18 - by * 2, ATLAS_SIZE, ATLAS_SIZE);
        }
    }

    public static void drawIcon(class_332 ctx, int iconIdx, int x, int y, int size) {
        if (iconIdx < 0) return;
        ensureLoaded();
        ctx.method_25293(ATLAS, x, y, size, size, iconIdx * 16, 128, 16, 16, ATLAS_SIZE, ATLAS_SIZE);
    }

    public static void pushOpenTransform(class_332 ctx, long openedAtMs, int screenW, int screenH) {
        long elapsed = Math.max(0L, System.currentTimeMillis() - openedAtMs);
        float t = Math.min(1f, elapsed / 180f);
        float inv = 1f - t;
        float ease = 1f - inv * inv * inv;
        float sc = 0.93f + 0.07f * ease;
        float dy = (1f - ease) * 10f;

        class_4587 ms = ctx.method_51448();
        ms.method_22903();
        ms.method_22904(screenW * 0.5, screenH * 0.5 + dy, 0);
        ms.method_22905(sc, sc, 1f);
        ms.method_22904(-screenW * 0.5, -screenH * 0.5, 0);
    }

    public static void popTransform(class_332 ctx) {
        ctx.method_51448().method_22909();
    }

    public static void drawShimmerBar(class_332 ctx, int x, int y, int w, int h, long nowMs, long periodMs, int color) {
        long m = nowMs % periodMs;
        if (m < 420L) {
            float p = m / 420f;
            int sx = x + (int) (p * (w + 18)) - 9;
            int a = Math.max(x + 2, sx);
            int b = Math.min(x + w - 2, sx + 5);
            if (b > a) ctx.method_25294(a, y + 2, b, y + h - 2, color);
        }
    }
}
