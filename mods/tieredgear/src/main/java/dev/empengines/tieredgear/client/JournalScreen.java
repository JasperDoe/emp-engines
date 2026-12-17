package dev.empengines.tieredgear.client;

import dev.empengines.tieredgear.data.AttributeDef;
import dev.empengines.tieredgear.data.GearData;
import dev.empengines.tieredgear.data.GearMaterial;
import dev.empengines.tieredgear.data.GearMaterial.Category;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The Smithing Journal, a vanilla-style book in three sections: tool materials, bow and crossbow materials, and armour
 * materials. A material the team has seen gets a page in each section it belongs to, saying what it can be used for
 * there. Once recorded, the page also shows its attributes and the stats for that section.
 */
public class JournalScreen extends Screen {
    private static final int WIDTH = 192, TEXT_WIDTH = 114, LINES_PER_PAGE = 13;

    /** One rendered page: already-wrapped lines (null = a small gap). */
    private final List<List<FormattedCharSequence>> pages = new ArrayList<>();
    private int page;
    private PageButton next, back;

    public JournalScreen() {
        super(Component.translatable("journal.tieredgear.title"));
    }

    // ---- content ----------------------------------------------------------------------------------------------

    private static String pct(float v) {
        int p = Math.round(v * 100);
        return (p > 0 ? "+" : "") + p + "%";
    }

    private static String num(float f) {
        return f == Math.floor(f) ? String.valueOf((int) f) : String.valueOf(f);
    }

    private static Component sub(String key) {
        return Component.translatable("journal.tieredgear." + key).withStyle(ChatFormatting.UNDERLINE);
    }

    private static Component line(String key, Object... args) {
        return Component.translatable("journal.tieredgear." + key, args);
    }

    /** Joins the non-null parts with " · ". */
    private static Component joined(List<Component> parts) {
        MutableComponent out = Component.empty();
        boolean first = true;
        for (Component c : parts) {
            if (c == null) continue;
            if (!first) out.append(" · ");
            out.append(c);
            first = false;
        }
        return out;
    }

    /** An attribute's text on armour ("…desc.armour" in the lang file), or its usual text where armour has none. */
    private static Component armourDescription(ResourceLocation a) {
        String key = "attribute." + a.getNamespace() + "." + a.getPath() + ".desc.armour";
        return net.minecraft.client.resources.language.I18n.exists(key) ? Component.translatable(key) : AttributeDef.description(a);
    }

    /** An attribute's text on bows and arrows ("…desc.bow"), or null where it has none of its own. */
    private static Component bowDescription(ResourceLocation a) {
        String key = "attribute." + a.getNamespace() + "." + a.getPath() + ".desc.bow";
        return net.minecraft.client.resources.language.I18n.exists(key) ? Component.translatable(key) : null;
    }

