package com.ninuna.losttales.compat.discord;

import com.ninuna.losttales.util.EnglishWords;
import net.minecraft.event.ClickEvent;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public final class DiscordGameEventRelayTest {

    private static IChatComponent announcedName(String shown,
                                                String account) {
        ChatComponentText name = new ChatComponentText(shown);
        name.getChatStyle().setChatClickEvent(new ClickEvent(
                ClickEvent.Action.SUGGEST_COMMAND, "/msg " + account + " "));
        return name;
    }

    @Test
    public void deathsBecomeDeathNoticesWithTheGamesOwnWords() {
        DiscordNotice notice = DiscordGameEventRelay.noticeFor(
                new ChatComponentTranslation("death.attack.mob",
                        announcedName("Aragorn", "Steve"),
                        new ChatComponentText("Mordor Orc")));
        assertEquals(DiscordNotice.Kind.PLAYER_DIED, notice.getKind());
        assertEquals("💀 Aragorn was slain by Mordor Orc", notice.getText(EnglishWords.INSTANCE));
        assertEquals("", notice.getIconUrl());
    }

    @Test
    public void achievementsBecomeAchievementNotices() {
        DiscordNotice vanilla = DiscordGameEventRelay.noticeFor(
                new ChatComponentTranslation("chat.type.achievement",
                        announcedName("Steve", "Steve"),
                        new ChatComponentText("[Taking Inventory]")));
        assertEquals(DiscordNotice.Kind.ACHIEVEMENT, vanilla.getKind());
        assertEquals("🏆 Steve has just earned the achievement "
                + "[Taking Inventory]", vanilla.getText(EnglishWords.INSTANCE));

        DiscordNotice lotr = DiscordGameEventRelay.noticeFor(
                new ChatComponentTranslation("chat.lotr.achievement",
                        announcedName("Aragorn", "Steve"),
                        new ChatComponentText("Middle-earth"),
                        new ChatComponentText("[Orc Slayer]")));
        assertEquals(DiscordNotice.Kind.ACHIEVEMENT, lotr.getKind());
        assertTrue(lotr.getText(EnglishWords.INSTANCE).startsWith("🏆 "));
    }

    @Test
    public void everythingElseIsNoNotice() {
        assertNull(DiscordGameEventRelay.noticeFor(
                new ChatComponentTranslation("multiplayer.player.joined",
                        announcedName("Steve", "Steve"))));
        assertNull(DiscordGameEventRelay.noticeFor(
                new ChatComponentTranslation("chat.type.announcement",
                        "Server", "hello")));
        assertNull(DiscordGameEventRelay.noticeFor(
                new ChatComponentTranslation("commands.gamemode.success.self",
                        "Creative")));
        assertNull(DiscordGameEventRelay.noticeFor(
                new ChatComponentText("Steve fell from a high place")));
        assertNull(DiscordGameEventRelay.noticeFor(null));
    }

    @Test
    public void theSubjectIsTheAccountBehindTheShownName() {
        assertEquals("Steve", DiscordGameEventRelay.subjectAccountName(
                new ChatComponentTranslation("death.fell.accident.generic",
                        announcedName("Aragorn", "Steve"))));
        assertEquals("", DiscordGameEventRelay.subjectAccountName(
                new ChatComponentTranslation("death.attack.mob",
                        new ChatComponentText("Aragorn"),
                        new ChatComponentText("Orc"))));
        assertEquals("", DiscordGameEventRelay.subjectAccountName(
                new ChatComponentTranslation("death.attack.mob", "Aragorn",
                        "Orc")));
        assertEquals("", DiscordGameEventRelay.subjectAccountName(
                new ChatComponentTranslation("death.attack.generic")));
        assertEquals("", DiscordGameEventRelay.subjectAccountName(
                new ChatComponentText("plain")));
        assertEquals("", DiscordGameEventRelay.subjectAccountName(null));
        ChatComponentText linked = new ChatComponentText("Aragorn");
        linked.getChatStyle().setChatClickEvent(new ClickEvent(
                ClickEvent.Action.OPEN_URL, "https://example.invalid"));
        assertEquals("", DiscordGameEventRelay.subjectAccountName(
                new ChatComponentTranslation("death.attack.mob", linked,
                        "Orc")));
    }

    @Test
    public void aJoinLineWaitsForItsLogin() {
        DiscordGameEventRelay.clear();
        try {
            DiscordGameEventRelay.noteLine(
                    com.ninuna.losttales.chat.ChatSystemLineClassifier.Kind.JOIN,
                    "Steve", 42L);
            assertEquals(com.ninuna.losttales.chat.ChatMessageIds.NONE,
                    DiscordGameEventRelay.takeLine(
                            com.ninuna.losttales.chat.ChatSystemLineClassifier.Kind.LEAVE,
                            "Steve"));
            assertEquals(42L, DiscordGameEventRelay.takeLine(
                    com.ninuna.losttales.chat.ChatSystemLineClassifier.Kind.JOIN,
                    "steve"));
            assertEquals("taken once", com.ninuna.losttales.chat.ChatMessageIds.NONE,
                    DiscordGameEventRelay.takeLine(
                            com.ninuna.losttales.chat.ChatSystemLineClassifier.Kind.JOIN,
                            "Steve"));
        } finally {
            DiscordGameEventRelay.clear();
        }
    }
}
