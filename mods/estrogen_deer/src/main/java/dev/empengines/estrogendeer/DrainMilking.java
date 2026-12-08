package dev.empengines.estrogendeer;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Animals standing on a drain are "milked" into it now and then. Which animals, into which fluid, how much and how
 * often is data: every file in data/&lt;namespace&gt;/drain_milking/ is one rule,
 * <pre>{ "entity": "#estrogen:urine_giving",  (an entity id or #tag)
 *   "fluid": "estrogen:horse_urine",
 *   "amount": 250,                           (mB per milking)
 *   "cooldown": 1200 }                       (ticks before the same animal gives again)</pre>
 * A drain is any block in block tag estrogen_deer:milking_drains with a fluid handler on top (Create's Item Drain by
 * default). Babies are never milked, and the drain must have room for the whole amount.
 */
@EventBusSubscriber(modid = EstrogenDeer.MODID)
public final class DrainMilking extends SimpleJsonResourceReloadListener {
    private static final TagKey<Block> DRAINS = TagKey.create(Registries.BLOCK, EstrogenDeer.id("milking_drains"));
    private static final String NEXT = EstrogenDeer.MODID + ":next_milking";
    private static final int CHECK_EVERY = 20;

    private record Rule(TagKey<EntityType<?>> tag, EntityType<?> type, Fluid fluid, int amount, int cooldown) {
        boolean matches(LivingEntity e) { return tag != null ? e.getType().is(tag) : e.getType() == type; }
    }

    private static volatile List<Rule> rules = List.of();

    private DrainMilking() { super(new Gson(), "drain_milking"); }

    @SubscribeEvent
    public static void reload(AddReloadListenerEvent e) { e.addListener(new DrainMilking()); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Rule> out = new ArrayList<>();
        files.forEach((id, json) -> {
            try {
                JsonObject o = json.getAsJsonObject();
                String entity = GsonHelper.getAsString(o, "entity");
                Fluid fluid = BuiltInRegistries.FLUID.get(ResourceLocation.parse(GsonHelper.getAsString(o, "fluid")));
                if (fluid == Fluids.EMPTY) return;   // that mod isn't loaded
                int amount = GsonHelper.getAsInt(o, "amount", 250), cooldown = GsonHelper.getAsInt(o, "cooldown", 1200);
                if (entity.startsWith("#")) {
                    out.add(new Rule(TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.parse(entity.substring(1))), null, fluid, amount, cooldown));
                } else {
                    BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse(entity))
                            .ifPresent(t -> out.add(new Rule(null, t, fluid, amount, cooldown)));
                }
            } catch (RuntimeException ex) {
                org.slf4j.LoggerFactory.getLogger(EstrogenDeer.MODID).warn("Bad drain_milking rule {}: {}", id, ex.getMessage());
            }
        });
        rules = List.copyOf(out);
    }

    /** A handler on the drain that takes the whole amount, or null. Create's Item Drain refuses fluid through its
     *  capability (it only drains items), so for Create blocks the internal tank is filled directly. */
    private static IFluidHandler fillable(Level level, BlockPos pos, FluidStack milk) {
        for (Direction side : new Direction[]{Direction.UP, null}) {
            IFluidHandler h = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side);
            if (h != null && h.fill(milk, IFluidHandler.FluidAction.SIMULATE) >= milk.getAmount()) return h;
        }
        IFluidHandler tank = CreateTank.of(level.getBlockEntity(pos));
        return tank != null && tank.fill(milk, IFluidHandler.FluidAction.SIMULATE) >= milk.getAmount() ? tank : null;
    }

    /** Create's SmartFluidTankBehaviour.getPrimaryHandler(), by reflection so the mod doesn't need Create to load. */
    private static final class CreateTank {
        private static java.lang.reflect.Method get, primary;
        private static Object type;
        private static boolean failed;

        static IFluidHandler of(net.minecraft.world.level.block.entity.BlockEntity be) {
            if (be == null || failed) return null;
            try {
                if (get == null) {
                    Class<?> behaviour = Class.forName("com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour");
                    Class<?> types = Class.forName("com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType");
                    Class<?> tank = Class.forName("com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour");
                    type = tank.getField("TYPE").get(null);
                    primary = tank.getMethod("getPrimaryHandler");
                    get = behaviour.getMethod("get", net.minecraft.world.level.block.entity.BlockEntity.class, types);
                }
                Object b = get.invoke(null, be, type);
                return b == null ? null : (IFluidHandler) primary.invoke(b);
            } catch (ReflectiveOperationException | LinkageError | ClassCastException ex) {
                failed = true;   // Create isn't loaded, or its API changed: only plain fluid handlers work
                return null;
            }
        }
    }

    @SubscribeEvent
    public static void tick(EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof LivingEntity animal) || animal.level().isClientSide) return;
        if ((animal.tickCount + animal.getId()) % CHECK_EVERY != 0 || animal.isBaby() || !animal.isAlive()) return;
        List<Rule> all = rules;
        if (all.isEmpty()) return;
        Rule rule = null;
        for (Rule r : all) if (r.matches(animal)) { rule = r; break; }
        if (rule == null) return;
        Level level = animal.level();
        long now = level.getGameTime();
        if (animal.getPersistentData().getLong(NEXT) > now) return;
        BlockPos pos = animal.getOnPos();
        if (!level.getBlockState(pos).is(DRAINS)) {
            pos = animal.blockPosition();   // a drain shorter than a block: the animal stands inside its space
            if (!level.getBlockState(pos).is(DRAINS)) return;
        }
        FluidStack milk = new FluidStack(rule.fluid(), rule.amount());
        IFluidHandler drain = fillable(level, pos, milk);
        if (drain == null) return;
        drain.fill(milk, IFluidHandler.FluidAction.EXECUTE);
        animal.getPersistentData().putLong(NEXT, now + rule.cooldown());
        level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.NEUTRAL, 0.8F, 0.9F);
    }
}
