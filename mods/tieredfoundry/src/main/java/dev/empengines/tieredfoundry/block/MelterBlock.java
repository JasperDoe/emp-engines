package dev.empengines.tieredfoundry.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Melter: a one-block foundry that sits on a Solid Fuel Heater. It shares the controller's block entity, menu and
 * melting code; the block entity sees it's a melter and forms on the heater below, with fewer slots, a small tank and
 * slower melting (config, melter section). Open-topped like a cauldron, so items thrown in drop into it and a tap on
 * any side pours from it.
 */
public class MelterBlock extends ControllerBlock {
    public static final MapCodec<MelterBlock> CODEC = simpleCodec(MelterBlock::new);
    /** A brick tub: 4 px floor, 2 px walls (the model in tools/foundry/gen.py matches). */
    private static final VoxelShape SHAPE = Shapes.join(Shapes.block(), Block.box(2, 4, 2, 14, 16, 14), BooleanOp.ONLY_FIRST);

    public MelterBlock(Properties p) {
        super(p);
    }

    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getInteractionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.block();
    }
}
