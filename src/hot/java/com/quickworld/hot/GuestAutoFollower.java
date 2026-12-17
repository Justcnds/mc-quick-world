package com.quickworld.hot;

import com.quickworld.shell.QuickWorldBridge;
import net.minecraft.class_310;
import net.minecraft.class_412;
import net.minecraft.class_442;
import net.minecraft.class_639;
import net.minecraft.class_642;

import java.net.InetSocketAddress;
import java.net.SocketAddress;

/**
 * Client-side automatic reconnect tracker for remote/LAN guests when the physical Host
 * switches to a new world or rolls back to a saved world.
 * Passively waits for the Host's verified S2C "lan_follow" notice and reconnects once LAN re-opens.
 */
public final class GuestAutoFollower {
    private static volatile class_642 targetServer = null;
    private static volatile String targetWorldName = "";
    private static volatile long startedAtMs = 0L;
    private static volatile long expireAtMs = 0L;
    private static volatile long nextAttemptAtMs = 0L;
    private static volatile int attemptCount = 0;
    private static volatile boolean sawDisconnected = false;

    private GuestAutoFollower() {}

    public static boolean isActive() {
        return targetServer != null && System.currentTimeMillis() < expireAtMs;
    }

    public static String getTargetWorldName() {
        return targetWorldName;
    }

    public static String getServerAddress() {
        class_642 s = targetServer;
        return s != null && s.field_3761 != null ? s.field_3761 : "";
    }

    public static int getAttemptCount() {
        return attemptCount;
    }

    public static int getRemainingSeconds() {
        long rem = expireAtMs - System.currentTimeMillis();
        return rem > 0L ? (int) Math.ceil(rem / 1000.0) : 0;
    }

    public static synchronized void onFollowNotice(String worldName) {
        if (QuickWorldBridge.isClientPhysicalHost()) return;
        class_310 mc = class_310.method_1551();
        if (mc == null) return;

        class_642 serverCopy = captureCurrentServerEntry(mc);
        if (serverCopy == null || serverCopy.field_3761 == null || serverCopy.field_3761.isBlank()) {
            return;
        }

        targetServer = serverCopy;
        targetWorldName = (worldName == null || worldName.isBlank()) ? "房主新世界" : worldName;
        long now = System.currentTimeMillis();
        startedAtMs = now;
        expireAtMs = now + 35_000L;
        nextAttemptAtMs = now + 1800L;
        attemptCount = 0;
        sawDisconnected = false;
    }

    private static class_642 captureCurrentServerEntry(class_310 mc) {
        class_642 cur = mc.method_1558();
        if (cur != null && cur.field_3761 != null && !cur.field_3761.isBlank()) {
            return new class_642(
                    cur.field_3752 != null ? cur.field_3752 : "房主联机世界",
                    cur.field_3761,
                    cur.method_55616() != null ? cur.method_55616() : class_642.class_8678.field_45611
            );
        }
        try {
            if (mc.method_1562() != null && mc.method_1562().method_48296() != null) {
                SocketAddress sa = mc.method_1562().method_48296().method_10755();
                if (sa instanceof InetSocketAddress isa) {
                    String host = isa.getHostString();
                    if (host != null && !host.isBlank() && isa.getPort() > 0) {
                        return new class_642("房主联机世界", host + ":" + isa.getPort(), class_642.class_8678.field_45611);
                    }
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    public static synchronized void cancel() {
        targetServer = null;
        targetWorldName = "";
        attemptCount = 0;
        sawDisconnected = false;
        class_310 mc = class_310.method_1551();
        if (mc != null && mc.field_1755 instanceof QuickWorldFollowScreen) {
            mc.method_1507(new class_442());
        }
    }

    public static void tick(class_310 mc) {
        class_642 srv = targetServer;
        if (srv == null || mc == null) return;

        long now = System.currentTimeMillis();
        if (now > expireAtMs) {
            cancel();
            return;
        }

        if (mc.field_1687 == null) {
            sawDisconnected = true;
            if (mc.field_1755 instanceof class_412) {
                // ConnectScreen is actively attempting connection; give brief pause if it fails
                nextAttemptAtMs = Math.max(nextAttemptAtMs, now + 1400L);
                return;
            }
            if (!(mc.field_1755 instanceof QuickWorldFollowScreen)) {
                mc.method_1507(new QuickWorldFollowScreen());
            }
            if (now >= nextAttemptAtMs) {
                attemptCount++;
                nextAttemptAtMs = now + 1800L;
                try {
                    class_412.method_36877(
                            new QuickWorldFollowScreen(),
                            mc,
                            class_639.method_2950(srv.field_3761),
                            srv,
                            false
                    );
                } catch (Throwable t) {
                    t.printStackTrace(System.err);
                    cancel();
                }
            }
        } else if (sawDisconnected && now > startedAtMs + 1000L) {
            // Successfully entered Host's new world!
            targetServer = null;
            sawDisconnected = false;
            HotEngineImpl.showLocalToast("§a✔ 已自动跟进进入房主的新世界: §f" + targetWorldName);
        }
    }
}
