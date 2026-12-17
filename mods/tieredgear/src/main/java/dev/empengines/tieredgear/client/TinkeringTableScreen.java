package dev.empengines.tieredgear.client;

import dev.empengines.tieredgear.TieredGear;
import dev.empengines.tieredgear.data.GearData;
import dev.empengines.tieredgear.data.GearMaterial;
import dev.empengines.tieredgear.gear.GearStats;
import dev.empengines.tieredgear.gear.GearType;
import dev.empengines.tieredgear.gear.PartType;
import dev.empengines.tieredgear.item.PartItem;
import dev.empengines.tieredgear.item.PatternItem;
import dev.empengines.tieredgear.menu.TinkeringTableMenu;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The Tinkering Table: vanilla-width (176) panel drawn from vanilla's crafting table (tools/tieredgear/table_gui.py),
 * a centre slot with three side slots around it, vanilla's arrow and output box, and vanilla's anvil cross over the
 * arrow when what's in the table is refused (the reason is written under the output).
 * <p>
 * Empty slots show nothing until something is placed. Then the empty side slots show what goes with it: the part
 * outlines (tieredgear:slot/&lt;part&gt;) of the gear the placed parts can make, still if only one fits, otherwise
 * cycling once a second; with gear in the centre, its own parts; with a pattern in the centre, the material, faded,
 * in as many side slots as the part takes pieces (up to three). Hovering an empty slot says what goes there.
 */
public class TinkeringTableScreen extends AbstractContainerScreen<TinkeringTableMenu> {
    private static final ResourceLocation BG = TieredGear.id("textures/gui/tinkering_table.png");
    private static final ResourceLocation ERROR = ResourceLocation.withDefaultNamespace("container/anvil/error");
    /** The side slots in the order a pattern's material fills them: top, bottom left, bottom right. */
    private static final int[] FILL = {TinkeringTableMenu.HEAD, TinkeringTableMenu.BINDING, TinkeringTableMenu.HANDLE};
    private static final int MSG_X = 97, MSG_Y = TinkeringTableMenu.CY + 24, MSG_W = 76;   // up to 3 lines above the inventory

    /** What an empty slot shows: a part outline sprite (with the part's name) or a faded item. */
    private record Ghost(ResourceLocation sprite, Component name, ItemStack item) {}

