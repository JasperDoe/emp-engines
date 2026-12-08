package dev.empengines.tieredfoundry.block.entity;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import dev.empengines.tieredfoundry.Config;
import dev.empengines.tieredfoundry.Registry;
import dev.empengines.tieredfoundry.block.AgitatorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * One agitator layer: a Create kinetic block on the vertical axis. Its stress impact follows its drum width
 * (config: agitator.stress1x1 / 3x3 / 5x5, per RPM), and is pushed to the network again whenever the controller
 * changes that width.
 */
public class AgitatorBlockEntity extends KineticBlockEntity {
    private int lastWidth = -1;

    public AgitatorBlockEntity(BlockPos pos, BlockState state) {
        super(Registry.AGITATOR_BE.get(), pos, state);
    }

    public int width() {
        return AgitatorBlock.width(getBlockState());
    }

    @Override
    public float calculateStressApplied() {
        int w = width();
        float impact = (float) Config.safe(w >= 5 ? Config.STRESS_5 : w >= 3 ? Config.STRESS_3 : Config.STRESS_1);
        this.lastStressApplied = impact;
        return impact;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide) return;
        int w = width();
        if (w != lastWidth) {
            boolean first = lastWidth < 0;
            lastWidth = w;
            if (!first && hasNetwork()) getOrCreateNetwork().updateStressFor(this, calculateStressApplied());
        }
    }

    /** The drum reaches past this block: draw it whenever any of it could be on screen. */
    public AABB renderBox() {
        double r = width() / 2.0;
        return new AABB(worldPosition).inflate(r, 0, r);
    }
}
