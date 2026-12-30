package dev.empengines.tieredgear.menu;

import dev.empengines.tieredgear.Config;
import dev.empengines.tieredgear.Registry;
import dev.empengines.tieredgear.data.GearData;
import dev.empengines.tieredgear.data.GearMaterial;
import dev.empengines.tieredgear.data.UpgradeDef;
import dev.empengines.tieredgear.gear.GearParts;
import dev.empengines.tieredgear.gear.GearStats;
import dev.empengines.tieredgear.gear.GearType;
import dev.empengines.tieredgear.gear.PartType;
import dev.empengines.tieredgear.item.GearItems;
import dev.empengines.tieredgear.item.PartItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/**
 * The Tinkering Table: a centre slot with three side slots around it (head on top, binding bottom left, handle
 * bottom right) and the output. What it does depends on what is in it:
 * <ul>
 * <li>centre empty, three parts at the sides: assemble a new tool;</li>
 * <li>gear in the centre and one part in its side slot: swap that part (the old one comes back). Wear belongs to the
 * head: a new head makes the gear as good as new, and the old head comes back as worn as the gear was;</li>
 * <li>gear in the centre and its head's material in any side slot: repair (also fixes broken gear);</li>
 * <li>gear in the centre and an upgrade item in any side slot: apply the upgrade (once per gear);</li>
 * <li>a pattern in the centre and one non-metal material across the side slots: make that part from the part's
 * count of the material (the pattern stays; two materials are refused). Metal parts are cast in the foundry.</li>
 * </ul>
 * A plan with a message but no result is refused: the screen puts vanilla's anvil cross over the arrow.
 */
public class TinkeringTableMenu extends AbstractContainerMenu {
    public static final int HEAD = 0, HANDLE = 1, BINDING = 2, GEAR = 3, RESULT = 4;
    /** The centre slot: gear to repair or change, or a pattern. */
    public static final int CENTRE = GEAR;
    private static final int INV_START = 5, INV_END = INV_START + 36;
    /** Sticks from one plank with a handle pattern (as in the crafting grid: two planks make four). */
    public static final int STICKS = 2;
    /** Slot positions (also the background, tools/tieredgear/table_gui.py). */
    public static final int CX = 78, CY = 32;          // centre slot, right of the side slots
    /** The side slots, a triangle left of the centre: head on top, binding bottom left, handle bottom right. */
    public static final int TX = 41, TY = 22, SIDE_DX = 12, SIDE_DY = 21;   // equal spacing: 24 between every pair
    /** The arrow (top left of its pixels) and the output slot. */
    public static final int ARROW_X = 101, OUT_X = 130;

    public enum Kind { NONE, ASSEMBLE, SWAP, REPAIR, UPGRADE, PART }

    /** What the inputs make. {@code message} is the hint line under the slots (may be null). */
    public record Plan(Kind kind, ItemStack result, int materialUse, int partSlot, ItemStack returned, Component message) {
        static final Plan NONE = new Plan(Kind.NONE, ItemStack.EMPTY, 0, -1, ItemStack.EMPTY, null);
        static Plan hint(Component message) {
            return new Plan(Kind.NONE, ItemStack.EMPTY, 0, -1, ItemStack.EMPTY, message);
        }
    }

    private final ContainerLevelAccess access;
    private final Player player;
    private final ResultContainer result = new ResultContainer();
    private final SimpleContainer inputs = new SimpleContainer(4) {
        @Override
        public void setChanged() {
            super.setChanged();
            slotsChanged(this);
        }
    };

    public TinkeringTableMenu(int id, Inventory inv) {
        this(id, inv, ContainerLevelAccess.NULL);
    }

