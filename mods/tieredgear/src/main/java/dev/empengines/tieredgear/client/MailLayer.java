package dev.empengines.tieredgear.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.empengines.tieredgear.TieredGear;
import dev.empengines.tieredgear.data.GearMaterial;
import dev.empengines.tieredgear.gear.GearStats;
import dev.empengines.tieredgear.gear.GearType;
import dev.empengines.tieredgear.item.GearArmorItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The mail under a plated chestplate, drawn as its own model: slimmer than the plates and starting higher, so it
 * shows as a skirt under the chest plate and cuffs under the sleeves. The boxes come from
 * assets/tieredgear/mail_model.json (written by tools/tieredgear/armour_art.py from the Blockbench model), each on the
 * body or an arm of the wearer's model so it moves with it. The texture is the lining's look under plates
 * ({@code under}: its "_model" texture, recoloured by its palette), tinted like the lining layer.
 */
public class MailLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    private record Box(String part, float x, float y, float z, float w, float h, float d, float inflate, int u, int v, boolean mirror) {}

    private record Shape(List<Box> boxes, float texW, float texH) {}

    private static final ResourceLocation MAIL_SHAPE = TieredGear.id("mail_model");
    private static final java.util.Map<ResourceLocation, Shape> SHAPES = new java.util.concurrent.ConcurrentHashMap<>();
    /** Whether a lining look has a mail-model texture; one without (leather) is worn as its vanilla layer instead. */
    private static final java.util.Map<ResourceLocation, Boolean> HAS_MODEL = new java.util.concurrent.ConcurrentHashMap<>();

    public MailLayer(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (entity.isInvisible()) return;
        ItemStack chest = entity.getItemBySlot(EquipmentSlot.CHEST);
        if (!(chest.getItem() instanceof GearArmorItem a) || a.gearType() != GearType.CHESTPLATE
                || !GearStats.isGear(chest) || GearStats.liningOnly(chest)) return;
        GearMaterial.Lining lining = GearArmorItem.lining(chest);
        GearMaterial.Worn under = lining == null ? GearMaterial.Worn.MAIL : lining.under();
        // a lining with its own shape (leather) is its worn texture on those boxes; otherwise the mail model and texture
        Shape shape = SHAPES.computeIfAbsent(under.shape().orElse(MAIL_SHAPE), MailLayer::load);
        if (shape.boxes.isEmpty()) return;
        ResourceLocation texture;
        if (under.shape().isPresent()) texture = ArmourTextures.get(under.layer(false), GearArmorItem.Trim.NONE, under.palette());
        else {
            if (!HAS_MODEL.computeIfAbsent(under.model(), t -> Minecraft.getInstance().getResourceManager().getResource(t).isPresent())) return;
            texture = ArmourTextures.get(under.model(), GearArmorItem.Trim.NONE, under.palette());
        }
        int colour = ClientSetup.liningTint(chest);
        VertexConsumer vc = buffers.getBuffer(RenderType.armorCutoutNoCull(texture));
        M model = getParentModel();
        for (Box b : shape.boxes) {
            ModelPart part = switch (b.part) {
                case "body" -> model.body;
                case "right_arm" -> model.rightArm;
                case "left_arm" -> model.leftArm;
                default -> null;
            };
            if (part == null || !part.visible) continue;
            pose.pushPose();
            part.translateAndRotate(pose);
            box(pose.last(), vc, b, light, colour, shape.texW, shape.texH);
            pose.popPose();
        }
    }

    /** One box, built the way vanilla builds a model part's cube (ModelPart.Cube), UVs on whole pixels like Blockbench. */
    private static void box(PoseStack.Pose pose, VertexConsumer vc, Box b, int light, int colour, float texW, float texH) {
        float x = b.x - b.inflate, y = b.y - b.inflate, z = b.z - b.inflate;
        float f = b.x + b.w + b.inflate, g = b.y + b.h + b.inflate, h = b.z + b.d + b.inflate;
        if (b.mirror) { float t = f; f = x; x = t; }
        float[][] v = {{x, y, z}, {f, y, z}, {f, g, z}, {x, g, z}, {x, y, h}, {f, y, h}, {f, g, h}, {x, g, h}};
        int w = (int) b.w, hh = (int) b.h, d = (int) b.d;
        float u0 = b.u, u1 = b.u + d, u2 = b.u + d + w, u3 = b.u + d + w + w, u4 = b.u + d + w + d, u5 = b.u + d + w + d + w;
        float v0 = b.v, v1 = b.v + d, v2 = b.v + d + hh;
        quad(pose, vc, v, new int[]{5, 4, 0, 1}, u1, v0, u2, v1, 0, -1, 0, b.mirror, light, colour, texW, texH);   // down
        quad(pose, vc, v, new int[]{2, 3, 7, 6}, u2, v1, u3, v0, 0, 1, 0, b.mirror, light, colour, texW, texH);    // up
        quad(pose, vc, v, new int[]{0, 4, 7, 3}, u0, v1, u1, v2, -1, 0, 0, b.mirror, light, colour, texW, texH);   // west
        quad(pose, vc, v, new int[]{1, 0, 3, 2}, u1, v1, u2, v2, 0, 0, -1, b.mirror, light, colour, texW, texH);   // north
        quad(pose, vc, v, new int[]{5, 1, 2, 6}, u2, v1, u4, v2, 1, 0, 0, b.mirror, light, colour, texW, texH);    // east
        quad(pose, vc, v, new int[]{4, 5, 6, 7}, u4, v1, u5, v2, 0, 0, 1, b.mirror, light, colour, texW, texH);    // south
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer vc, float[][] v, int[] idx, float ua, float va, float ub, float vb,
                             float nx, float ny, float nz, boolean mirror, int light, int colour, float texW, float texH) {
        float[][] uv = {{ub, va}, {ua, va}, {ua, vb}, {ub, vb}};
        int[] order = mirror ? new int[]{3, 2, 1, 0} : new int[]{0, 1, 2, 3};
        if (mirror) nx = -nx;
        for (int i : order) {
            float[] p = v[idx[i]];
            vc.addVertex(pose, p[0] / 16F, p[1] / 16F, p[2] / 16F).setColor(colour)
                    .setUv(uv[i][0] / texW, uv[i][1] / texH).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                    .setNormal(pose, nx, ny, nz);
        }
    }

    private static Shape load(ResourceLocation id) {
        List<Box> out = new ArrayList<>();
        float texW = 64, texH = 64;
        Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(id.withSuffix(".json"));
        if (res.isPresent()) {
            try (InputStreamReader r = new InputStreamReader(res.get().open(), StandardCharsets.UTF_8)) {
                JsonObject root = JsonParser.parseReader(r).getAsJsonObject();
                JsonArray size = root.getAsJsonArray("texture_size");
                texW = size.get(0).getAsFloat();
                texH = size.get(1).getAsFloat();
                for (JsonElement e : root.getAsJsonArray("boxes")) {
                    JsonObject o = e.getAsJsonObject();
                    JsonArray from = o.getAsJsonArray("from"), sz = o.getAsJsonArray("size"), uv = o.getAsJsonArray("uv");
                    out.add(new Box(o.get("part").getAsString(), from.get(0).getAsFloat(), from.get(1).getAsFloat(), from.get(2).getAsFloat(),
                            sz.get(0).getAsFloat(), sz.get(1).getAsFloat(), sz.get(2).getAsFloat(), o.get("inflate").getAsFloat(),
                            uv.get(0).getAsInt(), uv.get(1).getAsInt(), o.has("mirror") && o.get("mirror").getAsBoolean()));
                }
            } catch (Exception e) {
                TieredGear.LOGGER.warn("Tiered Gear: bad shape {}: {}", id, e.toString());
            }
        }
        return new Shape(out, texW, texH);
    }

    /** Resource reload: read the model again. */
    public static void clear() {
        SHAPES.clear();
        HAS_MODEL.clear();
    }
}
