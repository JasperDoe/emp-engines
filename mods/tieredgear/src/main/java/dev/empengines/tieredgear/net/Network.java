package dev.empengines.tieredgear.net;

import dev.empengines.tieredgear.client.ClientJournal;
import dev.empengines.tieredgear.data.GearData;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class Network {
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar reg = event.registrar("1");
        reg.playToClient(SyncGearDataPayload.TYPE, SyncGearDataPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    GearData.applySync(payload);
                    dev.empengines.tieredgear.compat.emi.EmiReload.afterGearData();
                }));
        reg.playToClient(SyncJournalPayload.TYPE, SyncJournalPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientJournal.apply(payload)));
    }

    private Network() {}
}
