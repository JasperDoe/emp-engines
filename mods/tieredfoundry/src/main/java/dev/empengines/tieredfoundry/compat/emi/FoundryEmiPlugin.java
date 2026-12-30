package dev.empengines.tieredfoundry.compat.emi;

import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.recipe.EmiInfoRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import dev.empengines.tieredfoundry.Config;
import dev.empengines.tieredfoundry.Registry;
import dev.empengines.tieredfoundry.TieredFoundry;
import dev.empengines.tieredfoundry.item.CastItem;
import dev.empengines.tieredfoundry.recipe.AlloyRecipe;
import dev.empengines.tieredfoundry.recipe.CastingRecipe;
import dev.empengines.tieredfoundry.recipe.MeltingRecipe;
import dev.empengines.tieredfoundry.recipe.PartCastingRecipe;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import java.util.ArrayList;
import java.util.List;

/** EMI pages: melting, alloying, table casting, basin casting, plus how casts are made. */
@EmiEntrypoint
public class FoundryEmiPlugin implements EmiPlugin {
    static EmiRecipeCategory MELTING, ALLOYING, TABLE, BASIN;

    @Override
    public void register(EmiRegistry registry) {
        EmiStack controller = EmiStack.of(Registry.CONTROLLER_ITEM.get());
        EmiStack table = EmiStack.of(Registry.CASTING_TABLE_ITEM.get());
        EmiStack basin = EmiStack.of(Registry.CASTING_BASIN_ITEM.get());
        MELTING = new EmiRecipeCategory(TieredFoundry.id("melting"), controller);
        ALLOYING = new EmiRecipeCategory(TieredFoundry.id("alloying"), EmiStack.of(Registry.AGITATOR_ITEM.get()));
        TABLE = new EmiRecipeCategory(TieredFoundry.id("casting_table"), table);
        BASIN = new EmiRecipeCategory(TieredFoundry.id("casting_basin"), basin);
        for (EmiRecipeCategory c : List.of(MELTING, ALLOYING, TABLE, BASIN)) registry.addCategory(c);
        registry.addWorkstation(MELTING, controller);
        registry.addWorkstation(MELTING, EmiStack.of(Registry.MELTER_ITEM.get()));
        registry.addWorkstation(ALLOYING, controller);
        registry.addWorkstation(ALLOYING, EmiStack.of(Registry.AGITATOR_ITEM.get()));
        registry.addWorkstation(TABLE, table);
        registry.addWorkstation(BASIN, basin);

        registry.addDeferredRecipes(out -> {
            var level = Minecraft.getInstance().level;
            if (level == null) return;
            var rm = level.getRecipeManager();
            for (RecipeHolder<MeltingRecipe> h : rm.getAllRecipesFor(Registry.MELTING.get())) out.accept(new Melt(h));
            for (RecipeHolder<AlloyRecipe> h : rm.getAllRecipesFor(Registry.ALLOYING.get())) out.accept(new Alloy(h));
            for (RecipeHolder<CastingRecipe> h : rm.getAllRecipesFor(Registry.CASTING.get())) out.accept(new Cast(h));
            // making casts: any ingot, nugget, plate, gem or finished part under 180 mB of molten gold
            List<Fluid> gold = BuiltInRegistries.FLUID.getTag(dev.empengines.tieredfoundry.block.entity.CastingBlockEntity.MOLTEN_GOLD)
                    .map(t -> t.stream().map(holder -> holder.value()).toList()).orElse(List.of());
            for (String p : CastItem.creativePatterns()) {
                List<EmiStack> items = new ArrayList<>();
                if (p.startsWith("item:")) {
                    // a part shape is cast round the finished part (the part casting recipe's part_type), not its pattern
                    for (RecipeHolder<PartCastingRecipe> h : rm.getAllRecipesFor(Registry.PART_CASTING.get())) {
                        if (!h.value().pattern().equals(p)) continue;
                        Item part = BuiltInRegistries.ITEM.get(h.value().partType());
                        if (part != Items.AIR && items.stream().noneMatch(s -> s.getItemStack().is(part))) items.add(EmiStack.of(part));
                    }
                } else {
                    var tag = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,
                            ResourceLocation.fromNamespaceAndPath("c", p + "s"));
                    for (var holder : BuiltInRegistries.ITEM.getTagOrEmpty(tag)) {
                        items.add(EmiStack.of(holder.value()));
                        if (items.size() >= 24) break;
                    }
                }
                if (!items.isEmpty()) out.accept(new MakeCast(p, gold, items));
            }
            // parts other mods cast (Tiered Gear), one page per part and metal
            for (RecipeHolder<PartCastingRecipe> h : rm.getAllRecipesFor(Registry.PART_CASTING.get())) {
                for (FluidStack f : unitFluids(rm)) {
                    dev.empengines.tieredfoundry.api.PartCastingHooks.Result r = dev.empengines.tieredfoundry.api.PartCastingHooks.cast(level, h.value(), f);
                    if (r == null) continue;
                    String fid = BuiltInRegistries.FLUID.getKey(f.getFluid()).getPath();
                    out.accept(new PartPage(TieredFoundry.id("/part/" + h.value().part().getPath() + "/" + fid), h.value().pattern(),
                            EmiStack.of(f.getFluid(), r.amount()), r.amount(), EmiStack.of(r.stack())));
                }
            }
        });

