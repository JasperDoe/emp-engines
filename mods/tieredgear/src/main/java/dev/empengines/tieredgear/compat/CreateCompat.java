package dev.empengines.tieredgear.compat;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.deployer.DeployerFakePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.fml.ModList;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Brass's Machined attribute: Deployers, and running Create machines near the player. */
public final class CreateCompat {
    private static final int RANGE = 8;
    private static final int RECHECK = 40;
    private static final Map<UUID, long[]> NEAR = new ConcurrentHashMap<>();

    public static boolean isDeployer(ServerPlayer player) {
        return ModList.get().isLoaded("create") && Linked.isDeployer(player);
    }

    /** Whether a turning Create machine is within 8 blocks. Checked at most every two seconds per player. */
    public static boolean nearRunningMachine(ServerPlayer player) {
        if (!ModList.get().isLoaded("create")) return false;
        long now = player.level().getGameTime();
        long[] cached = NEAR.get(player.getUUID());
        if (cached != null && now - cached[0] < RECHECK) return cached[1] != 0;
        boolean near = Linked.near(player);
        NEAR.put(player.getUUID(), new long[]{now, near ? 1 : 0});
        return near;
    }

    private static final class Linked {
        static boolean isDeployer(ServerPlayer player) {
            return player instanceof DeployerFakePlayer;
        }

        static boolean near(ServerPlayer player) {
            BlockPos pos = player.blockPosition();
            ChunkPos centre = new ChunkPos(pos);
            double r2 = RANGE * RANGE;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (!player.level().hasChunk(centre.x + dx, centre.z + dz)) continue;
                    LevelChunk chunk = player.level().getChunk(centre.x + dx, centre.z + dz);
                    for (BlockEntity be : chunk.getBlockEntities().values()) {
                        if (be instanceof KineticBlockEntity k && k.getSpeed() != 0 && be.getBlockPos().distSqr(pos) <= r2) return true;
                    }
                }
            }
            return false;
        }
    }

    private CreateCompat() {}
}
