package dev.empengines.tieredfoundry.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A vanilla cauldron that a tap is pouring molten metal into. It casts like the old casting basin (blocks, fire
 * bricks...): the metal cools into the result, which is taken by hand or pulled out by a hopper below, and then it
 * turns back into a plain cauldron. Looks and drops like a cauldron; never placed by a player.
 */
public class MoltenCauldronBlock extends CastingBlock {
    // vanilla's cauldron shape: a box hollowed out above y 4, with the leg cut-outs underneath
    private static final VoxelShape INSIDE = box(2, 4, 2, 14, 16, 14);
    private static final VoxelShape SHAPE = Shapes.join(Shapes.block(),
            Shapes.or(box(0, 0, 4, 16, 3, 12), box(4, 0, 0, 12, 3, 16), box(2, 0, 2, 14, 3, 14), INSIDE), BooleanOp.ONLY_FIRST);

    public MoltenCauldronBlock(Properties p) {
        super(true, p);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getInteractionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return INSIDE;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(Items.CAULDRON);
    }
}
