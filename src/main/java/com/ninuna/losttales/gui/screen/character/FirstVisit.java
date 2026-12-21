package com.ninuna.losttales.gui.screen.character;

import com.ninuna.losttales.character.sync.CharacterRosterSnapshot;
import com.ninuna.losttales.client.character.ClientCharacterNetwork;
import com.ninuna.losttales.client.character.ClientCharacterRosterCache;
import com.ninuna.losttales.client.window.PageCategory;
import com.ninuna.losttales.client.window.View;
import com.ninuna.losttales.client.window.Views;
import com.ninuna.losttales.client.window.WindowScreen;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.util.EnumSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;

@SideOnly(Side.CLIENT)
public final class FirstVisit {
    private static final int UNREADABLE_RETRY_TICKS = 600;
    private static final Set<PageCategory> CLOSED = EnumSet.of(
            PageCategory.MAP, PageCategory.QUEST_JOURNAL,
            PageCategory.FELLOWSHIPS, PageCategory.SKILLS);

    private static int ticksToRetry = UNREADABLE_RETRY_TICKS;
    private static boolean screenWasOpen;

    private FirstVisit() {}

    public static void install() {
        Views.addGate(new Views.Gate() {
            @Override
            public String closedWhy(View view) {
                if (!isWaiting() || !closes(view)) {
                    return "";
                }
                return I18n.format(isJournalHeld()
                        ? "gui.losttales.character.error.switch_journal_held"
                        : "gui.losttales.character.first.view_closed");
            }
        });
        FMLCommonHandler.instance().bus().register(new FirstVisit());
    }

    static boolean closes(View view) {
        return view != null && (view.isCustom()
                || CLOSED.contains(view.category()));
    }

    static boolean isWaiting() {
        CharacterRosterSnapshot roster = ClientCharacterRosterCache.getSnapshot();
        return roster != null && (roster.isWaitingForFirstCharacter()
                || roster.isJournalHeld());
    }

    static boolean isJournalHeld() {
        CharacterRosterSnapshot roster = ClientCharacterRosterCache.getSnapshot();
        return roster != null && roster.isJournalHeld();
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null || minecraft.theWorld == null
                || minecraft.thePlayer == null) {
            return;
        }
        CharacterRosterSnapshot roster = ClientCharacterRosterCache.getSnapshot();
        if (roster == null || !roster.isWaitingForFirstCharacter()
                && !roster.isJournalHeld()) {
            screenWasOpen = false;
            return;
        }
        if (!roster.isStoreUnreadable()) {
            ticksToRetry = UNREADABLE_RETRY_TICKS;
        } else if (--ticksToRetry <= 0) {
            ticksToRetry = UNREADABLE_RETRY_TICKS;
            ClientCharacterNetwork.requestRoster();
        }
        GuiScreen current = minecraft.currentScreen;
        if (current == null) {
            if (screenWasOpen) {
                screenWasOpen = false;
                minecraft.displayGuiScreen(new GuiIngameMenu());
            } else if (roster.isWaitingForFirstCharacter()) {
                CharacterEditorPage.openFirst();
            } else {
                WindowScreen.openPage(CharactersPage.PAGE_ID);
            }
            return;
        }
        screenWasOpen = current instanceof WindowScreen;
    }

    public static void clear() {
        ticksToRetry = UNREADABLE_RETRY_TICKS;
        screenWasOpen = false;
    }
}