        List<EmiIngredient> sand = new ArrayList<>();
        for (String p : CastItem.PATTERNS) sand.add(EmiStack.of(CastItem.of(Registry.SAND_CAST.get(), p)));
        sand.add(EmiStack.of(Items.SAND));
        registry.addRecipe(new EmiInfoRecipe(sand, List.of(Component.translatable("emi.info.tieredfoundry.sand_cast")), TieredFoundry.id("/info/sand_cast")));
        registry.addRecipe(new EmiInfoRecipe(List.of(controller, EmiStack.of(Items.BRICKS), EmiStack.of(Registry.FIRE_BRICKS_ITEM.get()),
                EmiStack.of(Registry.SOLID_HEATER_ITEM.get()), EmiStack.of(Registry.LAVA_HEATER_ITEM.get()), EmiStack.of(Registry.AIR_DUCT_ITEM.get()),
                EmiStack.of(Registry.DRAIN_ITEM.get()), EmiStack.of(Registry.AGITATOR_ITEM.get())), List.of(
                Component.translatable("emi.info.tieredfoundry.structure1"),
                Component.translatable("emi.info.tieredfoundry.structure2"),
                Component.translatable("emi.info.tieredfoundry.structure3"),
                Component.translatable("emi.info.tieredfoundry.structure4"),
                Component.translatable("emi.info.tieredfoundry.structure5")), TieredFoundry.id("/info/structure")));
        registry.addRecipe(new EmiInfoRecipe(List.of(EmiStack.of(Registry.MELTER_ITEM.get()), EmiStack.of(Registry.SOLID_HEATER_ITEM.get())), List.of(
                Component.translatable("emi.info.tieredfoundry.melter1"),
                Component.translatable("emi.info.tieredfoundry.melter2")), TieredFoundry.id("/info/melter")));
        registry.addRecipe(new EmiInfoRecipe(List.of(table, basin, EmiStack.of(Registry.TAP_ITEM.get())), List.of(
                Component.translatable("emi.info.tieredfoundry.casting1"),
                Component.translatable("emi.info.tieredfoundry.casting2")), TieredFoundry.id("/info/casting")));
    }

    /** Each fluid that one ingot's (or gem's) worth of something melts into: the metals a part can be cast from. */
    static List<FluidStack> unitFluids(net.minecraft.world.item.crafting.RecipeManager rm) {
        List<FluidStack> out = new ArrayList<>();
        for (RecipeHolder<MeltingRecipe> h : rm.getAllRecipesFor(Registry.MELTING.get())) {
            FluidStack f = h.value().result();
            if (h.value().ore() || f.getAmount() != 90) continue;
            if (out.stream().noneMatch(o -> FluidStack.isSameFluid(o, f))) out.add(f.copyWithAmount(90));
        }
        return out;
    }

    static EmiIngredient casts(String pattern) {
        return EmiIngredient.of(List.of(EmiStack.of(CastItem.of(Registry.GOLD_CAST.get(), pattern)),
                EmiStack.of(CastItem.of(Registry.SAND_CAST.get(), pattern))));
    }

    static EmiIngredient fluid(SizedFluidIngredient in) {
        List<EmiStack> list = new ArrayList<>();
        for (FluidStack f : in.getFluids()) list.add(EmiStack.of(f.getFluid(), in.amount()));
        return EmiIngredient.of(list);
    }

    static EmiStack fluid(FluidStack f) {
        return EmiStack.of(f.getFluid(), f.getAmount());
    }

    /** The foundry row under melting and alloying pages: bricks, heater, fuel (or lava), and fans blowing in from the side. */
    static void needsRow(WidgetHolder w, int temp, int y, boolean agitator) {
        Needs n = Needs.of(temp);
        if (!n.possible()) {
            w.addText(Component.translatable("emi.tieredfoundry.too_hot", temp), 0, y + 5, 0xFFB03030, false);
            return;
        }
        EmiStack bricks = EmiStack.of(n.tier() >= 2 ? Registry.FIRE_BRICKS_ITEM.get() : Items.BRICKS);
        w.addSlot(bricks, 0, y);
        w.addSlot(EmiStack.of(n.lava() ? Registry.LAVA_HEATER_ITEM.get() : Registry.SOLID_HEATER_ITEM.get()), 18, y);
        if (n.lava()) {
            w.addSlot(EmiStack.of(net.minecraft.world.level.material.Fluids.LAVA, 1000), 36, y)
                    .appendTooltip(Component.translatable("emi.tieredfoundry.lava_tip"));
        } else {
            w.addSlot(EmiIngredient.of(n.fuel().tag), 36, y).appendTooltip(Component.translatable("emi.tieredfoundry.fuel_tip"));
        }
        int x = 56;
        if (n.fans() > 0) {
            // air streaks flowing left toward the heaters, then the fan
            w.addDrawable(x, y + 3, 16, 12, (g, mx, my, delta) -> {
                long t = System.currentTimeMillis() / 60;
                for (int row = 0; row < 3; row++) {
                    int off = (int) ((t + row * 5) % 16);
                    int sx = 15 - off;
                    g.fill(sx, row * 4 + 1, Math.min(16, sx + 5), row * 4 + 2, 0xA0C8E8FF);
                }
            });
            w.addSlot(EmiStack.of(com.simibubi.create.AllBlocks.ENCASED_FAN.asStack()), x + 18, y).drawBack(false);
            w.addText(Component.translatable("emi.tieredfoundry.fans", n.fans()), x + 37, y + 5, 0xFF404040, false);
            w.addTooltipText(List.of(Component.translatable("emi.tieredfoundry.fans_tip", n.fans())), x, y, 50, 18);
            x += 52;
        }
        if (agitator) {
            w.addSlot(EmiStack.of(Registry.AGITATOR_ITEM.get()), x, y).appendTooltip(Component.translatable("emi.tieredfoundry.agitator_tip"));
        }
        w.addText(Component.translatable("emi.tieredfoundry.needs", temp,
                Component.translatable("emi.tieredfoundry.brick." + n.tier())), 0, y + 20, 0xFF404040, false);
    }

    /** Melting: the item, the molten fluid it becomes, and the foundry it takes (bricks, heater, fuel, fans). */
    static final class Melt extends BasicEmiRecipe {
        private final MeltingRecipe r;

        Melt(RecipeHolder<MeltingRecipe> h) {
            super(MELTING, h.id(), 140, 66);
            r = h.value();
            inputs.add(EmiIngredient.of(r.ingredient()));
            outputs.add(fluid(r.result()));
        }

        @Override public void addWidgets(WidgetHolder w) {
            // a plain slot for the fluid, like the alloy page: a stretched tank let the fluid run over its border
            w.addSlot(inputs.get(0), 0, 0);
            w.addFillingArrow(24, 1, 2000);
            w.addSlot(outputs.get(0), 56, 0).recipeContext(this);
            w.addText(Component.translatable("emi.tieredfoundry.amount", r.result().getAmount()), 78, 5, 0xFF404040, false);
            if (r.ore()) {
                w.addText(Component.translatable("emi.tieredfoundry.ore", String.format("%.1f", Config.safe(Config.MAX_PROD))),
                        0, 21, 0xFF707070, false);
            }
            needsRow(w, r.temperature(), 34, false);
        }
    }

    /** Alloying: the metals, the alloy, and the foundry it takes, with the agitator. */
    static final class Alloy extends BasicEmiRecipe {
        private final AlloyRecipe r;
        Alloy(RecipeHolder<AlloyRecipe> h) {
            super(ALLOYING, h.id(), 150, 56);
            r = h.value();
            for (SizedFluidIngredient in : r.inputs()) inputs.add(fluid(in));
            outputs.add(fluid(r.result()));
        }
        @Override public void addWidgets(WidgetHolder w) {
            int x = 0;
            for (EmiIngredient in : inputs) { w.addSlot(in, x, 0); x += 18; }
            w.addFillingArrow(x + 4, 1, 2000);
            w.addSlot(outputs.get(0), x + 32, 0).recipeContext(this);
            needsRow(w, r.temperature(), 24, true);
        }
    }

    static final class Cast extends BasicEmiRecipe {
        private final CastingRecipe r;
        Cast(RecipeHolder<CastingRecipe> h) {
            super(h.value().basin() ? BASIN : TABLE, h.id(), 110, 22);
            r = h.value();
            inputs.add(fluid(r.fluid()));
            if (!r.basin() && r.pattern().isPresent()) catalysts.add(casts(r.pattern().get()));
            if (r.cast().isPresent()) inputs.add(EmiIngredient.of(r.cast().get()));
            outputs.add(EmiStack.of(r.result()));
        }
        @Override public void addWidgets(WidgetHolder w) {
            w.addSlot(inputs.get(0), 0, 2);
            if (!catalysts.isEmpty()) w.addSlot(catalysts.get(0), 22, 2).catalyst(true);
            else if (inputs.size() > 1) w.addSlot(inputs.get(1), 22, 2);
            w.addFillingArrow(46, 3, 1000 + r.fluid().amount() * 50 / 6);
            w.addSlot(outputs.get(0), 78, 2).recipeContext(this);
        }
    }

    /** A gear part (Tiered Gear) cast from one metal. */
    static final class PartPage extends BasicEmiRecipe {
        private final int amount;
        PartPage(ResourceLocation id, String pattern, EmiStack fluid, int amount, EmiStack result) {
            super(TABLE, id, 110, 22);
            this.amount = amount;
            inputs.add(fluid);
            catalysts.add(casts(pattern));
            outputs.add(result);
        }
        @Override public void addWidgets(WidgetHolder w) {
            w.addSlot(inputs.get(0), 0, 2);
            w.addSlot(catalysts.get(0), 22, 2).catalyst(true);
            w.addFillingArrow(46, 3, 1000 + amount * 50 / 6);
            w.addSlot(outputs.get(0), 78, 2).recipeContext(this);
        }
    }

    static final class MakeCast extends BasicEmiRecipe {
        MakeCast(String pattern, List<Fluid> gold, List<EmiStack> items) {
            super(TABLE, TieredFoundry.id("/make_cast/" + pattern.replace(':', '/')), 110, 22);
            List<EmiStack> g = new ArrayList<>();
            for (Fluid f : gold) g.add(EmiStack.of(f, CastItem.GOLD_COST));
            inputs.add(EmiIngredient.of(g));
            inputs.add(EmiIngredient.of(items));
            outputs.add(EmiStack.of(CastItem.of(Registry.GOLD_CAST.get(), pattern)));
        }
        @Override public void addWidgets(WidgetHolder w) {
            w.addSlot(inputs.get(0), 0, 2);
            w.addSlot(inputs.get(1), 22, 2);
            w.addFillingArrow(46, 3, 1000 + CastItem.GOLD_COST * 50 / 6);
            w.addSlot(outputs.get(0), 78, 2).recipeContext(this);
        }
    }
}
