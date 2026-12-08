package dev.empengines.tieredfoundry;

import com.mojang.serialization.Codec;
import dev.empengines.tieredfoundry.block.CastingBlock;
import dev.empengines.tieredfoundry.block.ControllerBlock;
import dev.empengines.tieredfoundry.block.PartBlock;
import dev.empengines.tieredfoundry.block.TapBlock;
import dev.empengines.tieredfoundry.block.entity.CastingBlockEntity;
import dev.empengines.tieredfoundry.block.entity.ControllerBlockEntity;
import dev.empengines.tieredfoundry.block.entity.PartBlockEntity;
import dev.empengines.tieredfoundry.block.entity.TapBlockEntity;
import dev.empengines.tieredfoundry.item.AnimalGlueItem;
import dev.empengines.tieredfoundry.item.CastItem;
import dev.empengines.tieredfoundry.item.EdibleGlueItem;
import dev.empengines.tieredfoundry.menu.ControllerMenu;
import dev.empengines.tieredfoundry.recipe.AlloyRecipe;
import dev.empengines.tieredfoundry.recipe.CastingRecipe;
import dev.empengines.tieredfoundry.recipe.MeltingRecipe;
import dev.empengines.tieredfoundry.recipe.PartCastingRecipe;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

public final class Registry {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(TieredFoundry.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TieredFoundry.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, TieredFoundry.MODID);
    public static final DeferredRegister<FluidType> FLUID_TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, TieredFoundry.MODID);
    public static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, TieredFoundry.MODID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, TieredFoundry.MODID);
    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, TieredFoundry.MODID);
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, TieredFoundry.MODID);
    public static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, TieredFoundry.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, TieredFoundry.MODID);

    /** Light while the block's LIT is on: heaters while burning, the controller and drains while there's metal or heat. */
    private static java.util.function.ToIntFunction<net.minecraft.world.level.block.state.BlockState> lit(int level) {
        return s -> s.hasProperty(dev.empengines.tieredfoundry.block.FoundryProps.LIT) && s.getValue(dev.empengines.tieredfoundry.block.FoundryProps.LIT) ? level : 0;
    }

    private static BlockBehaviour.Properties bricks() {
        return BlockBehaviour.Properties.ofFullCopy(Blocks.BRICKS);
    }

    private static BlockBehaviour.Properties iron() {
        return BlockBehaviour.Properties.ofFullCopy(Blocks.CAULDRON).strength(3.0F, 6.0F);
    }

    // ---- blocks ------------------------------------------------------------------------------------------------
    public static final DeferredBlock<Block> FIRE_BRICKS = BLOCKS.register("fire_bricks", () -> new Block(bricks().strength(3.0F, 9.0F)));
    /** A tier 2 foundry's corners (tier 1 uses vanilla's Brick Wall). */
    public static final DeferredBlock<net.minecraft.world.level.block.WallBlock> FIRE_BRICK_WALL = BLOCKS.register("fire_brick_wall",
            () -> new net.minecraft.world.level.block.WallBlock(bricks().strength(3.0F, 9.0F).forceSolidOn()));
    public static final DeferredBlock<ControllerBlock> CONTROLLER = BLOCKS.register("foundry_controller", () -> new ControllerBlock(bricks().lightLevel(lit(13))));
    public static final DeferredBlock<dev.empengines.tieredfoundry.block.MelterBlock> MELTER = BLOCKS.register("melter",
            () -> new dev.empengines.tieredfoundry.block.MelterBlock(bricks().lightLevel(lit(13)).noOcclusion()));
    public static final DeferredBlock<PartBlock> SOLID_HEATER = BLOCKS.register("solid_fuel_heater", () -> new PartBlock(PartBlock.Kind.SOLID_HEATER, bricks().lightLevel(lit(12))));
    public static final DeferredBlock<PartBlock> LAVA_HEATER = BLOCKS.register("lava_heater", () -> new PartBlock(PartBlock.Kind.LAVA_HEATER, bricks().lightLevel(lit(14))));
    public static final DeferredBlock<PartBlock> AIR_DUCT = BLOCKS.register("air_duct", () -> new PartBlock(PartBlock.Kind.AIR_DUCT, bricks()));
    public static final DeferredBlock<PartBlock> DRAIN = BLOCKS.register("foundry_drain", () -> new PartBlock(PartBlock.Kind.DRAIN, bricks().lightLevel(lit(10))));
    public static final DeferredBlock<PartBlock> ITEM_HATCH = BLOCKS.register("item_input_hatch", () -> new PartBlock(PartBlock.Kind.ITEM_HATCH, bricks().lightLevel(lit(10))));
    /** A window for a foundry's walls, of either tier (it doesn't count towards the brick kind). */
    public static final DeferredBlock<net.minecraft.world.level.block.TransparentBlock> FOUNDRY_GLASS = BLOCKS.register("foundry_glass",
            () -> new net.minecraft.world.level.block.TransparentBlock(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.GLASS).strength(1.5F, 6.0F)));
    public static final DeferredBlock<PartBlock> ADDITIVE_INPUT = BLOCKS.register("additive_input", () -> new PartBlock(PartBlock.Kind.ADDITIVE_INPUT, bricks().lightLevel(lit(10))));
    /** Iron: built like a Create valve spout. */
    public static final DeferredBlock<TapBlock> TAP = BLOCKS.register("foundry_tap", () -> new TapBlock(iron().noOcclusion().strength(2.5F)));
    /** Iron table on girder legs. */
    public static final DeferredBlock<CastingBlock> CASTING_TABLE = BLOCKS.register("casting_table", () -> new CastingBlock(false, iron().noOcclusion()));
    /** Retired in 0.2 (a tap now pours into a vanilla cauldron); still registered so placed basins keep working. */
    public static final DeferredBlock<CastingBlock> CASTING_BASIN = BLOCKS.register("casting_basin", () -> new CastingBlock(true, bricks().noOcclusion()));
    /** One layer of the mixing drum in the middle of a foundry's inside; alloying needs it turning. Iron, like the tap. */
    public static final DeferredBlock<dev.empengines.tieredfoundry.block.AgitatorBlock> AGITATOR = BLOCKS.register("foundry_agitator",
            () -> new dev.empengines.tieredfoundry.block.AgitatorBlock(iron().noOcclusion()));
    /** A vanilla cauldron with molten metal poured in; turns back into a cauldron once emptied. No item. */
    public static final DeferredBlock<dev.empengines.tieredfoundry.block.MoltenCauldronBlock> MOLTEN_CAULDRON = BLOCKS.register("molten_cauldron",
            () -> new dev.empengines.tieredfoundry.block.MoltenCauldronBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.CAULDRON).lightLevel(s -> 9)));

    // ---- items ---------------------------------------------------------------------------------------------------
    public static final DeferredItem<BlockItem> FIRE_BRICKS_ITEM = ITEMS.registerSimpleBlockItem(FIRE_BRICKS);
    public static final DeferredItem<BlockItem> FIRE_BRICK_WALL_ITEM = ITEMS.registerSimpleBlockItem(FIRE_BRICK_WALL);
    public static final DeferredItem<BlockItem> CONTROLLER_ITEM = ITEMS.registerSimpleBlockItem(CONTROLLER);
    public static final DeferredItem<BlockItem> MELTER_ITEM = ITEMS.registerSimpleBlockItem(MELTER);
    public static final DeferredItem<BlockItem> SOLID_HEATER_ITEM = ITEMS.registerSimpleBlockItem(SOLID_HEATER);
    public static final DeferredItem<BlockItem> LAVA_HEATER_ITEM = ITEMS.registerSimpleBlockItem(LAVA_HEATER);
    public static final DeferredItem<BlockItem> AIR_DUCT_ITEM = ITEMS.registerSimpleBlockItem(AIR_DUCT);
    public static final DeferredItem<BlockItem> DRAIN_ITEM = ITEMS.registerSimpleBlockItem(DRAIN);
    public static final DeferredItem<BlockItem> ITEM_HATCH_ITEM = ITEMS.registerSimpleBlockItem(ITEM_HATCH);
    public static final DeferredItem<BlockItem> ADDITIVE_INPUT_ITEM = ITEMS.registerSimpleBlockItem(ADDITIVE_INPUT);
    public static final DeferredItem<BlockItem> FOUNDRY_GLASS_ITEM = ITEMS.registerSimpleBlockItem(FOUNDRY_GLASS);
    public static final DeferredItem<BlockItem> TAP_ITEM = ITEMS.registerSimpleBlockItem(TAP);
    public static final DeferredItem<BlockItem> CASTING_TABLE_ITEM = ITEMS.registerSimpleBlockItem(CASTING_TABLE);
    public static final DeferredItem<BlockItem> AGITATOR_ITEM = ITEMS.registerSimpleBlockItem(AGITATOR);
    public static final DeferredItem<BlockItem> CASTING_BASIN_ITEM = ITEMS.registerSimpleBlockItem(CASTING_BASIN);
    public static final DeferredItem<Item> FIRE_CLAY = ITEMS.registerSimpleItem("fire_clay");
    public static final DeferredItem<Item> FIRE_BRICK = ITEMS.registerSimpleItem("fire_brick");
    /** Thrown into a foundry, boosts ore yield while charges last (see Config.ADDITIVE_*). */
    public static final DeferredItem<Item> CRUSHED_CALCITE = ITEMS.registerSimpleItem("crushed_calcite");
    /** Cast from molten horse/deer glue through a ball mould. Edible (nausea + poison); + an iron plate makes animal glue. */
    public static final DeferredItem<EdibleGlueItem> HORSE_GLUE = ITEMS.register("horse_glue", () -> new EdibleGlueItem(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<EdibleGlueItem> DEER_GLUE = ITEMS.register("deer_glue", () -> new EdibleGlueItem(new Item.Properties().stacksTo(16)));
    /** Non-edible; sneak-use swaps between Create super glue and Aeronautics honey glue. */
    public static final DeferredItem<AnimalGlueItem> ANIMAL_GLUE = ITEMS.register("animal_glue", () -> new AnimalGlueItem(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<CastItem> GOLD_CAST = ITEMS.register("gold_cast", () -> new CastItem(false, new Item.Properties().stacksTo(16)));
    public static final DeferredItem<CastItem> SAND_CAST = ITEMS.register("sand_cast", () -> new CastItem(true, new Item.Properties().stacksTo(16)));

    // ---- data components -----------------------------------------------------------------------------------------
    /** What a cast is shaped like: "ingot", "nugget", "plate", "gem", "rod", "gear", or "item:<id>". */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> PATTERN = COMPONENTS.registerComponentType("pattern",
            b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    /** Animal glue mode: false = super glue, true = honey glue. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> GLUE_MODE = COMPONENTS.registerComponentType("glue_mode",
            b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));

    // ---- block entities ------------------------------------------------------------------------------------------
    public static final Supplier<BlockEntityType<ControllerBlockEntity>> CONTROLLER_BE = BLOCK_ENTITIES.register("controller",
            () -> BlockEntityType.Builder.of(ControllerBlockEntity::new, CONTROLLER.get(), MELTER.get()).build(null));
    public static final Supplier<BlockEntityType<PartBlockEntity>> PART_BE = BLOCK_ENTITIES.register("part",
            () -> BlockEntityType.Builder.of(PartBlockEntity::new, SOLID_HEATER.get(), LAVA_HEATER.get(), AIR_DUCT.get(), DRAIN.get(), ITEM_HATCH.get(), ADDITIVE_INPUT.get()).build(null));
    public static final Supplier<BlockEntityType<TapBlockEntity>> TAP_BE = BLOCK_ENTITIES.register("tap",
            () -> BlockEntityType.Builder.of(TapBlockEntity::new, TAP.get()).build(null));
    public static final Supplier<BlockEntityType<dev.empengines.tieredfoundry.block.entity.AgitatorBlockEntity>> AGITATOR_BE = BLOCK_ENTITIES.register("agitator",
            () -> BlockEntityType.Builder.of(dev.empengines.tieredfoundry.block.entity.AgitatorBlockEntity::new, AGITATOR.get()).build(null));
    public static final Supplier<BlockEntityType<CastingBlockEntity>> CASTING_BE = BLOCK_ENTITIES.register("casting",
            () -> BlockEntityType.Builder.of(CastingBlockEntity::new, CASTING_TABLE.get(), CASTING_BASIN.get(), MOLTEN_CAULDRON.get()).build(null));

    // ---- menu ------------------------------------------------------------------------------------------------------
    public static final DeferredHolder<MenuType<?>, MenuType<ControllerMenu>> CONTROLLER_MENU = MENUS.register("controller",
            () -> IMenuTypeExtension.create(ControllerMenu::new));

    // ---- recipes ---------------------------------------------------------------------------------------------------
    public static final DeferredHolder<RecipeType<?>, RecipeType<MeltingRecipe>> MELTING = RECIPE_TYPES.register("melting", () -> RecipeType.simple(TieredFoundry.id("melting")));
    public static final DeferredHolder<RecipeType<?>, RecipeType<AlloyRecipe>> ALLOYING = RECIPE_TYPES.register("alloying", () -> RecipeType.simple(TieredFoundry.id("alloying")));
    public static final DeferredHolder<RecipeType<?>, RecipeType<CastingRecipe>> CASTING = RECIPE_TYPES.register("casting", () -> RecipeType.simple(TieredFoundry.id("casting")));
    public static final DeferredHolder<RecipeType<?>, RecipeType<PartCastingRecipe>> PART_CASTING = RECIPE_TYPES.register("part_casting", () -> RecipeType.simple(TieredFoundry.id("part_casting")));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<PartCastingRecipe>> PART_CASTING_SERIALIZER = SERIALIZERS.register("part_casting", () -> PartCastingRecipe.SERIALIZER);
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<MeltingRecipe>> MELTING_SERIALIZER = SERIALIZERS.register("melting", () -> MeltingRecipe.SERIALIZER);
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<AlloyRecipe>> ALLOYING_SERIALIZER = SERIALIZERS.register("alloying", () -> AlloyRecipe.SERIALIZER);
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<CastingRecipe>> CASTING_SERIALIZER = SERIALIZERS.register("casting", () -> CastingRecipe.SERIALIZER);

    static {
        Molten.registerAll();
    }

    public static final Supplier<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.tieredfoundry"))
            .icon(() -> new ItemStack(CONTROLLER_ITEM.get()))
            .displayItems((params, out) -> {
                for (DeferredHolder<Item, ? extends Item> i : ITEMS.getEntries()) {
                    if (i.get() instanceof CastItem || i.get() == CASTING_BASIN_ITEM.get()) continue;   // the basin is retired
                    out.accept(i.get());
                }
                for (String p : CastItem.creativePatterns()) {
                    out.accept(CastItem.of(GOLD_CAST.get(), p));
                    out.accept(CastItem.of(SAND_CAST.get(), p));
                }
            }).build());

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        FLUID_TYPES.register(bus);
        FLUIDS.register(bus);
        MENUS.register(bus);
        RECIPE_TYPES.register(bus);
        SERIALIZERS.register(bus);
        COMPONENTS.register(bus);
        TABS.register(bus);
    }

    static void capabilities(RegisterCapabilitiesEvent e) {
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, CONTROLLER_BE.get(), (be, side) -> be.input());
        // a melter is its own fluid port: a tap on any side pours from it
        e.registerBlockEntity(Capabilities.FluidHandler.BLOCK, CONTROLLER_BE.get(), (be, side) -> be.isMelter() ? be.moltenHandler() : null);
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, PART_BE.get(), (be, side) -> be.items());
        e.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PART_BE.get(), (be, side) -> be.fluids());
        e.registerBlockEntity(Capabilities.FluidHandler.BLOCK, CASTING_BE.get(), (be, side) -> be.tank());
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, CASTING_BE.get(), (be, side) -> be.items());
    }

    private Registry() {}
}
