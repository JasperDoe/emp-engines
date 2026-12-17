package dev.empengines.tieredgear.journal;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Smithing Journal progress per team: materials seen (picked up, so the journal lists them and what they can be
 * used for) and materials recorded (crafted into the journal, which shows their attributes and stats). Saved with
 * the Overworld.
 */
public final class JournalData extends SavedData {
    private static final String NAME = "tieredgear_journal";
    private final Map<UUID, Set<ResourceLocation>> known = new HashMap<>();
    private final Map<UUID, Set<ResourceLocation>> seen = new HashMap<>();

    public static JournalData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(JournalData::new, JournalData::load, null), NAME);
    }

    public Set<ResourceLocation> known(UUID team) {
        return known.getOrDefault(team, Set.of());
    }

    public Set<ResourceLocation> seen(UUID team) {
        return seen.getOrDefault(team, Set.of());
    }

    /** Notes a material as seen; false if the team had already seen it. */
    public boolean addSeen(UUID team, ResourceLocation material) {
        boolean added = seen.computeIfAbsent(team, t -> new LinkedHashSet<>()).add(material);
        if (added) setDirty();
        return added;
    }

    /** Records a material; false if the team already had it. */
    public boolean add(UUID team, ResourceLocation material) {
        boolean added = known.computeIfAbsent(team, t -> new LinkedHashSet<>()).add(material);
        if (added) setDirty();
        return added;
    }

    private static JournalData load(CompoundTag tag, HolderLookup.Provider regs) {
        JournalData d = new JournalData();
        readInto(tag.getCompound("teams"), d.known);
        readInto(tag.getCompound("seen"), d.seen);
        return d;
    }

    private static void readInto(CompoundTag teams, Map<UUID, Set<ResourceLocation>> into) {
        for (String key : teams.getAllKeys()) {
            UUID id;
            try {
                id = UUID.fromString(key);
            } catch (IllegalArgumentException e) {
                continue;
            }
            Set<ResourceLocation> set = new LinkedHashSet<>();
            for (Tag t : teams.getList(key, Tag.TAG_STRING)) {
                ResourceLocation rl = ResourceLocation.tryParse(t.getAsString());
                if (rl != null) set.add(rl);
            }
            into.put(id, set);
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider regs) {
        tag.put("teams", write(known));
        tag.put("seen", write(seen));
        return tag;
    }

    private static CompoundTag write(Map<UUID, Set<ResourceLocation>> map) {
        CompoundTag teams = new CompoundTag();
        map.forEach((team, set) -> {
            ListTag list = new ListTag();
            for (ResourceLocation rl : set) list.add(StringTag.valueOf(rl.toString()));
            teams.put(team.toString(), list);
        });
        return teams;
    }
}
