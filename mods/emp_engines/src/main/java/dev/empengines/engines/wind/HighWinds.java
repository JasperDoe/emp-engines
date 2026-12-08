package dev.empengines.engines.wind;

import dev.empengines.engines.Config;
import dev.empengines.engines.launch.SableBridge;
import dev.empengines.engines.raid.RaidManager;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * High winds: a soft cap on building tall. Above config winds.startY (full strength at winds.fullY), in the
 * dimensions listed in winds.dimensions, gusts push players sideways and now and then lift and throw them. Sneaking
 * halves the push. Players standing on a ship are never pushed; the ship drifts gently with the wind instead (less
 * the heavier it is, and a pilot can always out-fly it). A roof overhead and walls around (any blocks) shelter a
 * player: up to half for the roof and half for the walls.
 *
 * Cheap by design: a player below startY costs one height check every CHECK_TICKS. Shelter is nine short raycasts,
 * redone only when the player has moved a block or every SHELTER_TICKS. Ships cost one velocity change a second.
 * The wind's sound (configurable breeze sounds, light and hard) and particles are drawn on each client ({@link HighWindsClient}) from the same wind direction, so
 * the server sends nothing for them; only the rare throw plays a sound for everyone.
 */
public final class HighWinds {
    static final int CHECK_TICKS = 10;
    private static final int SHELTER_TICKS = 40, SHIP_TICKS = 20, WARN_TICKS = 160;

    private record Shelter(Vec3 at, int tick, double value) {}
    private static final Map<UUID, Shelter> SHELTER = new HashMap<>();
    private static final Map<UUID, Integer> WARNED = new HashMap<>();

    private HighWinds() {}

    // --- shared with the client ----------------------------------------------------------------------------------

    /** True if high winds blow in this dimension. */
    public static boolean windy(Level level) {
        return Config.WINDS.get() && Config.WIND_DIMENSIONS.get().contains(level.dimension().location().toString());
    }

    /** 0 below startY, rising to 1 at fullY. */
    public static double strength(double y) {
        double start = Config.WIND_START_Y.get(), full = Config.WIND_FULL_Y.get();
        if (y < start) return 0;
        return full <= start ? 1 : Math.min(1, (y - start) / (full - start));
    }

    /** The wind's direction (horizontal, length 1): turns slowly over minutes, the same on server and client. */
    public static Vec3 direction(Level level) {
        double t = level.getGameTime();
        double seed = Math.floorMod(level.dimension().location().hashCode(), 628) / 100.0;
        double a = seed + 1.1 * Math.sin(t / 6000.0) + 0.5 * Math.sin(t / 1700.0 + 2.0);
        return new Vec3(Math.cos(a), 0, Math.sin(a));
    }

    /** How hard it's gusting right now for one player (0.1 to 1): each player's gusts come and go on their own. */
    public static double gust(Level level, int playerId) {
        return 0.55 + 0.45 * Math.sin(level.getGameTime() / 23.0 + playerId * 1.7);
    }

