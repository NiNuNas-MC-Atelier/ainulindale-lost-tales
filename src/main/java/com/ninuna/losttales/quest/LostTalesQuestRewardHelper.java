package com.ninuna.losttales.quest;

import com.ninuna.losttales.armour.Armour;
import com.ninuna.losttales.armour.Relics;
import com.ninuna.losttales.compat.lotr.LotrQuestRewards;
import com.ninuna.losttales.quest.player.LostTalesQuestPlayerData;
import com.ninuna.losttales.quest.player.WaitingReward;
import com.ninuna.losttales.quest.progress.LostTalesQuestProgress;
import com.ninuna.losttales.progression.ProgressionService;
import com.ninuna.losttales.util.LostTalesLog;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;
import net.minecraftforge.common.util.FakePlayer;

// What finds no room in the inventory waits under the quest in the journal until collected. Nothing
// is dropped while the quest log keeps it.
public final class LostTalesQuestRewardHelper {
    private static final Set<String> UNKNOWN_STARTERS = new HashSet<String>();

    private LostTalesQuestRewardHelper() {}

    public static boolean grantRewards(EntityPlayerMP player,
            LostTalesQuestDefinition quest,
            LostTalesQuestProgress progress, int picked) {
        if (player == null || quest == null) {
            return false;
        }

        Payout payout = new Payout(player, quest);
        boolean granted = payout.payBlock(quest.getRewards());
        List<LostTalesQuestItemSpec> picks =
                LostTalesQuestRewards.picks(quest.getRewards());
        if (!picks.isEmpty()) {
            granted |= payout.oweItem(picks.get(
                    picked >= 0 && picked < picks.size() ? picked : 0));
        }
        granted = grantOptionalRewards(payout, quest, progress, granted);
        payout.finish(granted);
        return granted;
    }

    private static boolean grantOptionalRewards(Payout payout,
            LostTalesQuestDefinition quest, LostTalesQuestProgress progress,
            boolean alreadyGranted) {
        boolean granted = alreadyGranted;
        if (quest == null || progress == null) {
            return granted;
        }
        for (LostTalesQuestStageDefinition stage : quest.getStages()) {
            for (LostTalesQuestObjectiveDefinition objective
                    : stage.getObjectives()) {
                if (!objective.isOptional()
                        || progress.getObjectiveProgress(objective.getId())
                        < LostTalesQuestObjectiveTextHelper
                        .getObjectiveTargetCount(objective)) {
                    continue;
                }
                granted |= payout.payBlock(
                        LostTalesQuestRewards.optionalRewards(objective));
            }
        }
        return granted;
    }

    public static boolean grantRewardBlock(EntityPlayerMP player,
            LostTalesQuestDefinition quest, Map<String, String> rewards) {
        if (player == null || quest == null) {
            return false;
        }
        Payout payout = new Payout(player, quest);
        boolean granted = payout.payBlock(rewards);
        payout.finish(granted);
        return granted;
    }