    public TinkeringTableMenu(int id, Inventory inv, ContainerLevelAccess access) {
        super(Registry.TINKERING_MENU.get(), id);
        this.access = access;
        this.player = inv.player;

        // side slots: their own parts; anything but a pattern while gear or a pattern is in the centre (material)
        addSlot(new FilteredSlot(inputs, HEAD, TX, TY, s -> sideAccepts(s, partSlotOf(s) == PartType.Slot.HEAD)));
        addSlot(new FilteredSlot(inputs, HANDLE, TX + SIDE_DX, TY + SIDE_DY, s -> sideAccepts(s, partSlotOf(s) == PartType.Slot.HANDLE
                || basicOf(s, PartType.Slot.HANDLE) != null || GearStats.liningOnly(s))));
        addSlot(new FilteredSlot(inputs, BINDING, TX - SIDE_DX, TY + SIDE_DY, s -> sideAccepts(s, partSlotOf(s) == PartType.Slot.BINDING
                || basicOf(s, PartType.Slot.BINDING) != null)));
        addSlot(new FilteredSlot(inputs, CENTRE, CX, CY, s -> GearStats.isGear(s) || isPattern(s)) {
            @Override public int getMaxStackSize() { return 1; }
        });
        addSlot(new Slot(result, 0, OUT_X, CY) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
            @Override public void onTake(Player p, ItemStack stack) {
                take(p);
                super.onTake(p, stack);
            }
        });

        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
                addSlot(new Slot(inv, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inv, col, 8 + col * 18, 142));
    }

    // ---- what the inputs make ----------------------------------------------------------------------------------

    public static boolean isPattern(ItemStack s) {
        return s.getItem() instanceof dev.empengines.tieredgear.item.PatternItem;
    }

    private boolean sideAccepts(ItemStack s, boolean ownPart) {
        if (isPattern(s)) return false;
        return ownPart || !inputs.getItem(CENTRE).isEmpty();
    }

    /** The side slots in order: head (top), handle (bottom right), binding (bottom left). */
    public static final int[] SIDES = {HEAD, HANDLE, BINDING};

    private static PartType.Slot partSlotOf(ItemStack s) {
        return s.getItem() instanceof PartItem p ? p.part().slot() : null;
    }

    /** The material a raw item stands for in this slot (a stick is a wooden handle), or null. */
    private static ResourceLocation basicOf(ItemStack s, PartType.Slot slot) {
        if (s.isEmpty() || s.getItem() instanceof PartItem) return null;
        ResourceLocation m = GearData.materialOf(s);
        GearMaterial gm = GearData.material(m);
        return gm != null && gm.isBasic(slot) ? m : null;
    }

    /**
     * The material of whatever is in a part slot for this gear type: a part item that is this type's part for the
     * slot, a raw basic item (tools), or a lining piece of the same armour type (armour's handle slot). Else null.
     */
    private static ResourceLocation materialIn(ItemStack s, PartType.Slot slot, GearType type) {
        if (s.getItem() instanceof PartItem p) return p.part() == type.part(slot) ? PartItem.material(s) : null;
        if (type.isArmour()) {
            if (slot != PartType.Slot.HANDLE || !GearStats.liningOnly(s) || GearStats.type(s) != type) return null;
            GearParts parts = GearStats.parts(s);
            return parts == null ? null : parts.handle();
        }
        return basicOf(s, slot);
    }

    /**
     * The item a removed part comes back as: a part item, the raw item for basic parts, or for armour's lining a
     * lining piece (also used by EMI).
     */
    public static ItemStack partStack(ResourceLocation material, PartType.Slot slot, GearType type) {
        if (type.isArmour()) {
            if (slot == PartType.Slot.HANDLE) return GearStats.liningPiece(type, material);
            return PartItem.of(type.part(slot), material);
        }
        GearMaterial gm = GearData.material(material);
        if (gm != null && gm.isBasic(slot)) {
            if (slot == PartType.Slot.HANDLE && gm.makesSticks()) return new ItemStack(Items.STICK);   // not a whole plank
            ItemStack[] items = gm.item().getItems();
            return items.length == 0 ? ItemStack.EMPTY : items[0].copyWithCount(1);
        }
        return PartItem.of(type.part(slot), material);
    }

    public Plan plan(Level level) {
        ItemStack head = inputs.getItem(HEAD), handle = inputs.getItem(HANDLE), binding = inputs.getItem(BINDING);
        ItemStack gear = inputs.getItem(GEAR);
        int parts = (head.isEmpty() ? 0 : 1) + (handle.isEmpty() ? 0 : 1) + (binding.isEmpty() ? 0 : 1);
        long now = level == null ? 0 : level.getGameTime();

        if (gear.getItem() instanceof dev.empengines.tieredgear.item.PatternItem pi) return makePart(pi.part(), head, handle, binding);

        if (gear.isEmpty()) {
            if (parts < 3) return Plan.NONE;
            if (!(head.getItem() instanceof PartItem hp)) return Plan.hint(Component.translatable("tinkering.tieredgear.doesnt_fit"));
            GearType type = GearType.byHead(hp.part());
            if (type == null) return Plan.hint(Component.translatable("tinkering.tieredgear.doesnt_fit"));
            if (type.isArmour()) return assembleArmour(type, head, handle, binding, now);
            ResourceLocation h = PartItem.material(head), hd = materialIn(handle, PartType.Slot.HANDLE, type), b = materialIn(binding, PartType.Slot.BINDING, type);
            if (h == null || hd == null || b == null) return Plan.hint(Component.translatable("tinkering.tieredgear.doesnt_fit"));
            ItemStack out = GearStats.build(type, new GearParts(h, hd, b));
            if (type.isAmmo()) {   // arrows: several at once, and nothing per-stack, so they stack
                out.setCount(type.makes());
                return new Plan(Kind.ASSEMBLE, out, 0, -1, ItemStack.EMPTY, Component.translatable("tinkering.tieredgear.makes_arrows", type.makes()));
            }
            out.set(Registry.FITTED.get(), List.of(now, now, now));
            fitHead(out, head);
            return new Plan(Kind.ASSEMBLE, out, 0, -1, ItemStack.EMPTY, null);
        }

        GearType type = GearStats.type(gear);
        GearParts current = GearStats.parts(gear);
        if (type == null || current == null) return Plan.NONE;

        if (type.isAmmo()) return Plan.NONE;

        if (parts > 1) return Plan.NONE;
        if (parts == 0) return Plan.NONE;
        int idx = !head.isEmpty() ? HEAD : !handle.isEmpty() ? HANDLE : BINDING;
        PartType.Slot slot = PartType.Slot.values()[idx];
        ItemStack inSide = inputs.getItem(idx);
        ResourceLocation swapIn = GearStats.liningOnly(gear) ? null : materialIn(inSide, slot, type);
        // a part for this slot swaps; anything else is repair or upgrade material
        if (swapIn != null || inSide.getItem() instanceof PartItem) {
            ResourceLocation m = swapIn;
            if (m == null) return Plan.hint(Component.translatable("tinkering.tieredgear.doesnt_fit"));
            ResourceLocation old = current.get(slot);
            ItemStack out = gear.copyWithCount(1);
            out.set(Registry.PARTS.get(), current.with(slot, m));
            List<Long> fitted = new ArrayList<>(gear.getOrDefault(Registry.FITTED.get(), List.of(now, now, now)));
            while (fitted.size() < 3) fitted.add(now);
            fitted.set(idx, now);
            out.set(Registry.FITTED.get(), fitted);
            GearMaterial oldMat = GearData.material(old);
            if (oldMat != null && oldMat.attributes().contains(GearItems.SACRIFICIAL)) out.remove(Registry.CORRODED.get());
            ItemStack returned = partStack(old, slot, type);
            if (slot == PartType.Slot.HEAD) {
                takeHead(gear, returned, oldMat);
                fitHead(out, inSide);
            } else {
                if (type.isArmour() && slot == PartType.Slot.HANDLE) {   // the dye is the lining's
                    returned.copyFrom(gear, DataComponents.DYED_COLOR);
                    out.copyFrom(inSide, DataComponents.DYED_COLOR);
                }
                GearStats.setWear(out, GearStats.wear(gear));   // the head is as worn as it was, whatever the new maximum
            }
            return new Plan(Kind.SWAP, out, 0, idx, returned, Component.translatable("tinkering.tieredgear.swap"));
        }

        ItemStack mat = inSide;
        {
            ResourceLocation up = type.isArmour() ? null : GearData.upgradeOf(mat);   // no armour upgrades yet
            if (up != null) {
                if (GearStats.upgrades(gear).contains(up)) return Plan.hint(Component.translatable("tinkering.tieredgear.already_upgraded"));
                ItemStack out = gear.copyWithCount(1);
                List<ResourceLocation> ups = new ArrayList<>(GearStats.upgrades(gear));
                ups.add(up);
                out.set(Registry.UPGRADES.get(), ups);
                GearStats.recalculate(out);
                return new Plan(Kind.UPGRADE, out, 1, idx, ItemStack.EMPTY, Component.translatable("tinkering.tieredgear.upgrade", UpgradeDef.name(up)));
            }
            ResourceLocation m = GearData.materialOf(mat);
            Component headName = GearMaterial.name(current.head());
            if (m == null || !m.equals(current.head())) return Plan.hint(Component.translatable("tinkering.tieredgear.needs", headName));
            if (!gear.isDamaged() && !GearStats.broken(gear)) return Plan.NONE;
            double share = Config.SERVER_SPEC.isLoaded() ? Config.REPAIR_PER_ITEM.get() : 0.25;
            int per = Math.max(1, (int) Math.round(gear.getMaxDamage() * share));
            int use = Math.min(mat.getCount(), (gear.getDamageValue() + per - 1) / per);
            ItemStack out = gear.copyWithCount(1);
            out.setDamageValue(Math.max(0, gear.getDamageValue() - use * per));
            out.remove(Registry.BROKEN.get());
            GearStats.recalculate(out);
            return new Plan(Kind.REPAIR, out, use, idx, ItemStack.EMPTY, Component.translatable("tinkering.tieredgear.repairs", headName));
        }
    }

    /** Gear with this head just fitted is as worn as the head is. */
    private static void fitHead(ItemStack gear, ItemStack head) {
        if (Boolean.TRUE.equals(head.get(Registry.CORRODED.get()))) gear.set(Registry.CORRODED.get(), true);
        GearStats.setWear(gear, PartItem.wear(head));
    }

    /** The head taken off this gear keeps its wear, and that it already used up its Sacrificial save. */
    private static void takeHead(ItemStack gear, ItemStack head, GearMaterial material) {
        float wear = GearStats.wear(gear);
        if (wear > 0) head.set(Registry.WEAR.get(), wear);
        if (material != null && material.attributes().contains(GearItems.SACRIFICIAL)
                && Boolean.TRUE.equals(gear.get(Registry.CORRODED.get()))) head.set(Registry.CORRODED.get(), true);
    }

    /**
     * A pattern and a non-metal material make that part: the part's count of the material (3 cobblestone for a
     * pickaxe head), taken from the side slots, which must all hold the same material. Metals are cast; a material
     * that can't be that part, or already is it (a stick is a handle), says so. A handle pattern turns planks into
     * vanilla sticks, the wooden handle.
     */
    private static Plan makePart(PartType part, ItemStack... sides) {
        ItemStack mat = ItemStack.EMPTY;
        int total = 0;
        for (ItemStack s : sides) {
            if (s.isEmpty()) continue;
            if (mat.isEmpty()) mat = s;
            else if (!ItemStack.isSameItemSameComponents(mat, s))
                return Plan.hint(Component.translatable("tinkering.tieredgear.one_material"));
            total += s.getCount();
        }
        if (mat.isEmpty()) return Plan.NONE;
        Component partName = Component.translatable("item.tieredgear." + part.id());
        ResourceLocation m = GearData.materialOf(mat);
        GearMaterial gm = m == null ? null : GearData.material(m);
        if (gm != null && gm.castable()) return Plan.hint(Component.translatable("tinkering.tieredgear.cast_only"));
        if (part == PartType.HANDLE && gm != null && gm.makesSticks() && !mat.is(Items.STICK))
            return new Plan(Kind.PART, new ItemStack(Items.STICK, STICKS), part.count(), -1, ItemStack.EMPTY, null);
        if (gm == null || !gm.shapes(part))
            return Plan.hint(Component.translatable("tinkering.tieredgear.cant_make", mat.getHoverName(), partName));
        if (total < part.count())
            return Plan.hint(Component.translatable("tinkering.tieredgear.needs_count", part.count(), mat.getHoverName()));
        return new Plan(Kind.PART, PartItem.of(part, m), part.count(), -1, ItemStack.EMPTY, null);
    }

    /**
     * Plating (main slot), rivets (bind slot) and a lining piece of the same armour type (secondary slot) make that
     * piece plated. The lining piece's enchantments, level, name and other data carry over. It is as worn as the more worn of
     * the lining piece and the plating.
     */
    private static Plan assembleArmour(GearType type, ItemStack plating, ItemStack lining, ItemStack rivets, long now) {
        if (GearStats.liningOnly(lining) && GearStats.type(lining) != type)
            return Plan.hint(Component.translatable("tinkering.tieredgear.plating_for", Component.translatable("item.tieredgear." + type.id())));
        ResourceLocation ln = materialIn(lining, PartType.Slot.HANDLE, type);
        if (ln == null) return Plan.hint(Component.translatable("tinkering.tieredgear.needs_lining"));
        ResourceLocation pl = PartItem.material(plating), rv = materialIn(rivets, PartType.Slot.BINDING, type);
        if (pl == null || rv == null) return Plan.hint(Component.translatable("tinkering.tieredgear.doesnt_fit"));
        ItemStack out = lining.copyWithCount(1);
        float worn = out.getMaxDamage() > 0 ? (float) out.getDamageValue() / out.getMaxDamage() : 0;
        out.set(Registry.PARTS.get(), new GearParts(pl, ln, rv));
        out.set(Registry.FITTED.get(), List.of(now, now, now));
        fitHead(out, plating);
        if (worn > PartItem.wear(plating)) GearStats.setWear(out, worn);
        return new Plan(Kind.ASSEMBLE, out, 0, -1, ItemStack.EMPTY, null);
    }

    private void take(Player p) {
        Plan plan = plan(p.level());
        switch (plan.kind()) {
            case ASSEMBLE -> {
                inputs.removeItem(HEAD, 1);
                inputs.removeItem(HANDLE, 1);
                inputs.removeItem(BINDING, 1);
            }
            case SWAP -> {
                inputs.removeItem(plan.partSlot(), 1);
                inputs.setItem(GEAR, ItemStack.EMPTY);
                if (!plan.returned().isEmpty()) p.getInventory().placeItemBackInInventory(plan.returned().copy());
            }
            case PART -> {
                int left = plan.materialUse();
                for (int i : SIDES) {
                    if (left <= 0) break;
                    left -= inputs.removeItem(i, left).getCount();
                }
            }
            case REPAIR, UPGRADE -> {
                inputs.setItem(GEAR, ItemStack.EMPTY);
                inputs.removeItem(plan.partSlot(), plan.materialUse());
            }
            default -> {}
        }
    }

    @Override
    public void slotsChanged(Container container) {
        super.slotsChanged(container);
        if (container == inputs) {
            access.execute((level, pos) -> {
                if (!level.isClientSide) {
                    result.setItem(0, plan(level).result());
                    broadcastChanges();
                }
            });
        }
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index == RESULT) {
            if (!moveItemStackTo(stack, INV_START, INV_END, true)) return ItemStack.EMPTY;
            slot.onQuickCraft(stack, copy);
        } else if (index < RESULT) {
            if (!moveItemStackTo(stack, INV_START, INV_END, false)) return ItemStack.EMPTY;
        } else if ((isPattern(stack) || GearStats.isGear(stack) && !GearStats.liningOnly(stack)) && !slots.get(CENTRE).hasItem()) {
            if (!moveItemStackTo(stack, CENTRE, CENTRE + 1, false)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(stack, HEAD, CENTRE, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        if (stack.getCount() == copy.getCount()) return ItemStack.EMPTY;
        slot.onTake(p, stack);
        return copy;
    }

    @Override
    public boolean stillValid(Player p) {
        return stillValid(access, p, Registry.TINKERING_TABLE.get());
    }

    @Override
    public void removed(Player p) {
        super.removed(p);
        access.execute((level, pos) -> clearContainer(p, inputs));
    }

    private static class FilteredSlot extends Slot {
        private final java.util.function.Predicate<ItemStack> filter;

        FilteredSlot(Container c, int index, int x, int y, java.util.function.Predicate<ItemStack> filter) {
            super(c, index, x, y);
            this.filter = filter;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return filter.test(stack);
        }
    }
}
