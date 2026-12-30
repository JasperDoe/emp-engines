package dev.empengines.tieredgear.journal;

import dev.empengines.tieredgear.data.GearData;
import dev.empengines.tieredgear.data.GearMaterial;
import dev.empengines.tieredgear.net.SyncJournalPayload;
import dev.empengines.tieredgear.recipe.JournalRecordRecipe;
import dev.empengines.tieredgear.item.JournalItem;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.Team;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The Smithing Journal for a whole FTB team. Any gear material that turns up in a member's inventory is noted as
 * seen (the journal lists it and what it can be used for); crafting it into the journal records it (attributes and
 * stats). Clients are kept in step.
 */
public final class JournalService {

    public static UUID teamOf(ServerPlayer player) {
        if (ModList.get().isLoaded("ftbteams") && FTBTeamsAPI.api().isManagerLoaded()) {
            Optional<Team> team = FTBTeamsAPI.api().getManager().getTeamForPlayer(player);
            if (team.isPresent()) return team.get().getId();
        }
        return player.getUUID();
    }

    private static Collection<ServerPlayer> members(ServerPlayer player, UUID team) {
        if (ModList.get().isLoaded("ftbteams") && FTBTeamsAPI.api().isManagerLoaded()) {
            Optional<Team> t = FTBTeamsAPI.api().getManager().getTeamByID(team);
            if (t.isPresent()) return t.get().getOnlineMembers();
        }
        return List.of(player);
    }

    public static boolean knows(ServerPlayer player, ResourceLocation material) {
        return JournalData.get(player.server).known(teamOf(player)).contains(material);
    }

    public static void tellKnown(ServerPlayer player, ResourceLocation material) {
        player.displayClientMessage(Component.translatable("message.tieredgear.journal_known", GearMaterial.name(material)), true);
    }

    /** Records a material for the player's team; false (and nothing changes) if the team already had it. */
    public static boolean record(ServerPlayer player, ResourceLocation material) {
        UUID team = teamOf(player);
        JournalData.get(player.server).addSeen(team, material);
        if (!JournalData.get(player.server).add(team, material)) {
            tellKnown(player, material);
            return false;
        }
        for (ServerPlayer m : members(player, team)) {
            sync(m);
            m.displayClientMessage(Component.translatable("message.tieredgear.journal_learned", GearMaterial.name(material)), true);
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1F, 1F);
        return true;
    }

    /** Notes a material as seen by the player's team, telling the team the first time. */
    public static void see(ServerPlayer player, ResourceLocation material) {
        UUID team = teamOf(player);
        if (!JournalData.get(player.server).addSeen(team, material)) return;
        for (ServerPlayer m : members(player, team)) sync(m);
        player.displayClientMessage(Component.translatable("message.tieredgear.journal_seen", GearMaterial.name(material)), true);
    }

    public static void sync(ServerPlayer player) {
        JournalData data = JournalData.get(player.server);
        UUID team = teamOf(player);
        PacketDistributor.sendToPlayer(player, new SyncJournalPayload(new ArrayList<>(data.seen(team)), new ArrayList<>(data.known(team))));
    }

    /** Every second, notes gear materials in the player's inventory that the team hasn't seen yet. */
    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0 || p.isSpectator()) return;
        java.util.Set<ResourceLocation> seen = JournalData.get(p.server).seen(teamOf(p));
        for (ItemStack s : p.getInventory().items) {
            if (s.isEmpty()) continue;
            ResourceLocation m = GearData.materialOf(s);
            if (m != null && !seen.contains(m)) {
                see(p, m);
                return; // one at a time, so each gets its own message
            }
        }
    }

    @SubscribeEvent
    public static void crafted(PlayerEvent.ItemCraftedEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getCrafting().getItem() instanceof JournalItem)) return;
        Container grid = e.getInventory();
        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < grid.getContainerSize(); i++) items.add(grid.getItem(i));
        int side = (int) Math.ceil(Math.sqrt(items.size()));
        ResourceLocation material = JournalRecordRecipe.material(CraftingInput.of(side, side, items));
        if (material == null || record(p, material)) return;
        for (ItemStack s : items)   // already recorded: the material this craft uses up comes back
            if (!s.isEmpty() && !(s.getItem() instanceof JournalItem)) p.getInventory().placeItemBackInInventory(s.copyWithCount(1));
    }

    @SubscribeEvent
    public static void loggedIn(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) sync(p);
    }

    private JournalService() {}
}
