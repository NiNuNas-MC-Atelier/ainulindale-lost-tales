package com.ninuna.losttales.permission;

import com.ninuna.losttales.chat.ChatAccountRole;
import com.ninuna.losttales.chat.ChatRoleCatalog;
import com.ninuna.losttales.chat.server.ChatAccountRoleResolver;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;

// Op status or a granting role can say yes, but nothing says no. Roles from LOTR ranks or on
// characters grant nothing. Asked every time a feature acts, never cached. Server only.
public final class LostTalesPermissions {

    // Vanilla only uses it to tell apart the few commands everyone may use (tell, help, me, and
    // seed in single player). Everything else goes by level.
    public static final String NODE = "losttales.permission";
    public static final int OPERATOR_LEVEL = 2;

    private LostTalesPermissions() {}

    // The mod's other operator-only checks read it from here.
    public static boolean isOperator(EntityPlayerMP player) {
        return player != null && player.canCommandSenderUseCommand(OPERATOR_LEVEL, NODE);
    }

    public static boolean has(EntityPlayerMP player, LostTalesCapability capability) {
        if (player == null || capability == null) {
            return false;
        }
        if (player.canCommandSenderUseCommand(capability.getRequiredOpLevel(), NODE)) {
            return true;
        }
        return decide(false, ChatAccountRoleResolver.grantingMask(player), capability,
                ChatRoleCatalog.server(), LostTalesPermissionCatalog.current());
    }

    public static boolean decide(boolean hasOperatorLevel, int roleMask,
                                 LostTalesCapability capability,
                                 ChatRoleCatalog catalog,
                                 LostTalesPermissionCatalog permissions) {
        return hasOperatorLevel || isGranted(roleMask, capability, catalog, permissions);
    }

    // The console, a command block and other non-players use vanilla's level check alone, which is
    // always yes for the console.
    public static boolean has(ICommandSender sender, LostTalesCapability capability) {
        if (sender == null || capability == null) {
            return false;
        }
        if (sender instanceof EntityPlayerMP) {
            return has((EntityPlayerMP)sender, capability);
        }
        return sender.canCommandSenderUseCommand(capability.getRequiredOpLevel(), NODE);
    }

    public static boolean isGranted(int roleMask, LostTalesCapability capability,
                                    ChatRoleCatalog catalog,
                                    LostTalesPermissionCatalog permissions) {
        if (roleMask == 0 || capability == null || catalog == null) {
            return false;
        }
        LostTalesPermissionCatalog defined = permissions == null
                ? LostTalesPermissionCatalog.empty() : permissions;
        for (ChatAccountRole role : catalog.roles()) {
            if ((roleMask & role.bit()) != 0
                    && defined.reachesAny(role.getGrants(), capability)) {
                return true;
            }
        }
        return false;
    }
}
