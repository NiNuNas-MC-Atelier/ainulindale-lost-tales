package com.ninuna.losttales.quest;

import com.ninuna.losttales.armour.Armour;
import com.ninuna.losttales.armour.ArmourCatalogue;
import com.ninuna.losttales.armour.ArmourSlot;
import com.ninuna.losttales.armour.ArmourWords;
import com.ninuna.losttales.armour.NamedSet;
import com.ninuna.losttales.armour.Relics;
import com.ninuna.losttales.compat.lotr.LotrQuestRewards;
import com.ninuna.losttales.progression.SkillWords;
import com.ninuna.losttales.quest.player.WaitingReward;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

// Items by name, never id (2x Bread). Optional rewards are shown too, so every reward shows before
// a quest is taken. Works on both sides, and a dedicated server names items in its own language.
public final class LostTalesQuestRewardText {

    private LostTalesQuestRewardText() {}

    public static List<String> phrases(Map<String, String> rewards) {
        List<String> result = new ArrayList<String>();
        if (rewards == null) {
            return result;
        }
        boolean own = true;
        for (Map<String, String> block
                : LostTalesQuestRewards.split(rewards).values()) {
            for (String phrase : blockPhrases(block)) {
                result.add(own ? phrase : StatCollector.translateToLocalFormatted(
                        "gui.losttales.quest.reward.optional", phrase));
            }
            own = false;
        }
        return result;
    }

    private static List<String> blockPhrases(Map<String, String> rewards) {
        List<String> result = new ArrayList<String>();
        for (Map.Entry<String, String> entry : rewards.entrySet()) {
            String key = entry.getKey() == null ? "" : entry.getKey();
            String value = entry.getValue() == null ? "" : entry.getValue().trim();
            if (value.length() == 0) {
                continue;
            }
            if (isOneOf(key, "experience")) {
                result.add(StatCollector.translateToLocalFormatted(
                        "gui.losttales.quest.reward.experience", value));
            } else if (isOneOf(key, "levels")) {
                result.add(StatCollector.translateToLocalFormatted("1".equals(value)
                        ? "gui.losttales.quest.reward.level"
                        : "gui.losttales.quest.reward.levels", value));
            } else if ("items".equals(key)) {
                for (LostTalesQuestItemSpec item
                        : LostTalesQuestItemSpec.rewardItems(rewards)) {
                    addPhrase(result, itemPhrase(item));
                }
            } else if ("item".equals(key)) {
                addPhrase(result, itemPhrase(
                        LostTalesQuestItemSpec.rewardItem(rewards)));
            } else if (LostTalesQuestRewards.ALIGNMENT.equals(key)) {
                for (LostTalesQuestRewards.Alignment alignment
                        : LostTalesQuestRewards.alignments(rewards)) {
                    result.add(StatCollector.translateToLocalFormatted(
                            "gui.losttales.quest.reward.alignment_with",
                            String.valueOf(alignment.getAmount()),
                            factionName(alignment.getFactionId())));
                }
            } else if (LostTalesQuestRewards.SKILLS.equals(key)) {
                for (LostTalesQuestRewards.SkillReward skill
                        : LostTalesQuestRewards.skills(rewards)) {
                    result.add(StatCollector.translateToLocalFormatted(
                            "gui.losttales.quest.reward.skill",
                            String.valueOf(skill.getAmount()),
                            SkillWords.localName(skill.getSkillId())));
                }
            } else if (LostTalesQuestRewards.COINS.equals(key)) {
                int coins = LostTalesQuestRewards.coins(rewards);
                if (coins > 0) {
                    result.add(StatCollector.translateToLocalFormatted(coins == 1
                            ? "gui.losttales.quest.reward.coin"
                            : "gui.losttales.quest.reward.coins",
                            String.valueOf(coins)));
                }
            } else if (LostTalesQuestRewards.PICK.equals(key)) {
                StringBuilder items = new StringBuilder();
                for (LostTalesQuestItemSpec item : LostTalesQuestRewards.picks(rewards)) {
                    if (items.length() > 0) {
                        items.append(", ");
                    }
                    items.append(itemPhrase(item));
                }
                if (items.length() > 0) {
                    result.add(StatCollector.translateToLocalFormatted(
                            "gui.losttales.quest.reward.pick", items.toString()));
                }
            } else if (LostTalesQuestRewards.STARTER.equals(key)) {
                String starter = LostTalesQuestRewards.starter(rewards);
                if (starter.length() > 0) {
                    result.add(starterPhrase(starter, 1));
                }
            } else if (LostTalesQuestRewards.RELIC.equals(key)) {
                for (String relic : LostTalesQuestRewards.relics(rewards)) {
                    for (Relics.Piece piece : Relics.pieces(Armour.sideCatalogue(), relic,
                            Relics.GAME)) {
                        addPhrase(result, relicPhrase(piece.getItemId(),
                                piece.getSet().getId(), 1));
                    }
                }
            } else if (("count".equals(key) || "meta".equals(key))
                    && LostTalesQuestParams.value(rewards, "item").length() > 0) {
                continue;
            } else {
                result.add(prettify(key) + ": " + value);
            }
        }
        return result;
    }

