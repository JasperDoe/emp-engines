package dev.empengines.estrogendeer;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.minecraft.sounds.SoundEvents;

import java.util.function.Supplier;

/**
 * Deer Urine for Estrogen: a darker twin of Horse Urine. Two water-like fluids (Deer Urine and Filtrated Deer Urine),
 * their buckets and the Deer Urine Bottle. Everything they do is data: recipes and tags in data/estrogen_deer, and
 * Item Drain milking rules in data/&lt;namespace&gt;/drain_milking (see {@link DrainMilking}).
 */
@Mod(EstrogenDeer.MODID)
public final class EstrogenDeer {
    public static final String MODID = "estrogen_deer";

    /** Fluid colours, ARGB: Horse Urine's (140, 139, 5) and (225, 225, 20), darkened. */
    public static final int DEER_URINE_COLOR = 0xFF5C4A08, FILTRATED_DEER_URINE_COLOR = 0xFFA89618;

    static final DeferredRegister<FluidType> TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, MODID);
    static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, MODID);
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);

    public static final Urine DEER_URINE = new Urine("deer_urine", MapColor.COLOR_BROWN);
    public static final Urine FILTRATED_DEER_URINE = new Urine("filtrated_deer_urine", MapColor.TERRACOTTA_YELLOW);

    public static final DeferredItem<Item> DEER_URINE_BOTTLE = ITEMS.register("deer_urine_bottle",
            () -> new DeerUrineBottleItem(new Item.Properties().stacksTo(16).craftRemainder(Items.GLASS_BOTTLE)));

    public EstrogenDeer(IEventBus bus) {
        TYPES.register(bus);
        FLUIDS.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
    }

    public static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(MODID, path); }

    /** One water-like fluid: type, source, flowing, its liquid block and bucket. */
    public static final class Urine {
        public final String name;
        public final DeferredHolder<FluidType, FluidType> type;
        public final DeferredHolder<Fluid, FlowingFluid> source, flowing;
        public final DeferredHolder<Block, LiquidBlock> block;
        public final DeferredItem<Item> bucket;
        private BaseFlowingFluid.Properties props;   // set at the end of the constructor, read lazily by the registry suppliers

        Urine(String name, MapColor color) {
            this.name = name;
            type = TYPES.register(name, () -> new FluidType(FluidType.Properties.create()
                    .descriptionId("fluid_type." + MODID + "." + name).canSwim(true).canDrown(true).canExtinguish(true)
                    .canHydrate(false).canConvertToSource(false).supportsBoating(true)
                    .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL).sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)));
            Supplier<BaseFlowingFluid.Properties> p = () -> this.props;
            source = FLUIDS.register(name, () -> new BaseFlowingFluid.Source(p.get()));
            flowing = FLUIDS.register("flowing_" + name, () -> new BaseFlowingFluid.Flowing(p.get()));
            block = BLOCKS.register(name, () -> new LiquidBlock(source.get(), BlockBehaviour.Properties.of().mapColor(color)
                    .replaceable().noCollission().strength(100F).pushReaction(PushReaction.DESTROY).noLootTable().liquid()));
            bucket = ITEMS.register(name + "_bucket", () -> new BucketItem(source.get(),
                    new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));
            props = new BaseFlowingFluid.Properties(type, source, flowing).bucket(bucket).block(block)
                    .slopeFindDistance(4).levelDecreasePerBlock(1).tickRate(5);
        }
    }
}
