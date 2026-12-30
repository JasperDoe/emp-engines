package dev.empengines.tieredgear.client;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BlockElement;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockFaceUV;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.NeoForgeRenderTypes;
import net.neoforged.neoforge.client.RenderTypeGroup;
import net.neoforged.neoforge.client.model.CompositeModel;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;
import net.neoforged.neoforge.client.model.geometry.UnbakedGeometryHelper;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.EnumMap;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import java.util.Map;
import java.util.function.Function;

/**
 * Layered gear models ({@code "loader": "tieredgear:gear_layers"}, textures layer0, layer1, ...), like vanilla's
 * item/generated but without z-fighting. Vanilla draws every layer's front and back over the whole 16x16 at the same
 * depth, so where two layers both have a pixel (the handle under the head, say) the two faces fight and the wrong part
 * shows at some angles. Here each pixel belongs to the highest layer that has it: a layer's front and back are drawn
 * only on its own pixels that no higher layer covers, and side faces only on the outer edge of the whole tool. The
 * textures are used as they are. Tint index = layer index, as before.
 * <p>{@code "lining_icons": {"<material>": "<model>"}} swaps in another model for a stack whose lining (handle) is
 * that material ("variants": keyed "&lt;head&gt;|&lt;handle&gt;", for plated armour by plates and lining), unless one of the model's own overrides applies: a lining worn alone shown as its vanilla armour
 * icon (leather; wool as a knitted one), or plated armour's chain lining in chainmail's grid.
 */
public class GearLayerModel implements IUnbakedGeometry<GearLayerModel> {
    /** Variant model by "head|handle" material, or by the handle (lining) material alone. */
    private final Map<String, ResourceLocation> liningIcons;
    /** Tint index per layer (default: the layer's own index); -1 untinted. */
    private final int[] tints;

    /** "trim": the armour piece whose vanilla trim icon goes on top of a trimmed stack, or null. */
    private final String trim;

    public GearLayerModel(Map<String, ResourceLocation> liningIcons, int[] tints, String trim) {
        this.trim = trim;
        this.liningIcons = liningIcons;
        this.tints = tints;
    }

    @Override
    public void resolveParents(Function<ResourceLocation, net.minecraft.client.resources.model.UnbakedModel> modelGetter, IGeometryBakingContext context) {
        for (ResourceLocation m : liningIcons.values()) modelGetter.apply(m).resolveParents(modelGetter);
    }

