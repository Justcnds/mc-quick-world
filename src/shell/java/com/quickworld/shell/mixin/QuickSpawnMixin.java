package com.quickworld.shell.mixin;

import com.quickworld.shell.QuickWorldBridge;
import net.minecraft.class_1923;
import net.minecraft.class_2338;
import net.minecraft.class_3215;
import net.minecraft.class_3218;
import net.minecraft.class_3230;
import net.minecraft.class_3902;
import net.minecraft.class_3949;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Accelerates world load / quick world-switch by shrinking vanilla's mandatory
 * 441-chunk (radius 10, level 11) spawn-region barrier down to the configured fast radius
 * (0 = ultra-fast 1-chunk non-blocking entrance, 1..9 = shrunk (2r+1)^2 barrier).
 */
@Mixin(value = MinecraftServer.class, remap = false)
public abstract class QuickSpawnMixin {
    @Shadow
    public abstract class_3218 method_30002();

    @Shadow
    public abstract void method_16208();

    @Unique
    private static final ThreadLocal<Integer> QW_ACTIVE_RADIUS = new ThreadLocal<>();

    @Inject(method = "method_3735()V", at = @At("HEAD"))
    private void quickworld$beforeLoadWorld(CallbackInfo ci) {
        int r = QuickWorldBridge.getFastSpawnRadius((MinecraftServer) (Object) this);
        if (r >= 0 && r < 10) {
            QW_ACTIVE_RADIUS.set(r);
        } else {
            QW_ACTIVE_RADIUS.remove();
        }
    }

    @Inject(method = "method_3735()V", at = @At("RETURN"))
    private void quickworld$afterLoadWorld(CallbackInfo ci) {
        QW_ACTIVE_RADIUS.remove();
    }

    @Inject(method = "method_3774(Lnet/minecraft/class_3949;)V", at = @At("HEAD"), cancellable = true)
    private void quickworld$beforePrepareStartRegion(class_3949 listener, CallbackInfo ci) {
        int r = QuickWorldBridge.getFastSpawnRadius((MinecraftServer) (Object) this);
        if (r >= 0 && r < 10) {
            QW_ACTIVE_RADIUS.set(r);
        } else {
            QW_ACTIVE_RADIUS.remove();
        }

        // Ultra-fast mode (r == 0): only load the exact spawn chunk (with 1200ms safety cap) and enter immediately
        if (r == 0) {
            class_3218 overworld = this.method_30002();
            if (overworld != null) {
                class_2338 spawn = overworld.method_43126();
                class_1923 center = new class_1923(spawn);
                if (listener != null) listener.method_17669(center);
                class_3215 cm = overworld.method_14178();
                cm.method_17297(class_3230.field_14030, center, 2, class_3902.field_17274);
                long deadline = System.currentTimeMillis() + 1200L;
                while (cm.method_17301() < 1 && System.currentTimeMillis() < deadline) {
                    this.method_16208();
                }
                if (listener != null) listener.method_17671();
            }
            QW_ACTIVE_RADIUS.remove();
            ci.cancel();
        }
    }

    @Inject(method = "method_3774(Lnet/minecraft/class_3949;)V", at = @At("RETURN"))
    private void quickworld$afterPrepareStartRegion(class_3949 listener, CallbackInfo ci) {
        QW_ACTIVE_RADIUS.remove();
    }

    @ModifyConstant(method = "method_3735()V", constant = @Constant(intValue = 11))
    private int quickworld$modifyProgressLevel(int orig) {
        Integer r = QW_ACTIVE_RADIUS.get();
        return (r != null && r >= 0 && r < 10) ? Math.max(1, r + 1) : orig;
    }

    @ModifyConstant(method = "method_3774(Lnet/minecraft/class_3949;)V", constant = @Constant(intValue = 11))
    private int quickworld$modifyTicketLevel(int orig) {
        Integer r = QW_ACTIVE_RADIUS.get();
        return (r != null && r >= 1 && r < 10) ? (r + 1) : orig;
    }

    @ModifyConstant(method = "method_3774(Lnet/minecraft/class_3949;)V", constant = @Constant(intValue = 441))
    private int quickworld$modifyChunkWaitCount(int orig) {
        Integer r = QW_ACTIVE_RADIUS.get();
        if (r != null && r >= 1 && r < 10) {
            int side = 2 * r + 1;
            return side * side;
        }
        return orig;
    }
}
