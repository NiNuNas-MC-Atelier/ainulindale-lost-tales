package com.ninuna.losttales.network.packet;

import com.ninuna.losttales.chat.ChatAccountRole;
import com.ninuna.losttales.chat.ChatRoleFixtures;
import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatChannelIconSpec;
import com.ninuna.losttales.chat.ChatRoleCatalog;
import com.ninuna.losttales.chat.ChatRoleSource;
import com.ninuna.losttales.chat.profanity.ChatProfanityWords;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class LostTalesChatAccessPacketTest {

    @Before
    public void setUp() {
        ChatRoleCatalog.install(ChatRoleFixtures.catalogue());
    }

    @After
    public void tearDown() {
        ChatRoleCatalog.resetToBuiltIn();
    }

    private static LostTalesChatAccessPacket roundTrip(
            LostTalesChatAccessPacket packet) {
        ByteBuf buffer = Unpooled.buffer();
        packet.toBytes(buffer);
        LostTalesChatAccessPacket decoded = new LostTalesChatAccessPacket();
        decoded.fromBytes(buffer);
        return decoded;
    }

    @Test
    public void accessAndRolesRoundTrip() {
        int roles = ChatRoleFixtures.maskOf(ChatRoleFixtures.OPERATOR);
        LostTalesChatAccessPacket decoded = roundTrip(
                ChatPacketFixtures.access(roles).build());
        assertFalse(decoded.isMalformed());
        assertEquals(roles, decoded.getRoleMask());
        assertEquals(2, decoded.getCatalog().size());
        assertEquals(LostTalesChatAccessPacket.allChannelIds(),
                decoded.getReadableChannels());
        assertTrue(decoded.getProfanityWords().isEmpty());
    }

    @Test
    public void theDiscordStatusFlagRoundTrips() {
        LostTalesChatAccessPacket decoded = roundTrip(ChatPacketFixtures.access(0).build()
                .withDiscordLinks(Arrays.asList("ooc", "gondor"))
                .withDiscordStatuses(true));
        assertFalse(decoded.isMalformed());
        assertEquals(Arrays.asList("ooc", "gondor"), decoded.getDiscordLinks());
        assertTrue(decoded.showsDiscordStatuses());
        assertFalse(roundTrip(ChatPacketFixtures.access(0).build())
                .showsDiscordStatuses());
    }

    @Test
    public void theWhisperLogFlagRoundTrips() {
        assertTrue(roundTrip(ChatPacketFixtures.access(0).build()
                .withWhispersLogged(true)).logsWhispers());
        LostTalesChatAccessPacket unlogged = roundTrip(
                ChatPacketFixtures.access(0).build());
        assertFalse(unlogged.isMalformed());
        assertFalse(unlogged.logsWhispers());
    }

    @Test
    public void aPayloadThatStopsShortIsMalformed() {
        ByteBuf buffer = Unpooled.buffer();
        buffer.writeInt(0);
        LostTalesChatAccessPacket decoded = new LostTalesChatAccessPacket();
        decoded.fromBytes(buffer);
        assertTrue(decoded.isMalformed());
        assertEquals(0, decoded.getRoleMask());
        assertTrue(decoded.getCatalog().isEmpty());
        assertEquals(LostTalesChatAccessPacket.allChannelIds(),
                decoded.getSendableChannels());
    }

    @Test
    public void anUnknownMaskIsDiscardedRatherThanShown() {
        LostTalesChatAccessPacket decoded = roundTrip(
                ChatPacketFixtures.access(0x40000000).build());
        assertFalse(decoded.isMalformed());
        assertEquals(0, decoded.getRoleMask());
    }

    @Test
    public void anOversizedPayloadIsRefused() {
        ByteBuf buffer = Unpooled.buffer();
        for (int index = 0; index < 64; index++) {
            buffer.writeByte(1);
        }
        LostTalesChatAccessPacket decoded = new LostTalesChatAccessPacket();
        decoded.fromBytes(buffer);
        assertTrue(decoded.isMalformed());
        assertEquals(0, decoded.getRoleMask());
    }

    @Test
    public void theHeldCapabilitiesRoundTrip() {
        List<String> held = Arrays.asList(
                com.ninuna.losttales.permission.LostTalesCapability.CHAT_MODERATE.getId(),
                com.ninuna.losttales.permission.LostTalesCapability.MAPMARKER_MANAGE.getId());
        LostTalesChatAccessPacket decoded = roundTrip(ChatPacketFixtures.access(0)
                .catalog(Collections.<ChatAccountRole>emptyList()).canModerate().capabilities(held)
                .build());
        assertFalse(decoded.isMalformed());
        assertEquals(held, decoded.getCapabilities());
        assertTrue(decoded.canModerate());
        assertFalse(decoded.canEditServerConfig());
    }

    @Test
    public void tooManyCapabilitiesAreRefused() {
        ByteBuf buffer = header();
        buffer.writeByte(0);
        buffer.writeByte(0);
        buffer.writeBoolean(false);
        buffer.writeBoolean(false);
        buffer.writeShort(LostTalesChatAccessPacket.MAX_CAPABILITIES + 1);
        LostTalesChatAccessPacket decoded = new LostTalesChatAccessPacket();
        decoded.fromBytes(buffer);
        assertTrue(decoded.isMalformed());
        assertTrue(decoded.getCapabilities().isEmpty());
    }

    @Test
    public void theCatalogueAndTheGatesRoundTrip() {
        ChatAccountRole moderator = ChatAccountRole.custom("moderator", "Moderator",
                "Keeps the peace.", 0xA94B54, true, 15,
                Collections.singletonList(ChatRoleSource.opLevel(1)), null,
                ChatChannelIconSpec.parse("emoji:bee"));
        ChatRoleCatalog catalog = ChatRoleCatalog.of(Arrays.asList(
                ChatAccountRole.fromWire(ChatRoleFixtures.OPERATOR_ID,
                        Integer.numberOfTrailingZeros(ChatRoleFixtures.OPERATOR.bit()),
                        "", "Staff", "", 0x00FF00,
                        true, ChatRoleFixtures.OPERATOR.isLocked(), 10,
                        ChatRoleFixtures.OPERATOR.getIcon()),
                moderator), null, null);
        int held = catalog.byId("moderator").bit() | ChatRoleFixtures.OPERATOR.bit();
        List<String> readable = Arrays.asList(
                ChatChannel.GLOBAL.getId(), ChatChannel.OPERATOR.getId());
        List<String> sendable = Arrays.asList(ChatChannel.GLOBAL.getId());
        LostTalesChatAccessPacket decoded = roundTrip(ChatPacketFixtures.access(held)
                .holders(Collections.singletonList(
                        new LostTalesChatAccessPacket.RoleHolder("Steve", held, held, null)))
                .catalog(catalog.roles()).channels(readable, sendable).build());
        assertFalse(decoded.isMalformed());
        assertEquals(held, decoded.getRoleMask());
        assertEquals(held, decoded.getRoleHolders().get(0).getMask());
        List<ChatAccountRole> roles = decoded.getCatalog();
        assertEquals(3, roles.size());
        ChatRoleCatalog read = ChatRoleCatalog.fromWire(roles);
        assertEquals("Moderator", read.byId("moderator").getDisplayName());
        assertEquals("Moderator", read.byId("moderator").getDisplayName());
        assertEquals("Keeps the peace.", read.byId("moderator").getDisplayDescription());
        assertEquals("emoji:bee", read.byId("moderator").getIcon().toText());
        assertEquals("channel:operator",
                read.byId("operator").getIcon().toText());
        assertEquals("emoji:purple_heart", read.byId("team").getIcon().toText());
        assertEquals(4, read.byId("moderator").bit());
        assertEquals("Staff", read.byId("operator").getDisplayName());
        assertEquals(0x00FF00, read.byId("operator").getColor());
        assertTrue(read.byId("team").isLocked());
        assertEquals("Lost Tales Team", read.byId("team").getName().length() == 0
                ? "Lost Tales Team" : read.byId("team").getName());
        assertEquals(Arrays.asList("team", "operator", "moderator"), ids(roles));
        assertEquals(readable, decoded.getReadableChannels());
        assertEquals(sendable, decoded.getSendableChannels());
        assertFalse(decoded.canModerate());
        assertFalse(decoded.canEditServerConfig());
    }

    @Test
    public void aRoleIsNamedByItsOwnLangLineOrByItsName() {
        LostTalesChatAccessPacket decoded = roundTrip(ChatPacketFixtures.access(0)
                .catalog(ChatRoleFixtures.catalogue().roles()).build());
        assertFalse(decoded.isMalformed());
        ChatAccountRole operator = ChatRoleCatalog.fromWire(decoded.getCatalog())
                .byId(ChatRoleFixtures.OPERATOR_ID);
        assertEquals("chat.losttales.role.operator", operator.getNameKey());
        assertEquals("", operator.getName());
        int bit = Integer.numberOfTrailingZeros(ChatRoleFixtures.OPERATOR.bit());
        for (ChatAccountRole forged : Arrays.asList(
                ChatAccountRole.fromWire("operator", bit, "chat.losttales.role.team",
                        "", "", 0, true, false, 10, null),
                ChatAccountRole.fromWire("operator", bit, "gui.losttales.anything",
                        "", "", 0, true, false, 10, null),
                ChatAccountRole.fromWire("operator", bit, "chat.losttales.role.operator",
                        "Staff", "", 0, true, false, 10, null))) {
            LostTalesChatAccessPacket refused = roundTrip(ChatPacketFixtures.access(0)
                    .catalog(Arrays.asList(ChatAccountRole.TEAM, forged)).build());
            assertTrue(forged.getNameKey() + "/" + forged.getName(),
                    refused.isMalformed());
        }
    }

    @Test
    public void theCapabilityFlagsRoundTrip() {
        LostTalesChatAccessPacket decoded = roundTrip(ChatPacketFixtures.access(0)
                .catalog(ChatRoleCatalog.builtIn().roles()).canModerate().build());
        assertFalse(decoded.isMalformed());
        assertTrue(decoded.canModerate());
        assertFalse(decoded.canEditServerConfig());
    }

    @Test
    public void theChannelIconsRoundTrip() {
        java.util.Map<String, com.ninuna.losttales.chat.ChatChannelIconSpec> icons =
                new java.util.LinkedHashMap<String,
                        com.ninuna.losttales.chat.ChatChannelIconSpec>();
        icons.put(ChatChannel.OPERATOR.getId(),
                com.ninuna.losttales.chat.ChatChannelIconSpec.parse(
                        "item:minecraft:iron_sword"));
        icons.put(ChatChannel.FELLOWSHIP.getId(),
                com.ninuna.losttales.chat.ChatChannelIconSpec.parse("emoji:joy"));
        LostTalesChatAccessPacket packet = new LostTalesChatAccessPacket(0,
                Collections.<LostTalesChatAccessPacket.RoleHolder>emptyList(),
                Collections.<UUID>emptyList(), ChatRoleCatalog.builtIn().roles(),
                LostTalesChatAccessPacket.allChannelIds(),
                LostTalesChatAccessPacket.allChannelIds(), false, false,
                Collections.<String>emptyList(), 0,
                Collections.<UUID, Integer>emptyMap(), 64, icons,
                ChatProfanityWords.NONE);
        LostTalesChatAccessPacket decoded = roundTrip(packet);
        assertFalse(decoded.isMalformed());
        assertEquals(64, decoded.getProximityRadius());
        assertEquals(icons, decoded.getChannelIcons());
        assertEquals(new java.util.ArrayList<String>(icons.keySet()),
                new java.util.ArrayList<String>(decoded.getChannelIcons().keySet()));

        LostTalesChatAccessPacket bare = ChatPacketFixtures.access(0)
                .catalog(ChatRoleCatalog.builtIn().roles()).proximity(64).build();
        ByteBuf broken = Unpooled.buffer();
        bare.toBytes(broken);
        broken.writerIndex(broken.writerIndex() - 3);
        broken.writeByte(1);
        writeString(broken, ChatChannel.OPERATOR.getId());
        writeString(broken, "item:");
        broken.writeShort(0);
        LostTalesChatAccessPacket refused = new LostTalesChatAccessPacket();
        refused.fromBytes(broken);
        assertTrue(refused.isMalformed());
    }

    @Test
    public void theServersProfanityWordsRoundTrip() {
        ChatProfanityWords words = ChatProfanityWords.parse(
                new String[] {"grumbold=grumpy", "fuck=fudge"},
                ChatProfanityWords.MAX_WORDS, null);
        LostTalesChatAccessPacket decoded = roundTrip(new LostTalesChatAccessPacket(0,
                Collections.<LostTalesChatAccessPacket.RoleHolder>emptyList(),
                Collections.<UUID>emptyList(), ChatRoleCatalog.builtIn().roles(),
                LostTalesChatAccessPacket.allChannelIds(),
                LostTalesChatAccessPacket.allChannelIds(), false, false,
                Collections.<String>emptyList(), 0,
                Collections.<UUID, Integer>emptyMap(), 0,
                Collections.<String, com.ninuna.losttales.chat.ChatChannelIconSpec>emptyMap(),
                words));
        assertFalse(decoded.isMalformed());
        assertEquals(words.entries(), decoded.getProfanityWords().entries());

        ByteBuf broken = Unpooled.buffer();
        ChatPacketFixtures.access(0).build().toBytes(broken);
        broken.writerIndex(broken.writerIndex() - 6);
        broken.writeShort(1);
        writeString(broken, "not a word=x");
        broken.writeByte(0);
        broken.writeByte(0);
        broken.writeBoolean(false);
        broken.writeBoolean(false);
        LostTalesChatAccessPacket refused = new LostTalesChatAccessPacket();
        refused.fromBytes(broken);
        assertTrue(refused.isMalformed());
        assertTrue(refused.getProfanityWords().isEmpty());

        ByteBuf tooMany = Unpooled.buffer();
        ChatPacketFixtures.access(0).build().toBytes(tooMany);
        tooMany.writerIndex(tooMany.writerIndex() - 6);
        tooMany.writeShort(ChatProfanityWords.MAX_WORDS + 1);
        LostTalesChatAccessPacket overfull = new LostTalesChatAccessPacket();
        overfull.fromBytes(tooMany);
        assertTrue(overfull.isMalformed());
    }

    @Test
    public void theServersPrivateCommandsRoundTrip() {
        LostTalesChatAccessPacket decoded = roundTrip(ChatPacketFixtures.access(0).build()
                .withPrivateCommands(Arrays.asList("vault", "bank", "vault", "Not One")));
        assertFalse(decoded.isMalformed());
        assertEquals(Arrays.asList("vault", "bank"), decoded.getPrivateCommands());

        ByteBuf badName = Unpooled.buffer();
        ChatPacketFixtures.access(0).build().toBytes(badName);
        badName.writerIndex(badName.writerIndex() - 4);
        badName.writeByte(1);
        writeString(badName, "two words");
        badName.writeByte(0);
        badName.writeBoolean(false);
        badName.writeBoolean(false);
        LostTalesChatAccessPacket refused = new LostTalesChatAccessPacket();
        refused.fromBytes(badName);
        assertTrue(refused.isMalformed());
        assertTrue(refused.getPrivateCommands().isEmpty());

        ByteBuf tooMany = Unpooled.buffer();
        ChatPacketFixtures.access(0).build().toBytes(tooMany);
        tooMany.writerIndex(tooMany.writerIndex() - 4);
        tooMany.writeByte(com.ninuna.losttales.chat.ChatCommandText.MAX_LISTED_NAMES + 1);
        LostTalesChatAccessPacket overfull = new LostTalesChatAccessPacket();
        overfull.fromBytes(tooMany);
        assertTrue(overfull.isMalformed());
    }

    private static void writeString(ByteBuf buffer, String text) {
        byte[] bytes = text.getBytes(java.nio.charset.Charset.forName("UTF-8"));
        cpw.mods.fml.common.network.ByteBufUtils.writeVarInt(buffer, bytes.length, 2);
        buffer.writeBytes(bytes);
    }

    @Test
    public void theChannelAnswerTravelsAsIdsAndNotAsPositions() {
        List<String> readable = Arrays.asList(
                ChatChannel.CONSOLE.getId(), ChatChannel.OOC.getId());
        LostTalesChatAccessPacket packet = ChatPacketFixtures.access(0)
                .catalog(ChatRoleCatalog.builtIn().roles())
                .channels(readable, Collections.<String>emptyList()).build();
        ByteBuf buffer = Unpooled.buffer();
        packet.toBytes(buffer);
        String written = buffer.toString(0, buffer.writerIndex(),
                java.nio.charset.Charset.forName("UTF-8"));
        LostTalesChatAccessPacket decoded = new LostTalesChatAccessPacket();
        decoded.fromBytes(buffer);

        assertFalse(decoded.isMalformed());
        assertEquals(readable, decoded.getReadableChannels());
        assertTrue(decoded.getSendableChannels().isEmpty());
        assertTrue(written.contains(ChatChannel.CONSOLE.getId()));
        assertTrue(written.contains(ChatChannel.OOC.getId()));
    }

    @Test
    public void aRepeatedOrEmptyChannelIdIsRefused() {
        LostTalesChatAccessPacket decoded = new LostTalesChatAccessPacket();
        decoded.fromBytes(channelPayload(
                ChatChannel.GLOBAL.getId(), ChatChannel.GLOBAL.getId()));
        assertTrue(decoded.isMalformed());

        LostTalesChatAccessPacket blank = new LostTalesChatAccessPacket();
        blank.fromBytes(channelPayload(""));
        assertTrue(blank.isMalformed());
    }

    @Test
    public void tooManyChannelIdsAreRefused() {
        ByteBuf buffer = header();
        buffer.writeByte(200);
        LostTalesChatAccessPacket decoded = new LostTalesChatAccessPacket();
        decoded.fromBytes(buffer);
        assertTrue(decoded.isMalformed());
    }

    private static ByteBuf header() {
        ByteBuf buffer = Unpooled.buffer();
        buffer.writeBoolean(true);
        buffer.writeInt(0);
        buffer.writeShort(0);
        buffer.writeShort(0);
        buffer.writeByte(0);
        return buffer;
    }

    private static ByteBuf channelPayload(String... ids) {
        ByteBuf buffer = header();
        buffer.writeByte(ids.length);
        for (String id : ids) {
            byte[] bytes = id.getBytes(java.nio.charset.Charset.forName("UTF-8"));
            cpw.mods.fml.common.network.ByteBufUtils.writeVarInt(
                    buffer, bytes.length, 2);
            buffer.writeBytes(bytes);
        }
        buffer.writeByte(0);
        return buffer;
    }

    // The client can't show a channel it was never told about, and shouldn't have to guess how one
    // routes.
    @Test
    public void aServerDefinedChannelTravelsWhole() {
        com.ninuna.losttales.chat.ChatChannel defined =
                com.ninuna.losttales.chat.ChatChannel.register(
                        new com.ninuna.losttales.chat.ChatChannelDescriptor(
                                "trade", "Trade",
                                com.ninuna.losttales.chat.ChatPresentationMode.OUT_OF_CHARACTER,
                                com.ninuna.losttales.chat.ChatRecipientRule.PROXIMITY,
                                com.ninuna.losttales.chat.ChatChannelAccess.NONE,
                                0xC9A227, true,
                                com.ninuna.losttales.chat.ChatChannelScope.NONE));
        try {
            LostTalesChatAccessPacket decoded = roundTrip(
                    ChatPacketFixtures.access(0).build());
            assertFalse(decoded.isMalformed());
            assertEquals(1, decoded.getDefinedChannels().size());
            com.ninuna.losttales.chat.ChatChannelDescriptor read =
                    decoded.getDefinedChannels().get(0);
            assertEquals("trade", read.getId());
            assertEquals("Trade", read.getDisplayName());
            assertEquals(com.ninuna.losttales.chat.ChatRecipientRule.PROXIMITY,
                    read.getRecipientRule());
            assertEquals(0xC9A227, read.getDisplayColor());
            assertTrue(read.isBridgeable());
        } finally {
            com.ninuna.losttales.chat.ChatChannel.resetToBuiltIn();
        }
        assertEquals("the built-ins are never sent", 0,
                ChatPacketFixtures.access(0).build()
                        .getDefinedChannels().size());
    }

    private static List<String> ids(List<ChatAccountRole> roles) {
        List<String> ids = new java.util.ArrayList<String>();
        for (ChatAccountRole role : roles) {
            ids.add(role.getId());
        }
        return ids;
    }
}