    /** How sheltered a spot is (0 open to 1 enclosed): half for a roof within reach above, half for walls around. */
    public static double shelterAt(Level level, Player p) {
        Vec3 eye = p.getEyePosition();
        double v = blocked(level, p, eye, eye.add(0, Config.WIND_ROOF_RANGE.get(), 0)) ? 0.5 : 0;
        double r = Config.WIND_WALL_RANGE.get();
        int walls = 0;
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            if (blocked(level, p, eye, eye.add(Math.cos(a) * r, 0, Math.sin(a) * r))) walls++;
        }
        return v + 0.5 * walls / 8.0;
    }

    /** A sound by id (config), or the fallback id when that one isn't registered (its mod isn't installed). */
    public static SoundEvent sound(String id, String fallback) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        SoundEvent s = rl == null ? null : BuiltInRegistries.SOUND_EVENT.get(rl);
        if (s != null || fallback == null) return s;
        ResourceLocation fb = ResourceLocation.tryParse(fallback);
        return fb == null ? null : BuiltInRegistries.SOUND_EVENT.get(fb);
    }

    private static boolean blocked(Level level, Player p, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS;
    }

    // --- server ------------------------------------------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        int now = server.getTickCount();
        boolean players = now % CHECK_TICKS == 0, ships = now % SHIP_TICKS == 0;
        if (!players && !ships) return;
        if (!Config.WINDS.get()) return;
        for (ServerLevel level : server.getAllLevels()) {
            if (!windy(level)) continue;
            if (players) for (ServerPlayer p : level.players()) blow(level, p, now);
            if (ships) driftShips(level);
        }
    }

    @SubscribeEvent
    public static void loggedOut(PlayerEvent.PlayerLoggedOutEvent e) {
        SHELTER.remove(e.getEntity().getUUID());
        WARNED.remove(e.getEntity().getUUID());
    }

    private static void blow(ServerLevel level, ServerPlayer p, int now) {
        double h = strength(p.getY());
        if (h <= 0 || p.isCreative() || p.isSpectator() || !p.isAlive() || p.isPassenger()) {
            SHELTER.remove(p.getUUID());
            return;
        }
        if (SableBridge.shipUnder(p) != null || RaidManager.onBoardingRope(p)) return;   // ships take the wind instead
        double wind = h * (1 - shelter(level, p, now));
        if (wind < 0.02) return;

        Vec3 dir = direction(level);
        Vec3 v = dir.scale(Config.WIND_GUST_PUSH.get() * wind * gust(level, p.getId()) * (p.isShiftKeyDown() ? 0.5 : 1));
        double throwChance = Config.WIND_THROWS_PER_MINUTE.get() * wind * CHECK_TICKS / 1200.0;
        if (p.getRandom().nextDouble() < throwChance) {
            v = v.add(dir.scale(Config.WIND_THROW_STRENGTH.get() * wind)).add(0, Config.WIND_THROW_LIFT.get() * wind, 0);
            SoundEvent burst = sound(Config.WIND_THROW_SOUND.get(), null);
            if (burst != null) level.playSound(null, p.getX(), p.getY(), p.getZ(), burst, SoundSource.WEATHER,
                    0.9f, 0.7f + p.getRandom().nextFloat() * 0.3f);
            level.sendParticles(ParticleTypes.GUST, p.getX(), p.getY() + 1, p.getZ(), 1, 0, 0, 0, 0);
        }
        p.push(v.x, v.y, v.z);
        p.hurtMarked = true;   // sends the new motion to the player, like knockback

        if (wind > 0.25 && now - WARNED.getOrDefault(p.getUUID(), Integer.MIN_VALUE / 2) >= WARN_TICKS) {
            p.displayClientMessage(Component.translatable("message.emp_engines.high_winds"), true);
            WARNED.put(p.getUUID(), now);
        }
    }

    private static double shelter(ServerLevel level, ServerPlayer p, int now) {
        Shelter s = SHELTER.get(p.getUUID());
        Vec3 at = p.position();
        if (s != null && now - s.tick() < SHELTER_TICKS && s.at().distanceToSqr(at) < 1) return s.value();
        double v = shelterAt(level, p);
        SHELTER.put(p.getUUID(), new Shelter(at, now, v));
        return v;
    }

    /** Ships high up are eased towards a slow drift with the wind (they're never pushed faster than that). */
    private static void driftShips(ServerLevel level) {
        Vec3 dir = direction(level);
        for (ServerSubLevel ship : SableBridge.allShips(level)) {
            double h = strength(SableBridge.position(ship).y);
            if (h <= 0 || RaidManager.involved(ship)) continue;
            double mass = Math.max(1, SableBridge.mass(ship));
            double target = Config.WIND_SHIP_DRIFT.get() * h * Math.min(1, Config.WIND_SHIP_MASS.get() / mass);
            double along = SableBridge.velocity(ship).dot(dir);
            if (along >= target) continue;
            double add = Math.min(target - along, target * 0.25);   // a quarter of the drift speed per second at most
            SableBridge.nudge(ship, dir.scale(add), Vec3.ZERO);
        }
    }
}
