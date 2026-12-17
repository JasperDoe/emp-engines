package dev.empengines.tieredfoundry;

import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.ArrayList;
import java.util.List;

/**
 * The molten fluids. Each has a source, a flowing fluid, a liquid block and a bucket, tagged c:molten_&lt;name&gt; (by
 * the data files), drawn with one shared greyscale texture tinted per fluid. The temperature is only for display and
 * for hot-liquid behaviour; what a recipe needs is in the recipe.
 */
public final class Molten {
    /** name, colour (ARGB), temperature (for display) */
    public record Def(String name, int colour, int temperature) {}

    public static final List<Def> DEFS = List.of(
            new Def("iron", 0xFFE0703C, 950),
            new Def("gold", 0xFFFFC43A, 850),
            new Def("copper", 0xFFE5784E, 800),
            new Def("zinc", 0xFFB7CBC2, 420),
            new Def("brass", 0xFFE2B45A, 900),
            new Def("netherite", 0xFF5A4448, 1500),
            new Def("ancient_debris", 0xFF7A5040, 1500),
            new Def("cinder_iron", 0xFFE0465A, 1100),     // Tiered Gear's Nether and End metals
            new Def("azure", 0xFF4FA3F0, 1200),
            new Def("cinder_steel", 0xFFB3243C, 1600),
            new Def("azure_electrum", 0xFF6FA8FF, 1500),
            new Def("eclipse_steel", 0xFF8A3FB0, 1800),
            new Def("diamond", 0xFF6FE8E0, 1450),
            new Def("shulker", 0xFFA07AAA, 1200),
            new Def("blaze", 0xFFFFB02B, 1000),
            new Def("magma_cream", 0xFFD9541E, 900),
            new Def("ender", 0xFF1E7A6E, 1000),
            new Def("gun_metal", 0xFF6A6E78, 1100),   // Point Blank's gun metal, alloyed from iron and copper
            new Def("glass", 0xFFFFB45E, 1000),
            new Def("horse_glue", 0xFF9A6B2E, 300),
            new Def("deer_glue", 0xFFB08440, 300),
            new Def("lead", 0xFF6B6F8A, 330),          // The Lead Age
            new Def("silver", 0xFFD8DEE8, 960),        // The Silver Age
            new Def("noctite", 0xFF3B2A6B, 1600),      // Create Riftborne
            new Def("electrum", 0xFFF2DE60, 1000),     // Create Crafts & Additions, alloyed from gold and silver
            new Def("bronze", 0xFFC9853A, 950));       // Create: Mechanisms, alloyed from copper and lead

    public static final List<Molten> ALL = new ArrayList<>();

    // Casting units: a nugget is 10 mB, an ingot 90 mB (9 nuggets), a block 810 mB (9 ingots).
    public static final int NUGGET = 10, INGOT = 90, BLOCK = 810;

    /** Molten amount in blocks, ingots and nuggets, e.g. {@code "2 blocks 3 ingots 5 nuggets"}; mB only for a
     * leftover below a nugget. */
    public static String units(int mB) {
        if (mB <= 0) return "0";
        int b = mB / BLOCK, rem = mB % BLOCK;
        int i = rem / INGOT; rem %= INGOT;
        int n = rem / NUGGET, mb = rem % NUGGET;
        StringBuilder sb = new StringBuilder();
        part(sb, b, "block");
        part(sb, i, "ingot");
        part(sb, n, "nugget");
        if (mb > 0) sb.append(mb).append(" mB");
        return sb.toString().strip();
    }

    private static void part(StringBuilder sb, int count, String name) {
        if (count > 0) sb.append(count).append(' ').append(name).append(count == 1 ? "" : "s").append(' ');
    }

    public final Def def;
    public final DeferredHolder<FluidType, FluidType> type;
    public final DeferredHolder<Fluid, BaseFlowingFluid.Source> source;
    public final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> flowing;
    public final DeferredBlock<LiquidBlock> block;
    public final DeferredItem<BucketItem> bucket;
    private BaseFlowingFluid.Properties props;

    private Molten(Def def) {
        this.def = def;
        String n = "molten_" + def.name();
        type = Registry.FLUID_TYPES.register(n, () -> new FluidType(FluidType.Properties.create()
                .descriptionId("fluid." + TieredFoundry.MODID + "." + n)
                .temperature(def.temperature() + 273).density(3000).viscosity(6000).lightLevel(12)
                .canSwim(false).canDrown(false).canExtinguish(false).supportsBoating(false)
                .canConvertToSource(false)));
        source = Registry.FLUIDS.register(n, () -> new BaseFlowingFluid.Source(props()));
        flowing = Registry.FLUIDS.register(n + "_flowing", () -> new BaseFlowingFluid.Flowing(props()));
        block = Registry.BLOCKS.register(n, () -> new LiquidBlock(source.get(),
                BlockBehaviour.Properties.ofFullCopy(Blocks.LAVA).lightLevel(s -> 12)));
        bucket = Registry.ITEMS.register(n + "_bucket", () -> new BucketItem(source.get(),
                new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));
    }

    private BaseFlowingFluid.Properties props() {
        if (props == null) {
            props = new BaseFlowingFluid.Properties(type, source, flowing).bucket(bucket).block(block)
                    .slopeFindDistance(2).levelDecreasePerBlock(2).tickRate(30).explosionResistance(100);
        }
        return props;
    }

    static void registerAll() {
        for (Def d : DEFS) ALL.add(new Molten(d));
    }

    /** Whether this is one of the foundry's molten fluids (source or flowing). */
    public static boolean isMolten(net.minecraft.world.level.material.Fluid f) {
        for (Molten m : ALL) if (m.source.get() == f || m.flowing.get() == f) return true;
        return false;
    }

    /** The registered molten fluid with this name (e.g. "glue"), or null. */
    public static Molten get(String name) {
        for (Molten m : ALL) if (m.def.name().equals(name)) return m;
        return null;
    }
}
