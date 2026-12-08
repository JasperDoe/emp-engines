package dev.empengines.engines.loot;

import dev.empengines.engines.Config;
import dev.empengines.engines.EmpyreanEngines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Stripping a log with an axe has a chance (config bark.barkChance) to drop one bark. All of it is data:
 * <ul>
 * <li>block tag emp_engines:bark_logs: the logs that give bark (default: #minecraft:logs);</li>
 * <li>block tag emp_engines:bark_logs_excluded: taken back out (default: the stripped logs and woods);</li>
 * <li>item tag emp_engines:bark: the item dropped, the first one in the tag (default: Farmer's Delight's tree bark).</li>
 * </ul>
 */
@EventBusSubscriber(modid = EmpyreanEngines.MODID)
public final class BarkFromStripping {
    private static final TagKey<Block> LOGS = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(EmpyreanEngines.MODID, "bark_logs"));
    private static final TagKey<Block> EXCLUDED = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(EmpyreanEngines.MODID, "bark_logs_excluded"));
    private static final TagKey<Item> BARK = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(EmpyreanEngines.MODID, "bark"));

    private BarkFromStripping() {}

    @SubscribeEvent
    public static void onStrip(BlockEvent.BlockToolModificationEvent e) {
        if (e.isSimulated() || e.getItemAbility() != ItemAbilities.AXE_STRIP) return;
        if (!(e.getLevel() instanceof Level level) || level.isClientSide) return;
        BlockState state = e.getState();
        if (!state.is(LOGS) || state.is(EXCLUDED)) return;
        if (level.random.nextDouble() >= Config.BARK_CHANCE.get()) return;
        BuiltInRegistries.ITEM.getTag(BARK).flatMap(set -> set.stream().findFirst()).ifPresent(item -> {
            BlockPos pos = e.getPos();
            Block.popResourceFromFace(level, pos, e.getContext().getClickedFace(), new ItemStack(item));
        });
    }
}
