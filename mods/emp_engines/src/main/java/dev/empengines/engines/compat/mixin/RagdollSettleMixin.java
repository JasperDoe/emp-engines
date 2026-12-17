package dev.empengines.engines.compat.mixin;

import dev.empengines.engines.Config;
import dev.leo.sableplayerragdoll.physics.RagdollBlockIdentity;
import dev.leo.sableplayerragdoll.physics.RagdollBlockOwnership;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Sable Ragdolls despawns a dead ragdoll ("TIMED" lifetime) the moment its time is up, even mid-fall. This holds it
 * until its body has stayed below ragdolls.settledSpeed for ragdolls.settledTicks, or ragdolls.maxWaitSeconds have
 * passed since its time ran out. Ragdolls of living mobs (getting back up) are untouched.
 */
@Pseudo
@Mixin(targets = "dev.leo.sableplayerragdoll.physics.RagdollBlockLifetime", remap = false)
public abstract class RagdollSettleMixin {
    /** owner -> {tick its time ran out (first seen expired), tick it last became settled, or -1} */
    @Unique private static final Map<UUID, long[]> emp_engines$waiting = new HashMap<>();

    @Shadow private static double speed(ServerSubLevel subLevel) { throw new AssertionError(); }

    @Inject(method = "expireBlock", at = @At("HEAD"), cancellable = true)
    private static void emp_engines$waitUntilSettled(BlockEntity block, ServerLevel level, ServerSubLevel subLevel,
                                                      RagdollBlockIdentity identity, CallbackInfo ci) {
        try {
            if (!Config.RAGDOLL_WAIT_FOR_GROUND.get() || !"TIMED".equals(identity.lifetime())) return;
            UUID owner = identity.owner();
            ServerSubLevel body = owner == null ? subLevel : RagdollBlockOwnership.root(level, owner);
            if (body == null) body = subLevel;
            if (body == null || body.isRemoved()) return;
            UUID key = owner != null ? owner : body.getUniqueId();
            long now = level.getGameTime();
            long[] w = emp_engines$waiting.computeIfAbsent(key, k -> new long[]{now, -1});

            long maxWait = Math.round(Config.RAGDOLL_MAX_WAIT_SECONDS.get() * 20);
            if (now - w[0] >= maxWait) { emp_engines$waiting.remove(key); return; }

            if (speed(body) <= Config.RAGDOLL_SETTLED_SPEED.get()) {
                if (w[1] < 0) w[1] = now;
                if (now - w[1] >= Config.RAGDOLL_SETTLED_TICKS.get()) { emp_engines$waiting.remove(key); return; }
            } else {
                w[1] = -1;
            }
            ci.cancel();
            if (emp_engines$waiting.size() > 512) emp_engines$waiting.values().removeIf(v -> now - v[0] > maxWait + 200);
        } catch (IllegalStateException notLoaded) {
            // config not loaded yet: Sable Ragdolls' own behaviour
        }
    }
}
