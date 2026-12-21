package com.ninuna.losttales.quest.world;

import com.ninuna.losttales.character.deletion.CharacterDeletionStorage;
import com.ninuna.losttales.character.deletion.CharacterDeletionTombstone;
import com.ninuna.losttales.character.identity.RoleplayCharacterIdentityHook;
import com.ninuna.losttales.character.model.RoleplayCharacter;
import com.ninuna.losttales.character.storage.CharacterStorage;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.LostTalesWorldQuestSyncPacket;
import com.ninuna.losttales.quest.LostTalesQuestDefinition;
import com.ninuna.losttales.quest.LostTalesQuestDefinitionValidator;
import com.ninuna.losttales.quest.LostTalesQuestObjectiveDefinition;
import com.ninuna.losttales.quest.LostTalesQuestObjectiveMatcher;
import com.ninuna.losttales.quest.LostTalesQuestObjectiveType;
import com.ninuna.losttales.quest.LostTalesQuestRegistry;
import com.ninuna.losttales.quest.LostTalesQuestRewardHelper;
import com.ninuna.losttales.quest.LostTalesQuestRules;
import com.ninuna.losttales.quest.LostTalesQuestWords;
import com.ninuna.losttales.quest.ServerQuestSync;
import com.ninuna.losttales.util.LostTalesLog;
import com.ninuna.losttales.progression.ProgressionHooks;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;

// Only players count, so a mob grinder or autocrafter adds nothing. Each account is paid once, by
// the identity that added most. The store is saved the moment a reward is paid, so a crash can lose
// a reward but never pay it twice.
public final class WorldQuests {
    public static final int MAX_RUNNING = 8;
    static final int SWEEP_TICKS = 20;

    public enum StartResult {
        STARTED,
        UNKNOWN_QUEST,
        NOT_A_WORLD_QUEST,
        NOT_READY,
        ALREADY_RUNNING,
        TOO_MANY,
        READ_ONLY
    }

    private static boolean changed;
    private static int ticks;
    private static final int SCHEDULE_SWEEPS = 60;
    private static int sweepsSinceSchedules = SCHEDULE_SWEEPS;
    private static final Map<UUID, UUID> SENT_AS = new HashMap<UUID, UUID>();

    public static StartResult start(MinecraftServer server, String questId) {
        LostTalesQuestDefinition quest = LostTalesQuestRegistry.getQuest(questId);
        if (quest == null) {
            return StartResult.UNKNOWN_QUEST;
        }
        if (!quest.isWorldQuest()) {
            return StartResult.NOT_A_WORLD_QUEST;
        }
        if (!problems(quest).isEmpty()) {
            return StartResult.NOT_READY;
        }
        WorldQuestWorldData data = data(server);
        if (data == null || data.isReadOnly()) {
            return StartResult.READ_ONLY;
        }
        WorldQuestRun kept = data.run(questId);
        if (kept != null && kept.isRunning()) {
            return StartResult.ALREADY_RUNNING;
        }
        if (data.runningCount() >= MAX_RUNNING) {
            return StartResult.TOO_MANY;
        }
        long now = now(server);
        long endsAt = now + WorldQuestRules.days(quest)
                * WorldQuestRules.TICKS_PER_DAY;
        if (!data.start(questId, now, endsAt)) {
            return StartResult.TOO_MANY;
        }
        markChanged();
        announce(server, quest);
        return StartResult.STARTED;
    }

    private static void announce(MinecraftServer server,
                                 LostTalesQuestDefinition quest) {
        if (server == null || server.getConfigurationManager() == null) {
            return;
        }
        server.getConfigurationManager().sendChatMsg(
                new net.minecraft.util.ChatComponentTranslation(
                        com.ninuna.losttales.chat.ChatSystemLineClassifier
                                .WORLD_QUEST_BEGUN_KEY,
                        LostTalesQuestWords.titleComponent(quest),
                        Integer.valueOf(WorldQuestRules.days(quest))));
    }

    public static List<String> problems(LostTalesQuestDefinition quest) {
        return LostTalesQuestDefinitionValidator.describeWarnings(
                java.util.Collections.singletonList(quest));
    }

    public static boolean stop(MinecraftServer server, String questId) {
        WorldQuestWorldData data = data(server);
        boolean stopped = data != null && data.end(questId,
                WorldQuestRun.State.STOPPED, now(server));
        if (stopped) {
            markChanged();
        }
        return stopped;
    }

    public static List<WorldQuestRun> runs(MinecraftServer server) {
        WorldQuestWorldData data = data(server);
        return data == null ? java.util.Collections.<WorldQuestRun>emptyList()
                : data.runs();
    }