    public static String summary(Map<String, String> rewards) {
        StringBuilder line = new StringBuilder();
        for (String phrase : phrases(rewards)) {
            if (line.length() > 0) {
                line.append(", ");
            }
            line.append(phrase);
        }
        return line.toString();
    }

    public static String itemPhrase(String written) {
        return itemPhrase(LostTalesQuestItemSpec.parse(written, 1, 0));
    }

    public static String waitingPhrase(WaitingReward reward) {
        if (reward == null) {
            return "";
        }
        if (reward.isStarter()) {
            return starterPhrase(reward.getId(), reward.getCount());
        }
        if (reward.getRelic().length() > 0) {
            return relicPhrase(reward.getId(), reward.getRelic(), reward.getCount());
        }
        return itemPhrase(LostTalesQuestItemSpec.parse(reward.getId()
                + "@" + reward.getMeta() + "*" + reward.getCount(), 1, 0));
    }

    static String starterPhrase(String questId, int count) {
        String key = LostTalesQuestWords.isKeySafe(questId)
                ? LostTalesQuestWords.titleKey(questId) : "";
        String title = QuestStarters.title(questId, "", key.length() > 0
                && StatCollector.canTranslate(key)
                ? StatCollector.translateToLocal(key) : "");
        return (count > 1 ? count + "x " : "") + StatCollector.translateToLocalFormatted(
                "item.quest_starter.named", title);
    }

    static String relicPhrase(String itemId, String relicId, int count) {
        String item = itemPhrase(LostTalesQuestItemSpec.parse(itemId + "*" + count, 1, 0));
        ArmourCatalogue catalogue = Armour.sideCatalogue();
        NamedSet set = catalogue.set(relicId);
        if (set == null || !set.isRelic()) {
            return item;
        }
        String piece = "";
        for (ArmourSlot slot : ArmourSlot.values()) {
            if (piece.length() == 0 && set.items(slot).contains(itemId)) {
                piece = ArmourWords.pieceName(set, slot);
            }
        }
        String name = piece.length() > 0 ? (count > 1 ? count + "x " : "") + piece : item;
        return StatCollector.translateToLocalFormatted("gui.losttales.quest.reward.relic",
                name, ArmourWords.setName(set));
    }

    static String itemPhrase(LostTalesQuestItemSpec item) {
        if (item == null || item.isEmpty()) {
            return "";
        }
        return (item.getCount() > 1 ? item.getCount() + "x " : "")
                + itemName(item);
    }

    private static String itemName(LostTalesQuestItemSpec spec) {
        String id = spec.getItemId();
        String readable = prettify(id.substring(id.indexOf(':') + 1));
        Item item;
        try {
            item = spec.item();
        } catch (RuntimeException unreadable) {
            return readable;
        }
        if (item == null) {
            return readable;
        }
        try {
            String name = new ItemStack(item, 1, spec.getMeta()).getDisplayName();
            return name == null || name.trim().length() == 0 ? readable : name;
        } catch (RuntimeException unnamed) {
            return readable;
        }
    }

    private static String factionName(String factionId) {
        String name;
        try {
            name = LotrQuestRewards.factionName(factionId);
        } catch (LinkageError noLotr) {
            name = "";
        }
        // LOTR names a faction it has no line for by the line's key.
        if (name.length() > 0 && !name.startsWith("lotr.faction.")) {
            return name;
        }
        String id = factionId == null ? "" : factionId;
        return prettify(id.substring(id.indexOf(':') + 1));
    }

    private static void addPhrase(List<String> phrases, String phrase) {
        if (phrase.length() > 0) {
            phrases.add(phrase);
        }
    }

    private static boolean isOneOf(String key, String... names) {
        for (String name : names) {
            if (name.equals(key)) {
                return true;
            }
        }
        return false;
    }

    static String prettify(String value) {
        String text = value == null ? "" : value.replace('_', ' ').trim();
        return text.length() == 0 ? ""
                : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
