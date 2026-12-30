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
 * there. Once recorded, the page also shows its attributes and the stats for that section. The contents and each
 * section's list of materials are links to their pages, and a link at the foot of a page goes back up.
 * <p>
 * A page is laid out from blocks (a heading with its text or stats) that stay in one piece: a block that doesn't fit
 * starts the next page, which repeats the title.
 */
public class JournalScreen extends Screen {
    private static final int WIDTH = 192, TEXT_WIDTH = 114, TEXT_X = 36, TEXT_Y = 31, PAGE_HEIGHT = 128, FOOT_Y = 163;
    private static final int LINE = 9, GAP = 6, INDENT = 4, SWATCH = 9;
    private static final int TITLE = 0x3A2616, TEXT = 0x2B231C, LABEL = 0x6E6052, FADED = 0x8C8072, RULE = 0xFFC9B48F;
    private static final int TRAIT = 0x0B6E78, DRAWBACK = 0xA23B22, HEADING = 0x7A4A1E, LINK = 0x1F4E9E, LINK_HOVER = 0x3B7BE0;

    /**
     * One laid-out line.
     *
     * @param x      from the left edge of the text
     * @param right  drawn against the right edge (a stat's value, a page number), or null
     * @param dots   a dotted leader between the two
     * @param swatch the material colour shown before the text, or null
     * @param filled whether that swatch is filled in (recorded) or an outline
     * @param anchor what the line links to, or null
     */
    private record Row(int height, int x, FormattedCharSequence text, int colour, FormattedCharSequence right, boolean dots,
                       Integer swatch, boolean filled, boolean rule, String anchor) {
        static Row text(int x, FormattedCharSequence t, int colour) {
            return new Row(LINE, x, t, colour, null, false, null, false, false, null);
        }

        static Row space(int height, boolean rule) {
            return new Row(height, 0, null, 0, null, false, null, false, rule, null);
        }
    }

    /** One page, and the anchor its foot link goes up to (or null). */
    private record Page(List<Row> rows, String up) {}

    private static final String CONTENTS = "contents";

    private final List<Page> pages = new ArrayList<>();
    /** Anchor to the page it starts on: the contents, a section, or a material in a section. */
    private final Map<String, Integer> anchors = new java.util.HashMap<>();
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