    public static void handleKill(EntityPlayerMP player, Entity victim) {
        if (player == null || player instanceof FakePlayer || victim == null) {
            return;
        }
        count(player, LostTalesQuestObjectiveType.KILL, victim, null, 1);
    }

    public static boolean handleDelivery(EntityPlayerMP player, Entity target) {
        return target != null && deliver(player, target);
    }

    public static boolean deliverAtBoard(EntityPlayerMP player) {
        return deliver(player, null);
    }

    private static boolean deliver(EntityPlayerMP player, Entity target) {
        if (player == null || player instanceof FakePlayer) {
            return false;
        }
        MinecraftServer server = MinecraftServer.getServer();
        WorldQuestWorldData data = data(server);
        if (data == null || data.runningCount() == 0) {
            return false;
        }
        UUID helper = RoleplayCharacterIdentityHook.resolveGameplayId(player);
        boolean any = false;
        for (String questId : data.runningQuestIds(now(server))) {
            LostTalesQuestDefinition quest =
                    LostTalesQuestRegistry.getQuest(questId);
            if (quest == null || !quest.isWorldQuest()) {
                continue;
            }
            boolean added = false;
            for (LostTalesQuestObjectiveDefinition objective
                    : WorldQuestRules.objectives(quest)) {
                boolean atBoard = LostTalesQuestDefinitionValidator
                        .isBoardDelivery(objective.getParams());
                if (!LostTalesQuestObjectiveType.DELIVER.is(objective)
                        || (target == null) != atBoard
                        || target != null && !LostTalesQuestObjectiveMatcher
                                .matchesEntity(target, objective, player)) {
                    continue;
                }
                int lacking = WorldQuestRules.goal(objective)
                        - data.count(questId, objective.getId());
                int taken = take(player, objective, lacking);
                if (taken > 0 && data.add(questId, objective.getId(), taken,
                        WorldQuestRules.goal(objective), helper) > 0) {
                    added = true;
                }
            }
            if (added) {
                any = true;
                markChanged();
                completeIfDone(server, data, quest);
            }
        }
        return any;
    }

    private static int take(EntityPlayerMP player,
                            LostTalesQuestObjectiveDefinition objective,
                            int most) {
        int taken = 0;
        ItemStack[] inventory = player.inventory.mainInventory;
        for (int slot = 0; slot < inventory.length && taken < most; slot++) {
            ItemStack stack = inventory[slot];
            if (stack == null || !LostTalesQuestObjectiveMatcher.matchesItem(stack, objective)) {
                continue;
            }
            int part = Math.min(stack.stackSize, most - taken);
            stack.stackSize -= part;
            taken += part;
            if (stack.stackSize <= 0) {
                inventory[slot] = null;
            }
        }
        if (taken > 0) {
            player.inventory.markDirty();
            player.inventoryContainer.detectAndSendChanges();
        }
        return taken;
    }

    public static void handleCraft(EntityPlayerMP player, ItemStack crafted) {
        if (player == null || player instanceof FakePlayer || crafted == null
                || crafted.getItem() == null) {
            return;
        }
        count(player, LostTalesQuestObjectiveType.CRAFT, null, crafted,
                Math.max(1, crafted.stackSize));
    }

    private static void count(EntityPlayerMP player,
                              LostTalesQuestObjectiveType type, Entity victim,
                              ItemStack crafted, int amount) {
        MinecraftServer server = MinecraftServer.getServer();
        WorldQuestWorldData data = data(server);
        if (data == null || data.runningCount() == 0) {
            return;
        }
        UUID helper = RoleplayCharacterIdentityHook.resolveGameplayId(player);
        for (String questId : data.runningQuestIds(now(server))) {
            LostTalesQuestDefinition quest =
                    LostTalesQuestRegistry.getQuest(questId);
            if (quest == null || !quest.isWorldQuest()) {
                continue;
            }
            boolean added = false;
            for (LostTalesQuestObjectiveDefinition objective
                    : WorldQuestRules.objectives(quest)) {
                if (!type.is(objective)) {
                    continue;
                }
                boolean matches = victim != null
                        ? LostTalesQuestObjectiveMatcher.matchesEntity(victim,
                                objective, player)
                        : LostTalesQuestObjectiveMatcher.matchesItem(crafted,
                                objective);
                if (matches && data.add(questId, objective.getId(), amount,
                        WorldQuestRules.goal(objective), helper) > 0) {
                    added = true;
                }
            }
            if (added) {
                markChanged();
                completeIfDone(server, data, quest);
            }
        }
    }

