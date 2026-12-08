package dev.empengines.tieredfoundry.block;

import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.foundation.block.IBE;
import dev.empengines.tieredfoundry.Registry;
import dev.empengines.tieredfoundry.block.entity.AgitatorBlockEntity;
import dev.empengines.tieredfoundry.block.entity.ControllerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Foundry Agitator: one layer of the mixing drum that stands in the middle of a foundry's inside. Layers stack into a
 * column and pass rotation up and down like a shaft; the top one takes a shaft (or gearbox) from above.
 *
 * <p>SIZE is set by the controller: the largest odd square (1, 3 or 5) centred on this column that fits the inside.
 * The block itself is a slim hub; the drum of that size is drawn spinning by {@code AgitatorRenderer}.
 */
public class AgitatorBlock extends KineticBlock implements IBE<AgitatorBlockEntity> {
    public static final IntegerProperty SIZE = IntegerProperty.create("size", 1, 5);
    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 16, 14);

    public AgitatorBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(SIZE, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(SIZE);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return Direction.Axis.Y;
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face.getAxis() == Direction.Axis.Y;
    }

    /** A size change (set by the controller) is not a kinetic change: keep the network. */
    @Override
    protected boolean areStatesKineticallyEquivalent(BlockState oldState, BlockState newState) {
        return oldState.getBlock() == newState.getBlock();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;   // all drawn by the block entity renderer
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide) ControllerBlockEntity.Watch.changed(level, pos);
        super.onRemove(state, level, pos, newState, moved);
    }

    /** Drum width for a SIZE value: 1, 3 or 5 (2 and 4 never occur; drawn as the size below). */
    public static int width(BlockState state) {
        int s = state.hasProperty(SIZE) ? state.getValue(SIZE) : 1;
        return s >= 5 ? 5 : s >= 3 ? 3 : 1;
    }

    @Override
    public Class<AgitatorBlockEntity> getBlockEntityClass() {
        return AgitatorBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends AgitatorBlockEntity> getBlockEntityType() {
        return Registry.AGITATOR_BE.get();
    }
}
