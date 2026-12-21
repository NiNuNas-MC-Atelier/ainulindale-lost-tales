package com.ninuna.losttales.fellowship.server;

import com.ninuna.losttales.character.state.CharacterPlayerStateAccount;
import com.ninuna.losttales.character.state.CharacterPlayerStateRecord;
import com.ninuna.losttales.character.state.CharacterPlayerStateStorage;
import com.ninuna.losttales.character.state.CharacterPlayerStateWorldData;
import com.ninuna.losttales.character.state.component.LotrProgressionStateComponent;
import com.ninuna.losttales.compat.lotr.LotrFellowshipRules;
import com.ninuna.losttales.fellowship.model.FellowshipMember;
import com.ninuna.losttales.util.LostTalesLog;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

// The caller counts a character played now from its account's live LOTR data. Any other is counted
// here from its saved progression. Where none can be read, it may lead one.
final class FellowshipLeadLimits {

    private static final Set<UUID> LOGGED = new HashSet<UUID>();

    private FellowshipLeadLimits() {}

    static void clear() {
        synchronized (LOGGED) {
            LOGGED.clear();
        }
    }

    static boolean firstUnreadable(UUID ownerId) {
        synchronized (LOGGED) {
            return LOGGED.add(ownerId);
        }
    }

    static int savedLimitOf(World world, FellowshipMember member) {
        return LotrFellowshipRules.leadLimit(savedProgressionOf(world, member));
    }

    static NBTTagCompound savedProgressionOf(World world, FellowshipMember member) {
        if (world == null || member == null || member.isUnheld()) {
            return null;
        }
        try {
            return savedProgressionOf(CharacterPlayerStateStorage.get(world,
                    member.getOwnerId()), member);
        } catch (RuntimeException unreadable) {
            if (firstUnreadable(member.getOwnerId())) {
                LostTalesLog.warning("Could not read the saved LOTR state of fellowship member"
                        + " %s (%s), so they may lead one fellowship",
                        member.getIdentityId(), unreadable.toString());
            }
            return null;
        }
    }

    static NBTTagCompound savedProgressionOf(CharacterPlayerStateWorldData states,
                                             FellowshipMember member) {
        if (states == null || member == null || member.isUnheld()
                || states.isReadOnlyForNewerVersion()
                || states.isOwnerBlocked(member.getOwnerId())) {
            return null;
        }
        CharacterPlayerStateAccount account = states.getAccount(member.getOwnerId());
        CharacterPlayerStateRecord record = account == null ? null
                : account.getRecord(member.getIdentityId());
        return record == null || record.getCurrent() == null ? null
                : LotrProgressionStateComponent.progressionOf(record.getCurrent()
                        .getComponent(LotrProgressionStateComponent.ID));
    }
}
