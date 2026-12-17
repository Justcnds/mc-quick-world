package com.quickworld.hot;

import com.quickworld.shell.QuickWorldBridge;
import net.minecraft.class_2561;
import net.minecraft.class_332;
import net.minecraft.class_437;

public class QuickWorldConfirmScreen extends class_437 {
    private final long openedAtMs = System.currentTimeMillis();

    public QuickWorldConfirmScreen() {
        super(class_2561.method_43470("确认生成并切换全新世界"));
    }

    @Override
    protected void method_25426() {
        super.method_25426();
        int panelW = 300;
        int panelH = 128;
        int left = (this.field_22789 - panelW) / 2;
        int top = (this.field_22790 - panelH) / 2;

        int bw = (panelW - 36) / 2;
        this.method_37063(new PixelButton(left + 14, top + panelH - 36, bw, 22,
                "确认切入新世界 [" + QuickWorldBridge.getQuickNewKeyLabel() + "]",
                PixelButton.THEME_GOLD, PixelUiHelper.ICON_BOLT, true,
                () -> {
                    this.method_25419();
                    WorldSwitchExecutor.triggerQuickNewWorld();
                }));
        this.method_37063(new PixelButton(left + 22 + bw, top + panelH - 36, bw, 22,
                "取消返回", PixelButton.THEME_SLATE, -1, false,
                this::method_25419));
    }

    @Override
    public void method_25394(class_332 ctx, int mouseX, int mouseY, float delta) {
        this.method_25420(ctx, mouseX, mouseY, delta);
        PixelUiHelper.pushOpenTransform(ctx, openedAtMs, this.field_22789, this.field_22790);

        QuickWorldConfig cfg = QuickWorldConfig.get();
        int panelW = 300;
        int panelH = 128;
        int left = (this.field_22789 - panelW) / 2;
        int top = (this.field_22790 - panelH) / 2;

        PixelUiHelper.drawPanel(ctx, PixelUiHelper.PANEL_GOLD, left, top, panelW, panelH);
        PixelUiHelper.drawIcon(ctx, PixelUiHelper.ICON_GLOBE, left + 14, top + 14, 16);
        ctx.method_25303(this.field_22793, "§6§l确认立即重开全新独立世界？", left + 35, top + 17, 0xFFFFFF);
        ctx.method_25303(this.field_22793,
                "§7目标名称: §f" + cfg.worldPrefix + "_" + String.format("%03d", cfg.nextWorldSeq)
                        + " §8(" + StandbyPoolManager.get().countReadyStandbys() + " 个备用档已预热)",
                left + 14, top + 44, 0xE2E8F0);
        ctx.method_25303(this.field_22793,
                "§7当前世界将按策略保存；之后随时按 §d[" + QuickWorldBridge.getRollbackKeyLabel() + "] §7可回溯返回。",
                left + 14, top + 60, 0x94A3B8);

        super.method_25394(ctx, mouseX, mouseY, delta);
        PixelUiHelper.popTransform(ctx);
    }

    @Override
    public boolean method_25421() {
        return false;
    }
}
