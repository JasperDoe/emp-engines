package dev.empengines.tieredgear;

import com.mojang.serialization.Codec;
import dev.empengines.tieredgear.block.TinkeringTableBlock;
import dev.empengines.tieredgear.data.GearData;
import dev.empengines.tieredgear.data.GearMaterial;
import dev.empengines.tieredgear.gear.GearLevel;
import dev.empengines.tieredgear.gear.GearParts;
import dev.empengines.tieredgear.gear.GearStats;
import dev.empengines.tieredgear.gear.GearType;
import dev.empengines.tieredgear.gear.PartType;
import dev.empengines.tieredgear.item.GearArmorItem;
import dev.empengines.tieredgear.item.GearAxeItem;
import dev.empengines.tieredgear.item.GearHoeItem;
import dev.empengines.tieredgear.item.GearPickaxeItem;
import dev.empengines.tieredgear.item.GearShovelItem;
import dev.empengines.tieredgear.item.GearSwordItem;
import dev.empengines.tieredgear.item.JournalItem;
import dev.empengines.tieredgear.item.PartItem;
import dev.empengines.tieredgear.item.PatternItem;
import dev.empengines.tieredgear.menu.TinkeringTableMenu;
import dev.empengines.tieredgear.recipe.JournalRecordRecipe;
import dev.empengines.tieredgear.recipe.PatternPartRecipe;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public final class Registry {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TieredGear.MODID);
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(TieredGear.MODID);
    public static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, TieredGear.MODID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, TieredGear.MODID);
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, TieredGear.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, TieredGear.MODID);
    public static final DeferredRegister<net.minecraft.world.item.ArmorMaterial> ARMOR_MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, TieredGear.MODID);

    /**
     * The one armour material every Tiered Gear piece uses. Armour points, toughness and knockback resistance come
     * from the parts (GearStats); this only gives the equip sound, enchantability (iron's, like the tools' tier) and the
     * three tinted worn layers (the textures are picked per stack by GearArmorItem, the colours by the client).
     */
    public static final DeferredHolder<net.minecraft.world.item.ArmorMaterial, net.minecraft.world.item.ArmorMaterial> GEAR_ARMOR =
            ARMOR_MATERIALS.register("gear", () -> new net.minecraft.world.item.ArmorMaterial(
                    java.util.Map.of(net.minecraft.world.item.ArmorItem.Type.HELMET, 0, net.minecraft.world.item.ArmorItem.Type.CHESTPLATE, 0,
                            net.minecraft.world.item.ArmorItem.Type.LEGGINGS, 0, net.minecraft.world.item.ArmorItem.Type.BOOTS, 0,
                            net.minecraft.world.item.ArmorItem.Type.BODY, 0),
                    9, net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_IRON, net.minecraft.world.item.crafting.Ingredient::of,
                    // drawn in order: lining (under), plating, bolts (rivets); each tinted by its part's material
                    List.of(new net.minecraft.world.item.ArmorMaterial.Layer(TieredGear.id("gear"), "_lining", true),
                            new net.minecraft.world.item.ArmorMaterial.Layer(TieredGear.id("gear"), "_plating", true),
                            new net.minecraft.world.item.ArmorMaterial.Layer(TieredGear.id("gear"), "_rivets", true)), 0F, 0F));

    // ---- data components ---------------------------------------------------------------------------------------

    /** On part items: what they are made of. */
    public static final Supplier<DataComponentType<ResourceLocation>> MATERIAL = COMPONENTS.registerComponentType("material",
            b -> b.persistent(ResourceLocation.CODEC).networkSynchronized(ResourceLocation.STREAM_CODEC));
    public static final Supplier<DataComponentType<GearParts>> PARTS = COMPONENTS.registerComponentType("parts",
            b -> b.persistent(GearParts.CODEC).networkSynchronized(GearParts.STREAM));
    public static final Supplier<DataComponentType<GearLevel>> LEVEL = COMPONENTS.registerComponentType("level",
            b -> b.persistent(GearLevel.CODEC).networkSynchronized(GearLevel.STREAM));
    public static final Supplier<DataComponentType<List<ResourceLocation>>> UPGRADES = COMPONENTS.registerComponentType("upgrades",
            b -> b.persistent(ResourceLocation.CODEC.listOf()).networkSynchronized(ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list())));
    public static final Supplier<DataComponentType<Boolean>> BROKEN = COMPONENTS.registerComponentType("broken",
            b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
    /** Game time each part (head, handle, binding) was fitted, for Oxidising. */
    public static final Supplier<DataComponentType<List<Long>>> FITTED = COMPONENTS.registerComponentType("fitted",
            b -> b.persistent(Codec.LONG.listOf()).networkSynchronized(ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list())));
    /** Set once a Sacrificial part has saved the gear; cleared when that part is replaced. */
    public static final Supplier<DataComponentType<Boolean>> CORRODED = COMPONENTS.registerComponentType("corroded",
            b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));

    // ---- blocks and items --------------------------------------------------------------------------------------

    public static final DeferredBlock<TinkeringTableBlock> TINKERING_TABLE = BLOCKS.register("tinkering_table",
            () -> new TinkeringTableBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5F).sound(SoundType.WOOD)));
    public static final DeferredItem<BlockItem> TINKERING_TABLE_ITEM = ITEMS.registerSimpleBlockItem(TINKERING_TABLE);

    public static final DeferredItem<JournalItem> JOURNAL = ITEMS.register("smithing_journal", () -> new JournalItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> BLANK_PATTERN = ITEMS.register("blank_pattern", () -> new Item(new Item.Properties()));

    public static final Map<PartType, DeferredItem<PartItem>> PART_ITEMS = new EnumMap<>(PartType.class);
    public static final Map<PartType, DeferredItem<PatternItem>> PATTERNS = new EnumMap<>(PartType.class);

    static {
        for (PartType p : PartType.values()) {
            PART_ITEMS.put(p, ITEMS.register(p.id(), () -> new PartItem(p, new Item.Properties())));
            PATTERNS.put(p, ITEMS.register(p.id() + "_pattern", () -> new PatternItem(p, new Item.Properties().stacksTo(1))));
        }
    }

    public static final DeferredItem<GearPickaxeItem> PICKAXE = ITEMS.register("pickaxe",
            () -> new GearPickaxeItem(Tiers.WOOD, new Item.Properties()));
    public static final DeferredItem<GearAxeItem> AXE = ITEMS.register("axe",
            () -> new GearAxeItem(Tiers.WOOD, new Item.Properties()));
    public static final DeferredItem<GearShovelItem> SHOVEL = ITEMS.register("shovel",
            () -> new GearShovelItem(Tiers.WOOD, new Item.Properties()));
    public static final DeferredItem<GearHoeItem> HOE = ITEMS.register("hoe",
            () -> new GearHoeItem(Tiers.WOOD, new Item.Properties()));
    public static final DeferredItem<GearSwordItem> SWORD = ITEMS.register("sword",
            () -> new GearSwordItem(Tiers.WOOD, new Item.Properties()));

    public static final DeferredItem<GearPickaxeItem> HAMMER = ITEMS.register("hammer",
            () -> new GearPickaxeItem(GearType.HAMMER, Tiers.WOOD, new Item.Properties()));
    public static final DeferredItem<GearShovelItem> EXCAVATOR = ITEMS.register("excavator",
            () -> new GearShovelItem(GearType.EXCAVATOR, Tiers.WOOD, new Item.Properties()));
    public static final DeferredItem<GearAxeItem> SAW = ITEMS.register("saw",
            () -> new GearAxeItem(GearType.SAW, Tiers.WOOD, new Item.Properties()));

    public static final DeferredItem<dev.empengines.tieredgear.item.GearKnifeItem> KNIFE = ITEMS.register("knife",
            () -> new dev.empengines.tieredgear.item.GearKnifeItem(Tiers.WOOD, new Item.Properties()));
    public static final DeferredItem<dev.empengines.tieredgear.item.GearBowItem> BOW = ITEMS.register("bow",
            () -> new dev.empengines.tieredgear.item.GearBowItem(new Item.Properties().durability(384)));
    public static final DeferredItem<dev.empengines.tieredgear.item.GearCrossbowItem> CROSSBOW = ITEMS.register("crossbow",
            () -> new dev.empengines.tieredgear.item.GearCrossbowItem(new Item.Properties().durability(465)
                    .component(net.minecraft.core.component.DataComponents.CHARGED_PROJECTILES, net.minecraft.world.item.component.ChargedProjectiles.EMPTY)));
    public static final DeferredItem<dev.empengines.tieredgear.item.GearArrowItem> ARROW = ITEMS.register("arrow",
            () -> new dev.empengines.tieredgear.item.GearArrowItem(new Item.Properties()));

    public static final Map<GearType, DeferredItem<GearArmorItem>> ARMOUR = new EnumMap<>(GearType.class);

    static {
        for (GearType t : GearType.armour()) {
            ARMOUR.put(t, ITEMS.register(t.id(), () -> new GearArmorItem(t, GEAR_ARMOR,
                    new Item.Properties().durability(t.armourType().getDurability(15)))));
        }
    }

    public static Item gearItem(GearType type) {
        return switch (type) {
            case PICKAXE -> PICKAXE.get();
            case AXE -> AXE.get();
            case SHOVEL -> SHOVEL.get();
            case HOE -> HOE.get();
            case SWORD -> SWORD.get();
            case HAMMER -> HAMMER.get();
            case EXCAVATOR -> EXCAVATOR.get();
            case SAW -> SAW.get();
            case HELMET, CHESTPLATE, LEGGINGS, BOOTS -> ARMOUR.get(type).get();
            case KNIFE -> KNIFE.get();
            case BOW -> BOW.get();
            case CROSSBOW -> CROSSBOW.get();
            case ARROW -> ARROW.get();
        };
    }

    // ---- menus and recipes -------------------------------------------------------------------------------------

    public static final DeferredHolder<MenuType<?>, MenuType<TinkeringTableMenu>> TINKERING_MENU = MENUS.register("tinkering_table",
            () -> IMenuTypeExtension.create((id, inv, buf) -> new TinkeringTableMenu(id, inv)));

    public static final DeferredHolder<RecipeSerializer<?>, SimpleCraftingRecipeSerializer<PatternPartRecipe>> PATTERN_PART = SERIALIZERS.register("pattern_part",
            () -> new SimpleCraftingRecipeSerializer<>(PatternPartRecipe::new));
    public static final DeferredHolder<RecipeSerializer<?>, SimpleCraftingRecipeSerializer<dev.empengines.tieredgear.recipe.LiningDyeRecipe>> LINING_DYE = SERIALIZERS.register("lining_dye",
            () -> new SimpleCraftingRecipeSerializer<>(dev.empengines.tieredgear.recipe.LiningDyeRecipe::new));
    public static final DeferredHolder<RecipeSerializer<?>, SimpleCraftingRecipeSerializer<JournalRecordRecipe>> JOURNAL_RECORD = SERIALIZERS.register("journal_record",
            () -> new SimpleCraftingRecipeSerializer<>(JournalRecordRecipe::new));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.tieredgear"))
            .icon(() -> new ItemStack(TINKERING_TABLE_ITEM.get()))
            .displayItems((params, out) -> {
                out.accept(TINKERING_TABLE_ITEM.get());
                out.accept(JOURNAL.get());
                out.accept(BLANK_PATTERN.get());
                for (var m : dev.empengines.tieredgear.metal.Metals.ITEMS) out.accept(m.get());
                for (PartType p : PartType.values()) out.accept(PATTERNS.get(p).get());
                // parts and finished tools for every material that can be one
                for (var e : GearData.materials().entrySet()) {
                    GearMaterial m = e.getValue();
                    for (PartType p : PartType.values()) {
                        if (m.fits(p) && !m.isBasic(p.slot())) out.accept(PartItem.of(p, e.getKey()));
                    }
                }
                // every head material on each tool, bow and arrow, with plain other parts
                for (GearType t : GearType.tools()) {
                    GearParts plain = GearStats.plainParts(t);
                    for (var e : GearData.materials().entrySet()) {
                        if (!e.getValue().fits(t.head())) continue;
                        out.accept(GearStats.build(t, new GearParts(e.getKey(), plain.handle(), plain.binding())));
                    }
                }
                // armour: every lining worn alone, then every plate material over the first lining, with its own rivets
                ResourceLocation lining = null;
                for (var e : GearData.materials().entrySet()) {
                    if (e.getValue().lining().isEmpty()) continue;
                    if (lining == null) lining = e.getKey();
                    for (GearType t : GearType.armour()) out.accept(GearStats.liningPiece(t, e.getKey()));
                }
                if (lining != null) {
                    for (var e : GearData.materials().entrySet()) {
                        if (e.getValue().plates().isEmpty()) continue;
                        ResourceLocation rivets = e.getValue().rivets().isPresent() ? e.getKey() : null;
                        if (rivets == null) for (var r : GearData.materials().entrySet()) if (r.getValue().rivets().isPresent()) { rivets = r.getKey(); break; }
                        if (rivets == null) continue;
                        for (GearType t : GearType.armour()) out.accept(GearStats.build(t, new GearParts(e.getKey(), lining, rivets)));
                    }
                }
            })
            .build());

    static void register(IEventBus bus) {
        dev.empengines.tieredgear.metal.Metals.init();
        BLOCKS.register(bus);
        ITEMS.register(bus);
        COMPONENTS.register(bus);
        MENUS.register(bus);
        SERIALIZERS.register(bus);
        TABS.register(bus);
        ARMOR_MATERIALS.register(bus);
    }

    private Registry() {}
}
