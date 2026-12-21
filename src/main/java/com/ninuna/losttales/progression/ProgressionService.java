package com.ninuna.losttales.progression;

import com.ninuna.losttales.armour.Armour;
import com.ninuna.losttales.character.model.RoleplayCharacter;
import com.ninuna.losttales.character.server.CharacterActiveResolver;
import com.ninuna.losttales.progression.perk.Perks;
import com.ninuna.losttales.progression.skill.PerkDefinition;
import com.ninuna.losttales.progression.skill.PerkEffect;
import com.ninuna.losttales.progression.skill.SkillDefinition;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraftforge.common.util.FakePlayer;

// Only a played character grows. A ghost, a fake player or an unreadable save changes nothing.
// Skill gains are never shared and a death takes none.
public final class ProgressionService {
    private static final Map<UUID, RepeatMemory> MEMORIES = new HashMap<UUID, RepeatMemory>();

    private ProgressionService() {}

    public static synchronized void clear() {
        MEMORIES.clear();
    }

    public static RoleplayCharacter playedCharacter(EntityPlayerMP player) {
        if (player == null || player instanceof FakePlayer || player.worldObj == null
                || player.worldObj.isRemote || player.playerNetServerHandler == null) {
            return null;
        }
        return CharacterActiveResolver.get(player);
    }

    public static double count(EntityPlayerMP player, String skillId, String repeatKey,
                               boolean repeats, double worth) {
        return count(player, skillId, repeatKey, repeats, worth, GrantSource.ACT);
    }

    public static double count(EntityPlayerMP player, String skillId, String repeatKey,
                               boolean repeats, double worth, GrantSource source) {
        if (!(worth > 0.0D)) {
            return 0.0D;
        }
        RoleplayCharacter character = playedCharacter(player);
        if (character == null) {
            return 0.0D;
        }
        double share = 1.0D;
        if (repeatKey != null && repeatKey.length() > 0) {
            RepeatMemory memory = memory(character.getCharacterId());
            String key = skillId + "|" + repeatKey;
            long now = System.currentTimeMillis();
            share = repeats ? memory.countRepeat(key, ProgressionSettings.repeatRule(), now)
                    : memory.peekShare(key, ProgressionSettings.repeatRule(), now);
        }
        double sets = 1.0D + Armour.worn(player).experience(skillId);
        return grant(player, character, skillId, worth * share * sets,
                source == null ? GrantSource.ACT : source);
    }

    public static double give(EntityPlayerMP player, String skillId, double amount) {
        RoleplayCharacter character = playedCharacter(player);
        return character == null ? 0.0D
                : grant(player, character, skillId, amount, GrantSource.GIVE);
    }

    public static double questReward(EntityPlayerMP player, String skillId, double amount) {
        RoleplayCharacter character = playedCharacter(player);
        return character == null ? 0.0D
                : grant(player, character, skillId, amount * storyteller(player),
                        GrantSource.QUEST);
    }

    public static double storyteller(EntityPlayerMP player) {
        return 1.0D + Perks.of(player).total(PerkEffect.QUEST_SKILL_BONUS);
    }

    private static double grant(EntityPlayerMP player, RoleplayCharacter character,
                                String skillId, double amount, GrantSource source) {
        SkillDefinition skill = ProgressionCatalog.skill(skillId);
        ProgressionPlayerData data = ProgressionPlayerData.get(player);
        if (skill == null || data == null || data.isReadOnly() || !(amount > 0.0D)) {
            return 0.0D;
        }
        double allowed = source.allow(memory(character.getCharacterId()), skillId, amount,
                ProgressionSettings.hourlyCap(), System.currentTimeMillis());
        if (!(allowed > 0.0D)) {
            return 0.0D;
        }
        ProgressionState state = data.state();
        ProgressionRules.Gain gain = ProgressionRules.gain(state, skillId, allowed,
                ProgressionSettings.curve(), ProgressionSettings.characterRule());
        if (gain == ProgressionRules.Gain.NONE) {
            return 0.0D;
        }
        data.replace(state);
        if (gain.changedLevels()) {
            int reached = gain.levelsReached.get(gain.levelsReached.size() - 1).intValue();
            player.addChatMessage(new ChatComponentTranslation(
                    "chat.losttales.skill.note.level", SkillWords.name(skill),
                    Integer.valueOf(reached)));
            if (gain.characterLevels > 0) {
                player.addChatMessage(new ChatComponentTranslation(
                        "chat.losttales.skill.note.character",
                        Integer.valueOf(state.getCharacterLevel())));
            }
            ProgressionEvents.levelsReached(player, state, gain);
        }
        return allowed;
    }

    // Returns whether it's the first time, which is when Lore counts it.
    public static boolean waypointReached(EntityPlayerMP player, String waypointId) {
        ProgressionPlayerData data = ProgressionPlayerData.get(player);
        if (data == null || data.isReadOnly() || !ProgressionState.fitsId(waypointId)
                || data.view().hasWaypoint(waypointId) || playedCharacter(player) == null) {
            return false;
        }
        ProgressionState state = data.state();
        try {
            if (!state.addWaypoint(waypointId)) {
                return false;
            }
        } catch (IllegalStateException full) {
            return false;
        }
        return data.replace(state);
    }

    public static void takePerk(EntityPlayerMP player, String skillId, String perkId) {
        RoleplayCharacter character = playedCharacter(player);
        ProgressionPlayerData data = ProgressionPlayerData.get(player);
        if (character == null || data == null || data.isReadOnly()) {
            refuse(player, "unavailable");
            return;
        }
        SkillDefinition skill = ProgressionCatalog.skill(skillId);
        PerkDefinition perk = skill == null ? null : skill.perk(perkId);
        ProgressionState state = data.state();
        int points = ProgressionRules.availablePoints(state,
                ProgressionSettings.pointsPerLevel(), ProgressionCatalog.skillsById());
        ProgressionRules.Refusal refusal = ProgressionRules.canTake(state, skill, perk, points);
        if (refusal != ProgressionRules.Refusal.NONE) {
            refuse(player, refusal.name().toLowerCase(Locale.ROOT));
            data.markDirty();
            return;
        }
        int rank = state.perkRank(skillId, perkId) + 1;
        state.setPerkRank(skillId, perkId, rank);
        data.replace(state);
        player.addChatMessage(new ChatComponentTranslation("chat.losttales.skill.perk.taken",
                SkillWords.perkName(skill, perk), Integer.valueOf(rank)));
    }

    public static void tick(EntityPlayerMP player) {
        ProgressionPlayerData data = ProgressionPlayerData.get(player);
        if (data != null && data.takeDirty()) {
            ProgressionSync.sendState(player);
        }
    }

    private static void refuse(EntityPlayerMP player, String why) {
        player.addChatMessage(new ChatComponentTranslation(
                "chat.losttales.skill.perk.refused." + why));
    }

    private static synchronized RepeatMemory memory(UUID characterId) {
        RepeatMemory memory = MEMORIES.get(characterId);
        if (memory == null) {
            memory = new RepeatMemory();
            MEMORIES.put(characterId, memory);
        }
        return memory;
    }
}
