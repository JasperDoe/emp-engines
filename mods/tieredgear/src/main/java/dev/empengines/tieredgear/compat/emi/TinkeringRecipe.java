package dev.empengines.tieredgear.compat.emi;

import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;
import java.util.Locale;

/**
 * One Tinkering Table page in EMI, laid out like the table: assembling shows head, binding and handle top to bottom;
 * swapping, repairing and upgrading show the gear and what goes in with it. The page's line of text sits underneath:
 * {@code emi.tieredgear.tinkering.<kind>.<variant>} when the lang has it (the variant is the gear type, or "lining"),
 * otherwise {@code emi.tieredgear.tinkering.<kind>}.
 */
public class TinkeringRecipe extends BasicEmiRecipe {
    public enum Kind { ASSEMBLE, SWAP, REPAIR, UPGRADE, PART }

    private static final int W = 140, TEXT_COLOUR = 0x404040;
    private final Kind kind;
    private final List<EmiIngredient> in;
    private final List<EmiStack> out;
    private final List<FormattedCharSequence> text;

    /**
     * @param in  ASSEMBLE: head, binding, handle. PART: the pattern, then the material. Otherwise: the gear, then what
     *            goes in with it.
     * @param out the result; for a swap, then the part that comes back.
     */
    public TinkeringRecipe(ResourceLocation id, Kind kind, List<EmiIngredient> in, List<EmiStack> out) {
        this(id, kind, null, in, out);
    }

    /** @param variant picks the page's text: the gear type's id, "lining", or null for the general text. */
    public TinkeringRecipe(ResourceLocation id, Kind kind, String variant, List<EmiIngredient> in, List<EmiStack> out) {
        super(TinkeringEmiPlugin.CATEGORY, id, W, height(kind, variant));
        this.kind = kind;
        this.in = in;
        this.out = out;
        this.text = lines(kind, variant);
        inputs.addAll(in);
        outputs.add(out.get(0));
        if (out.size() > 1) outputs.add(out.get(1));
    }

    private static List<FormattedCharSequence> lines(Kind kind, String variant) {
        String key = "emi.tieredgear.tinkering." + kind.name().toLowerCase(Locale.ROOT);
        if (variant != null && I18n.exists(key + "." + variant)) key += "." + variant;
        return Minecraft.getInstance().font.split(Component.translatable(key), W);
    }

    private static int height(Kind kind, String variant) {
        return (kind == Kind.ASSEMBLE ? 54 : 26) + 3 + lines(kind, variant).size() * 10;
    }

    @Override
    public void addWidgets(WidgetHolder w) {
        int textY;
        if (kind == Kind.ASSEMBLE) {
            for (int i = 0; i < 3; i++) w.addSlot(in.get(i), 18, i * 18);
            w.addTexture(EmiTexture.EMPTY_ARROW, 52, 19);
            w.addSlot(out.get(0), 86, 14).large(true).recipeContext(this);
            textY = 57;
        } else {
            w.addSlot(in.get(0), 4, 4);
            w.addSlot(in.get(1), 26, 4);
            w.addTexture(EmiTexture.EMPTY_ARROW, 52, 5);
            w.addSlot(out.get(0), 86, 0).large(true).recipeContext(this);
            if (out.size() > 1) w.addSlot(out.get(1), 118, 4).recipeContext(this);
            textY = 29;
        }
        for (FormattedCharSequence line : text) {
            w.addText(line, 0, textY, TEXT_COLOUR, false);
            textY += 10;
        }
    }
}