    public static void collect(EntityPlayerMP player, String questId) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        if (data == null || questId == null) {
            return;
        }
        List<WaitingReward> waiting = data.getWaitingRewards(questId);
        IChatComponent title = titleOf(questId);
        if (waiting.isEmpty()) {
            say(player, "chat.losttales.quest.collect.nothing", title);
            LostTalesQuestManager.syncToClient(player);
            return;
        }
        if (!mayBePaid(player) || data.isReadOnlyForNewerVersion()) {
            say(player, "chat.losttales.quest.collect.not_now", title);
            return;
        }
        List<WaitingReward> left = QuestRewardPayout.leftOver(waiting,
                new PlayerHands(player));
        long before = total(waiting);
        long after = total(left);
        data.replaceWaitingRewards(questId, left);
        if (after < before) {
            player.inventory.markDirty();
        }
        say(player, left.isEmpty() ? "chat.losttales.quest.collect.done"
                : after < before ? "chat.losttales.quest.collect.some"
                : "chat.losttales.quest.collect.full", title);
        LostTalesQuestManager.syncToClient(player);
    }

    public static synchronized void clear() {
        UNKNOWN_STARTERS.clear();
    }

    static List<LostTalesQuestItemSpec> itemsGranted(Map<String, String> rewards) {
        List<LostTalesQuestItemSpec> items = new ArrayList<LostTalesQuestItemSpec>();
        LostTalesQuestItemSpec single = LostTalesQuestItemSpec.rewardItem(rewards);
        if (single != null) {
            items.add(single);
        }
        items.addAll(LostTalesQuestItemSpec.rewardItems(rewards));
        return items;
    }

    static int[] stackSizes(int count, int limit) {
        int each = Math.max(1, limit);
        int total = Math.max(0, count);
        int[] sizes = new int[(total + each - 1) / each];
        for (int index = 0; index < sizes.length; index++) {
            sizes[index] = Math.min(each, total - index * each);
        }
        return sizes;
    }

    private static final class Payout {
        private final EntityPlayerMP player;
        private final LostTalesQuestDefinition quest;
        private final List<WaitingReward> owed = new ArrayList<WaitingReward>();

        Payout(EntityPlayerMP player, LostTalesQuestDefinition quest) {
            this.player = player;
            this.quest = quest;
        }

        boolean payBlock(Map<String, String> rewards) {
            if (rewards == null || rewards.isEmpty()) {
                return false;
            }
            boolean granted = false;

            int xp = LostTalesQuestParams.parseInt(rewards.get("experience"), 0);
            if (xp > 0) {
                this.player.addExperience(xp);
                granted = true;
            }

            int levels = LostTalesQuestParams.parseInt(rewards.get("levels"), 0);
            if (levels > 0) {
                this.player.addExperienceLevel(levels);
                granted = true;
            }

            for (LostTalesQuestItemSpec item : itemsGranted(rewards)) {
                granted |= oweItem(item);
            }

            for (String relic : LostTalesQuestRewards.relics(rewards)) {
                for (Relics.Piece piece : Relics.pieces(Armour.serverCatalogue(), relic,
                        Relics.GAME)) {
                    this.owed.add(WaitingReward.relic(piece.getItemId(),
                            piece.getSet().getId(), 1));
                    granted = true;
                }
            }

            for (LostTalesQuestRewards.Alignment alignment
                    : LostTalesQuestRewards.alignments(rewards)) {
                granted |= LotrQuestRewards.addAlignment(this.player,
                        alignment.getFactionId(), alignment.getAmount());
            }

            granted |= oweCoins(LostTalesQuestRewards.coins(rewards));

            for (LostTalesQuestRewards.SkillReward skill
                    : LostTalesQuestRewards.skills(rewards)) {
                granted |= ProgressionService.questReward(this.player,
                        skill.getSkillId(), skill.getAmount()) > 0.0D;
            }

            granted |= oweStarter(LostTalesQuestRewards.starter(rewards));
            return granted;
        }

        boolean oweItem(LostTalesQuestItemSpec spec) {
            Item registered = spec == null ? null : spec.item();
            if (registered == null) {
                return false;
            }
            Object name = Item.itemRegistry.getNameForObject(registered);
            this.owed.add(WaitingReward.item(name == null ? spec.getItemId()
                    : String.valueOf(name), spec.getMeta(), spec.getCount()));
            return true;
        }

        // Where LOTR's coins can't be read that way, LOTR pays them its own way and drops what
        // doesn't fit.
        boolean oweCoins(int value) {
            if (value <= 0) {
                return false;
            }
            String coin = LotrQuestRewards.coinItemId();
            int[] counts = coin.length() == 0 ? null
                    : LotrQuestRewards.coinCounts(value);
            if (counts == null) {
                return LotrQuestRewards.giveCoins(this.player, value);
            }
            for (int meta = counts.length - 1; meta >= 0; meta--) {
                if (counts[meta] > 0) {
                    this.owed.add(WaitingReward.item(coin, meta, counts[meta]));
                }
            }
            return true;
        }

        boolean oweStarter(String questId) {
            if (questId == null || questId.length() == 0) {
                return false;
            }
            if (LostTalesQuestRegistry.getQuest(questId) == null) {
                warnUnknownStarter(questId, this.quest.getId());
                return false;
            }
            this.owed.add(WaitingReward.starter(questId, 1));
            return true;
        }

        void finish(boolean granted) {
            List<WaitingReward> left = QuestRewardPayout.leftOver(this.owed,
                    mayBePaid(this.player) ? new PlayerHands(this.player) : NO_HANDS);
            boolean waits = false;
            if (!left.isEmpty()) {
                LostTalesQuestPlayerData data =
                        LostTalesQuestPlayerData.get(this.player);
                List<WaitingReward> unkept = data == null ? left
                        : data.addWaitingRewards(this.quest.getId(), left);
                waits = total(unkept) < total(left);
                if (!unkept.isEmpty()) {
                    LostTalesLog.warning("The quest log of %s cannot hold more waiting rewards"
                            + " (%s). What %s paid that did not fit was dropped at their feet:"
                            + " %s", this.player.getCommandSenderName(),
                            data == null ? "none" : data.isReadOnlyForNewerVersion()
                                    ? "read-only" : "full",
                            this.quest.getId(), unkept);
                    for (WaitingReward reward : unkept) {
                        drop(this.player, reward);
                    }
                }
            }
            if (granted) {
                say(this.player, "chat.losttales.quest.note.rewards");
            }
            if (waits) {
                say(this.player, "chat.losttales.quest.note.rewards_waiting",
                        LostTalesQuestWords.titleComponent(this.quest));
                LostTalesQuestManager.syncToClient(this.player);
            }
        }
    }

    private static final QuestRewardPayout.Hands NO_HANDS = new QuestRewardPayout.Hands() {
        @Override
        public int hand(WaitingReward reward) {
            return reward.getCount();
        }
    };

    private static final class PlayerHands implements QuestRewardPayout.Hands {
        private final EntityPlayerMP player;

        PlayerHands(EntityPlayerMP player) {
            this.player = player;
        }

        @Override
        public int hand(WaitingReward reward) {
            return reward.isStarter() ? handStarters(reward) : handItems(reward);
        }

        private int handItems(WaitingReward reward) {
            Item item = itemOf(reward.getId());
            if (item == null) {
                return reward.getCount();
            }
            int each = Math.max(1, new ItemStack(item, 1, reward.getMeta())
                    .getMaxStackSize());
            int left = reward.getCount();
            while (left > 0) {
                int size = Math.min(each, left);
                ItemStack stack = new ItemStack(item, size, reward.getMeta());
                Relics.mark(stack, reward.getRelic());
                this.player.inventory.addItemStackToInventory(stack);
                int notTaken = Math.max(0, Math.min(size, stack.stackSize));
                left -= size - notTaken;
                if (notTaken > 0) {
                    break;
                }
            }
            return left;
        }

        private int handStarters(WaitingReward reward) {
            LostTalesQuestDefinition quest =
                    LostTalesQuestRegistry.getQuest(reward.getId());
            if (quest == null) {
                return reward.getCount();
            }
            for (int index = 0; index < reward.getCount(); index++) {
                ItemStack stack = QuestStarters.create(this.player.worldObj, quest);
                if (stack == null) {
                    return reward.getCount() - index;
                }
                this.player.inventory.addItemStackToInventory(stack);
                if (stack.stackSize > 0) {
                    return reward.getCount() - index;
                }
            }
            return 0;
        }
    }

    private static void drop(EntityPlayerMP player, WaitingReward reward) {
        if (reward.isStarter()) {
            LostTalesQuestDefinition quest =
                    LostTalesQuestRegistry.getQuest(reward.getId());
            for (int index = 0; quest != null && index < reward.getCount(); index++) {
                ItemStack stack = QuestStarters.create(player.worldObj, quest);
                if (stack != null) {
                    dropStack(player, stack);
                }
            }
            return;
        }
        Item item = itemOf(reward.getId());
        if (item == null) {
            return;
        }
        int limit = new ItemStack(item, 1, reward.getMeta()).getMaxStackSize();
        for (int size : stackSizes(reward.getCount(), limit)) {
            ItemStack stack = new ItemStack(item, size, reward.getMeta());
            Relics.mark(stack, reward.getRelic());
            dropStack(player, stack);
        }
    }

    private static void dropStack(EntityPlayerMP player, ItemStack stack) {
        EntityItem entityItem = player.dropPlayerItemWithRandomChoice(stack, false);
        if (entityItem != null) {
            entityItem.delayBeforeCanPickup = 0;
        }
    }

    private static Item itemOf(String itemId) {
        Object found = itemId == null ? null : Item.itemRegistry.getObject(itemId);
        return found instanceof Item ? (Item) found : null;
    }

    // Not on the death screen, where rewards would stay with the body, and not for a fake player.
    public static boolean mayBePaid(EntityPlayerMP player) {
        return !(player instanceof FakePlayer) && !player.isDead
                && player.getHealth() > 0.0F;
    }

    private static long total(List<WaitingReward> rewards) {
        long total = 0L;
        for (WaitingReward reward : rewards) {
            total += reward.getCount();
        }
        return total;
    }

    private static IChatComponent titleOf(String questId) {
        LostTalesQuestDefinition quest = LostTalesQuestRegistry.getQuest(questId);
        return quest == null ? new ChatComponentText(questId)
                : LostTalesQuestWords.titleComponent(quest);
    }

    private static synchronized void warnUnknownStarter(String starter, String paidBy) {
        if (UNKNOWN_STARTERS.add(starter)) {
            LostTalesLog.warning("The quest %s rewards the starter of quest %s, which this"
                    + " server does not have. That reward is skipped", paidBy, starter);
        }
    }

    private static void say(EntityPlayerMP player, String key, Object... args) {
        player.addChatMessage(new ChatComponentTranslation(key, args));
    }
}
