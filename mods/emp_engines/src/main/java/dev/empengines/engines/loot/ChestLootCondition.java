package dev.empengines.engines.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.empengines.engines.ModRegistry;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;

import java.util.List;

/**
 * Loot condition "emp_engines:chest_loot": true while a loot table is filling a container (a chest, barrel, Lootr
 * chest, trial vault...), from any mod. Told apart by what the game hands the table: a container gets a position
 * and nothing else of these (blocks get a block state and tool, mobs a damage source, fishing a tool). Tables whose
 * path starts with one of {@code exclude} never count (brushing, cat gifts, mob gear, which pass the same way).
 */
public record ChestLootCondition(List<String> exclude) implements LootItemCondition {
    public static final List<String> DEFAULT_EXCLUDE = List.of("gameplay/", "archaeology/", "equipment/", "entities/",
            "blocks/", "shearing/", "spawners/", "dispensers/", "pots/");
    public static final MapCodec<ChestLootCondition> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.listOf().optionalFieldOf("exclude", DEFAULT_EXCLUDE).forGetter(ChestLootCondition::exclude)
    ).apply(i, ChestLootCondition::new));

    @Override
    public LootItemConditionType getType() { return ModRegistry.CHEST_LOOT.get(); }

    @Override
    public boolean test(LootContext ctx) {
        if (!ctx.hasParam(LootContextParams.ORIGIN) || ctx.hasParam(LootContextParams.BLOCK_STATE)
                || ctx.hasParam(LootContextParams.DAMAGE_SOURCE) || ctx.hasParam(LootContextParams.TOOL)) return false;
        String path = ctx.getQueriedLootTableId().getPath();
        for (String prefix : exclude) if (path.startsWith(prefix) || path.contains("/" + prefix)) return false;
        return true;
    }
}
