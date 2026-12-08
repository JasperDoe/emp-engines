package dev.empengines.engines.compat.mixin;

import dev.empengines.engines.Config;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Method;

/**
 * Research in a loot-only category (config research.lootOnlyCategories, e.g. the Armory's gun classes) can't be
 * researched at the Research Table: its Researched Blueprints are only found in chests. Using a found one still works.
 */
@Pseudo
@Mixin(targets = "dev.empengines.expresearch.menu.ResearchTableMenu", remap = false)
public abstract class ResearchLootOnlyMixin {
    private static Method emp_engines$node, emp_engines$category;

    @Inject(method = "tryResearch", at = @At("HEAD"), cancellable = true)
    private void emp_engines$lootOnly(ServerPlayer player, ResourceLocation id, CallbackInfo ci) {
        try {
            if (emp_engines$node == null) {
                emp_engines$node = Class.forName("dev.empengines.expresearch.research.ResearchRegistry").getMethod("node", ResourceLocation.class);
                emp_engines$category = Class.forName("dev.empengines.expresearch.research.ResearchNode").getMethod("category");
            }
            Object node = emp_engines$node.invoke(null, id);
            if (node == null) return;
            Object category = emp_engines$category.invoke(node);
            if (category != null && Config.LOOT_ONLY_RESEARCH.get().contains(category.toString())) {
                player.displayClientMessage(Component.translatable("message.emp_engines.research_loot_only"), true);
                ci.cancel();
            }
        } catch (Throwable t) {
            // EXP Research changed shape: leave the table alone
        }
    }
}
