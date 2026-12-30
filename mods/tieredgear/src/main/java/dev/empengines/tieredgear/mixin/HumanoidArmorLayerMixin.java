package dev.empengines.tieredgear.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.empengines.tieredgear.client.ArmourTrims;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.armortrim.ArmorTrim;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Armour trims on Tiered Gear: cut where the plates are cut, and darker on plates of the trim's own metal. */
@Mixin(HumanoidArmorLayer.class)
public abstract class HumanoidArmorLayerMixin {
    @Shadow @Final private TextureAtlas armorTrimAtlas;

    @WrapOperation(method = "renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;FFFFFF)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/layers/HumanoidArmorLayer;renderTrim(Lnet/minecraft/core/Holder;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/item/armortrim/ArmorTrim;Lnet/minecraft/client/model/Model;Z)V"))
    private void tieredgear$trim(HumanoidArmorLayer<?, ?, ?> self, Holder<ArmorMaterial> material, PoseStack pose, MultiBufferSource buffers, int light,
                                 ArmorTrim trim, Model model, boolean inner, Operation<Void> original, @Local ItemStack stack) {
        Holder<ArmorMaterial> as = ArmourTrims.material(stack, material);
        ResourceLocation cut = ArmourTrims.cut(stack, inner, () -> armorTrimAtlas.getSprite(inner ? trim.innerTexture(as) : trim.outerTexture(as)));
        if (cut == null) original.call(self, as, pose, buffers, light, trim, model, inner);
        else model.renderToBuffer(pose, buffers.getBuffer(RenderType.armorCutoutNoCull(cut)), light, OverlayTexture.NO_OVERLAY);
    }
}
