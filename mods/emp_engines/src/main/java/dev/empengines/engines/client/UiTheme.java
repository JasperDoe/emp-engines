package dev.empengines.engines.client;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.PackRepository;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * /uitheme grey|light|dark: picks the menu and HUD look.
 * <ul>
 * <li>grey: vanilla.</li>
 * <li>light: Recolourful Containers.</li>
 * <li>dark (the pack's default): Recolourful Containers DARK on top of Default Dark Mode and its Expansion, which
 * darken every screen Recolourful doesn't cover (EMI, modded screens).</li>
 * </ul>
 * It just switches those resource packs on or off (Options > Resource Packs does the same) and remembers the choice
 * like any resource pack setting.
 */
@EventBusSubscriber(modid = "emp_engines", value = Dist.CLIENT)
public final class UiTheme {
    private static final List<String> THEMES = List.of("grey", "light", "dark");

    private UiTheme() {}

    @SubscribeEvent
    public static void commands(RegisterClientCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("uitheme")
                .executes(c -> { c.getSource().sendSystemMessage(Component.literal("UI theme: " + current() + ". Use /uitheme grey, light or dark.")); return 1; })
                .then(Commands.argument("theme", StringArgumentType.word())
                        .suggests((c, b) -> { for (String s : THEMES) b.suggest(s); return b.buildFuture(); })
                        .executes(c -> set(c.getSource(), StringArgumentType.getString(c, "theme")))));
    }

    private static String key(String id) { return id.toLowerCase(Locale.ROOT).replaceAll("[^a-z]", ""); }

    private static boolean isRecolourful(String id) { return key(id).contains("recolourful"); }

    private static boolean isDarkBase(String id) { return key(id).contains("defaultdarkmode"); }

    private static boolean isTheme(String id) { return isRecolourful(id) || isDarkBase(id); }

    /** Bottom to top: Default Dark Mode, its Expansion, Recolourful. */
    /** A pack that themes a single mod (the FTB Quests theme): kept above the UI theme packs. */
    private static boolean staysOnTop(String id) {
        String k = key(id);
        return k.contains("ftb") && k.contains("quest");
    }

        private static int layer(String id) {
        if (isDarkBase(id)) return key(id).contains("expansion") ? 1 : 0;
        return 2;
    }

    private static String current() {
        PackRepository repo = Minecraft.getInstance().getResourcePackRepository();
        for (String id : repo.getSelectedIds()) if (isRecolourful(id)) return key(id).contains("dark") ? "dark" : "light";
        return "grey";
    }

    private static int set(CommandSourceStack source, String theme) {
        String t = theme.toLowerCase(Locale.ROOT).replace("gray", "grey");
        if (!THEMES.contains(t)) {
            source.sendFailure(Component.literal("Unknown theme: " + theme + " (grey, light or dark)"));
            return 0;
        }
        Minecraft mc = Minecraft.getInstance();
        PackRepository repo = mc.getResourcePackRepository();
        repo.reload();
        List<String> wanted = new ArrayList<>();
        if (!t.equals("grey")) {
            boolean dark = t.equals("dark");
            String recolourful = null;
            for (String id : repo.getAvailableIds()) {
                if (isRecolourful(id) && key(id).contains("dark") == dark) { recolourful = id; break; }
            }
            if (recolourful == null) {
                source.sendFailure(Component.literal("The " + t + " UI pack isn't installed (resourcepacks folder)."));
                return 0;
            }
            if (dark) {
                for (String id : repo.getAvailableIds()) if (isDarkBase(id) && wanted.stream().noneMatch(w -> layer(w) == layer(id))) wanted.add(id);
            }
            wanted.add(recolourful);
            wanted.sort(Comparator.comparingInt(UiTheme::layer));
        }
        List<String> selected = new ArrayList<>(repo.getSelectedIds());
        selected.removeIf(UiTheme::isTheme);
        selected.addAll(wanted);   // last = highest priority
        // packs that restyle one mod's screens on purpose (the FTB Quests theme) stay above the general UI theme
        List<String> onTop = selected.stream().filter(UiTheme::staysOnTop).toList();
        selected.removeAll(onTop);
        selected.addAll(onTop);
        if (selected.equals(new ArrayList<>(repo.getSelectedIds()))) {
            source.sendSystemMessage(Component.literal("UI theme is already " + t + "."));
            return 1;
        }
        repo.setSelected(selected);
        source.sendSystemMessage(Component.literal("UI theme: " + t + " (reloading resources...)").withStyle(ChatFormatting.GRAY));
        mc.execute(() -> mc.options.updateResourcePacks(repo));
        return 1;
    }
}
