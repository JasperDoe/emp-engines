package dev.empengines.tieredgear.net;

import dev.empengines.tieredgear.TieredGear;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** Server to client: the materials the player's team has seen, and recorded, in the Smithing Journal. */
public record SyncJournalPayload(List<ResourceLocation> seen, List<ResourceLocation> known) implements CustomPacketPayload {
    public static final Type<SyncJournalPayload> TYPE = new Type<>(TieredGear.id("sync_journal"));
    public static final StreamCodec<ByteBuf, SyncJournalPayload> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list()), SyncJournalPayload::seen,
            ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list()), SyncJournalPayload::known,
            SyncJournalPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
