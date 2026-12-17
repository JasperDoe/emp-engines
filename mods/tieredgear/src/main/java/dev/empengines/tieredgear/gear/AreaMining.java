package dev.empengines.tieredgear.gear;

import dev.empengines.tieredgear.Config;
import dev.empengines.tieredgear.TieredGear;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Area tools. Breaking a block with a hammer or excavator also breaks the square around it, facing the player; a saw
 * fells every log connected to the one cut (blocks in {@code #tieredgear:saw_fells}), up to the config cap. Sneaking
 * breaks only the one block (config areaSneakSingle). Only blocks the tool is meant for and can harvest are broken, and never one harder than the block
 * mined. Each is broken through vanilla's own block breaking, so claims, drops, durability (config durabilityPerBlock,
 * set on the tool) and gear XP all apply per block. Fake players (Deployers and the like) mine one block.
 */
@EventBusSubscriber(modid = TieredGear.MODID)
public final class AreaMining {
    public static final TagKey<Block> SAW_FELLS = BlockTags.create(TieredGear.id("saw_fells"));
    private static final ThreadLocal<Boolean> BUSY = ThreadLocal.withInitial(() -> false);

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void broke(BlockEvent.BreakEvent e) {
        if (e.isCanceled() || BUSY.get()) return;
        if (!(e.getPlayer() instanceof ServerPlayer player) || player instanceof FakePlayer) return;
        if (!(e.getLevel() instanceof Level level)) return;
        if (player.isShiftKeyDown() && Config.AREA_SNEAK_SINGLE.get()) return;
        ItemStack stack = player.getMainHandItem();
        GearType type = GearStats.type(stack);
        if (type == null || type.area() == GearType.Area.NONE || !GearStats.isGear(stack) || GearStats.broken(stack)) return;
        BlockState state = e.getState();
        if (!stack.isCorrectToolForDrops(state)) return;

        List<BlockPos> targets = type.area() == GearType.Area.SQUARE
                ? square(player, level, e.getPos(), state, type, stack)
                : tree(level, e.getPos(), state);
        if (targets.isEmpty()) return;
        BUSY.set(true);
        try {
            for (BlockPos p : targets) {
                if (GearStats.broken(stack) || player.getMainHandItem() != stack) break;
                player.gameMode.destroyBlock(p);
            }
        } finally {
            BUSY.set(false);
        }
    }

    /** The square around the mined block, facing the player; same rules as the block itself. */
    private static List<BlockPos> square(ServerPlayer player, Level level, BlockPos origin, BlockState state, GearType type, ItemStack stack) {
        int r = type.radius();
        if (r <= 0) return List.of();
        HitResult hit = player.pick(player.blockInteractionRange(), 1.0F, false);
        Direction face = hit instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK && b.getBlockPos().equals(origin)
                ? b.getDirection() : Direction.orderedByNearest(player)[0].getOpposite();
        float hardness = state.getDestroySpeed(level, origin);
        List<BlockPos> out = new ArrayList<>();
        for (int a = -r; a <= r; a++) {
            for (int b = -r; b <= r; b++) {
                if (a == 0 && b == 0) continue;
                BlockPos p = switch (face.getAxis()) {
                    case X -> origin.offset(0, a, b);
                    case Y -> origin.offset(a, 0, b);
                    case Z -> origin.offset(a, b, 0);
                };
                BlockState s = level.getBlockState(p);
                if (s.isAir() || !s.is(type.mineable()) || !stack.isCorrectToolForDrops(s)) continue;
                float h = s.getDestroySpeed(level, p);
                if (h < 0 || h > hardness) continue;
                out.add(p);
            }
        }
        return out;
    }

    /** Every #tieredgear:saw_fells block connected to the one cut (diagonals too), nearest first, up to the cap. */
    private static List<BlockPos> tree(Level level, BlockPos origin, BlockState state) {
        if (!state.is(SAW_FELLS)) return List.of();
        int cap = Config.SAW_MAX_LOGS.get() - 1;   // the cut log counts
        List<BlockPos> out = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.add(origin);
        queue.add(origin);
        while (!queue.isEmpty() && out.size() < cap) {
            BlockPos at = queue.poll();
            for (BlockPos n : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
                if (out.size() >= cap) break;
                BlockPos p = n.immutable();
                if (!seen.add(p) || !level.getBlockState(p).is(SAW_FELLS)) continue;
                out.add(p);
                queue.add(p);
            }
        }
        return out;
    }

    private AreaMining() {}
}
