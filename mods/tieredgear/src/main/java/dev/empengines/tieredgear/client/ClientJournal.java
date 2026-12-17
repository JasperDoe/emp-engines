package dev.empengines.tieredgear.client;

import dev.empengines.tieredgear.net.SyncJournalPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;

/** The materials this player's team has seen and recorded, as last sent by the server. No client-only classes here. */
public final class ClientJournal {
    private static final Set<ResourceLocation> KNOWN = new CopyOnWriteArraySet<>();
    private static final Set<ResourceLocation> SEEN = new CopyOnWriteArraySet<>();

    public static void apply(SyncJournalPayload payload) {
        KNOWN.clear();
        KNOWN.addAll(payload.known());
        SEEN.clear();
        SEEN.addAll(payload.seen());
        SEEN.addAll(payload.known());
    }

    public static boolean knows(ResourceLocation material) {
        return material != null && KNOWN.contains(material);
    }

    /** Seen or recorded: the journal lists it and what it can be used for. */
    public static boolean seen(ResourceLocation material) {
        return material != null && SEEN.contains(material);
    }

    public static Set<ResourceLocation> known() {
        return Set.copyOf(KNOWN);
    }

    private ClientJournal() {}
}
