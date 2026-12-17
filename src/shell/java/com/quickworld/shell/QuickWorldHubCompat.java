package com.quickworld.shell;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;

public final class QuickWorldHubCompat {
    private static final boolean HUB_LOADED = FabricLoader.getInstance().isModLoaded("cnhub");
    private static volatile boolean standaloneEnabled = true;

    private QuickWorldHubCompat() {}

    public static boolean isHubLoaded() { return HUB_LOADED; }

    public static boolean isEnabled(String modId) {
        return HUB_LOADED ? QuickWorldHubRealBridge.isEnabled(modId) : standaloneEnabled;
    }

    public static void setEnabled(String modId, boolean enabled, MinecraftServer server, boolean broadcast) {
        standaloneEnabled = enabled;
        if (HUB_LOADED) {
            QuickWorldHubRealBridge.setEnabled(modId, enabled, server, broadcast);
        } else if (!enabled && QuickWorldBridge.getEngine() != null) {
            QuickWorldBridge.getEngine().forceCleanupOnDisable(server);
        }
    }

    public static void registerMain() {
        if (HUB_LOADED) QuickWorldHubRealBridge.registerMain();
    }

    public static void registerClient() {
        if (HUB_LOADED) QuickWorldHubRealBridge.registerClient();
    }
}
