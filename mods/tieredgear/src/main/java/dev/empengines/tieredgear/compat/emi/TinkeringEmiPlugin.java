package dev.empengines.tieredgear.compat.emi;

import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.empengines.tieredgear.Config;
import dev.empengines.tieredgear.Registry;
import dev.empengines.tieredgear.TieredGear;
import dev.empengines.tieredgear.data.GearData;
import dev.empengines.tieredgear.data.GearMaterial;
import dev.empengines.tieredgear.data.UpgradeDef;
import dev.empengines.tieredgear.gear.GearParts;
import dev.empengines.tieredgear.gear.GearStats;
import dev.empengines.tieredgear.gear.GearType;
import dev.empengines.tieredgear.gear.PartType;
import dev.empengines.tieredgear.item.PartItem;
import dev.empengines.tieredgear.menu.TinkeringTableMenu;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * EMI's "Tinkering Table" category. Every page is generated from the synced gear data (materials and upgrades) and
 * the registered gear types, so new materials, upgrades and tools show up without code changes:
 * <ul>
 * <li>assemble: each gear type with each head material (any binding, any handle);</li>
 * <li>swap: each gear type, each slot, each material that fits it (the old part comes back);</li>
 * <li>repair: each gear type with each head material, repaired with that material;</li>
 * <li>upgrade: each gear type with each upgrade.</li>
 * </ul>
 * Materials and upgrades whose item matches nothing in this pack (their mod isn't installed) get no pages.
 * The data reaches the client after joining, so {@link EmiReload} reloads EMI when it arrives.
 */
@EmiEntrypoint
public class TinkeringEmiPlugin implements EmiPlugin {
    static EmiRecipeCategory CATEGORY;

    @Override
    public void register(EmiRegistry registry) {
        EmiStack table = EmiStack.of(Registry.TINKERING_TABLE_ITEM.get());
        CATEGORY = new EmiRecipeCategory(TieredGear.id("tinkering_table"), table);
        registry.addCategory(CATEGORY);
        registry.addWorkstation(CATEGORY, table);
        registry.addDeferredRecipes(TinkeringEmiPlugin::generate);
    }

    /** Materials that pass the test and can be had in this pack (their item matches something). */
    private static List<ResourceLocation> where(Map<ResourceLocation, GearMaterial> mats, Predicate<GearMaterial> test) {
        List<ResourceLocation> out = new ArrayList<>();
        mats.forEach((id, m) -> { if (test.test(m) && !m.item().hasNoItems()) out.add(id); });
        return out;
    }

    /** A material that is the raw item itself for this slot (stick, string), else the first that fits. */
    private static ResourceLocation plainest(Map<ResourceLocation, GearMaterial> mats, List<ResourceLocation> fits, PartType.Slot slot) {
        for (ResourceLocation id : fits) if (mats.get(id).isBasic(slot)) return id;
        return fits.get(0);
    }

    private static ResourceLocation other(List<ResourceLocation> list, ResourceLocation not) {
        for (ResourceLocation id : list) if (!id.equals(not)) return id;
        return null;
    }

    private static String key(ResourceLocation id) {
        return id.getNamespace() + "/" + id.getPath();
    }

    private static void generate(Consumer<EmiRecipe> add) {
        Map<ResourceLocation, GearMaterial> mats = GearData.materials();
        double repairShare = Config.SERVER_SPEC.isLoaded() ? Config.REPAIR_PER_ITEM.get() : 0.25;

        armour(add, mats, repairShare);

        // parts from a pattern and a non-metal material (metals are cast: Tiered Foundry's own pages)
        for (PartType part : PartType.values()) {
            ItemStack pattern = new ItemStack(Registry.PATTERNS.get(part).get());
            for (ResourceLocation m : where(mats, gm -> !gm.castable() && gm.shapes(part))) {
                add.accept(new TinkeringRecipe(TieredGear.id("/tinkering/part/" + part.id() + "/" + key(m)), TinkeringRecipe.Kind.PART,
                        List.of(EmiStack.of(pattern), EmiIngredient.of(mats.get(m).item(), part.count())),
                        List.of(EmiStack.of(PartItem.of(part, m)))));
            }
        }

        // vanilla sticks, the wooden handle, from planks
        for (ResourceLocation m : where(mats, GearMaterial::makesSticks)) {
            List<EmiStack> wood = new ArrayList<>();
            for (ItemStack s : mats.get(m).item().getItems())
                if (!s.is(Items.STICK) && m.equals(GearData.materialOf(s))) wood.add(EmiStack.of(s));
            if (wood.isEmpty()) continue;
            add.accept(new TinkeringRecipe(TieredGear.id("/tinkering/sticks/" + key(m)), TinkeringRecipe.Kind.PART,
                    List.of(EmiStack.of(new ItemStack(Registry.PATTERNS.get(PartType.HANDLE).get())), EmiIngredient.of(wood)),
                    List.of(EmiStack.of(new ItemStack(Items.STICK, TinkeringTableMenu.STICKS)))));
        }

        for (GearType type : GearType.tools()) {
            String t = type.id();
            // this type's own parts: tools a head, handle and binding; bows limbs, bowstring, grip; arrows head, shaft, fletching
            List<ResourceLocation> heads = where(mats, m -> m.fits(type.head()));
            List<ResourceLocation> handles = where(mats, m -> m.fits(type.part(PartType.Slot.HANDLE)));
            List<ResourceLocation> bindings = where(mats, m -> m.fits(type.part(PartType.Slot.BINDING)));
            if (heads.isEmpty() || handles.isEmpty() || bindings.isEmpty()) continue;
            ResourceLocation handle0 = plainest(mats, handles, PartType.Slot.HANDLE);
            ResourceLocation binding0 = plainest(mats, bindings, PartType.Slot.BINDING);
            List<EmiStack> anyHandle = new ArrayList<>(), anyBinding = new ArrayList<>();
            for (ResourceLocation h : handles) anyHandle.add(EmiStack.of(TinkeringTableMenu.partStack(h, PartType.Slot.HANDLE, type)));
            for (ResourceLocation b : bindings) anyBinding.add(EmiStack.of(TinkeringTableMenu.partStack(b, PartType.Slot.BINDING, type)));
            ResourceLocation head0 = heads.get(0);

            for (ResourceLocation h : heads) {
                ItemStack tool = GearStats.build(type, new GearParts(h, handle0, binding0));
                ItemStack headPart = PartItem.of(type.part(PartType.Slot.HEAD), h);
                ItemStack made = tool.copyWithCount(type.makes());
                add.accept(new TinkeringRecipe(TieredGear.id("/tinkering/assemble/" + t + "/" + key(h)), TinkeringRecipe.Kind.ASSEMBLE, t,
                        List.of(EmiStack.of(headPart), EmiIngredient.of(anyBinding), EmiIngredient.of(anyHandle)),
                        List.of(EmiStack.of(made))));
                if (type.isAmmo()) continue;   // arrows: no repair, swap or upgrade

                ItemStack worn = tool.copy();
                worn.setDamageValue(Math.min(worn.getMaxDamage() - 1, (int) Math.round(worn.getMaxDamage() * repairShare)));
                add.accept(new TinkeringRecipe(TieredGear.id("/tinkering/repair/" + t + "/" + key(h)), TinkeringRecipe.Kind.REPAIR, t,
                        List.of(EmiStack.of(worn), EmiIngredient.of(mats.get(h).item())),
                        List.of(EmiStack.of(tool))));

                ResourceLocation oldHead = other(heads, h);
                if (oldHead != null) swap(add, type, PartType.Slot.HEAD, new GearParts(oldHead, handle0, binding0), h, oldHead, headPart);
            }
            if (type.isAmmo()) continue;
            for (ResourceLocation h : handles) {
                ResourceLocation old = other(handles, h);
                if (old != null) swap(add, type, PartType.Slot.HANDLE, new GearParts(head0, old, binding0), h, old,
                        TinkeringTableMenu.partStack(h, PartType.Slot.HANDLE, type));
            }
            for (ResourceLocation b : bindings) {
                ResourceLocation old = other(bindings, b);
                if (old != null) swap(add, type, PartType.Slot.BINDING, new GearParts(head0, handle0, old), b, old,
                        TinkeringTableMenu.partStack(b, PartType.Slot.BINDING, type));
            }
            for (Map.Entry<ResourceLocation, UpgradeDef> u : GearData.upgrades().entrySet()) {
                if (u.getValue().item().hasNoItems()) continue;
                ItemStack base = GearStats.build(type, new GearParts(head0, handle0, binding0));
                ItemStack up = base.copy();
                up.set(Registry.UPGRADES.get(), List.of(u.getKey()));
                GearStats.recalculate(up);
                add.accept(new TinkeringRecipe(TieredGear.id("/tinkering/upgrade/" + t + "/" + key(u.getKey())), TinkeringRecipe.Kind.UPGRADE, t,
                        List.of(EmiStack.of(base), EmiIngredient.of(u.getValue().item())),
                        List.of(EmiStack.of(up))));
            }
        }
    }

    /**
     * Armour pages, per piece: assemble (plating + any rivets + any lining piece), repair (plated with each plate
     * material, a lining piece with its lining), and swapping plates, rivets or the lining. No upgrades yet.
     */
    private static void armour(Consumer<EmiRecipe> add, Map<ResourceLocation, GearMaterial> mats, double repairShare) {
        List<ResourceLocation> plates = where(mats, m -> m.plates().isPresent());
        List<ResourceLocation> rivets = where(mats, m -> m.rivets().isPresent());
        List<ResourceLocation> linings = where(mats, m -> m.lining().isPresent());
        if (plates.isEmpty() || rivets.isEmpty() || linings.isEmpty()) return;
        ResourceLocation plate0 = plates.get(0), rivet0 = rivets.get(0), lining0 = linings.get(0);
        for (GearType type : GearType.armour()) {
            String t = type.id();
            List<EmiStack> anyRivets = new ArrayList<>(), anyLining = new ArrayList<>();
            for (ResourceLocation r : rivets) anyRivets.add(EmiStack.of(PartItem.of(PartType.RIVETS, r)));
            for (ResourceLocation l : linings) anyLining.add(EmiStack.of(GearStats.liningPiece(type, l)));

            for (ResourceLocation p : plates) {
                ItemStack piece = GearStats.build(type, new GearParts(p, lining0, rivet0));
                ItemStack plating = PartItem.of(type.head(), p);
                add.accept(new TinkeringRecipe(TieredGear.id("/tinkering/assemble/" + t + "/" + key(p)), TinkeringRecipe.Kind.ASSEMBLE, t,
                        List.of(EmiStack.of(plating), EmiIngredient.of(anyRivets), EmiIngredient.of(anyLining)),
                        List.of(EmiStack.of(piece))));
                add.accept(new TinkeringRecipe(TieredGear.id("/tinkering/repair/" + t + "/" + key(p)), TinkeringRecipe.Kind.REPAIR, t,
                        List.of(EmiStack.of(worn(piece, repairShare)), EmiIngredient.of(mats.get(p).item())),
                        List.of(EmiStack.of(piece))));
                ResourceLocation old = other(plates, p);
                if (old != null) swap(add, type, PartType.Slot.HEAD, new GearParts(old, lining0, rivet0), p, old, plating);
            }
            for (ResourceLocation l : linings) {
                ItemStack alone = GearStats.liningPiece(type, l);
                add.accept(new TinkeringRecipe(TieredGear.id("/tinkering/repair/" + t + "/lining/" + key(l)), TinkeringRecipe.Kind.REPAIR, "lining",
                        List.of(EmiStack.of(worn(alone, repairShare)), EmiIngredient.of(mats.get(l).item())),
                        List.of(EmiStack.of(alone))));
                ResourceLocation old = other(linings, l);
                if (old != null) swap(add, type, PartType.Slot.HANDLE, new GearParts(plate0, old, rivet0), l, old, alone);
            }
            for (ResourceLocation r : rivets) {
                ResourceLocation old = other(rivets, r);
                if (old != null) swap(add, type, PartType.Slot.BINDING, new GearParts(plate0, lining0, old), r, old,
                        PartItem.of(PartType.RIVETS, r));
            }
        }
    }

    private static ItemStack worn(ItemStack gear, double share) {
        ItemStack w = gear.copy();
        w.setDamageValue(Math.min(w.getMaxDamage() - 1, (int) Math.round(w.getMaxDamage() * share)));
        return w;
    }

    /** Gear with {@code old} in the slot, plus the new part, gives the gear with {@code material} and returns the old part. */
    private static void swap(Consumer<EmiRecipe> add, GearType type, PartType.Slot slot, GearParts before,
                             ResourceLocation material, ResourceLocation old, ItemStack newPart) {
        ItemStack gear = GearStats.build(type, before);
        ItemStack after = GearStats.build(type, before.with(slot, material));
        add.accept(new TinkeringRecipe(TieredGear.id("/tinkering/swap/" + type.id() + "/" + slot.key() + "/" + key(material)),
                TinkeringRecipe.Kind.SWAP, type.id(),
                List.of(EmiStack.of(gear), EmiStack.of(newPart)),
                List.of(EmiStack.of(after), EmiStack.of(TinkeringTableMenu.partStack(old, slot, type)))));
    }
}
