package dev.empengines.tieredgear.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import dev.empengines.tieredgear.TieredGear;
import dev.empengines.tieredgear.net.SyncGearDataPayload;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * Everything Tiered Gear reads from datapacks. The server loads it on reload and sends materials, attributes and
 * upgrades to clients (tooltips and the Smithing Journal need them); conversions stay on the server.
 */
public final class GearData {
    private static final Gson GSON = new GsonBuilder().create();

    private static volatile Map<ResourceLocation, GearMaterial> materials = Map.of();
    private static volatile Map<ResourceLocation, AttributeDef> attributes = Map.of();
    private static volatile Map<ResourceLocation, UpgradeDef> upgrades = Map.of();
    private static volatile Map<ResourceLocation, Conversion> conversions = Map.of();

    public static Map<ResourceLocation, GearMaterial> materials() { return materials; }
    public static Map<ResourceLocation, AttributeDef> attributes() { return attributes; }
    public static Map<ResourceLocation, UpgradeDef> upgrades() { return upgrades; }
    public static Map<ResourceLocation, Conversion> conversions() { return conversions; }

    public static GearMaterial material(ResourceLocation id) {
        return id == null ? null : materials.get(id);
    }

    public static AttributeDef attribute(ResourceLocation id) {
        return attributes.getOrDefault(id, new AttributeDef(java.util.List.of(1.0), false));
    }

    /** The material this item is, or null. Materials are checked in id order, so the result is stable. */
    public static ResourceLocation materialOf(ItemStack stack) {
        if (stack.isEmpty()) return null;
        for (var e : materials.entrySet()) if (e.getValue().matches(stack)) return e.getKey();
        return null;
    }

    public static ResourceLocation upgradeOf(ItemStack stack) {
        if (stack.isEmpty()) return null;
        for (var e : upgrades.entrySet()) if (e.getValue().item().test(stack)) return e.getKey();
        return null;
    }

    /** Called on the client with what the server sent. */
    public static void applySync(SyncGearDataPayload p) {
        materials = Collections.unmodifiableMap(new TreeMap<>(p.materials()));
        attributes = Collections.unmodifiableMap(new TreeMap<>(p.attributes()));
        upgrades = Collections.unmodifiableMap(new TreeMap<>(p.upgrades()));
    }

    // ---- loading -----------------------------------------------------------------------------------------------

    public static void addReloadListeners(AddReloadListenerEvent e) {
        HolderLookup.Provider regs = e.getRegistryAccess();
        e.addListener(new Loader<>("materials", GearMaterial.CODEC, regs, m -> materials = m));
        e.addListener(new Loader<>("attributes", AttributeDef.CODEC, regs, m -> attributes = m));
        e.addListener(new Loader<>("upgrades", UpgradeDef.CODEC, regs, m -> upgrades = m));
        e.addListener(new Loader<>("conversions", Conversion.CODEC, regs, m -> conversions = m));
    }

    public static void onDatapackSync(OnDatapackSyncEvent e) {
        SyncGearDataPayload payload = new SyncGearDataPayload(materials, attributes, upgrades);
        if (e.getPlayer() != null) PacketDistributor.sendToPlayer(e.getPlayer(), payload);
        else for (ServerPlayer p : e.getPlayerList().getPlayers()) PacketDistributor.sendToPlayer(p, payload);
    }

    private static final class Loader<T> extends SimpleJsonResourceReloadListener {
        private final String kind;
        private final Codec<T> codec;
        private final HolderLookup.Provider regs;
        private final java.util.function.Consumer<Map<ResourceLocation, T>> sink;

        Loader(String kind, Codec<T> codec, HolderLookup.Provider regs, java.util.function.Consumer<Map<ResourceLocation, T>> sink) {
            super(GSON, TieredGear.MODID + "/" + kind);
            this.kind = kind;
            this.codec = codec;
            this.regs = regs;
            this.sink = sink;
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
            DynamicOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, regs);
            Map<ResourceLocation, T> out = new TreeMap<>();
            files.forEach((id, json) -> {
                // "neoforge:conditions" (e.g. a conversion for another mod's item, only when that mod is loaded)
                if (!net.neoforged.neoforge.common.conditions.ICondition.conditionsMatched(JsonOps.INSTANCE, json)) return;
                codec.parse(ops, json)
                    .resultOrPartial(err -> TieredGear.LOGGER.error("Tiered Gear: bad {} file {}: {}", kind, id, err))
                    .ifPresent(v -> out.put(id, v));
            });
            sink.accept(Collections.unmodifiableMap(new LinkedHashMap<>(out)));
            TieredGear.LOGGER.info("Tiered Gear: loaded {} {}", out.size(), kind);
        }
    }

    private GearData() {}
}
