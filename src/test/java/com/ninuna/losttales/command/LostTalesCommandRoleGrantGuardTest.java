package com.ninuna.losttales.command;

import com.ninuna.losttales.chat.ChatAccountRole;
import com.ninuna.losttales.chat.ChatRoleCatalog;
import com.ninuna.losttales.permission.LostTalesCapability;
import java.util.Arrays;
import java.util.LinkedHashSet;
import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public final class LostTalesCommandRoleGrantGuardTest {

    @After
    public void tearDown() {
        ChatRoleCatalog.resetToBuiltIn();
        com.ninuna.losttales.permission.LostTalesPermissionCatalog.install(
                com.ninuna.losttales.permission.LostTalesPermissionCatalog.empty());
    }

    private static ChatAccountRole granting(LostTalesCapability... capabilities) {
        LinkedHashSet<String> grants = new LinkedHashSet<String>();
        for (LostTalesCapability capability : capabilities) {
            grants.add(capability.getId());
        }
        return ChatAccountRole.custom("moderator", "Moderator", "",
                0xA94B54, true, 15, null, grants, null);
    }

    private static ChatAccountRole grantingPermission(String permissionId) {
        return ChatAccountRole.custom("moderator", "Moderator", "",
                0xA94B54, true, 15, null,
                new LinkedHashSet<String>(Arrays.asList(permissionId)), null);
    }

    @Test
    public void anAdministratorMayWriteAnyGrant() {
        assertNull(LostTalesCommandRole.withheldGrant(
                FakeCommandSender.administrator("Admin"),
                granting(LostTalesCapability.CHAT_MODERATE,
                        LostTalesCapability.SERVER_CONFIG)));
    }

    @Test
    public void anOperatorIsWithheldTheServersSettings() {
        assertNull(LostTalesCommandRole.withheldGrant(
                FakeCommandSender.operator("Ops"),
                granting(LostTalesCapability.CHAT_MODERATE)));
        assertEquals(LostTalesCapability.SERVER_CONFIG.getId(),
                LostTalesCommandRole.withheldGrant(
                        FakeCommandSender.operator("Ops"),
                        granting(LostTalesCapability.CHAT_MODERATE,
                                LostTalesCapability.SERVER_CONFIG)));
    }

    @Test
    public void aPermissionIsWithheldByWhatItReaches() {
        com.ninuna.losttales.permission.LostTalesPermissionCatalog.install(
                com.ninuna.losttales.chat.ChatRoleConfig.parsePermissions(
                        new String[] {"keeper=capability:server.config"},
                        com.ninuna.losttales.chat.ChatRoleConfig.SILENT));
        assertEquals(LostTalesCapability.SERVER_CONFIG.getId(),
                LostTalesCommandRole.withheldGrant(
                        FakeCommandSender.player("Someone"),
                        grantingPermission("keeper")));
        assertNull("an administrator holds what the permission reaches",
                LostTalesCommandRole.withheldGrant(
                        FakeCommandSender.administrator("Admin"),
                        grantingPermission("keeper")));
    }

    @Test
    public void aGrantThatReachesNothingIsWithheldFromNobody() {
        assertNull(LostTalesCommandRole.withheldGrant(
                FakeCommandSender.player("Someone"),
                grantingPermission("build.everything")));
    }

    @Test
    public void aRoleThatGrantsNothingIsWithheldFromNobody() {
        assertNull(LostTalesCommandRole.withheldGrant(
                FakeCommandSender.player("Someone"),
                ChatAccountRole.custom("herald", "Herald", "", 0x112233,
                        true, 30, null, null, null)));
    }

    @Test
    public void aCapabilityNotHeldIsWithheld() {
        assertEquals(LostTalesCapability.SERVER_CONFIG.getId(),
                LostTalesCommandRole.withheldGrant(
                        FakeCommandSender.player("Someone"),
                        granting(LostTalesCapability.SERVER_CONFIG)));
    }

}
