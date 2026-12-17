package dev.empengines.tieredgear.net;

import com.mojang.serialization.Codec;
import dev.empengines.tieredgear.TieredGear;
import dev.empengines.tieredgear.data.AttributeDef;
import dev.empengines.tieredgear.data.GearMaterial;
import dev.empengines.tieredgear.data.UpgradeDef;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/** Server to client: the loaded materials, attributes and upgrades. */
public record SyncGearDataPayload(Map<ResourceLocation, GearMaterial> materials,
                                  Map<ResourceLocation, AttributeDef> attributes,
                                  Map<ResourceLocation, UpgradeDef> upgrades) implements CustomPacketPayload {
    public static final Type<SyncGearDataPayload> TYPE = new Type<>(TieredGear.id("sync_data"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SyncGearDataPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.fromCodecWithRegistries(Codec.unboundedMap(ResourceLocation.CODEC, GearMaterial.CODEC)), SyncGearDataPayload::materials,
            ByteBufCodecs.fromCodecWithRegistries(Codec.unboundedMap(ResourceLocation.CODEC, AttributeDef.CODEC)), SyncGearDataPayload::attributes,
            ByteBufCodecs.fromCodecWithRegistries(Codec.unboundedMap(ResourceLocation.CODEC, UpgradeDef.CODEC)), SyncGearDataPayload::upgrades,
            SyncGearDataPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
