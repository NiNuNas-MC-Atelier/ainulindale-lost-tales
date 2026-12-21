package com.ninuna.losttales.chat.server;

import com.mojang.authlib.GameProfile;
import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatRoleCatalog;
import com.ninuna.losttales.permission.LostTalesCapability;
import com.ninuna.losttales.permission.LostTalesPermissionCatalog;
import com.ninuna.losttales.permission.LostTalesPermissions;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ServerConfigurationManager;
import net.minecraft.server.management.UserListOpsEntry;

public final class ChatAbsentReader implements ChatChannelPolicy.Reader {
    private final MinecraftServer server;
    private final GameProfile profile;
    private final boolean spokeAsOperator;
    private boolean levelRead;
    private int opLevel;
    private boolean rolesRead;
    private int accountRoles;

    ChatAbsentReader(MinecraftServer server, GameProfile profile,
                     boolean spokeAsOperator) {
        this.server = server;
        this.profile = profile;
        this.spokeAsOperator = spokeAsOperator;
    }

    public static ChatAbsentReader of(UUID accountId, String accountName) {
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null || accountId == null) {
            return null;
        }
        return new ChatAbsentReader(server, new GameProfile(accountId,
                accountName == null ? "" : accountName.trim()),
                ChatHistory.authorsIn(ChatChannel.OPERATOR)
                        .contains(accountId));
    }

    boolean mayJoin() {
        try {
            ServerConfigurationManager players = this.server.getConfigurationManager();
            return players != null
                    && !players.func_152608_h().func_152702_a(this.profile)
                    && players.func_152607_e(this.profile);
        } catch (RuntimeException unreadable) {
            return false;
        }
    }

    @Override
    public boolean isOperator() {
        return opLevel() >= LostTalesPermissions.OPERATOR_LEVEL;
    }

    @Override
    public boolean readsConsole() {
        return holds(LostTalesCapability.CHAT_SERVER_LOG_READ);
    }

    public boolean holds(LostTalesCapability capability) {
        if (capability == null) {
            return false;
        }
        int level = opLevel();
        return LostTalesPermissions.decide(
                level != ChatAccountRoleResolver.NOT_OPERATOR
                        && level >= capability.getRequiredOpLevel(),
                accountRoles(), capability, ChatRoleCatalog.server(),
                LostTalesPermissionCatalog.current());
    }

    @Override
    public int accountRoles() {
        if (!this.rolesRead) {
            this.accountRoles = ChatAccountRoleResolver.absentMask(
                    ChatRoleCatalog.server(), this.profile.getId(), null, opLevel());
            this.rolesRead = true;
        }
        return this.accountRoles;
    }

    int rolesAs(UUID characterId) {
        return characterId == null ? accountRoles()
                : ChatAccountRoleResolver.absentMask(ChatRoleCatalog.server(),
                        this.profile.getId(), characterId, opLevel());
    }

    private int opLevel() {
        if (!this.levelRead) {
            this.levelRead = true;
            this.opLevel = ChatAccountRoleResolver.NOT_OPERATOR;
            try {
                ServerConfigurationManager players = this.server.getConfigurationManager();
                if (players != null && players.func_152596_g(this.profile)) {
                    UserListOpsEntry entry = (UserListOpsEntry)players.func_152603_m()
                            .func_152683_b(this.profile);
                    this.opLevel = entry != null ? entry.func_152644_a()
                            : this.server.getOpPermissionLevel();
                } else if (this.spokeAsOperator
                        && !this.server.isDedicatedServer()) {
                    this.opLevel = this.server.getOpPermissionLevel();
                }
            } catch (RuntimeException unreadable) {
                this.opLevel = ChatAccountRoleResolver.NOT_OPERATOR;
            }
        }
        return this.opLevel;
    }
}