    @Override
    public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> spriteGetter,
                           ModelState modelState, ItemOverrides overrides) {
        if (!liningIcons.isEmpty()) {
            Map<String, BakedModel> variants = new java.util.HashMap<>();
            for (var e : liningIcons.entrySet()) variants.put(e.getKey(), baker.bake(e.getValue(), modelState));
            ItemOverrides inner = overrides;
            ArmourTrims.Icons trims = trim == null ? null : new ArmourTrims.Icons(trim, modelState);
            overrides = new ItemOverrides() {
                @Override
                public BakedModel resolve(BakedModel model, net.minecraft.world.item.ItemStack stack, net.minecraft.client.multiplayer.ClientLevel level,
                                          net.minecraft.world.entity.LivingEntity entity, int seed) {
                    BakedModel shown = pick(model, stack, level, entity, seed);
                    return trims == null ? shown : trims.with(shown, stack);
                }

                private BakedModel pick(BakedModel model, net.minecraft.world.item.ItemStack stack, net.minecraft.client.multiplayer.ClientLevel level,
                                          net.minecraft.world.entity.LivingEntity entity, int seed) {
                    BakedModel o = inner.resolve(model, stack, level, entity, seed);   // the model's own overrides first (worn alone)
                    if (o == null) return null;
                    if (o != model) return o.getOverrides().resolve(o, stack, level, entity, seed);   // that model may swap by lining too
                    var parts = dev.empengines.tieredgear.gear.GearStats.parts(stack);
                    BakedModel v = parts == null ? null : variants.get(parts.head() + "|" + parts.handle());
                    if (v == null && parts != null) v = variants.get(parts.handle().toString());
                    return v != null ? v : model;
                }
            };
        }
        List<TextureAtlasSprite> sprites = new ArrayList<>();
        for (int i = 0; context.hasMaterial("layer" + i); i++) sprites.add(spriteGetter.apply(context.getMaterial("layer" + i)));
        TextureAtlasSprite particle = spriteGetter.apply(context.hasMaterial("particle") ? context.getMaterial("particle") : context.getMaterial("layer0"));
        var rootTransform = context.getRootTransform();
        if (!rootTransform.isIdentity()) modelState = UnbakedGeometryHelper.composeRootTransformIntoModelState(modelState, rootTransform);

        int size = 16;
        List<BitSet> opaque = new ArrayList<>();
        BitSet union = new BitSet(size * size);
        for (int i = 0; i < sprites.size(); i++) {
            BitSet bits = opaquePixels(sprites.get(i).contents(), size);
            // "mask<i>": the layer shows only where the mask texture is opaque (a vanilla icon cut to a part's shape)
            if (context.hasMaterial("mask" + i)) bits.and(opaquePixels(spriteGetter.apply(context.getMaterial("mask" + i)).contents(), size));
            opaque.add(bits);
            union.or(bits);
        }

        var renderTypes = new RenderTypeGroup(RenderType.translucent(), NeoForgeRenderTypes.ITEM_UNSORTED_TRANSLUCENT.get());
        CompositeModel.Baked.Builder builder = CompositeModel.Baked.builder(context, particle, overrides, context.getTransforms());
        for (int i = 0; i < sprites.size(); i++) {
            BitSet visible = (BitSet) opaque.get(i).clone();
            for (int j = i + 1; j < sprites.size(); j++) visible.andNot(opaque.get(j));
            TextureAtlasSprite sprite = sprites.get(i);
            List<BlockElement> elements = elements(i, i < tints.length ? tints[i] : i, visible, union, size);
            ClientHooks.fixItemModelSeams(elements, sprite);
            builder.addQuads(renderTypes, UnbakedGeometryHelper.bakeElements(elements, $ -> sprite, modelState));
        }
        return builder.build();
    }

    /** Pixels opaque in any frame, on a size x size grid (a larger texture is sampled down). */
    private static BitSet opaquePixels(SpriteContents c, int size) {
        BitSet bits = new BitSet(size * size);
        int w = c.width(), h = c.height();
        c.getUniqueFrames().forEach(frame -> {
            for (int x = 0; x < w; x++)
                for (int y = 0; y < h; y++)
                    if (!c.isTransparent(frame, x, y)) bits.set(x * size / w + (y * size / h) * size);
        });
        return bits;
    }

    private static Map<Direction, BlockElementFace> face(Direction d, int layer, int tint, float[] uv) {
        Map<Direction, BlockElementFace> m = new EnumMap<>(Direction.class);
        m.put(d, new BlockElementFace(null, tint, "layer" + layer, new BlockFaceUV(uv, 0)));
        return m;
    }

    /** A texture's own pixels as a thin layer just proud of the icon's front and back. */
    static List<BlockElement> overlay(SpriteContents c) {
        BitSet bits = opaquePixels(c, 16);
        List<BlockElement> out = elements(0, -1, bits, bits, 16);
        for (BlockElement e : out) {
            e.from.z -= 0.02F;
            e.to.z += 0.02F;
        }
        return out;
    }

    /** Front and back over this layer's visible pixels (merged into rectangles); sides only on the tool's outline. */
    private static List<BlockElement> elements(int layer, int tint, BitSet visible, BitSet union, int n) {
        List<BlockElement> out = new ArrayList<>();
        BitSet todo = (BitSet) visible.clone();
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                if (!todo.get(x + y * n)) continue;
                int x1 = x;
                while (x1 + 1 < n && todo.get(x1 + 1 + y * n)) x1++;
                int y1 = y;
                grow:
                while (y1 + 1 < n) {
                    for (int i = x; i <= x1; i++) if (!todo.get(i + (y1 + 1) * n)) break grow;
                    y1++;
                }
                for (int j = y; j <= y1; j++) for (int i = x; i <= x1; i++) todo.clear(i + j * n);
                float fx0 = x * 16f / n, fx1 = (x1 + 1) * 16f / n, fy0 = y * 16f / n, fy1 = (y1 + 1) * 16f / n;
                Map<Direction, BlockElementFace> faces = new EnumMap<>(Direction.class);
                faces.put(Direction.SOUTH, new BlockElementFace(null, tint, "layer" + layer, new BlockFaceUV(new float[]{fx0, fy0, fx1, fy1}, 0)));
                faces.put(Direction.NORTH, new BlockElementFace(null, tint, "layer" + layer, new BlockFaceUV(new float[]{fx1, fy0, fx0, fy1}, 0)));
                out.add(new BlockElement(new Vector3f(fx0, 16 - fy1, 7.5F), new Vector3f(fx1, 16 - fy0, 8.5F), faces, null, true));
            }
        }
        float p = 16f / n;
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                if (!visible.get(x + y * n)) continue;
                float px0 = x * p, px1 = (x + 1) * p, top = 16 - y * p, bottom = 16 - (y + 1) * p;
                float[] uv = {px0, y * p, px1, (y + 1) * p};
                if (y == 0 || !union.get(x + (y - 1) * n))
                    out.add(new BlockElement(new Vector3f(px0, top, 7.5F), new Vector3f(px1, top, 8.5F), face(Direction.UP, layer, tint, uv.clone()), null, true));
                if (y == n - 1 || !union.get(x + (y + 1) * n))
                    out.add(new BlockElement(new Vector3f(px0, bottom, 7.5F), new Vector3f(px1, bottom, 8.5F), face(Direction.DOWN, layer, tint, uv.clone()), null, true));
                if (x == 0 || !union.get(x - 1 + y * n))
                    out.add(new BlockElement(new Vector3f(px0, bottom, 7.5F), new Vector3f(px0, top, 8.5F), face(Direction.WEST, layer, tint, uv.clone()), null, true));
                if (x == n - 1 || !union.get(x + 1 + y * n))
                    out.add(new BlockElement(new Vector3f(px1, bottom, 7.5F), new Vector3f(px1, top, 8.5F), face(Direction.EAST, layer, tint, uv.clone()), null, true));
            }
        }
        return out;
    }

    public static final class Loader implements IGeometryLoader<GearLayerModel> {
        public static final Loader INSTANCE = new Loader();

        @Override
        public GearLayerModel read(JsonObject json, JsonDeserializationContext ctx) {
            Map<String, ResourceLocation> icons = new java.util.HashMap<>();
            for (String key : new String[]{"lining_icons", "variants"})
                if (json.has(key))
                    for (var e : json.getAsJsonObject(key).entrySet())
                        icons.put(e.getKey(), ResourceLocation.parse(e.getValue().getAsString()));
            int[] tints = new int[0];
            if (json.has("tints")) {
                var a = json.getAsJsonArray("tints");
                tints = new int[a.size()];
                for (int i = 0; i < tints.length; i++) tints[i] = a.get(i).getAsInt();
            }
            return new GearLayerModel(icons, tints, json.has("trim") ? json.get("trim").getAsString() : null);
        }
    }
}