    private static List<Component> materialPage(ResourceLocation id, GearMaterial m, Category cat) {
        List<Component> out = new ArrayList<>();
        out.add(GearMaterial.name(id).copy().withStyle(ChatFormatting.BOLD));
        MutableComponent uses = Component.empty();
        List<String> keys = m.uses(cat);
        for (int i = 0; i < keys.size(); i++) {
            if (i > 0) uses.append(", ");
            uses.append(Component.translatable("journal.tieredgear.use." + keys.get(i)));
        }
        out.add(Component.translatable("journal.tieredgear.used_for", uses).withStyle(ChatFormatting.DARK_GRAY));

        if (!ClientJournal.knows(id)) {
            out.add(Component.empty());
            out.add(Component.translatable("journal.tieredgear.unrecorded").withStyle(ChatFormatting.DARK_AQUA));
            return out;
        }

        for (ResourceLocation a : m.attributes()) {
            out.add(Component.empty());
            out.add(AttributeDef.name(a).copy().withStyle(ChatFormatting.DARK_AQUA));
            Component bow = bowDescription(a);
            if (cat == Category.ARMOUR) out.add(armourDescription(a));
            else if (cat == Category.BOWS && bow != null) out.add(bow);
            else {
                out.add(AttributeDef.description(a));
                if (cat == Category.TOOLS && bow != null) {   // also works on arrow hits
                    out.add(Component.translatable("journal.tieredgear.on_bows").withStyle(ChatFormatting.DARK_GRAY));
                    out.add(bow);
                }
            }
        }

        switch (cat) {
            case TOOLS -> {
                m.head().ifPresent(h -> {
                    out.add(Component.empty());
                    out.add(sub("as_toolhead"));
                    out.add(line("head_stats", h.durability(), num(h.miningSpeed()), "+" + num(h.damage())));
                    out.add(line("mines_up_to", Component.translatable("journal.tieredgear.tier." + h.incorrectFor().location().getPath())));
                });
                m.handle().ifPresent(h -> {
                    out.add(Component.empty());
                    out.add(sub("as_handle"));
                    out.add(joined(java.util.Arrays.asList(line("durability_x", num(h.durability())),
                            h.attackSpeed() != 0 ? line("attack_speed", pct(h.attackSpeed())) : null,
                            h.miningSpeed() != 0 ? line("mining_speed", pct(h.miningSpeed())) : null)));
                });
                if (m.binding()) {
                    out.add(Component.empty());
                    out.add(sub("as_binding"));
                    out.add(line("no_stats"));
                }
            }
            case BOWS -> {
                m.bow().ifPresent(b -> {
                    b.limbs().ifPresent(l -> {
                        out.add(Component.empty());
                        out.add(sub("as_limbs"));
                        out.add(line("limb_stats", l.durability(), num(l.drawPower()), num(l.drawTime())));
                    });
                    b.string().ifPresent(s -> {
                        out.add(Component.empty());
                        out.add(sub("as_string"));
                        out.add(s.drawSpeed() == 0 && s.accuracy() == 0 && s.arrowSpeed() == 0 ? line("no_stats") : joined(java.util.Arrays.asList(
                                s.drawSpeed() != 0 ? line("draw_speed", pct(s.drawSpeed())) : null,
                                s.accuracy() != 0 ? line("accuracy", pct(s.accuracy())) : null,
                                s.arrowSpeed() != 0 ? line("arrow_speed", pct(s.arrowSpeed())) : null)));
                    });
                    if (b.grip()) {
                        out.add(Component.empty());
                        out.add(sub("as_grip"));
                        out.add(line("no_stats"));
                    }
                });
                m.arrow().ifPresent(a -> {
                    a.head().ifPresent(d -> {
                        out.add(Component.empty());
                        out.add(sub("as_arrow_head"));
                        out.add(line("arrow_damage", num(d)));
                    });
                    a.shaft().ifPresent(s -> {
                        out.add(Component.empty());
                        out.add(sub("as_shaft"));
                        out.add(s.arrowSpeed() == 0 && s.accuracy() == 0 && s.recovery() == 0 ? line("no_stats") : joined(java.util.Arrays.asList(
                                s.arrowSpeed() != 0 ? line("arrow_speed", pct(s.arrowSpeed())) : null,
                                s.accuracy() != 0 ? line("accuracy", pct(s.accuracy())) : null,
                                s.recovery() != 0 ? line("recovery", pct(s.recovery())) : null)));
                    });
                    if (a.fletching()) {
                        out.add(Component.empty());
                        out.add(sub("as_fletching"));
                        out.add(line("no_stats"));
                    }
                });
            }
            case ARMOUR -> {
                m.armour().ifPresent(a -> {
                    a.plates().ifPresent(p -> {
                        out.add(Component.empty());
                        out.add(sub("as_plates"));
                        out.add(joined(java.util.Arrays.asList(line("armour_set", p.armour()),
                                p.toughness() != 0 ? line("toughness", num(p.toughness())) : null,
                                line("durability_x", p.durability()),
                                p.knockback() != 0 ? line("knockback", pct(p.knockback())) : null)));
                    });
                    a.rivets().ifPresent(r -> {
                        out.add(Component.empty());
                        out.add(sub("as_rivets"));
                        out.add(r.durability() != 1f ? line("durability_x", num(r.durability())) : line("no_stats"));
                    });
                    a.lining().ifPresent(l -> {
                        out.add(Component.empty());
                        out.add(sub("as_lining"));
                        out.add(line("lining_alone", joined(java.util.Arrays.asList(line("armour_set", l.armour()), line("durability_x", l.durability())))));
                        out.add(line("lining_under", joined(java.util.Arrays.asList(line("durability_x", num(l.underDurability())),
                                l.knockback() != 0 ? line("knockback_piece", pct(l.knockback())) : null))));
                    });
                });
            }
        }
        return out;
    }

