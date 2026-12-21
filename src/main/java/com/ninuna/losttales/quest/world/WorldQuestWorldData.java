package com.ninuna.losttales.quest.world;

import com.ninuna.losttales.quest.LostTalesQuestIds;
import com.ninuna.losttales.storage.NbtTags;
import com.ninuna.losttales.util.LostTalesLog;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldSavedData;

public final class WorldQuestWorldData extends WorldSavedData {
    public static final String DATA_NAME = "losttales_world_quests";

    private final Map<String, WorldQuestRun> runs =
            new LinkedHashMap<String, WorldQuestRun>();
    private final Map<UUID, List<String>> rewards =
            new LinkedHashMap<UUID, List<String>>();
    private final List<NBTTagCompound> quarantined =
            new ArrayList<NBTTagCompound>();
    private NBTTagCompound preservedNewerData;

    public WorldQuestWorldData(String name) {
        super(name);
    }

    @Override
    public synchronized void readFromNBT(NBTTagCompound compound) {
        this.runs.clear();
        this.rewards.clear();
        this.quarantined.clear();
        this.preservedNewerData = null;
        WorldQuestNbtCodec.ReadResult read = WorldQuestNbtCodec.read(compound);
        if (!read.isSupported()) {
            this.preservedNewerData = read.unsupported;
            LostTalesLog.warning("World quest data uses version %d, which this build cannot"
                    + " read. It is kept as it is, read-only",
                    Integer.valueOf(read.unsupportedVersion));
            return;
        }
        this.runs.putAll(read.runs);
        this.rewards.putAll(read.rewards);
        this.quarantined.addAll(read.quarantined);
        if (read.repaired) {
            markDirty();
        }
    }

    @Override
    public synchronized void writeToNBT(NBTTagCompound compound) {
        if (this.preservedNewerData != null) {
            NbtTags.copyContents(this.preservedNewerData, compound);
            return;
        }
        WorldQuestNbtCodec.write(compound, this.runs.values(), this.rewards,
                this.quarantined);
    }

    public synchronized boolean isReadOnly() {
        return this.preservedNewerData != null;
    }

    public synchronized List<WorldQuestRun> runs() {
        List<WorldQuestRun> copies = new ArrayList<WorldQuestRun>();
        for (WorldQuestRun run : this.runs.values()) {
            copies.add(run.copy());
        }
        return copies;
    }

    public synchronized WorldQuestRun run(String questId) {
        WorldQuestRun run = this.runs.get(questId);
        return run == null ? null : run.copy();
    }

    public synchronized List<String> runningQuestIds(long now) {
        List<String> running = new ArrayList<String>();
        for (WorldQuestRun run : this.runs.values()) {
            if (run.isRunning() && now < run.getEndsAt()) {
                running.add(run.getQuestId());
            }
        }
        return running;
    }

    public synchronized int count(String questId, String objectiveId) {
        WorldQuestRun run = this.runs.get(questId);
        return run == null ? 0 : run.getCount(objectiveId);
    }

    public synchronized int runningCount() {
        int running = 0;
        for (WorldQuestRun run : this.runs.values()) {
            if (run.isRunning()) {
                running++;
            }
        }
        return running;
    }

    public synchronized boolean start(String questId, long now, long endsAt) {
        if (isReadOnly()) {
            return false;
        }
        WorldQuestRun kept = this.runs.get(questId);
        if (kept != null && kept.isRunning()) {
            return false;
        }
        this.runs.remove(questId);
        if (this.runs.size() >= WorldQuestNbtCodec.MAX_RUNS) {
            String oldestEnded = null;
            for (WorldQuestRun run : this.runs.values()) {
                if (!run.isRunning()) {
                    oldestEnded = run.getQuestId();
                    break;
                }
            }
            if (oldestEnded == null) {
                return false;
            }
            this.runs.remove(oldestEnded);
        }
        this.runs.put(questId, new WorldQuestRun(questId,
                WorldQuestRun.State.RUNNING, now, endsAt, 0L,
                Collections.<String, Integer>emptyMap(),
                Collections.<UUID, Integer>emptyMap()));
        markDirty();
        return true;
    }

    public synchronized int add(String questId, String objectiveId,
                                int amount, int goal, UUID helper) {
        WorldQuestRun run = this.runs.get(questId);
        if (isReadOnly() || run == null || !run.isRunning()) {
            return 0;
        }
        int added = run.add(objectiveId, amount, goal, helper);
        if (added > 0) {
            markDirty();
        }
        return added;
    }

    public synchronized boolean end(String questId, WorldQuestRun.State state,
                                    long now) {
        return state != WorldQuestRun.State.COMPLETED
                && end(questId, state, now, Integer.MAX_VALUE,
                        WorldQuestPayees.EACH_ITS_OWN, false);
    }

    public synchronized boolean end(String questId, WorldQuestRun.State state,
                                    long now, int least,
                                    WorldQuestPayees.Accounts accounts,
                                    boolean podium) {
        WorldQuestRun run = this.runs.get(questId);
        if (isReadOnly() || run == null || !run.isRunning()
                || state == WorldQuestRun.State.RUNNING) {
            return false;
        }
        run.end(state, now);
        if (state == WorldQuestRun.State.COMPLETED) {
            int lost = 0;
            for (UUID payee : WorldQuestPayees.of(run.getHelpers(), least,
                    accounts)) {
                if (!waitReward(payee, questId)) {
                    lost++;
                }
            }
            String podiumId = WorldQuestRules.PODIUM_REWARD_PREFIX + questId;
            if (podium && LostTalesQuestIds.fits(podiumId)) {
                for (UUID best : WorldQuestPayees.podium(run.getHelpers(),
                        least, accounts, WorldQuestRules.PODIUM_PLACES)) {
                    if (!waitReward(best, podiumId)) {
                        lost++;
                    }
                }
            } else if (podium) {
                LostTalesLog.warning("The world quest %s has an id too long to store its podium"
                        + " reward, so the podium is not paid",
                        questId);
            }
            if (lost > 0) {
                LostTalesLog.warning("The world quest %s was won, but the helpers already have"
                        + " %d rewards waiting, the most the world keeps. The new ones are not"
                        + " paid", questId,
                        Integer.valueOf(lost));
            }
        }
        markDirty();
        return true;
    }

    private boolean waitReward(UUID identity, String questId) {
        List<String> waiting = this.rewards.get(identity);
        if (waiting == null) {
            if (this.rewards.size() >= WorldQuestNbtCodec.MAX_REWARDED) {
                return false;
            }
            waiting = new ArrayList<String>();
            this.rewards.put(identity, waiting);
        }
        if (waiting.size() >= WorldQuestNbtCodec.MAX_REWARDS_EACH) {
            return false;
        }
        waiting.add(questId);
        return true;
    }

    public synchronized boolean hasRewards(UUID identity) {
        return identity != null && this.rewards.containsKey(identity);
    }

    public synchronized List<String> takeRewards(UUID identity) {
        if (isReadOnly() || identity == null) {
            return Collections.emptyList();
        }
        List<String> waiting = this.rewards.remove(identity);
        if (waiting == null) {
            return Collections.emptyList();
        }
        markDirty();
        return waiting;
    }
}
