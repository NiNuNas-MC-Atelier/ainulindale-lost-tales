package com.ninuna.losttales.command;

import com.ninuna.losttales.chat.ChatAccountRole;
import com.ninuna.losttales.chat.ChatRoleCatalog;
import com.ninuna.losttales.permission.LostTalesCapability;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.List;
import java.util.UUID;
import net.minecraft.util.EnumChatFormatting;
import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class LostTalesCommandAuthorizationTest {

    private static final UUID MODERATOR_ACCOUNT =
            UUID.fromString("00000000-0000-0000-0000-0000000000a1");

    @After
    public void tearDown() {
        ChatRoleCatalog.resetToBuiltIn();
    }

    private static void installRoleGranting(LostTalesCapability capability, UUID member) {
        ChatAccountRole role = ChatAccountRole.custom("moderator", "Moderator", "",
                0xA94B54, true, 15, null, new LinkedHashSet<String>(
                        Collections.singletonList(capability.getId())), null);
        Map<String, Set<UUID>> members = new LinkedHashMap<String, Set<UUID>>();
        members.put("moderator", new HashSet<UUID>(Collections.singletonList(member)));
        ChatRoleCatalog.installServer(ChatRoleCatalog.of(
                Arrays.asList(role), members, null));
    }



    @Test
    public void aCommandWithoutACapabilityKeepsTheLevelCheck() {
        LostTalesCommandRoot root = new LostTalesCommandRoot();
        assertEquals(null, root.getCapability());
        assertTrue(root.canCommandSenderUseCommand(FakeCommandSender.operator("Ops")));
        assertFalse(root.canCommandSenderUseCommand(FakeCommandSender.player("Someone")));
    }


    @Test
    public void aRoleGrantOpensACommandWithoutOperatorLevel() {
        installRoleGranting(LostTalesCapability.CHAT_MODERATE, MODERATOR_ACCOUNT);
        assertFalse(new LostTalesCommandChatModeration().canCommandSenderUseCommand(
                FakeCommandSender.player("Someone")));
        assertTrue(com.ninuna.losttales.permission.LostTalesPermissions.decide(false,
                ChatRoleCatalog.server().byId("moderator").bit(),
                LostTalesCapability.CHAT_MODERATE, ChatRoleCatalog.server(),
                com.ninuna.losttales.permission.LostTalesPermissionCatalog.current()));
        assertFalse(com.ninuna.losttales.permission.LostTalesPermissions.decide(false,
                ChatRoleCatalog.server().byId("moderator").bit(),
                LostTalesCapability.SERVER_CONFIG, ChatRoleCatalog.server(),
                com.ninuna.losttales.permission.LostTalesPermissionCatalog.current()));
    }


    @Test
    public void anUnknownSubCommandIsAnsweredWithWhatTheSenderMayRun() {
        final FakeCommandSender operator = FakeCommandSender.administrator("Ops");
        final FakeCommandSender player = FakeCommandSender.player("Someone");
        onTheServerThread(new Runnable() {
            @Override
            public void run() {
                new LostTalesCommandRoot().processCommand(operator, new String[] {"%s%n"});
                new LostTalesCommandRoot().processCommand(player, new String[] {"nowhere"});
            }
        });
        List<String> told = operator.told();
        assertEquals("Unknown Lost Tales sub-command: %s%n", told.get(0));
        assertEquals(EnumChatFormatting.RED,
                operator.heard().get(0).getChatStyle().getColor());
        assertEquals("Lost Tales commands:", told.get(1));
        assertEquals("/losttales " + ELostTalesSubCommand.QUEST.getUsage(), told.get(2));
        assertEquals(2 + ELostTalesSubCommand.values().length, told.size());

        assertEquals(Arrays.asList("Unknown Lost Tales sub-command: nowhere",
                "Lost Tales commands:"), player.told());
    }

    @Test
    public void onlyTheServerThreadRunsASubCommand() {
        assertTrue(LostTalesCommandRoot.onServerThread(new Thread("Server thread")));
        assertFalse(LostTalesCommandRoot.onServerThread(new Thread("RCON Client #1")));
        assertFalse(LostTalesCommandRoot.onServerThread(new Thread("Netty Server IO #2")));
        assertFalse(LostTalesCommandRoot.onServerThread(null));

        FakeCommandSender rcon = FakeCommandSender.administrator("Rcon");
        Thread thread = Thread.currentThread();
        String name = thread.getName();
        thread.setName("RCON Client #1");
        try {
            new LostTalesCommandRoot().processCommand(rcon, new String[] {"help"});
            new LostTalesCommandRoot().processCommand(rcon, new String[] {"clock", "accept"});
        } finally {
            thread.setName(name);
        }
        assertEquals(2, rcon.told().size());
        assertTrue(rcon.told().get(0).contains("RCON"));
        assertEquals(EnumChatFormatting.RED, rcon.heard().get(0).getChatStyle().getColor());
    }

    private static void onTheServerThread(Runnable body) {
        Thread thread = Thread.currentThread();
        String name = thread.getName();
        thread.setName(LostTalesCommandRoot.SERVER_THREAD);
        try {
            body.run();
        } finally {
            thread.setName(name);
        }
    }

    @Test
    public void completionOffersOnlyWhatTheSenderMayRun() {
        LostTalesCommandRoot root = new LostTalesCommandRoot();
        assertEquals(null, root.addTabCompletionOptions(FakeCommandSender.player("Someone"),
                new String[] {"role", ""}));
        assertEquals(null, root.addTabCompletionOptions(FakeCommandSender.operator("Ops"),
                new String[] {"config", ""}));
        assertTrue(root.addTabCompletionOptions(FakeCommandSender.administrator("Admin"),
                new String[] {"role", ""}).contains("assign"));
    }

    @Test
    public void everySubCommandAsksTheSameQuestion() {
        FakeCommandSender player = FakeCommandSender.player("Someone");
        for (ELostTalesSubCommand subCommand : ELostTalesSubCommand.values()) {
            net.minecraft.command.CommandBase command = subCommand.getCommand();
            if (!(command instanceof LostTalesCommandBase)) {
                continue;
            }
            LostTalesCapability capability =
                    ((LostTalesCommandBase)command).getCapability();
            FakeCommandSender operator = new FakeCommandSender("Ops",
                    command.getRequiredPermissionLevel());
            assertTrue(subCommand.name() + " must open for an operator of its level",
                    command.canCommandSenderUseCommand(operator));
            assertFalse(subCommand.name() + " must refuse a plain player",
                    command.canCommandSenderUseCommand(player));
            if (capability != null) {
                assertEquals(subCommand.name() + " states one level",
                        capability.getRequiredOpLevel(),
                        command.getRequiredPermissionLevel());
            }
        }
    }

    @Test
    public void theServersSettingsAndTheRolesNeedLevelThree() {
        Set<ELostTalesSubCommand> administration = new HashSet<ELostTalesSubCommand>(
                Arrays.asList(ELostTalesSubCommand.CONFIG, ELostTalesSubCommand.DISCORD,
                        ELostTalesSubCommand.ROLE, ELostTalesSubCommand.CLOCK));
        FakeCommandSender operator = FakeCommandSender.operator("Ops");
        FakeCommandSender administrator = FakeCommandSender.administrator("Admin");
        assertTrue(new LostTalesCommandRoot().canCommandSenderUseCommand(operator));
        for (ELostTalesSubCommand subCommand : ELostTalesSubCommand.values()) {
            net.minecraft.command.CommandBase command = subCommand.getCommand();
            assertEquals(subCommand.name(), !administration.contains(subCommand),
                    command.canCommandSenderUseCommand(operator));
            assertTrue(subCommand.name(), command.canCommandSenderUseCommand(administrator));
        }
    }
}
