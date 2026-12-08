package dev.empengines.engines.wind;

import dev.empengines.engines.EmpyreanEngines;
import dev.ryanhcode.sable.Sable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import dev.empengines.engines.Config;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * The look and sound of high winds, drawn only on the player's own client: streaks of air blowing past along the
 * wind direction and a gusting whoosh, both scaling with how exposed the player is. Uses the same numbers as the
 * server ({@link HighWinds}), which come over with the server config, so nothing extra is sent.
 */
@EventBusSubscriber(modid = EmpyreanEngines.MODID, value = Dist.CLIENT)
public final class HighWindsClient {
    private static double exposure;   // 0..1, refreshed every SHELTER_TICKS
    private static boolean onShip;
    private static int ticks;
    private static final int SHELTER_TICKS = 20, SOUND_TICKS = 40;

    private HighWindsClient() {}

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        ClientLevel level = mc.level;
        if (p == null || level == null || mc.isPaused()) return;
        double h;
        try {
            if (!HighWinds.windy(level)) return;
            h = HighWinds.strength(p.getY());
        } catch (IllegalStateException configNotLoaded) {
            return;
        }
        if (h <= 0 || p.isSpectator()) { exposure = 0; return; }
        ticks++;
        if (ticks % SHELTER_TICKS == 0) {
            onShip = Sable.HELPER.getTrackingSubLevel(p) != null;
            exposure = onShip ? 0.5 : 1 - HighWinds.shelterAt(level, p);   // decks still feel the wind, just don't push
        }
        double wind = h * exposure * HighWinds.gust(level, p.getId());
        if (wind < 0.05) return;

        Vec3 dir = HighWinds.direction(level);
        RandomSource r = level.random;
        int puffs = (int) (wind * 3 + r.nextDouble());
        for (int i = 0; i < puffs; i++) {
            // start upwind of the player so the streaks blow past them
            double x = p.getX() - dir.x * 6 + (r.nextDouble() - 0.5) * 10;
            double y = p.getY() + r.nextDouble() * 3;
            double z = p.getZ() - dir.z * 6 + (r.nextDouble() - 0.5) * 10;
            double speed = 0.4 + 0.6 * wind;
            level.addParticle(ParticleTypes.CLOUD, x, y, z, dir.x * speed, 0.01, dir.z * speed);
        }
        if (ticks % SOUND_TICKS == 0 && wind > 0.1) {
            // light gusts and decks: the airy whoosh; hard gusts: the heavier one (throws play their own, from the server)
            boolean hard = !onShip && wind >= Config.WIND_MID_LEVEL.get();
            SoundEvent s = HighWinds.sound(hard ? Config.WIND_SOUND_MID.get() : Config.WIND_SOUND_LIGHT.get(), null);
            if (s != null) level.playLocalSound(p.getX(), p.getY(), p.getZ(), s, SoundSource.WEATHER,
                    (float) (0.15 + 0.6 * wind), 0.9f + r.nextFloat() * 0.2f, false);
        }
    }
}
