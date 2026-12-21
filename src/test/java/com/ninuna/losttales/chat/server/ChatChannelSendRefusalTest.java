package com.ninuna.losttales.chat.server;

import com.ninuna.losttales.chat.ChatAccountRole;
import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatChannelGates;
import com.ninuna.losttales.chat.ChatRoleCatalog;
import com.ninuna.losttales.chat.ChatRoleConfig;
import com.ninuna.losttales.fellowship.model.Fellowship;
import com.ninuna.losttales.fellowship.model.FellowshipFixtures;
import com.ninuna.losttales.fellowship.model.FellowshipColor;
import com.ninuna.losttales.fellowship.model.FellowshipMember;
import java.util.ArrayList;
import java.util.UUID;
import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public final class ChatChannelSendRefusalTest {

    private static final UUID ALDRIC =
            UUID.fromString("00000000-0000-0000-0000-0000000000c1");
    private static final UUID BEREN =
            UUID.fromString("00000000-0000-0000-0000-0000000000c2");

    private static final String FELLOWSHIP_REFUSAL = "chat.losttales.channel.fellowship_unavailable";
    private static final String GATE_REFUSAL = "chat.losttales.channel.role_unavailable";

    @After
    public void tearDown() {
        ChatChannelGates.install(ChatChannelGates.defaults());
        ChatRoleCatalog.resetToBuiltIn();
    }

    private static Fellowship fellowshipOf(UUID leader) {
        ArrayList<FellowshipMember> members = new ArrayList<FellowshipMember>();
        members.add(new FellowshipMember(leader, UUID.randomUUID(), "Aldric", 1L,
                FellowshipColor.GREEN));
        return FellowshipFixtures.of(UUID.randomUUID(), leader, members);
    }

    @Test
    public void anOpenChannelRefusesNobody() {
        assertNull(ChatChannelPolicy.sendRefusal(ChatChannel.GLOBAL, null, ALDRIC, 0, false, false));
        assertNull(ChatChannelPolicy.sendRefusal(ChatChannel.PROXIMITY, null, ALDRIC, 0, false, false));
        assertNull(ChatChannelPolicy.sendRefusal(ChatChannel.OOC, null, null, 0, false, false));
    }

    @Test
    public void noChannelIsRefused() {
        assertEquals(GATE_REFUSAL,
                ChatChannelPolicy.sendRefusal(null, null, ALDRIC, 0, false, false));
    }

    @Test
    public void aFellowshipLineNeedsThatFellowshipsMembership() {
        assertEquals(FELLOWSHIP_REFUSAL,
                ChatChannelPolicy.sendRefusal(ChatChannel.FELLOWSHIP, null, ALDRIC, 0, false, false));
        Fellowship fellowship = fellowshipOf(ALDRIC);
        assertNull(ChatChannelPolicy.sendRefusal(ChatChannel.FELLOWSHIP, fellowship, ALDRIC, 0, false, false));
        assertEquals("someone else's fellowship is not the sender's",
                FELLOWSHIP_REFUSAL,
                ChatChannelPolicy.sendRefusal(ChatChannel.FELLOWSHIP, fellowship, BEREN, 0, false, false));
        assertEquals("an identity with no gameplay id is in no fellowship",
                FELLOWSHIP_REFUSAL,
                ChatChannelPolicy.sendRefusal(ChatChannel.FELLOWSHIP, fellowship, null, 0, false, false));
    }

    @Test
    public void aFactionLineIsRefusedByItsGateAlone() {
        assertNull(ChatChannelPolicy.sendRefusal(
                ChatChannel.FACTION, null, ALDRIC, 0, false, false));
        installOperatorGateOn(ChatChannel.FACTION);
        assertEquals(GATE_REFUSAL, ChatChannelPolicy.sendRefusal(
                ChatChannel.FACTION, null, ALDRIC, 0, false, false));
    }

    @Test
    public void membershipIsAskedBeforeTheGate() {
        installOperatorGateOn(ChatChannel.FELLOWSHIP);
        assertEquals("no fellowship is the reason, not the gate",
                FELLOWSHIP_REFUSAL,
                ChatChannelPolicy.sendRefusal(ChatChannel.FELLOWSHIP, null, ALDRIC, 0, false, false));
    }

    @Test
    public void theGateRefusesWhoeverDoesNotHoldItsRole() {
        installOperatorGateOn(ChatChannel.OPERATOR);
        assertEquals(GATE_REFUSAL,
                ChatChannelPolicy.sendRefusal(ChatChannel.OPERATOR, null, ALDRIC, 0, false, false));
        int operator = ChatRoleCatalog.server().byId("operator").bit();
        assertNull(ChatChannelPolicy.sendRefusal(
                ChatChannel.OPERATOR, null, ALDRIC, operator, false, false));
        assertTrue("the client is told to ask again for its pages",
                ChatChannelPolicy.isGateRefusal(GATE_REFUSAL));
        assertTrue(!ChatChannelPolicy.isGateRefusal(FELLOWSHIP_REFUSAL));
    }

    @Test
    public void anUngatedStaffChannelIsOperatorsOnly() {
        ChatRoleCatalog catalog = ChatRoleConfig.parse(
                new String[] {ChatRoleConfig.DEFAULT_OPERATOR_ENTRY}, null,
                ChatRoleConfig.SILENT);
        ChatRoleCatalog.installServer(catalog);
        ChatChannelGates.install(ChatChannelGates.defaults());

        assertTrue("the staff channel is restricted by its own rule",
                ChatChannelPolicy.staffOnly(ChatChannel.OPERATOR,
                        ChatChannelGates.current()));
        assertEquals("a player who is not an operator is refused",
                GATE_REFUSAL, ChatChannelPolicy.sendRefusal(
                        ChatChannel.OPERATOR, null, ALDRIC, 0, false, false));
        assertNull("an operator still reaches it",
                ChatChannelPolicy.sendRefusal(
                        ChatChannel.OPERATOR, null, ALDRIC, 0, true, false));
        assertTrue("no other channel is restricted by its rule",
                !ChatChannelPolicy.staffOnly(ChatChannel.GLOBAL,
                        ChatChannelGates.current())
                        && !ChatChannelPolicy.staffOnly(ChatChannel.OOC,
                                ChatChannelGates.current()));
    }

    @Test
    public void aStaffChannelTheConfigDeliberatelyOpensStaysOpen() {
        ChatRoleCatalog catalog = ChatRoleConfig.parse(
                new String[] {ChatRoleConfig.DEFAULT_OPERATOR_ENTRY}, null,
                ChatRoleConfig.SILENT);
        ChatRoleCatalog.installServer(catalog);
        ChatChannelGates.install(ChatRoleConfig.parseGates(
                new String[] {"operator=read:any;send:any"}, catalog,
                ChatRoleConfig.SILENT));

        assertTrue("the file named it, so the floor stands down",
                !ChatChannelPolicy.staffOnly(ChatChannel.OPERATOR,
                        ChatChannelGates.current()));
        assertNull("anyone may send into it",
                ChatChannelPolicy.sendRefusal(
                        ChatChannel.OPERATOR, null, ALDRIC, 0, false, false));
    }

    @Test
    public void aGatedStaffChannelFollowsTheConfigNotTheOperatorFloor() {
        installOperatorGateOn(ChatChannel.OPERATOR);
        assertTrue("a gate is what the config put there",
                !ChatChannelPolicy.staffOnly(ChatChannel.OPERATOR,
                        ChatChannelGates.current()));
        assertEquals("the gate refuses whoever does not hold its role",
                GATE_REFUSAL, ChatChannelPolicy.sendRefusal(
                        ChatChannel.OPERATOR, null, ALDRIC, 0, true, false));
    }

    private static void installOperatorGateOn(ChatChannel channel) {
        ChatRoleCatalog catalog = ChatRoleConfig.parse(
                new String[] {ChatRoleConfig.DEFAULT_OPERATOR_ENTRY}, null,
                ChatRoleConfig.SILENT);
        ChatRoleCatalog.installServer(catalog);
        ChatAccountRole operator = catalog.byId("operator");
        assertTrue("the fixture role exists", operator != null);
        ChatChannelGates.install(ChatRoleConfig.parseGates(
                new String[] {channel.getId() + "=read:operator;send:operator"},
                catalog, ChatRoleConfig.SILENT));
    }

    @Test
    public void theServerLogAsksForItsCapabilityAlone() {
        assertTrue("the rule is what marks the channel",
                ChatChannelPolicy.isServerLog(ChatChannel.SERVER_LOG));
        assertTrue("no other channel takes it",
                !ChatChannelPolicy.isServerLog(ChatChannel.CONSOLE)
                        && !ChatChannelPolicy.isServerLog(ChatChannel.OPERATOR));
        assertEquals("a player without the capability is refused",
                GATE_REFUSAL, ChatChannelPolicy.sendRefusal(
                        ChatChannel.SERVER_LOG, null, ALDRIC, 0,
                        false, false));
        assertEquals("being an operator is not the question asked",
                GATE_REFUSAL, ChatChannelPolicy.sendRefusal(
                        ChatChannel.SERVER_LOG, null, ALDRIC, 0,
                        true, false));
        assertNull("a reader reaches it",
                ChatChannelPolicy.sendRefusal(ChatChannel.SERVER_LOG,
                        null, ALDRIC, 0, false, true));
    }

    @Test
    public void theConsoleIsEveryPlayersOwn() {
        assertNull(ChatChannelPolicy.sendRefusal(ChatChannel.CONSOLE, null,
                ALDRIC, 0, false, false));
    }

    @Test
    public void aMisspeltRoleClosesTheSideItNames() {
        ChatRoleCatalog catalog = ChatRoleConfig.parse(
                new String[] {ChatRoleConfig.DEFAULT_OPERATOR_ENTRY}, null,
                ChatRoleConfig.SILENT);
        ChatRoleCatalog.installServer(catalog);
        ChatChannelGates.install(ChatRoleConfig.parseGates(
                new String[] {"operator=read:opreator;send:opreator"}, catalog,
                ChatRoleConfig.SILENT));
        assertEquals(GATE_REFUSAL, ChatChannelPolicy.sendRefusal(
                ChatChannel.OPERATOR, null, ALDRIC, catalog.byId("operator").bit(), false, false));
    }

}
