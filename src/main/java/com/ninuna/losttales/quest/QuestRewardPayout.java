package com.ninuna.losttales.quest;

import com.ninuna.losttales.quest.player.WaitingReward;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public final class QuestRewardPayout {

    public interface Hands {
        int hand(WaitingReward reward);
    }

    private QuestRewardPayout() {}

    public static List<WaitingReward> leftOver(Collection<WaitingReward> owed,
                                               Hands hands) {
        List<WaitingReward> left = new ArrayList<WaitingReward>();
        if (owed == null || hands == null) {
            return left;
        }
        for (WaitingReward reward : owed) {
            if (reward == null || reward.getCount() <= 0) {
                continue;
            }
            int notTaken = Math.max(0, Math.min(reward.getCount(), hands.hand(reward)));
            if (notTaken > 0) {
                merge(left, reward.withCount(notTaken));
            }
        }
        return left;
    }

    static void merge(List<WaitingReward> rewards, WaitingReward reward) {
        for (int index = 0; index < rewards.size(); index++) {
            WaitingReward kept = rewards.get(index);
            if (kept.isSameKind(reward)) {
                long total = (long) kept.getCount() + reward.getCount();
                rewards.set(index, kept.withCount(
                        (int) Math.min(Integer.MAX_VALUE, total)));
                return;
            }
        }
        rewards.add(reward);
    }
}