    private static void completeIfDone(MinecraftServer server,
                                       WorldQuestWorldData data,
                                       LostTalesQuestDefinition quest) {
        for (LostTalesQuestObjectiveDefinition objective
                : WorldQuestRules.objectives(quest)) {
            if (data.count(quest.getId(), objective.getId())
                    < WorldQuestRules.goal(objective)) {
                return;
            }
        }
        if (data.end(quest.getId(), WorldQuestRun.State.COMPLETED, now(server),
                WorldQuestRules.least(quest), accounts(server),
                !LostTalesQuestRules.podiumRewards(quest).isEmpty())) {
            payEveryoneHere(server, data);
        }
    }

    // A deleted character's owner too, since it may be restored.
    private static WorldQuestPayees.Accounts accounts(MinecraftServer server) {
        final WorldServer overworld = server == null ? null
                : server.worldServerForDimension(0);
        return new WorldQuestPayees.Accounts() {
            @Override
            public UUID accountOf(UUID identity) {
                if (overworld == null || identity == null) {
                    return identity;
                }
                try {
                    RoleplayCharacter character = CharacterStorage.get(overworld)
                            .findCharacter(identity);
                    if (character != null) {
                        return character.getOwnerId();
                    }
                    CharacterDeletionTombstone deleted = CharacterDeletionStorage
                            .get(overworld).getTombstone(identity);
                    return deleted != null ? deleted.getOwnerId() : identity;
                } catch (RuntimeException unreadable) {
                    LostTalesLog.warning("A world quest could not tell whose character %s is,"
                            + " so it pays them as their own account: %s", identity, unreadable);
                    return identity;
                }
            }
        };
    }

    public static void handlePlayerTick(EntityPlayerMP player) {
        if (player == null) {
            return;
        }
        MinecraftServer server = MinecraftServer.getServer();
        WorldQuestWorldData data = data(server);
        if (data == null) {
            return;
        }
        UUID identity = RoleplayCharacterIdentityHook.resolveGameplayId(player);
        if (LostTalesQuestRewardHelper.mayBePaid(player)
                && data.hasRewards(identity)) {
            Map<EntityPlayerMP, List<String>> owed =
                    new LinkedHashMap<EntityPlayerMP, List<String>>();
            owed.put(player, data.takeRewards(identity));
            pay(server, owed);
        }
        UUID sent;
        synchronized (WorldQuests.class) {
            sent = SENT_AS.get(player.getUniqueID());
        }
        if (identity != null && !identity.equals(sent)) {
            syncTo(player);
        }
    }

    private static void payEveryoneHere(MinecraftServer server,
                                        WorldQuestWorldData data) {
        Map<EntityPlayerMP, List<String>> owed =
                new LinkedHashMap<EntityPlayerMP, List<String>>();
        for (Object each : server.getConfigurationManager().playerEntityList) {
            if (!(each instanceof EntityPlayerMP)) {
                continue;
            }
            EntityPlayerMP player = (EntityPlayerMP)each;
            UUID identity = RoleplayCharacterIdentityHook.resolveGameplayId(
                    player);
            if (LostTalesQuestRewardHelper.mayBePaid(player)
                    && data.hasRewards(identity)) {
                owed.put(player, data.takeRewards(identity));
            }
        }
        pay(server, owed);
    }

    // Saves once with every reward taken out, then pays. A crash in between loses them but never
    // pays twice.
    private static void pay(MinecraftServer server,
                            Map<EntityPlayerMP, List<String>> owed) {
        boolean any = false;
        for (List<String> questIds : owed.values()) {
            any |= !questIds.isEmpty();
        }
        if (!any) {
            return;
        }
        WorldServer overworld = server == null ? null
                : server.worldServerForDimension(0);
        if (overworld != null && overworld.mapStorage != null) {
            overworld.mapStorage.saveAllData();
        }
        for (Map.Entry<EntityPlayerMP, List<String>> each : owed.entrySet()) {
            pay(each.getKey(), each.getValue());
        }
    }

    private static void pay(EntityPlayerMP player, List<String> questIds) {
        for (String waiting : questIds) {
            boolean podium = waiting.startsWith(WorldQuestRules.PODIUM_REWARD_PREFIX);
            String questId = podium ? waiting.substring(
                    WorldQuestRules.PODIUM_REWARD_PREFIX.length()) : waiting;
            LostTalesQuestDefinition quest =
                    LostTalesQuestRegistry.getQuest(questId);
            if (quest == null) {
                LostTalesLog.warning("A world quest reward was waiting for %s, but the quest %s"
                        + " is gone. Nothing was paid",
                        player.getCommandSenderName(), questId);
                continue;
            }
            if (podium) {
                LostTalesQuestRewardHelper.grantRewardBlock(player, quest,
                        LostTalesQuestRules.podiumRewards(quest));
            } else {
                LostTalesQuestRewardHelper.grantRewards(player, quest, null, -1);
                ProgressionHooks.questCompleted(player, quest);
            }
        }
    }