    /** Lays the content out into book pages: contents, then each section's cover and its material pages. */
    private void build() {
        pages.clear();
        Map<Category, List<ResourceLocation>> sections = new EnumMap<>(Category.class);
        for (Category c : Category.values()) sections.put(c, new ArrayList<>());
        for (var e : GearData.materials().entrySet()) {
            if (!ClientJournal.seen(e.getKey())) continue;
            for (Category c : Category.values()) if (e.getValue().in(c)) sections.get(c).add(e.getKey());
        }

        // section pages first, so the contents page can give page numbers
        List<List<FormattedCharSequence>> body = new ArrayList<>();
        Map<Category, Integer> startPage = new EnumMap<>(Category.class);
        for (Category c : Category.values()) {
            List<ResourceLocation> mats = sections.get(c);
            if (mats.isEmpty()) continue;
            startPage.put(c, 2 + body.size());
            List<Component> cover = new ArrayList<>();
            cover.add(Component.translatable("journal.tieredgear.section." + c.name().toLowerCase()).withStyle(ChatFormatting.BOLD));
            cover.add(Component.empty());
            for (ResourceLocation id : mats) {
                MutableComponent n = GearMaterial.name(id).copy();
                cover.add(ClientJournal.knows(id) ? n : n.withStyle(ChatFormatting.GRAY));
            }
            body.addAll(paginate(cover));
            for (ResourceLocation id : mats) body.addAll(paginate(materialPage(id, GearData.material(id), c)));
        }

        List<Component> contents = new ArrayList<>();
        contents.add(Component.translatable("journal.tieredgear.title").withStyle(ChatFormatting.BOLD));
        contents.add(Component.empty());
        if (startPage.isEmpty()) {
            contents.add(Component.translatable("journal.tieredgear.empty"));
            contents.add(Component.empty());
            contents.add(Component.translatable("journal.tieredgear.empty_hint"));
        } else {
            for (Category c : Category.values()) {
                Integer p = startPage.get(c);
                if (p == null) continue;
                contents.add(Component.translatable("journal.tieredgear.contents_line",
                        Component.translatable("journal.tieredgear.section." + c.name().toLowerCase()), p));
            }
            contents.add(Component.empty());
            contents.add(Component.translatable("journal.tieredgear.contents_hint").withStyle(ChatFormatting.DARK_GRAY));
        }
        pages.addAll(paginate(contents));
        // the contents page may in theory run long; page numbers above assume one page
        pages.addAll(body);
    }

    private List<List<FormattedCharSequence>> paginate(List<Component> content) {
        List<List<FormattedCharSequence>> out = new ArrayList<>();
        List<FormattedCharSequence> current = new ArrayList<>();
        for (Component c : content) {
            if (c.getString().isEmpty()) {
                if (!current.isEmpty()) current.add(null);
                continue;
            }
            for (FormattedCharSequence l : font.split(c, TEXT_WIDTH)) {
                if (current.size() >= LINES_PER_PAGE) {
                    out.add(current);
                    current = new ArrayList<>();
                }
                current.add(l);
            }
        }
        if (!current.isEmpty() || out.isEmpty()) out.add(current);
        return out;
    }

    // ---- screen -----------------------------------------------------------------------------------------------

    @Override
    protected void init() {
        build();
        page = Math.min(page, pages.size() - 1);
        int left = (width - WIDTH) / 2;
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(width / 2 - 100, 196, 200, 20).build());
        next = addRenderableWidget(new PageButton(left + 116, 159, true, b -> turn(1), true));
        back = addRenderableWidget(new PageButton(left + 43, 159, false, b -> turn(-1), true));
        updateButtons();
    }

    private void turn(int by) {
        page = Math.max(0, Math.min(pages.size() - 1, page + by));
        updateButtons();
    }

    private void updateButtons() {
        if (next != null) next.visible = page < pages.size() - 1;
        if (back != null) back.visible = page > 0;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        g.blit(BookViewScreen.BOOK_LOCATION, (width - WIDTH) / 2, 2, 0, 0, WIDTH, WIDTH);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        int left = (width - WIDTH) / 2;
        Component pageNo = Component.translatable("book.pageIndicator", page + 1, pages.size());
        g.drawString(font, pageNo, left - font.width(pageNo) + WIDTH - 44, 18, 0, false);
        int y = 32;
        for (FormattedCharSequence l : pages.get(page)) {
            if (l == null) {
                y += 5;
                continue;
            }
            g.drawString(font, l, left + 36, y, 0, false);
            y += 9;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
