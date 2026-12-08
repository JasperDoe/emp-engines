package dev.empengines.engines.compat.mixin;

import dev.empengines.engines.Config;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Sable Ragdolls leaves a dead mob's ragdoll lying for a fixed 5 s (its DEFAULT_CORPSE_DURATION_TICKS) and has no
 * setting for it. Mobs launched with that default get config ragdolls.corpseSeconds instead; a mod asking for its own
 * duration through Sable Ragdolls' API keeps it.
 */
@Pseudo
@Mixin(targets = "dev.leo.sableplayerragdoll.mob.api.MobRagdollLaunchOptions", remap = false)
public abstract class RagdollCorpseTimeMixin {
    private static final int SABLE_DEFAULT = 100;

    @Inject(method = "corpseDurationTicks()I", at = @At("RETURN"), cancellable = true)
    private void emp_engines$corpseTime(CallbackInfoReturnable<Integer> cir) {
        if (cir.getReturnValueI() != SABLE_DEFAULT) return;
        try {
            cir.setReturnValue((int) Math.round(Config.RAGDOLL_CORPSE_SECONDS.get() * 20));
        } catch (IllegalStateException notLoaded) {
            // config not loaded yet: keep Sable Ragdolls' default
        }
    }
}