    public static void syncTo(EntityPlayerMP player) {
        if (player != null) {
            MinecraftServer server = MinecraftServer.getServer();
            List<WorldQuestRun> runs = runs(server);
            syncTo(player, runs, podiums(server, runs));
        }
    }

    private static Map<String, WorldQuestView> podiums(MinecraftServer server,
                                                       List<WorldQuestRun> runs) {
        Map<String, WorldQuestView> podiums = new HashMap<String, WorldQuestView>();
        WorldServer overworld = server == null ? null
                : server.worldServerForDimension(0);
        if (overworld == null) {
            return podiums;
        }
        WorldQuestPayees.Accounts accounts = accounts(server);
        for (WorldQuestRun run : runs) {
            LostTalesQuestDefinition quest =
                    LostTalesQuestRegistry.getQuest(run.getQuestId());
            if (quest == null || run.getHelpers().isEmpty()) {
                continue;
            }
            List<String> names = new ArrayList<String>();
            List<Integer> parts = new ArrayList<Integer>();
            for (UUID best : WorldQuestPayees.podium(run.getHelpers(),
                    WorldQuestRules.least(quest), accounts,
                    WorldQuestRules.PODIUM_PLACES)) {
                RoleplayCharacter character;
                try {
                    character = CharacterStorage.get(overworld).findCharacter(best);
                } catch (RuntimeException unreadable) {
                    character = null;
                }
                if (character != null) {
                    names.add(character.getName());
                    parts.add(Integer.valueOf(run.getHelped(best)));
                }
            }
            podiums.put(run.getQuestId(), WorldQuestView.of(run, null, names, parts));
        }
        return podiums;
    }

    private static void syncTo(EntityPlayerMP player, List<WorldQuestRun> runs,
                               Map<String, WorldQuestView> podiums) {
        UUID identity = RoleplayCharacterIdentityHook.resolveGameplayId(player);
        synchronized (WorldQuests.class) {
            SENT_AS.put(player.getUniqueID(), identity);
        }
        List<String> questIds = new ArrayList<String>();
        for (WorldQuestRun run : runs) {
            questIds.add(run.getQuestId());
        }
        ServerQuestSync.reveal(player, questIds);
        LostTalesNetworkHandler.CHANNEL.sendTo(
                LostTalesWorldQuestSyncPacket.of(runs, identity, podiums), player);
    }

    public static synchronized void forget(UUID playerId) {
        SENT_AS.remove(playerId);
    }

    private static synchronized void markChanged() {
        changed = true;
    }

    @SubscribeEvent
    public void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        synchronized (WorldQuests.class) {
            if (++ticks < SWEEP_TICKS) {
                return;
            }
            ticks = 0;
        }
        MinecraftServer server = MinecraftServer.getServer();
        WorldQuestWorldData data = data(server);
        if (data == null) {
            return;
        }
        boolean lookAtSchedules;
        synchronized (WorldQuests.class) {
            lookAtSchedules = ++sweepsSinceSchedules >= SCHEDULE_SWEEPS;
            if (lookAtSchedules) {
                sweepsSinceSchedules = 0;
            }
        }
        if (lookAtSchedules) {
            WorldQuestSchedules.check(server, System.currentTimeMillis());
        }
        long now = now(server);
        for (WorldQuestRun run : data.runs()) {
            if (run.isRunning() && now >= run.getEndsAt()
                    && data.end(run.getQuestId(), WorldQuestRun.State.FAILED,
                            now)) {
                markChanged();
            }
        }
        boolean send;
        synchronized (WorldQuests.class) {
            send = changed;
            changed = false;
        }
        if (!send) {
            return;
        }
        List<WorldQuestRun> runs = data.runs();
        Map<String, WorldQuestView> podiums = podiums(server, runs);
        for (Object each : server.getConfigurationManager().playerEntityList) {
            if (each instanceof EntityPlayerMP) {
                syncTo((EntityPlayerMP)each, runs, podiums);
            }
        }
    }

    public static synchronized void clear() {
        changed = false;
        ticks = 0;
        sweepsSinceSchedules = SCHEDULE_SWEEPS;
        SENT_AS.clear();
    }

    private static WorldQuestWorldData data(MinecraftServer server) {
        WorldServer overworld = server == null ? null
                : server.worldServerForDimension(0);
        return overworld == null ? null : WorldQuestStorage.get(overworld);
    }

    private static long now(MinecraftServer server) {
        WorldServer overworld = server == null ? null
                : server.worldServerForDimension(0);
        return overworld == null ? 0L : overworld.getTotalWorldTime();
    }
}
