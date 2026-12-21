package com.ninuna.losttales.chat.server;

import com.ninuna.losttales.chat.ChatMessageIds;
import net.minecraft.event.ClickEvent;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

public final class LostTalesServerBroadcastHookJoinLineTest {

    @After
    public void clear() {
        LostTalesServerBroadcastHook.clear();
    }

    @Test
    public void aJoinLineNamesTheAccountItsNameSuggestsWhispering() {
        ChatComponentText name = new ChatComponentText("[Gondor] Elf");
        name.getChatStyle().setChatClickEvent(new ClickEvent(
                ClickEvent.Action.SUGGEST_COMMAND, "/msg Elf "));
        assertEquals("Elf", LostTalesServerBroadcastHook.announcedAccount(
                new ChatComponentTranslation("multiplayer.player.joined", name)));
        assertEquals("Plain", LostTalesServerBroadcastHook.announcedAccount(
                new ChatComponentTranslation("multiplayer.player.joined",
                        new ChatComponentText(" Plain "))));
        assertEquals("Renamed", LostTalesServerBroadcastHook.announcedAccount(
                new ChatComponentTranslation(
                        "multiplayer.player.joined.renamed", "Renamed", "Old")));
        assertNull(LostTalesServerBroadcastHook.announcedAccount(
                new ChatComponentText("Elf joined the game")));
        assertNull(LostTalesServerBroadcastHook.announcedAccount(
                new ChatComponentTranslation("multiplayer.player.joined")));
    }

    @Test
    public void aLoginReplayTakesItsOwnJoinLineOnce() {
        LostTalesServerBroadcastHook.noteJoinLine("Elf", 42L);
        LostTalesServerBroadcastHook.noteJoinLine("Dwarf", 43L);
        assertEquals(42L, LostTalesServerBroadcastHook.takeJoinLine("elf"));
        assertEquals(ChatMessageIds.NONE,
                LostTalesServerBroadcastHook.takeJoinLine("Elf"));
        assertEquals(ChatMessageIds.NONE,
                LostTalesServerBroadcastHook.takeJoinLine("Hobbit"));
        assertEquals(ChatMessageIds.NONE,
                LostTalesServerBroadcastHook.takeJoinLine(null));
        LostTalesServerBroadcastHook.noteJoinLine("Dwarf", 44L);
        assertEquals(44L, LostTalesServerBroadcastHook.takeJoinLine("Dwarf"));
    }

    @Test
    public void aJoinOrALeaveGoesOutNamingTheAccount() {
        ChatComponentTranslation joined = new ChatComponentTranslation(
                "multiplayer.player.joined", characterName("Aragorn", "Steve"));
        joined.getChatStyle().setColor(EnumChatFormatting.YELLOW);
        IChatComponent out = LostTalesServerBroadcastHook.namingTheAccount(joined);
        assertEquals("multiplayer.player.joined",
                ((ChatComponentTranslation)out).getKey());
        IChatComponent name = (IChatComponent)
                ((ChatComponentTranslation)out).getFormatArgs()[0];
        assertEquals("Steve", name.getUnformattedText());
        assertEquals("/msg Steve ",
                name.getChatStyle().getChatClickEvent().getValue());
        assertEquals(EnumChatFormatting.YELLOW, out.getChatStyle().getColor());
        assertEquals(EnumChatFormatting.YELLOW, name.getChatStyle().getColor());

        IChatComponent left = LostTalesServerBroadcastHook.namingTheAccount(
                new ChatComponentTranslation("multiplayer.player.left",
                        characterName("Aragorn", "Steve")));
        assertEquals("Steve", ((IChatComponent)((ChatComponentTranslation)left)
                .getFormatArgs()[0]).getUnformattedText());

        IChatComponent renamed = LostTalesServerBroadcastHook.namingTheAccount(
                new ChatComponentTranslation("multiplayer.player.joined.renamed",
                        characterName("Aragorn", "Steve"), "Stephen"));
        assertEquals("Stephen", ((ChatComponentTranslation)renamed).getFormatArgs()[1]);
    }

    @Test
    public void otherLinesGoOutAsTheyCame() {
        ChatComponentTranslation death = new ChatComponentTranslation(
                "death.attack.mob", characterName("Aragorn", "Steve"), "Zombie");
        assertSame(death, LostTalesServerBroadcastHook.namingTheAccount(death));
        ChatComponentTranslation clickless = new ChatComponentTranslation(
                "multiplayer.player.joined", new ChatComponentText("Aragorn"));
        assertSame(clickless, LostTalesServerBroadcastHook.namingTheAccount(clickless));
        ChatComponentText plain = new ChatComponentText("Steve joined the game");
        assertSame(plain, LostTalesServerBroadcastHook.namingTheAccount(plain));
    }

    @Test
    public void everyPlayerALineNamesIsFound() {
        ChatComponentText achievement = new ChatComponentText("First Steps");
        ChatComponentTranslation line = new ChatComponentTranslation(
                "chat.lotr.achievement", characterName("Steve", "Steve"),
                achievement);
        assertEquals(java.util.Collections.singletonList("Steve"),
                LostTalesServerBroadcastHook.namedAccounts(line));
        assertEquals(java.util.Collections.<String>emptyList(),
                LostTalesServerBroadcastHook.namedAccounts(
                        new ChatComponentText("Nobody")));
    }

    private static ChatComponentText characterName(String character, String account) {
        ChatComponentText name = new ChatComponentText(character);
        name.getChatStyle().setChatClickEvent(new ClickEvent(
                ClickEvent.Action.SUGGEST_COMMAND, "/msg " + account + " "));
        return name;
    }
}
