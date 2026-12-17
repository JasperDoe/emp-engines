package dev.empengines.tieredgear.metal;

import dev.empengines.tieredgear.Registry;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.ArrayList;
import java.util.List;

/**
 * Tiered Gear's own metals and ores (slice 4): Cinder Iron from the Nether, Azure from the End, and the alloys
 * Cinder Steel, Azure Electrum and Eclipse Steel. Only the blocks and items are registered here: their tags, loot,
 * recipes, world gen and gear stats are data written by tools/tieredgear/gen.py, and what melts and alloys in the
 * foundry is Tiered Foundry data (tools/foundry/gen.py). The ore challenges (burning, lifting) go by item tags.
 */
public final class Metals {
    /** Metals that come as ingot, nugget and storage block. */
    public static final List<String> INGOT_METALS = List.of("cinder_iron", "cinder_steel", "azure_electrum", "eclipse_steel");

    public static final List<DeferredItem<? extends Item>> ITEMS = new ArrayList<>();

    static {
        for (String m : INGOT_METALS) {
            item(m + "_ingot");
            item(m + "_nugget");
            block(m + "_block", metalBlock(m.startsWith("azure") ? MapColor.COLOR_LIGHT_BLUE
                    : m.startsWith("eclipse") ? MapColor.COLOR_PURPLE : MapColor.COLOR_RED));
        }
        item("raw_cinder_iron");
        block("raw_cinder_iron_block", BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED)
                .requiresCorrectToolForDrops().strength(5.0F, 6.0F));
        ore("cinder_iron_ore", BlockBehaviour.Properties.ofFullCopy(Blocks.NETHER_GOLD_ORE).strength(3.0F, 3.0F)
                .sound(SoundType.NETHER_ORE), 0, 0);
        ore("blackstone_cinder_iron_ore", BlockBehaviour.Properties.ofFullCopy(Blocks.GILDED_BLACKSTONE).strength(3.0F, 6.0F), 0, 0);
        item("azure");
        block("azure_block", BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE)
                .requiresCorrectToolForDrops().strength(5.0F, 6.0F).sound(SoundType.AMETHYST));
        ore("azure_ore", BlockBehaviour.Properties.ofFullCopy(Blocks.END_STONE).strength(3.0F, 9.0F), 3, 7);
    }

    private static BlockBehaviour.Properties metalBlock(MapColor colour) {
        return BlockBehaviour.Properties.of().mapColor(colour).requiresCorrectToolForDrops().strength(5.0F, 6.0F).sound(SoundType.METAL);
    }

    private static void item(String id) {
        ITEMS.add(Registry.ITEMS.registerSimpleItem(id));
    }

    private static void block(String id, BlockBehaviour.Properties props) {
        DeferredBlock<Block> b = Registry.BLOCKS.register(id, () -> new Block(props));
        ITEMS.add(Registry.ITEMS.registerSimpleBlockItem(b));
    }

    private static void ore(String id, BlockBehaviour.Properties props, int minXp, int maxXp) {
        DeferredBlock<DropExperienceBlock> b = Registry.BLOCKS.register(id,
                () -> new DropExperienceBlock(UniformInt.of(minXp, maxXp), props.requiresCorrectToolForDrops()));
        ITEMS.add(Registry.ITEMS.registerSimpleBlockItem(b));
    }

    /** Called from Registry so the static block above runs before the registers are handed to the mod bus. */
    public static void init() {}

    private Metals() {}
}
