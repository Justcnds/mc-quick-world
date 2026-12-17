package com.quickworld.hot;

import net.minecraft.class_2561;
import net.minecraft.class_332;
import net.minecraft.class_437;

/**
 * Clean pixel progress screen displayed to remote LAN/FRP guests while waiting for
 * the Host's new world to finish loading and re-open LAN for seamless auto-follow.
 */
public class QuickWorldFollowScreen extends class_437 {
    private long openedAtMs = System.currentTimeMillis();

    public QuickWorldFollowScreen() {
        super(class_2561.method_43470("正在跟进房主切换新世界"));
    }

    @Override
    protected void method_25426() {
        super.method_25426();
        int panelW = Math.min(340, this.field_22789 - 20);
        int panelH = 128;
        int left = (this.field_22789 - panelW) / 2;
        int top = (this.field_22790 - panelH) / 2;

        this.method_37063(new PixelButton(
                left + (panelW - 150) / 2, top + panelH - 30, 150, 20,
                "取消跟进并返回", PixelButton.THEME_CRIMSON, -1, false,
                GuestAutoFollower::cancel
        ));
    }

    @Override
    public void method_25419() {
        GuestAutoFollower.cancel();
    }

    @Override
    public void method_25394(class_332 ctx, int mouseX, int mouseY, float delta) {
        this.method_25420(ctx, mouseX, mouseY, delta);
        PixelUiHelper.pushOpenTransform(ctx, openedAtMs, this.field_22789, this.field_22790);

        int panelW = Math.min(340, this.field_22789 - 20);
        int panelH = 128;
        int left = (this.field_22789 - panelW) / 2;
        int top = (this.field_22790 - panelH) / 2;

        PixelUiHelper.drawPanel(ctx, PixelUiHelper.PANEL_AMETHYST, left, top, panelW, panelH);
        PixelUiHelper.drawIcon(ctx, PixelUiHelper.ICON_GLOBE, left + 14, top + 13, 16);
        ctx.method_25303(this.field_22793, "§b房主正在切换新世界 · 自动跟进中...", left + 36, top + 16, 0xFFFFFF);

        String world = GuestAutoFollower.getTargetWorldName();
        String addr = GuestAutoFollower.getServerAddress();
        int tries = GuestAutoFollower.getAttemptCount();
        int remSec = GuestAutoFollower.getRemainingSeconds();

        ctx.method_25303(this.field_22793, "§7目标世界: §f" + world, left + 16, top + 44, 0xE2E8F0);
        ctx.method_25303(this.field_22793, "§7服务器地址: §e" + addr, left + 16, top + 58, 0xCBD5E1);
        String status = tries == 0
                ? "§a等待房主开启新世界并自动放行..."
                : "§b正在重连房主 (第 " + tries + " 次尝试，剩余 " + remSec + "s)...";
        ctx.method_25303(this.field_22793, status, left + 16, top + 74, 0xFFFFFF);

        super.method_25394(ctx, mouseX, mouseY, delta);
        PixelUiHelper.popTransform(ctx);
    }

    @Override
    public boolean method_25421() {
        return false;
    }
}
