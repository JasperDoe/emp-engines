package dev.empengines.engines.compat.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.empengines.engines.Config;
import dev.empengines.engines.EmpyreanEngines;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.EmptyMapItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;

/**
 * Map Atlases: adding to an atlas in the crafting grid counts every empty map or sheet of paper as one map. Here an
 * empty map counts as config atlas.emptyMapValue maps and anything in item tag emp_engines:atlas_paper as
 * atlas.paperValue, so exploring far needs far less crafting. (Paper is only taken at all with Map Atlases'
 * accept_paper_for_empty_maps on.)
 */
@Pseudo
@Mixin(targets = "pepjebs.mapatlases.item.recipe.MapAtlasesAddRecipe", remap = false)
public abstract class MapAtlasBulkMapsMixin {
    private static final TagKey<Item> PAPER = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(EmpyreanEngines.MODID, "atlas_paper"));

    @WrapOperation(method = "assemble(Lnet/minecraft/world/item/crafting/CraftingInput;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;",
            at = @At(value = "INVOKE", target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object emp_engines$bulkMaps(Map<Object, Object> counts, Object type, Object value, Operation<Object> original,
                                        @Local(ordinal = 1) ItemStack stack) {
        if (value instanceof Integer n) {
            int worth = 1;
            try {
                if (stack.getItem() instanceof EmptyMapItem) worth = Config.ATLAS_EMPTY_MAP.get();
                else if (stack.is(PAPER)) worth = Config.ATLAS_PAPER.get();
            } catch (IllegalStateException notLoaded) {
                // server config not loaded yet (a client preview before joining): count as Map Atlases does
            }
            value = n - 1 + Math.max(1, worth);
        }
        return original.call(counts, type, value);
    }
}
