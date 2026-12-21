package com.ninuna.losttales.chat;

import com.ninuna.losttales.permission.LostTalesCapability;
import com.ninuna.losttales.util.EnglishWords;
import org.junit.After;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public final class ChatRoleConfigTest {

    private static final UUID STEVE = UUID.fromString("c6000000-0000-0000-0000-00000000006c");
    private static final UUID ALEX = UUID.fromString("d6000000-0000-0000-0000-00000000006d");
    private static final UUID ALDRIC = UUID.fromString("e6000000-0000-0000-0000-00000000006e");

    private final List<String> warnings = new ArrayList<String>();
    private final ChatRoleConfig.Warnings collect = new ChatRoleConfig.Warnings() {
        @Override
        public void warn(String message) {
            warnings.add(message);
        }
    };

    @After
    public void tearDown() {
        ChatRoleCatalog.resetToBuiltIn();
        ChatRoleCatalog.installServer(null);
    }

    @Test
    public void anOptionNoEntryReadsIsReported() {
        ChatRoleCatalog catalog = ChatRoleConfig.parse(new String[] {
                "operator=name:Operator;tag:[Operator];color:A94B54;rank:10",
                "herald=name:Herald;colour:A94B54",
        }, null, collect);
        assertEquals(2, warnings.size());
        assertTrue(warnings.get(0), warnings.get(0).contains("'tag'"));
        assertTrue(warnings.get(1), warnings.get(1).contains("'color'"));
        assertEquals(0xA94B54, catalog.byId("herald").getColor());
        assertFalse("the misspelt colour is not read",
                catalog.byId("operator").getColor() == 0xA94B54);
        warnings.clear();
        ChatRoleConfig.parseGates(new String[] {
                "operator=read:herald;write:herald"}, catalog, collect);
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0), warnings.get(0).contains("'write'"));
        warnings.clear();
        ChatRoleConfig.parsePermissions(new String[] {
                "keeper=capability:chat.moderate;grants:chat.narrate"}, collect);
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0), warnings.get(0).contains("'grants'"));
        warnings.clear();
        ChatRoleConfig.parseChannelDefinitions(new String[] {
                "trade=name:Trade;rule:everyone;color:C9A227"}, collect);
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0), warnings.get(0).contains("'color'"));
    }

    @Test
    public void aRoleWearsTheIconItsEntryNames() {
        ChatRoleCatalog catalog = ChatRoleConfig.parse(new String[] {
                "herald=name:Herald;icon:emoji:bee",
                "smith=name:Smith;icon:item:minecraft:iron_sword@3",
                "scribe=name:Scribe;icon:not an icon",
                "reeve=name:Reeve",
        }, null, collect);
        ChatAccountRole herald = catalog.byId("herald");
        assertEquals(ChatChannelIconSpec.Kind.EMOJI, herald.getIcon().getKind());
        assertEquals("bee", herald.getIcon().getName());
        ChatAccountRole smith = catalog.byId("smith");
        assertEquals(ChatChannelIconSpec.Kind.ITEM, smith.getIcon().getKind());
        assertEquals(3, smith.getIcon().getMeta());
        assertNull(catalog.byId("scribe").getIcon());
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("scribe"));
        assertNull(catalog.byId("reeve").getIcon());
        assertTrue(ChatRoleConfig.formatRole(herald).contains(";icon:emoji:bee"));
        assertTrue(ChatRoleConfig.formatRole(smith)
                .contains(";icon:item:minecraft:iron_sword@3"));
        assertFalse(ChatRoleConfig.formatRole(catalog.byId("reeve"))
                .contains("icon:"));
        ChatRoleCatalog seeded = ChatRoleConfig.parse(new String[] {
                ChatRoleConfig.DEFAULT_OPERATOR_ENTRY}, null, collect);
        assertEquals(ChatChannelIconSpec.Kind.CHANNEL,
                seeded.byId("operator").getIcon().getKind());
        assertEquals(ChatChannel.OPERATOR.getId(),
                seeded.byId("operator").getIcon().getName());
        assertEquals("purple_heart", ChatAccountRole.TEAM.getIcon().getName());
    }

    @Test
    public void rolesMembersAndSourcesAreRead() {
        ChatRoleCatalog catalog = ChatRoleConfig.parse(new String[] {
                "# comment",
                "moderator=name:Moderator;colour:#A94B54;mention:true;rank:15;op:1;"
                        + "faction:GONDOR@gondor.knight;desc:Keeps the peace.",
                "builder=colour:112233;mention:false",
        }, new String[] {
                "moderator=" + STEVE + "," + ALEX,
                "builder=" + STEVE + ", not-a-uuid",
        }, collect);
        ChatAccountRole moderator = catalog.byId("moderator");
        assertNotNull(moderator);
        assertEquals("Moderator", moderator.getName());
        assertEquals(0xA94B54, moderator.getColor());
        assertTrue(moderator.isMentionable());
        assertEquals(15, moderator.getRank());
        assertEquals("Keeps the peace.", moderator.getDescription());
        assertEquals(2, moderator.getSources().size());
        assertEquals(ChatRoleSource.Kind.OP_LEVEL, moderator.getSources().get(0).getKind());
        assertEquals(1, moderator.getSources().get(0).getLevel());
        assertEquals("GONDOR", moderator.getSources().get(1).getFaction());
        assertEquals("gondor.knight", moderator.getSources().get(1).getRank());
        ChatAccountRole builder = catalog.byId("builder");
        assertEquals("builder", builder.getDisplayName());
        assertFalse(builder.isMentionable());
        assertEquals(0x112233, builder.getColor());
        assertEquals(new HashSet<UUID>(Arrays.asList(STEVE, ALEX)),
                catalog.membersOf("moderator"));
        assertEquals(Collections.singleton(STEVE), catalog.membersOf("builder"));
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("not-a-uuid"));
        assertEquals(2, moderator.bit());
        assertEquals(4, builder.bit());
        assertNull(catalog.byId(ChatRoleFixtures.OPERATOR_ID));
        assertEquals(Arrays.asList(ChatAccountRole.TEAM, moderator, builder), catalog.roles());
    }

    @Test
    public void theSeededOperatorIsARoleLikeAnyOther() {
        ChatRoleCatalog catalog = ChatRoleConfig.parse(
                new String[] {ChatRoleConfig.DEFAULT_OPERATOR_ENTRY}, null, collect);
        ChatAccountRole operator = catalog.byId(ChatRoleFixtures.OPERATOR_ID);
        assertNotNull(operator);
        assertEquals("", operator.getName());
        assertEquals("chat.losttales.role.operator", operator.getNameKey());
        assertEquals("Operator", operator.displayName(EnglishWords.INSTANCE));
        assertEquals("Runs the server day to day.",
                operator.displayDescription(EnglishWords.INSTANCE));
        assertEquals(0xA94B54, operator.getColor());
        assertEquals(10, operator.getRank());
        assertEquals(2, operator.bit());
        assertTrue(operator.isMentionable());
        assertFalse(operator.isLocked());
        assertEquals(1, operator.getSources().size());
        assertEquals(2, operator.getSources().get(0).getLevel());
        assertTrue(operator.getGrants().isEmpty());
        assertTrue(warnings.isEmpty());
        ChatRoleCatalog restyled = ChatRoleConfig.parse(new String[] {
                "operator=name:Staff;colour:00FF00;op:4;grant:chat.moderate",
        }, null, collect);
        ChatAccountRole staff = restyled.byId(ChatRoleFixtures.OPERATOR_ID);
        assertEquals("Staff", staff.getDisplayName());
        assertEquals("", staff.getNameKey());
        assertEquals(0x00FF00, staff.getColor());
        assertEquals(4, staff.getSources().get(0).getLevel());
        assertEquals(java.util.Collections.singleton(
                LostTalesCapability.CHAT_MODERATE.getId()), staff.getGrants());
        assertTrue(warnings.isEmpty());
    }

    @Test
    public void theTeamMarkAndTheMalformedAreRefusedWithAWarning() {
        ChatRoleCatalog catalog = ChatRoleConfig.parse(new String[] {
                "team=name:Owner",
                "Bad Id=name:x",
                "dup=name:One",
                "dup=name:Two",
        }, new String[] {
                "team=" + STEVE,
                "ghost=" + STEVE,
        }, collect);
        assertNull(catalog.byId("bad id"));
        assertNull(catalog.byId("team=name:Owner"));
        assertEquals("One", catalog.byId("dup").getName());
        assertTrue(catalog.membersOf("team").isEmpty());
        assertTrue(catalog.membersOf("ghost").isEmpty());
        assertEquals(5, warnings.size());
    }

    @Test
    public void grantsAreReadAndWarned() {
        ChatRoleCatalog catalog = ChatRoleConfig.parse(new String[] {
                "moderator=name:Moderator;grant:chat.moderate;grant:Server.Config",
                "builder=grant:build.everything",
        }, null, collect);
        assertEquals(new java.util.LinkedHashSet<String>(java.util.Arrays.asList(
                        LostTalesCapability.CHAT_MODERATE.getId(),
                        LostTalesCapability.SERVER_CONFIG.getId())),
                catalog.byId("moderator").getGrants());
        assertEquals(java.util.Collections.singleton("build.everything"),
                catalog.byId("builder").getGrants());
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("build.everything"));
        assertTrue(ChatRoleConfig.formatRole(catalog.byId("moderator"))
                .endsWith(";grant:chat.moderate;grant:server.config"));
        assertTrue(ChatRoleConfig.formatRole(catalog.byId("builder"))
                .endsWith(";grant:build.everything"));
    }

    @Test
    public void characterMembersAreKeptApartFromAccounts() {
        ChatRoleCatalog catalog = ChatRoleConfig.parse(new String[] {"knight=name:Knight"},
                new String[] {
                        "knight=" + STEVE + ",character:" + ALDRIC + ",Character:not-a-uuid",
                }, collect);
        assertEquals(Collections.singleton(STEVE), catalog.membersOf("knight"));
        assertEquals(Collections.singleton(ALDRIC), catalog.characterMembersOf("knight"));
        assertTrue(catalog.characterMembersOf("nobody").isEmpty());
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("character UUID"));
        List<String> written = ChatRoleConfig.withMembers(new String[] {"builder=" + STEVE},
                "knight", Collections.singleton(STEVE), Collections.singleton(ALDRIC));
        assertEquals(Arrays.asList("builder=" + STEVE,
                "knight=" + STEVE + ",character:" + ALDRIC), written);
        assertEquals(Collections.singletonList("knight=character:" + ALDRIC),
                ChatRoleConfig.withMembers(new String[0], "knight",
                        Collections.<UUID>emptySet(), Collections.singleton(ALDRIC)));
        assertTrue(ChatRoleConfig.withMembers(new String[] {"knight=" + STEVE}, "knight",
                Collections.<UUID>emptySet(), Collections.<UUID>emptySet()).isEmpty());
    }

    @Test
    public void manyMembersAreWrittenOverSeveralLinesAndReadBackWhole() {
        Set<UUID> accounts = new HashSet<UUID>();
        Set<UUID> characters = new HashSet<UUID>();
        for (int index = 0; index < 150; index++) {
            accounts.add(new UUID(0x1000L, index));
            characters.add(new UUID(0x2000L, index));
        }
        String longestId = "a2345678901234567890123456789012";
        List<String> written = ChatRoleConfig.withMembers(new String[] {"builder=" + STEVE},
                longestId, accounts, characters);
        int perLine = ChatRoleConfig.MEMBERS_PER_LINE;
        assertEquals(1 + (300 + perLine - 1) / perLine, written.size());
        assertEquals("builder=" + STEVE, written.get(0));
        for (String entry : written) {
            assertTrue(entry.length() + " letters",
                    entry.length() <= com.ninuna.losttales.config.server
                            .ServerConfigChangeValidator.MAX_VALUE_LENGTH);
        }
        ChatRoleCatalog catalog = ChatRoleConfig.parse(new String[] {
                longestId + "=name:Long", "builder=name:Builder"},
                written.toArray(new String[written.size()]), collect);
        assertTrue(warnings.toString(), warnings.isEmpty());
        assertEquals(accounts, catalog.membersOf(longestId));
        assertEquals(characters, catalog.characterMembersOf(longestId));
        assertEquals(Collections.singleton(STEVE), catalog.membersOf("builder"));

        List<String> fewer = ChatRoleConfig.withMembers(
                written.toArray(new String[written.size()]), longestId,
                Collections.singleton(ALEX), Collections.<UUID>emptySet());
        assertEquals(Arrays.asList("builder=" + STEVE, longestId + "=" + ALEX), fewer);
    }

    @Test
    public void gatesNameTheRolesAChannelAsksFor() {
        ChatRoleCatalog catalog = ChatRoleConfig.parse(new String[] {
                ChatRoleConfig.DEFAULT_OPERATOR_ENTRY, "moderator=name:Mod"}, null, collect);
        ChatRoleCatalog.installServer(catalog);
        ChatChannelGates gates = ChatRoleConfig.parseGates(new String[] {
                "global=send:moderator,operator",
                "operator=read:moderator,operator;send:operator",
                "nowhere=read:operator",
                "ooc=read:ghost",
                "fellowship=send:none",
        }, catalog, collect);
        int moderator = catalog.byId("moderator").bit();
        int operator = catalog.byId("operator").bit();
        assertTrue(gates.canRead(0, ChatChannel.GLOBAL));
        assertFalse(gates.canSend(0, ChatChannel.GLOBAL));
        assertTrue(gates.canSend(moderator, ChatChannel.GLOBAL));
        assertTrue(gates.canRead(moderator, ChatChannel.OPERATOR));
        assertFalse(gates.canSend(moderator, ChatChannel.OPERATOR));
        assertTrue(gates.canSend(operator, ChatChannel.OPERATOR));
        assertTrue(gates.isGated(ChatChannel.GLOBAL));
        assertFalse(gates.isGated(ChatChannel.PROXIMITY));
        assertFalse(gates.canRead(moderator | operator, ChatChannel.OOC));
        assertTrue(gates.canSend(0, ChatChannel.OOC));
        assertTrue(gates.isGated(ChatChannel.OOC));
        assertFalse(gates.canSend(operator, ChatChannel.FELLOWSHIP));
        assertTrue(gates.canRead(0, ChatChannel.FELLOWSHIP));
        assertEquals(2, warnings.size());
        assertTrue(warnings.get(1).contains("closed"));
        ChatChannelGates defaults = ChatChannelGates.defaults();
        assertTrue(defaults.canRead(moderator, ChatChannel.OPERATOR));
        ChatChannelGates seeded = ChatRoleConfig.parseGates(
                new String[] {ChatRoleConfig.DEFAULT_OPERATOR_GATE}, catalog, collect);
        assertFalse(seeded.canRead(moderator, ChatChannel.OPERATOR));
        assertTrue(seeded.canRead(operator, ChatChannel.OPERATOR));
        assertFalse(seeded.canSend(0, ChatChannel.OPERATOR));
    }

    @Test
    public void theOperatorGateIsPutBackWhenItsLineIsMissing() {
        String[] reseeded = ChatRoleConfig.withRequiredGates(new String[] {
                "# gates", "global=send:moderator"}, collect);
        assertEquals(3, reseeded.length);
        assertEquals(ChatRoleConfig.DEFAULT_OPERATOR_GATE, reseeded[2]);
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("Operator channel"));
        assertEquals(1, ChatRoleConfig.withRequiredGates(null, collect).length);
        assertEquals(1, ChatRoleConfig.withRequiredGates(new String[0], collect).length);
        warnings.clear();
        String[] opened = new String[] {"operator=read:any;send:any"};
        assertSame(opened, ChatRoleConfig.withRequiredGates(opened, collect));
        String[] spaced = new String[] {" Operator = read:operator;send:none "};
        assertSame(spaced, ChatRoleConfig.withRequiredGates(spaced, collect));
        assertTrue(warnings.isEmpty());
        ChatRoleCatalog catalog = ChatRoleConfig.parse(new String[] {
                ChatRoleConfig.DEFAULT_OPERATOR_ENTRY, "moderator=name:Mod"}, null, collect);
        ChatRoleCatalog.installServer(catalog);
        ChatChannelGates gates = ChatRoleConfig.parseGates(
                ChatRoleConfig.withRequiredGates(new String[0], collect), catalog, collect);
        assertTrue(gates.hasEntry(ChatChannel.OPERATOR));
        assertFalse(gates.canRead(catalog.byId("moderator").bit(), ChatChannel.OPERATOR));
        assertTrue(gates.canSend(catalog.byId("operator").bit(), ChatChannel.OPERATOR));
    }

    @Test
    public void onlyAShippedRoleNamedNothingIsNamedByTheLangFile() {
        ChatRoleCatalog catalog = ChatRoleConfig.parse(new String[] {
                ChatRoleConfig.DEFAULT_OPERATOR_ENTRY,
                "moderator=colour:A94B54",
                "herald=name:Heralds;desc:Cries the news.",
        }, null, collect);
        ChatAccountRole operator = catalog.byId("operator");
        String written = ChatRoleConfig.formatRole(operator);
        assertFalse(written, written.contains("name:"));
        assertFalse(written, written.contains("desc:"));
        assertEquals(operator.getNameKey(), ChatRoleConfig.parse(
                new String[] {written}, null, collect).byId("operator").getNameKey());
        ChatAccountRole moderator = catalog.byId("moderator");
        assertEquals("", moderator.getNameKey());
        assertEquals("moderator", moderator.getDisplayName());
        assertEquals("Heralds", catalog.byId("herald").getDisplayName());
        assertEquals("Cries the news.", catalog.byId("herald").getDisplayDescription());
        ChatAccountRole unnamed = ChatRoleConfig.parse(new String[] {
                "operator=name:;desc:Keeps the lights on."}, null, collect)
                .byId("operator");
        assertEquals("chat.losttales.role.operator", unnamed.getNameKey());
        assertEquals("Keeps the lights on.",
                unnamed.displayDescription(EnglishWords.INSTANCE));
        assertTrue(warnings.isEmpty());
    }

    @Test
    public void rolesAndMembersWriteThemselvesBackAndRoundTrip() {
        ChatAccountRole moderator = ChatAccountRole.custom("moderator", "Moderator",
                "Keeps the peace.", 0xA94B54, true, 15,
                Arrays.asList(ChatRoleSource.opLevel(1),
                        ChatRoleSource.factionRank("gondor", "Gondor.Knight")), null, null);
        String entry = ChatRoleConfig.formatRole(moderator);
        assertEquals("moderator=name:Moderator;colour:A94B54;mention:true;rank:15;"
                + "op:1;faction:GONDOR@gondor.knight;desc:Keeps the peace.", entry);
        ChatAccountRole again = ChatRoleConfig.parse(new String[] {entry}, null, collect)
                .byId("moderator");
        assertEquals(entry, ChatRoleConfig.formatRole(again));

        List<String> upserted = ChatRoleConfig.upsertRole(
                new String[] {"# keep", "moderator=name:Old", "builder=name:B"}, moderator);
        assertEquals(Arrays.asList("# keep", entry, "builder=name:B"), upserted);
        assertEquals(Arrays.asList("# keep", "builder=name:B"),
                ChatRoleConfig.removeKey(new String[] {"# keep", "moderator=x", "builder=name:B"},
                        "MODERATOR"));
        Set<UUID> members = new HashSet<UUID>(Arrays.asList(ALEX, STEVE));
        List<String> written = ChatRoleConfig.withMembers(
                new String[] {"builder=" + STEVE, "moderator=old"}, "moderator", members,
                Collections.<UUID>emptySet());
        assertEquals(Arrays.asList("builder=" + STEVE, "moderator=" + STEVE + "," + ALEX),
                written);
        assertEquals(Collections.singletonList("builder=" + STEVE),
                ChatRoleConfig.withMembers(new String[] {"builder=" + STEVE, "moderator=old"},
                        "moderator", Collections.<UUID>emptySet(),
                        Collections.<UUID>emptySet()));
    }

    @Test
    public void grantsARankOrACharacterWouldHoldAreWarnedAboutOnce() {
        ChatRoleCatalog catalog = ChatRoleConfig.parse(new String[] {
                "knight=name:Knight;faction:GONDOR@gondor.knight;faction:ROHAN@rohan.marshal"
                        + ";grant:chat.moderate",
                "herald=name:Herald;grant:chat.moderate",
                "squire=name:Squire;faction:GONDOR@gondor.soldier",
        }, new String[] {
                "herald=" + STEVE + ",character:" + ALDRIC + ",character:" + UUID.randomUUID(),
                "squire=character:" + ALDRIC,
        }, collect);
        assertEquals(warnings.toString(), 2, warnings.size());
        assertTrue(warnings.get(0), warnings.get(0).contains("'knight'"));
        assertTrue(warnings.get(0), warnings.get(0).contains("grants only apply"));
        assertTrue(warnings.get(1), warnings.get(1).contains("'herald'"));
        assertTrue(warnings.get(1), warnings.get(1).contains("grants only apply"));
        assertEquals(Collections.singleton(LostTalesCapability.CHAT_MODERATE.getId()),
                catalog.byId("knight").getGrants());
        assertEquals(Collections.singleton(STEVE), catalog.membersOf("herald"));
        assertEquals(2, catalog.characterMembersOf("herald").size());

        warnings.clear();
        ChatRoleConfig.parse(new String[] {"herald=name:Herald;grant:chat.moderate"},
                new String[] {"herald=" + STEVE}, collect);
        assertTrue(warnings.toString(), warnings.isEmpty());
    }
}
