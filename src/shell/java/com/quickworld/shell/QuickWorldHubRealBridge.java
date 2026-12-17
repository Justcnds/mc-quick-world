package com.quickworld.shell;

import com.cnhub.api.CnHubApi;
import net.minecraft.class_2561;
import net.minecraft.class_310;
import net.minecraft.server.MinecraftServer;
import org.lwjgl.glfw.GLFW;

final class QuickWorldHubRealBridge {
    private QuickWorldHubRealBridge() {}

    static boolean isEnabled(String modId) { return CnHubApi.isEnabled(modId); }

    static void setEnabled(String modId, boolean enabled, MinecraftServer server, boolean broadcast) {
        CnHubApi.setEnabled(modId, enabled, server, broadcast);
    }

    static void registerMain() {
        CnHubApi.registerMod(new CnHubApi.ModDescriptor(
                QuickWorldBridge.MOD_ID,
                "秒开新世界",
                "房主独占·备用池预加载·近3局存档回溯",
                CnHubApi.ModCategory.GAMEPLAY,
                60,
                true,
                (enabled, server) -> {
                    if (!enabled && QuickWorldBridge.getEngine() != null) {
                        QuickWorldBridge.getEngine().forceCleanupOnDisable(server);
                    }
                }
        ));
    }

    static void registerClient() {
        CnHubApi.bindClientKey(QuickWorldBridge.MOD_ID, "一键快速生成新世界", GLFW.GLFW_KEY_N, () -> QuickWorldBridge.KEY_QUICK_NEW);
        CnHubApi.bindClientKey(QuickWorldBridge.MOD_ID, "回溯上一局存档", GLFW.GLFW_KEY_B, () -> QuickWorldBridge.KEY_ROLLBACK);
        CnHubApi.bindClientKey(QuickWorldBridge.MOD_ID, "打开创世与预热配置", GLFW.GLFW_KEY_I, () -> QuickWorldBridge.KEY_CONFIG);
        CnHubApi.setClientMenuOpener(QuickWorldBridge.MOD_ID, () -> {
            class_310 mc = class_310.method_1551();
            if (mc == null) return;
            if (!QuickWorldBridge.isClientPhysicalHost()) {
                if (mc.field_1724 != null) {
                    mc.field_1724.method_7353(class_2561.method_43470("§c[秒开新世界] 本模组仅限物理房主本人使用，客机（含 OP）无权操作！"), false);
                }
                return;
            }
            QuickWorldHotEngine e = QuickWorldBridge.getEngine();
            if (e != null) {
                mc.method_1507(e.createConfigScreen(mc.field_1755));
            }
        });
    }
}
