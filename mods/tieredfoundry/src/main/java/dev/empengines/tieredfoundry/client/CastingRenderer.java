package dev.empengines.tieredfoundry.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.empengines.tieredfoundry.block.entity.CastingBlockEntity;
import dev.empengines.tieredfoundry.item.CastItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Shows the cast, the poured metal and the cooled result on casting tables and in cauldrons. While a full pour cools,
 * its result is drawn under the metal and the metal fades and darkens into it.
 */
public class CastingRenderer implements BlockEntityRenderer<CastingBlockEntity> {
    public CastingRenderer(BlockEntityRendererProvider.Context ctx) {}

    // The table's tray is at y 15 (rim to 16). A cast lies in it as a flat item, 1/16 thick at the item's 0.875 scale,
    // centred at 15.5: its solid parts cover 15.06..15.94. The metal rises from 15.08 to 15.9, so it never shows over
    // the cast itself, only through the cast's cut-out shape. The result is drawn with the cast's exact transform (its
    // hole is the result's own silhouette, pixel for pixel), sunk a little so its top sits just under the metal's.
    private static final float CAST_Y = 15.5F / 16, METAL_BOTTOM = 15.08F / 16, METAL_TOP = 15.9F / 16;
    private static final float RESULT_Y = CAST_Y - 0.08F / 16;
    private static final Direction[] FACES = {null, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    @Override
    public void render(CastingBlockEntity be, float partial, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
        boolean basin = be.basin();
        ItemStack cast = be.cast();
        if (!basin && !cast.isEmpty()) flat(cast, CAST_Y, null, ps, buffers, light, overlay, be);

        FluidStack fluid = be.fluid();
        float cooling = be.cooling(partial);
        // what to draw as the result: the finished output, or what the full pour is turning into
        // (not over a plain item being cast over: that item is still there until the pour sets)
        boolean blend = basin || cast.getItem() instanceof CastItem;
        ItemStack out = be.output();
        if (out.isEmpty() && cooling > 0 && blend) out = be.pending();
        if (!out.isEmpty()) {
            if (basin) block(out, ps, buffers, light, overlay, be);
            else flat(out, RESULT_Y, CastFit.get(CastItem.patternOf(cast)), ps, buffers, light, overlay, be);
        }

        if (fluid.isEmpty() || be.need() <= 0) return;
        float fill = Math.min(1F, fluid.getAmount() / (float) be.need());
        // cooling: hold fully molten for the first 15%, then fade out and darken towards the solid result
        float k = blend ? Mth.clamp((cooling - 0.15F) / 0.85F, 0, 1) : 0;
        k = k * k * (3 - 2 * k);
        float alpha = 1 - k, shade = 1 - 0.45F * k;
        if (alpha <= 0.01F) return;
        var vc = buffers.getBuffer(RenderType.translucent());
        int lit = LightTexture.FULL_BRIGHT;
        if (basin) {
            FluidDraw.top(ps.last(), vc, fluid, 2 / 16F, 2 / 16F, 14 / 16F, 14 / 16F, (4 + 11.8F * fill) / 16F, lit, alpha, shade);
        } else if (cast.getItem() instanceof CastItem) {
            // inside the mould: under the cast's surface, seen through its cut-out
            FluidDraw.top(ps.last(), vc, fluid, 1 / 16F, 1 / 16F, 15 / 16F, 15 / 16F, METAL_BOTTOM + (METAL_TOP - METAL_BOTTOM) * fill, lit, alpha, shade);
        } else {
            // poured over a plain item (gold making a cast, Silent Gear coating): a layer over it
            FluidDraw.top(ps.last(), vc, fluid, 1 / 16F, 1 / 16F, 15 / 16F, 15 / 16F, (15.95F + 0.04F * fill) / 16F, lit, alpha, shade);
        }
    }

    /**
     * A flat item lying in the tray: the cast, and the result in it (same transform, so the two line up). {@code fit}
     * moves/shrinks the result to where the cast's hole was moved (see {@link CastFit}), or is null.
     */
    private static void flat(ItemStack stack, float y, float[] fit, PoseStack ps, MultiBufferSource buffers, int light, int overlay, CastingBlockEntity be) {
        ps.pushPose();
        ps.translate(0.5, y, 0.5);
        ps.mulPose(Axis.XP.rotationDegrees(-90));
        ps.scale(0.875F, 0.875F, 0.875F);
        var ir = Minecraft.getInstance().getItemRenderer();
        BakedModel model = ir.getModel(stack, be.getLevel(), null, 0);
        if (fit != null || hasMarker(model)) unmarked(stack, model, fit, ps, buffers, light, overlay);
        else ir.render(stack, ItemDisplayContext.FIXED, false, ps, buffers, light, overlay, model);
        ps.popPose();
    }

    /** Silent Gear parts carry a "Part" label layer (item/part_marker): fine in a slot, wrong on a cooled casting. */
    private static boolean isMarker(BakedQuad q) {
        return q.getSprite().contents().name().getPath().equals("item/part_marker");
    }

    private static boolean hasMarker(BakedModel model) {
        RandomSource r = RandomSource.create(42);
        for (Direction d : FACES) {
            r.setSeed(42);
            for (BakedQuad q : model.getQuads(null, d, r)) if (isMarker(q)) return true;
        }
        return false;
    }

    /** Draws a plain generated item model as ItemRenderer would, minus the part marker quads, optionally moved to a fit. */
    private static void unmarked(ItemStack stack, BakedModel model, float[] fit, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
        model = model.applyTransform(ItemDisplayContext.FIXED, ps, false);
        ps.translate(-0.5F, -0.5F, -0.5F);
        if (fit != null) {
            // in model space a texture pixel (u, v) sits at x = u/16, y = 1 - v/16: map u -> s*u + dx, v -> s*v + dy
            float s = fit[0];
            ps.translate(fit[1] / 16F, (1 - s) - fit[2] / 16F, 0);
            ps.scale(s, s, 1);
        }
        VertexConsumer vc = buffers.getBuffer(Sheets.translucentItemSheet());
        var colors = Minecraft.getInstance().getItemColors();
        RandomSource r = RandomSource.create(42);
        for (Direction d : FACES) {
            r.setSeed(42);
            for (BakedQuad q : model.getQuads(null, d, r)) {
                if (isMarker(q)) continue;
                float red = 1, green = 1, blue = 1, alpha = 1;
                if (q.isTinted()) {
                    int c = colors.getColor(stack, q.getTintIndex());
                    int a = c >>> 24;
                    alpha = a == 0 ? 1 : a / 255F;
                    red = (c >> 16 & 255) / 255F; green = (c >> 8 & 255) / 255F; blue = (c & 255) / 255F;
                }
                vc.putBulkData(ps.last(), q, red, green, blue, alpha, light, overlay);
            }
        }
    }

    private static void block(ItemStack stack, PoseStack ps, MultiBufferSource buffers, int light, int overlay, CastingBlockEntity be) {
        ps.pushPose();
        ps.translate(0.5, stack.getItem() instanceof BlockItem ? 0.62 : 0.3, 0.5);
        if (!(stack.getItem() instanceof BlockItem)) ps.mulPose(Axis.XP.rotationDegrees(-90));
        float s = stack.getItem() instanceof BlockItem ? 1.45F : 0.75F;
        ps.scale(s, s, s);
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, light, overlay, ps, buffers, be.getLevel(), 0);
        ps.popPose();
    }
}
