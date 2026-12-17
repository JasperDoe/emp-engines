package dev.empengines.engines.compat.mixin;

import dev.empengines.engines.Config;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Sable Ragdolls plays the Breeze jump sound with its smoke puff whenever a ragdoll despawns. Config
 * ragdolls.despawnSound (default off) decides whether it plays; the smoke stays.
 */
@Pseudo
@Mixin(targets = "dev.leo.sableplayerragdoll.physics.RagdollRegistry", remap = false)
public abstract class RagdollPuffSoundMixin {
    @Redirect(method = "emitRemovalPuff", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"))
    private static void emp_engines$puffSound(ServerLevel level, Player except, double x, double y, double z,
                                              SoundEvent sound, SoundSource source, float volume, float pitch) {
        boolean play;
        try { play = Config.RAGDOLL_DESPAWN_SOUND.get(); } catch (IllegalStateException notLoaded) { play = true; }
        if (play) level.playSound(except, x, y, z, sound, source, volume, pitch);
    }
}
