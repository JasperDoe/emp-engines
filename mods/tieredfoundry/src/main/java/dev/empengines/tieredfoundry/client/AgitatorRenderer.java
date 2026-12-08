package dev.empengines.tieredfoundry.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import dev.empengines.tieredfoundry.TieredFoundry;
import dev.empengines.tieredfoundry.block.AgitatorBlock;
import dev.empengines.tieredfoundry.block.entity.AgitatorBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Spins an agitator layer's part of the whisk (models/block/agitator/agitator_N_PART, OBJs made by
 * tools/art/agitator.py) about the vertical axis at the layer's kinetic speed. The column draws one big mixer whisk:
 * the top layer has the loops' top bars, the bottom layer their bottom bars, the layers between the upright wires.
 * The whisk is drawn for the layer's SIZE, so it reaches past its own block.
 */
public class AgitatorRenderer implements BlockEntityRenderer<AgitatorBlockEntity> {
    private static final int[] SIZES = {1, 3, 5};
    private static final String[] PARTS = {"single", "top", "middle", "bottom"};
    /** [size index][part index] */
    private static final ModelResourceLocation[][] MODELS = new ModelResourceLocation[SIZES.length][PARTS.length];

    static {
        for (int i = 0; i < SIZES.length; i++)
            for (int j = 0; j < PARTS.length; j++)
                MODELS[i][j] = ModelResourceLocation.standalone(TieredFoundry.id("block/agitator/agitator_" + SIZES[i] + "_" + PARTS[j]));
    }

    public AgitatorRenderer(BlockEntityRendererProvider.Context ctx) {}

    /** The drum models are not used by any block state, so they have to be asked for. */
    public static void registerModels(ModelEvent.RegisterAdditional e) {
        for (ModelResourceLocation[] size : MODELS) for (ModelResourceLocation m : size) e.register(m);
    }

    @Override
    public void render(AgitatorBlockEntity be, float partial, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
        int w = be.width();
        boolean above = be.getLevel() != null && be.getLevel().getBlockState(be.getBlockPos().above()).getBlock() instanceof AgitatorBlock;
        boolean below = be.getLevel() != null && be.getLevel().getBlockState(be.getBlockPos().below()).getBlock() instanceof AgitatorBlock;
        int part = above ? (below ? 2 : 3) : (below ? 1 : 0);
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(MODELS[w >= 5 ? 2 : w >= 3 ? 1 : 0][part]);
        float angle = KineticBlockEntityRenderer.getAngleForBe(be, be.getBlockPos(), Direction.Axis.Y);   // radians
        ps.pushPose();
        ps.translate(0.5, 0, 0.5);
        ps.mulPose(Axis.YP.rotation(angle));
        ps.translate(-0.5, 0, -0.5);
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(ps.last(), buffers.getBuffer(RenderType.cutout()),
                be.getBlockState(), model, 1F, 1F, 1F, light, overlay, ModelData.EMPTY, RenderType.cutout());
        ps.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(AgitatorBlockEntity be) {
        return be.renderBox();
    }
}
