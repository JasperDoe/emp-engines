package dev.empengines.tieredgear.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.empengines.tieredgear.gear.GearParts;
import dev.empengines.tieredgear.gear.GearStats;
import dev.empengines.tieredgear.item.GearArmorItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.neoforged.neoforge.client.NeoForgeRenderTypes;
import net.neoforged.neoforge.client.RenderTypeGroup;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.geometry.UnbakedGeometryHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Vanilla armour trims on Tiered Gear armour: worn (mixin.HumanoidArmorLayerMixin) and on the icon (GearLayerModel). */
public final class ArmourTrims {
    /**
     * The vanilla armour this piece counts as, so an iron trim on iron plates is the darker iron it is in vanilla:
     * its plates' metal, or its lining's when worn alone. Anything else keeps {@code own}.
     */
    public static Holder<ArmorMaterial> material(ItemStack stack, Holder<ArmorMaterial> own) {
        GearParts p = GearStats.parts(stack);
        if (p == null || !(stack.getItem() instanceof GearArmorItem)) return own;
        return switch (GearStats.liningOnly(stack) ? p.handle().getPath() : p.head().getPath()) {
            case "iron" -> ArmorMaterials.IRON;
            case "gold" -> ArmorMaterials.GOLD;
            case "diamond" -> ArmorMaterials.DIAMOND;
            case "netherite" -> ArmorMaterials.NETHERITE;
            default -> own;
        };
    }

    /** The trim's texture without the pixels its plates are cut short by, or null where it can be drawn whole. */
    public static @Nullable ResourceLocation cut(ItemStack stack, boolean inner, Supplier<TextureAtlasSprite> trim) {
        if (!(stack.getItem() instanceof GearArmorItem a) || !GearStats.isGear(stack) || GearStats.liningOnly(stack)) return null;
        GearArmorItem.Trim cut = a.plateTrim(stack, inner);
        return cut == GearArmorItem.Trim.NONE ? null : ArmourTextures.trimOverlay(trim.get(), GearArmorItem.plates(stack).worn().layer(inner), cut);
    }

    // ---- icons --------------------------------------------------------------------------------------------------

    /** One gear model's icons with trims on them: vanilla's trim icon for the piece, laid over whatever the stack shows. */
    static final class Icons {
        private final String piece;
        private final ModelState state;
        private final Map<ResourceLocation, BakedModel> overlays = new HashMap<>();
        private final Map<BakedModel, Map<ResourceLocation, BakedModel>> trimmed = new java.util.IdentityHashMap<>();

        Icons(String piece, ModelState state) {
            this.piece = piece;
            this.state = state;
        }

        BakedModel with(BakedModel model, ItemStack stack) {
            ArmorTrim trim = stack.get(DataComponents.TRIM);
            if (trim == null || model == null || !(stack.getItem() instanceof GearArmorItem a)) return model;
            var m = trim.material().value();
            String colour = m.overrideArmorMaterials().getOrDefault(material(stack, a.getMaterial()), m.assetName());
            ResourceLocation id = ResourceLocation.withDefaultNamespace("trims/items/" + piece + "_trim_" + colour);
            BakedModel overlay = overlays.computeIfAbsent(id, this::bake);
            if (overlay == null) return model;
            return trimmed.computeIfAbsent(model, k -> new HashMap<>()).computeIfAbsent(id, k -> new Trimmed(model, overlay));
        }

        /** Null for a trim material without an icon in the atlas (another mod's). */
        private @Nullable BakedModel bake(ResourceLocation id) {
            TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(id);
            if (sprite.contents().name().equals(MissingTextureAtlasSprite.getLocation())) return null;
            var types = new RenderTypeGroup(RenderType.translucent(), NeoForgeRenderTypes.ITEM_UNSORTED_TRANSLUCENT.get());
            var b = new SimpleBakedModel.Builder(false, false, false, net.minecraft.client.renderer.block.model.ItemTransforms.NO_TRANSFORMS, ItemOverrides.EMPTY).particle(sprite);
            for (var q : UnbakedGeometryHelper.bakeElements(GearLayerModel.overlay(sprite.contents()), $ -> sprite, state)) b.addUnculledFace(q);
            return b.build(types);
        }
    }

    private static final class Trimmed extends BakedModelWrapper<BakedModel> {
        private final BakedModel overlay;

        Trimmed(BakedModel model, BakedModel overlay) {
            super(model);
            this.overlay = overlay;
        }

        @Override
        public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean leftHand) {
            BakedModel m = originalModel.applyTransform(context, pose, leftHand);
            return m == originalModel ? this : new Trimmed(m, overlay);
        }

        @Override
        public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
            List<BakedModel> out = new ArrayList<>(originalModel.getRenderPasses(stack, fabulous));
            out.add(overlay);
            return out;
        }
    }

    private ArmourTrims() {}
}