    private static Component tr(String key, Object... args) {
        return Component.translatable("journal.tieredgear." + key, args);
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

    /** Rows that stay together on a page. */
    private final class Block {
        final List<Row> rows = new ArrayList<>();

        Block text(Component c, int colour, int indent) {
            for (FormattedCharSequence l : font.split(c, TEXT_WIDTH - indent)) rows.add(Row.text(indent, l, colour));
            return this;
        }

        Block heading(Component c, int colour) {
            text(c, colour, 0);
            rows.add(Row.space(1, false));
            return this;
        }

        /** "Label ....... value"; the label wraps if the two don't fit on a line. */
        Block stat(String key, String value) {
            return stat(key, Component.literal(value));
        }

        Block stat(String key, Component value) {
            FormattedCharSequence v = value.getVisualOrderText();
            List<FormattedCharSequence> label = font.split(tr("stat." + key), TEXT_WIDTH - INDENT - font.width(v) - 4);
            for (int i = 0; i < label.size(); i++)
                rows.add(new Row(LINE, INDENT, label.get(i), LABEL, i == label.size() - 1 ? v : null, false, null, false, false, null));
            return this;
        }

        /** The stat as a percentage, left out at 0. */
        Block percent(String key, float value) {
            return value == 0 ? this : stat(key, pct(value));
        }

        /** As percent, for a stat that is itself a reduction ("Less knockback 40%"). */
        Block reduction(String key, float value) {
            return value == 0 ? this : stat(key, Math.round(value * 100) + "%");
        }

        /** Whether anything follows the heading. */
        boolean hasStats() {
            return rows.get(rows.size() - 1).text() != null;
        }
    }

    private Block part(String key) {
        return new Block().heading(tr(key), HEADING);
    }

    /** The title across the top of a page, with a line under it. */
    private Block title(Component c) {
        Block b = new Block();
        for (FormattedCharSequence l : font.split(c.copy().withStyle(ChatFormatting.BOLD), TEXT_WIDTH))
            b.rows.add(Row.text((TEXT_WIDTH - font.width(l)) / 2, l, TITLE));
        b.rows.add(Row.space(5, true));
        return b;
    }

    private List<Block> materialPage(ResourceLocation id, GearMaterial m, Category cat) {
        List<Block> out = new ArrayList<>();
        MutableComponent uses = Component.empty();
        List<String> keys = m.uses(cat);
        for (int i = 0; i < keys.size(); i++) {
            if (i > 0) uses.append(", ");
            uses.append(tr("use." + keys.get(i)));
        }
        out.add(new Block().text(tr("used_for", uses), LABEL, 0));

        if (!ClientJournal.knows(id)) {
            out.add(new Block().text(tr("unrecorded"), TRAIT, 0));
            return out;
        }

        for (ResourceLocation a : m.attributes()) {
            Component bow = bowDescription(a);
            Block b = new Block().heading(AttributeDef.name(a), GearData.attribute(a).downside() ? DRAWBACK : TRAIT);
            b.text(cat == Category.ARMOUR ? armourDescription(a) : cat == Category.BOWS && bow != null ? bow : AttributeDef.description(a), TEXT, INDENT);
            out.add(b);
            if (cat == Category.TOOLS && bow != null) {   // also works on arrow hits
                out.add(new Block().heading(tr("on_bows", AttributeDef.name(a)), TRAIT).text(bow, TEXT, INDENT));
            }
        }

        List<Component> plain = new ArrayList<>();   // parts that change no stats, listed together at the end
        switch (cat) {
            case TOOLS -> {
                m.head().ifPresent(h -> out.add(part("as_toolhead").stat("durability", String.valueOf(h.durability()))
                        .stat("mining_speed", num(h.miningSpeed())).stat("damage", "+" + num(h.damage()))
                        .stat("mines_up_to", tr("tier." + h.incorrectFor().location().getPath()))));
                m.handle().ifPresent(h -> out.add(part("as_handle").stat("durability", "x" + num(h.durability()))
                        .percent("attack_speed", h.attackSpeed()).percent("mining_speed", h.miningSpeed())));
                if (m.binding()) plain.add(tr("use.binding"));
            }
            case BOWS -> {
                m.bow().ifPresent(b -> {
                    b.limbs().ifPresent(l -> out.add(part("as_limbs").stat("durability", String.valueOf(l.durability()))
                            .stat("draw_power", "x" + num(l.drawPower())).stat("draw_time", num(l.drawTime()) + "s")));
                    b.string().ifPresent(s -> addPart(out, plain, "string", part("as_string").percent("draw_speed", s.drawSpeed())
                            .percent("accuracy", s.accuracy()).percent("arrow_speed", s.arrowSpeed())));
                    if (b.grip()) plain.add(tr("use.grip"));
                });
                m.arrow().ifPresent(a -> {
                    a.head().ifPresent(d -> out.add(part("as_arrow_head").stat("damage", num(d))));
                    a.shaft().ifPresent(s -> addPart(out, plain, "shaft", part("as_shaft").percent("arrow_speed", s.arrowSpeed())
                            .percent("accuracy", s.accuracy()).percent("recovery", s.recovery())));
                    if (a.fletching()) plain.add(tr("use.fletching"));
                });
            }
            case ARMOUR -> m.armour().ifPresent(a -> {
                a.plates().ifPresent(p -> {
                    Block b = part("as_plates").stat("armour_set", String.valueOf(p.armour()));
                    if (p.toughness() != 0) b.stat("toughness", num(p.toughness()));
                    out.add(b.stat("durability", "x" + p.durability()).reduction("knockback", p.knockback()));
                });
                a.rivets().ifPresent(r -> {
                    Block b = part("as_rivets");
                    if (r.durability() != 1F) b.stat("durability", "x" + num(r.durability()));
                    addPart(out, plain, "rivets", b);
                });
                a.lining().ifPresent(l -> {
                    out.add(part("as_lining_alone").stat("armour_set", String.valueOf(l.armour())).stat("durability", "x" + l.durability()));
                    out.add(part("as_lining_under").stat("durability", "x" + num(l.underDurability())).reduction("knockback_piece", l.knockback()));
                });
            });
        }
        if (!plain.isEmpty()) {
            MutableComponent names = Component.empty();
            for (int i = 0; i < plain.size(); i++) names.append(i > 0 ? ", " : "").append(plain.get(i));
            out.add(part("no_stats").text(names, LABEL, INDENT));
        }
        return out;
    }

    private static void addPart(List<Block> out, List<Component> plain, String use, Block part) {
        if (part.hasStats()) out.add(part);
        else plain.add(tr("use." + use));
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
        anchors.clear();
        List<Page> body = new ArrayList<>();
        Map<Category, Integer> startPage = new EnumMap<>(Category.class);
        for (Category c : Category.values()) {
            List<ResourceLocation> mats = sections.get(c);
            if (mats.isEmpty()) continue;
            startPage.put(c, body.size());
            anchors.put(c.name(), body.size());
            Block list = new Block();
            for (ResourceLocation id : mats) {
                boolean known = ClientJournal.knows(id);
                List<FormattedCharSequence> name = font.split(GearMaterial.name(id), TEXT_WIDTH - SWATCH);
                for (int i = 0; i < name.size(); i++) list.rows.add(new Row(LINE, SWATCH, name.get(i), known ? LINK : FADED, null, false,
                        i == 0 ? 0xFF000000 | GearData.material(id).color() : null, known, false, anchor(c, id)));
            }
            body.addAll(paginate(title(tr("section." + c.name().toLowerCase())), List.of(list), CONTENTS));
            for (ResourceLocation id : mats) {
                anchors.put(anchor(c, id), body.size());
                body.addAll(paginate(title(GearMaterial.name(id)), materialPage(id, GearData.material(id), c), c.name()));
            }
        }

        // the page numbers depend on how many pages the contents take, and hardly change that: lay it out twice
        int offset = contents(startPage, 1).size();
        List<Page> contents = contents(startPage, offset);
        anchors.replaceAll((a, p) -> p + contents.size());
        anchors.put(CONTENTS, 0);
        pages.addAll(contents);
        pages.addAll(body);
    }

    /** @param startPage each section's first page, counted from the end of the contents ({@code offset} pages) */
    private List<Page> contents(Map<Category, Integer> startPage, int offset) {
        List<Block> out = new ArrayList<>();
        if (startPage.isEmpty()) {
            out.add(new Block().text(tr("empty"), TEXT, 0));
            out.add(new Block().text(tr("empty_hint"), LABEL, 0));
        } else {
            Block list = new Block();
            for (Category c : Category.values()) {
                Integer p = startPage.get(c);
                if (p == null) continue;
                list.rows.add(new Row(LINE + 3, 0, tr("contents." + c.name().toLowerCase()).getVisualOrderText(), LINK,
                        Component.literal(String.valueOf(p + offset + 1)).getVisualOrderText(), true, null, false, false, c.name()));
            }
            out.add(list);
            out.add(new Block().text(tr("contents_hint"), LABEL, 0));
        }
        return paginate(title(title), out, null);
    }

    private static String anchor(Category c, ResourceLocation material) {
        return c.name() + "/" + material;
    }

    /** Fills pages with the blocks, a gap between them and the title on top of each page. */
    private static List<Page> paginate(Block title, List<Block> content, String up) {
        List<Page> out = new ArrayList<>();
        List<Row> current = new ArrayList<>(title.rows);
        int top = height(title.rows), y = top;
        for (Block b : content) {
            int h = height(b.rows);
            if (y > top) {
                // a block longer than a page (a list) just runs on
                if (y + GAP + h > PAGE_HEIGHT && top + h <= PAGE_HEIGHT) {
                    out.add(new Page(current, up));
                    current = new ArrayList<>(title.rows);
                    y = top;
                } else {
                    current.add(Row.space(GAP, false));
                    y += GAP;
                }
            }
            for (Row r : b.rows) {
                if (y + r.height() > PAGE_HEIGHT) {
                    out.add(new Page(current, up));
                    current = new ArrayList<>(title.rows);
                    y = top;
                }
                current.add(r);
                y += r.height();
            }
        }
        out.add(new Page(current, up));
        return out;
    }

    private static int height(List<Row> rows) {
        int h = 0;
        for (Row r : rows) h += r.height();
        return h;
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

    private Component footText(Page p) {
        return Component.translatable("journal.tieredgear." + (CONTENTS.equals(p.up()) ? "to_contents" : "to_list"));
    }

    private int footX(Page p) {
        return (width - WIDTH) / 2 + 91 - font.width(footText(p)) / 2;
    }

    /** The anchor of the link under the mouse, or null. */
    private String linkAt(double mouseX, double mouseY) {
        Page p = pages.get(page);
        int x = (width - WIDTH) / 2 + TEXT_X, y = TEXT_Y;
        for (Row r : p.rows()) {
            if (r.anchor() != null && mouseY >= y && mouseY < y + r.height() && mouseX >= x
                    && mouseX < x + (r.right() != null ? TEXT_WIDTH : r.x() + font.width(r.text()))) return r.anchor();
            y += r.height();
        }
        if (p.up() != null && mouseY >= FOOT_Y && mouseY < FOOT_Y + LINE && mouseX >= footX(p) && mouseX < footX(p) + font.width(footText(p))) return p.up();
        return null;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        Integer to = button == 0 ? anchors.get(linkAt(mouseX, mouseY)) : null;
        if (to == null) return super.mouseClicked(mouseX, mouseY, button);
        page = to;
        updateButtons();
        minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN, 1F));
        return true;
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
        g.drawString(font, pageNo, left - font.width(pageNo) + WIDTH - 44, 18, FADED, false);
        Page p = pages.get(page);
        String hovered = linkAt(mouseX, mouseY);
        int x = left + TEXT_X, y = TEXT_Y;
        for (Row r : p.rows()) {
            draw(g, r, x, y, r.anchor() != null && r.anchor().equals(hovered));
            y += r.height();
        }
        if (p.up() != null) {
            Row foot = Row.text(0, footText(p).getVisualOrderText(), LINK);
            draw(g, foot, footX(p), FOOT_Y, p.up().equals(hovered));
        }
    }

    private void draw(GuiGraphics g, Row r, int x, int y, boolean hover) {
        if (r.rule()) g.fill(x, y + 1, x + TEXT_WIDTH, y + 2, RULE);
        if (r.text() == null) return;
        int colour = hover ? LINK_HOVER : r.colour(), end = x + r.x() + font.width(r.text());
        if (r.swatch() != null) {
            g.fill(x, y + 1, x + 6, y + 7, r.filled() ? 0xFF000000 | TITLE : RULE);
            g.fill(x + 1, y + 2, x + 5, y + 6, r.filled() ? r.swatch() : 0xFFF6EBD2);
        }
        g.drawString(font, r.text(), x + r.x(), y, colour, false);
        if (r.right() != null) {
            int start = x + TEXT_WIDTH - font.width(r.right());
            g.drawString(font, r.right(), start, y, r.anchor() != null ? colour : TEXT, false);
            if (r.dots()) for (int d = start - 4; d > end + 1; d -= 4) g.fill(d, y + 6, d + 1, y + 7, 0xFF000000 | FADED);
        }
        if (hover) g.fill(x + r.x(), y + 8, end, y + 9, 0xFF000000 | colour);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