    public TinkeringTableScreen(TinkeringTableMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 176;
        imageHeight = 166;
        inventoryLabelY = imageHeight - 94;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        g.blit(BG, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        for (int i : TinkeringTableMenu.SIDES) {
            Ghost ghost = ghost(i);
            if (ghost == null) continue;
            Slot s = menu.getSlot(i);
            int x = leftPos + s.x, y = topPos + s.y;
            if (ghost.sprite() != null) {
                g.blitSprite(ghost.sprite(), x, y, 16, 16);
            } else {
                g.renderFakeItem(ghost.item(), x, y);
                g.pose().pushPose();
                g.pose().translate(0, 0, 300);
                g.fill(x, y, x + 16, y + 16, 0xA08B8B8B);   // faded, like a ghost item
                g.pose().popPose();
            }
        }
        TinkeringTableMenu.Plan plan = menu.plan(minecraft == null ? null : minecraft.level);
        if (plan.result().isEmpty() && plan.message() != null)
            g.blitSprite(ERROR, leftPos + TinkeringTableMenu.ARROW_X - 3, topPos + TinkeringTableMenu.CY - 3, 28, 21);
    }

    // ---- what empty slots show -----------------------------------------------------------------------------------

    private Ghost ghost(int index) {
        if (menu.getSlot(index).hasItem()) return null;
        PartType.Slot role = PartType.Slot.values()[index];
        ItemStack centre = menu.getSlot(TinkeringTableMenu.CENTRE).getItem();

        if (centre.getItem() instanceof PatternItem pi) return materialGhost(index, pi.part());

        List<GearType> types = new ArrayList<>();
        if (GearStats.isGear(centre)) {
            GearType t = GearStats.type(centre);
            if (t != null) types.add(t);
        } else {
            boolean any = false;
            for (int i : TinkeringTableMenu.SIDES) any |= menu.getSlot(i).hasItem();
            if (!any) return null;
            for (GearType t : GearType.values()) {
                boolean fits = true;
                for (int i : TinkeringTableMenu.SIDES) {
                    ItemStack s = menu.getSlot(i).getItem();
                    if (!s.isEmpty() && !fits(t, PartType.Slot.values()[i], s)) fits = false;
                }
                if (fits) types.add(t);
            }
        }
        Map<String, Ghost> options = new LinkedHashMap<>();
        for (GearType t : types) {
            PartType part = t.part(role);
            String id = part != null ? part.id() : t.id() + "_lining";
            Component name = part != null ? Component.translatable("item.tieredgear." + part.id())
                    : Component.translatable("tinkering.tieredgear.slot.handle");
            options.putIfAbsent(id, new Ghost(TieredGear.id("slot/" + id), name, ItemStack.EMPTY));
        }
        return cycle(new ArrayList<>(options.values()));
    }

    /** Could this item be gear type t's part in this slot (a part item, a raw basic item, or a lining piece)? */
    private static boolean fits(GearType t, PartType.Slot slot, ItemStack s) {
        if (s.getItem() instanceof PartItem p) return p.part() == t.part(slot);
        if (t.isArmour()) return slot == PartType.Slot.HANDLE && GearStats.liningOnly(s) && GearStats.type(s) == t;
        ResourceLocation m = GearData.materialOf(s);
        GearMaterial gm = m == null ? null : GearData.material(m);
        return gm != null && gm.isBasic(slot) && t.part(slot) != null;
    }

    /** A pattern in the centre: the material, faded, in the side slots the part's pieces take (up to three). */
    private Ghost materialGhost(int index, PartType part) {
        int needed = Math.min(3, part.count()), pos = -1;
        for (int k = 0; k < FILL.length; k++) if (FILL[k] == index) pos = k;
        if (pos < 0 || pos >= needed) return null;
        ItemStack placed = ItemStack.EMPTY;
        for (int i : FILL) if (placed.isEmpty() && menu.getSlot(i).hasItem()) placed = menu.getSlot(i).getItem();
        if (!placed.isEmpty()) return new Ghost(null, placed.getHoverName(), placed.copyWithCount(1));
        List<Ghost> options = new ArrayList<>();
        for (GearMaterial gm : GearData.materials().values()) {
            if (gm.castable() || !gm.fits(part) || gm.isBasic(part.slot())) continue;
            ItemStack[] items = gm.item().getItems();
            if (items.length > 0) options.add(new Ghost(null, items[0].getHoverName(), items[0].copyWithCount(1)));
        }
        return cycle(options);
    }

    private static Ghost cycle(List<Ghost> options) {
        if (options.isEmpty()) return null;
        return options.get((int) (Util.getMillis() / 1000L % options.size()));
    }

    // ---- text ----------------------------------------------------------------------------------------------------

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        super.renderLabels(g, mouseX, mouseY);
        TinkeringTableMenu.Plan plan = menu.plan(minecraft == null ? null : minecraft.level);
        if (plan.message() != null) {
            int y = MSG_Y;
            List<FormattedCharSequence> lines = font.split(plan.message(), MSG_W);
            for (FormattedCharSequence line : lines.subList(0, Math.min(3, lines.size()))) {
                g.drawString(font, line, MSG_X, y, 0x404040, false);
                y += 9;
            }
        }
    }

    @Override
    protected void renderTooltip(GuiGraphics g, int x, int y) {
        if (hoveredSlot != null && !hoveredSlot.hasItem() && menu.getCarried().isEmpty() && hoveredSlot.index < TinkeringTableMenu.RESULT) {
            g.renderTooltip(font, hint(hoveredSlot.index), x, y);
            return;
        }
        super.renderTooltip(g, x, y);
    }

    private Component hint(int index) {
        if (index == TinkeringTableMenu.CENTRE) return Component.translatable("tinkering.tieredgear.slot.gear");
        Ghost ghost = ghost(index);
        if (ghost != null) return Component.translatable("tinkering.tieredgear.slot.needs", ghost.name());
        if (GearStats.isGear(menu.getSlot(TinkeringTableMenu.CENTRE).getItem()))
            return Component.translatable("tinkering.tieredgear.slot.side_tool");
        return Component.translatable("tinkering.tieredgear.slot." + PartType.Slot.values()[index].name().toLowerCase(java.util.Locale.ROOT));
    }
}
