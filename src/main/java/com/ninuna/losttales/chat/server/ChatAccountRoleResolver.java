package com.ninuna.losttales.chat.server;

import com.ninuna.losttales.chat.ChatAccountRole;
import com.ninuna.losttales.chat.ChatRoleCatalog;
import com.ninuna.losttales.chat.ChatRoleSource;
import com.ninuna.losttales.compat.lotr.LotrFactionRankAdapter;
import com.ninuna.losttales.user.ELostTalesUser;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayerMP;

public final class ChatAccountRoleResolver {
    public static final int NOT_OPERATOR = -1;

    interface OperatorLevel {
        boolean reaches(int level, String roleId);
    }

    private ChatAccountRoleResolver() {}

    public static int resolve(EntityPlayerMP player) {
        return resolve(player, null);
    }

    public static int grantingMask(final EntityPlayerMP player) {
        if (player == null) {
            return 0;
        }
        return grantingMask(ChatRoleCatalog.server(), player.getUniqueID(),
                new OperatorLevel() {
                    @Override
                    public boolean reaches(int level, String roleId) {
                        return player.canCommandSenderUseCommand(level,
                                "losttales.role." + roleId);
                    }
                });
    }

    static int grantingMask(ChatRoleCatalog catalog, UUID accountId,
                            OperatorLevel operator) {
        int mask = assignedMask(catalog, accountId, null) | teamMask(accountId);
        if (catalog == null || operator == null) {
            return mask;
        }
        for (ChatAccountRole role : catalog.roles()) {
            if (role.isLocked()) {
                continue;
            }
            for (ChatRoleSource source : role.getSources()) {
                if (source.getKind() == ChatRoleSource.Kind.OP_LEVEL
                        && operator.reaches(source.getLevel(), role.getId())) {
                    mask |= role.bit();
                    break;
                }
            }
        }
        return mask;
    }

    public static int resolve(EntityPlayerMP player, UUID characterId) {
        if (player == null) {
            return 0;
        }
        ChatRoleCatalog catalog = ChatRoleCatalog.server();
        int mask = assignedMask(catalog, player.getUniqueID(), characterId)
                | teamMask(player.getUniqueID());
        for (ChatAccountRole role : catalog.roles()) {
            if (!role.isLocked() && grantedBySource(player, role)) {
                mask |= role.bit();
            }
        }
        return mask;
    }

    public static int absentMask(ChatRoleCatalog catalog, UUID accountId,
                                 UUID characterId, int opLevel) {
        int mask = assignedMask(catalog, accountId, characterId)
                | teamMask(accountId);
        if (catalog == null || opLevel == NOT_OPERATOR) {
            return mask;
        }
        for (ChatAccountRole role : catalog.roles()) {
            if (role.isLocked()) {
                continue;
            }
            for (ChatRoleSource source : role.getSources()) {
                if (source.getKind() == ChatRoleSource.Kind.OP_LEVEL
                        && opLevel >= source.getLevel()) {
                    mask |= role.bit();
                    break;
                }
            }
        }
        return mask;
    }

    private static int teamMask(UUID accountId) {
        return accountId != null && ELostTalesUser.byUniqueId(accountId)
                .getRecognition().getChatRole() == ChatAccountRole.TEAM
                ? ChatAccountRole.TEAM.bit() : 0;
    }

    static int assignedMask(ChatRoleCatalog catalog, UUID accountId, UUID characterId) {
        if (catalog == null) {
            return 0;
        }
        int mask = 0;
        for (ChatAccountRole role : catalog.roles()) {
            if (role.isLocked()) {
                continue;
            }
            if ((accountId != null && catalog.membersOf(role.getId()).contains(accountId))
                    || (characterId != null
                            && catalog.characterMembersOf(role.getId()).contains(characterId))) {
                mask |= role.bit();
            }
        }
        return mask;
    }

    private static boolean grantedBySource(EntityPlayerMP player, ChatAccountRole role) {
        for (ChatRoleSource source : role.getSources()) {
            if (source.getKind() == ChatRoleSource.Kind.OP_LEVEL) {
                if (player.canCommandSenderUseCommand(source.getLevel(),
                        "losttales.role." + role.getId())) {
                    return true;
                }
            } else if (source.getKind() == ChatRoleSource.Kind.FACTION_RANK
                    && LotrFactionRankAdapter.hasRank(player, source.getFaction(),
                            source.getRank())) {
                return true;
            }
        }
        return false;
    }
}
