package com.ninuna.losttales.gui.screen.missive;

import com.ninuna.losttales.client.window.PageKeys;
import com.ninuna.losttales.client.quest.LostTalesClientQuestProgressStore;
import com.ninuna.losttales.client.window.BarItem;
import com.ninuna.losttales.client.window.PageContent;
import com.ninuna.losttales.client.window.OtherPage;
import com.ninuna.losttales.client.window.WindowBar;
import com.ninuna.losttales.client.window.WindowLayout;
import com.ninuna.losttales.client.window.WindowPages;
import com.ninuna.losttales.client.window.WindowScreen;
import com.ninuna.losttales.client.window.WorldPageWatch;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.LostTalesMissiveAcceptPacket;
import com.ninuna.losttales.quest.missive.LostTalesMissiveData;
import com.ninuna.losttales.quest.missive.MissiveWords;
import com.ninuna.losttales.quest.missive.LostTalesMissiveNbt;
import com.ninuna.losttales.quest.missive.MissiveAcceptance;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import org.lwjgl.input.Keyboard;

// Closes itself once the slot no longer holds the letter, checked every tick. The server reads the
// slot again before starting the quest.
public final class MissiveLetterPage extends PageContent
        implements WorldPageWatch.Watched {
    public static final String PAGE_ID = "missive_letter";

    public static final ItemStack ICON = new ItemStack(Items.paper);

    private static final String ACCEPT = "accept";
    private static final int ACCEPT_KEY = Keyboard.KEY_A;
    private static final int MARGIN = 8;
    private static final int MAX_WIDTH = 300;
    private static final int ANSWER_TICKS = 100;

    private final Minecraft mc = Minecraft.getMinecraft();
    private final MissiveLetterView view = new MissiveLetterView();
    private int slot = -1;
    private String questId = "";
    private LostTalesMissiveData missive;
    private boolean accepted;
    private int waitedTicks;
    private LostTalesUiHitBox lastBox;
    private ItemStack lookedAt;
    private String lookedAtId;

    static MissiveLetterPage current() {
        WindowPages.Page page = WindowPages.byId(PAGE_ID);
        PageContent content = page == null ? null : page.content();
        return content instanceof MissiveLetterPage
                ? (MissiveLetterPage)content : null;
    }

    public static void open(int slot) {
        MissiveLetterPage page = current();
        if (page != null && page.show(slot)) {
            WindowScreen.openPage(PAGE_ID);
        }
    }

    private static String questIdOf(ItemStack stack) {
        if (!MissiveAcceptance.isLetter(stack)) {
            return null;
        }
        LostTalesMissiveData read = LostTalesMissiveNbt.readFromItemStack(stack);
        return read == null ? "" : read.getQuestId();
    }

    private ItemStack stackIn(int inventorySlot) {
        EntityPlayer player = this.mc.thePlayer;
        return player == null || inventorySlot < 0
                || inventorySlot >= player.inventory.getSizeInventory() ? null
                : player.inventory.getStackInSlot(inventorySlot);
    }

    private boolean show(int inventorySlot) {
        ItemStack stack = stackIn(inventorySlot);
        String read = questIdOf(stack);
        if (read == null) {
            return false;
        }
        OtherPage tab = WindowPages.tab(PAGE_ID);
        boolean same = tab != null && WindowLayout.isOpen(tab)
                && inventorySlot == this.slot && read.equals(this.questId);
        this.slot = inventorySlot;
        this.questId = read;
        this.missive = LostTalesMissiveNbt.readFromItemStack(stack);
        if (!same) {
            this.accepted = false;
            this.view.toTop();
            clearAnswer();
        }
        return true;
    }

    private void forget() {
        this.slot = -1;
        this.questId = "";
        this.missive = null;
        this.accepted = false;
        this.lookedAt = null;
        this.lookedAtId = null;
        this.view.toTop();
        clearAnswer();
    }

    @Override
    public boolean answersLine(String key) {
        return MissiveActions.answersRequest(key);
    }

    @Override
    public void answerLine(String key, String words) {
        this.accepted = false;
        sayRefused(words);
    }

    @Override
    public void tick() {
        watch();
        if (this.accepted && ++this.waitedTicks >= ANSWER_TICKS) {
            this.accepted = false;
        }
    }

    @Override
    public void watch() {
        OtherPage tab = WindowPages.tab(PAGE_ID);
        if (tab == null || !WindowLayout.isOpen(tab)) {
            return;
        }
        if (this.slot >= 0 && MissiveActions.stillHolds(this.questId,
                questIdNow())) {
            return;
        }
        WorldPageWatch.close(tab, this.accepted ? ""
                : StatCollector.translateToLocalFormatted(
                        "gui.losttales.missive_letter.left", title()));
        forget();
    }

    private String questIdNow() {
        ItemStack stack = stackIn(this.slot);
        if (stack != this.lookedAt) {
            this.lookedAt = stack;
            this.lookedAtId = questIdOf(stack);
        }
        return this.lookedAtId;
    }

    private String title() {
        return this.missive == null
                ? StatCollector.translateToLocal("item.missive_letter.name")
                : MissiveWords.title(this.missive);
    }

    @Override
    public void hidden() {
        OtherPage tab = WindowPages.tab(PAGE_ID);
        if (tab == null || !WindowLayout.isOpen(tab)) {
            forget();
        }
    }

    private static LostTalesUiHitBox sheet(LostTalesUiHitBox box) {
        int boxWidth = (int)Math.floor(box.width);
        int width = Math.max(0, Math.min(boxWidth - MARGIN * 2, MAX_WIDTH));
        return new LostTalesUiHitBox(Math.floor(box.left)
                + LostTalesUiInk.centredStart(boxWidth, width),
                Math.floor(box.top) + MARGIN, width,
                Math.max(0.0D, Math.floor(box.height) - MARGIN * 2));
    }

    @Override
    public void draw(Minecraft minecraft, LostTalesUiHitBox box, double clipX,
                     double clipY, double pointerX, double pointerY,
                     float partialTicks, int alpha) {
        this.lastBox = box;
        if (this.slot < 0) {
            return;
        }
        this.view.draw(minecraft, sheet(box), this.missive,
                StatCollector.translateToLocal(
                        "gui.losttales.missive_letter.invalid"), alpha);
    }

    @Override
    public boolean scroll(LostTalesUiHitBox box, double x, double y,
                          int lines) {
        LostTalesUiHitBox sheet = sheet(box);
        return this.slot >= 0 && sheet.contains(x, y)
                && this.view.scroll(sheet, lines);
    }

    @Override
    public List<PageKeys.Area> keyAreas() {
        return PageKeys.pageArea("gui.losttales.page.missive_letter",
                PageKeys.pageKey(PAGE_ID, "accept", Keyboard.KEY_A),
                PageKeys.pageKey(PAGE_ID, "turn",
                        Keyboard.KEY_PRIOR, PageKeys.OR, Keyboard.KEY_NEXT),
                PageKeys.pageKey(PAGE_ID, "wheel", PageKeys.WHEEL));
    }

    @Override
    public boolean keyTyped(char typedChar, int keyCode) {
        if (this.slot >= 0 && keyCode == ACCEPT_KEY) {
            if (whyNotAccept().length() == 0) {
                barPressed(ACCEPT, -1);
            }
            return true;
        }
        if (this.slot < 0 || keyCode != Keyboard.KEY_PRIOR
                && keyCode != Keyboard.KEY_NEXT) {
            return false;
        }
        LostTalesUiHitBox shown = this.lastBox;
        if (shown != null) {
            this.view.page(sheet(shown), keyCode == Keyboard.KEY_PRIOR ? -1 : 1);
        }
        return true;
    }

    @Override
    public int tone() {
        return LostTalesColors.rgb(LostTalesColors.TAN);
    }

    @Override
    public List<BarItem> barItems() {
        List<BarItem> items = new ArrayList<BarItem>(1);
        if (this.slot < 0) {
            return items;
        }
        BarItem accept = BarItem.button(ACCEPT, StatCollector.translateToLocal(
                "gui.losttales.missive_letter.accept"), LostTalesUiSheet.QUEST,
                LostTalesUiSheet.QUEST_HOVER).tip(WindowBar.withKey(
                        StatCollector.translateToLocal(
                                "gui.losttales.missive_letter.accept.tip"),
                        ACCEPT_KEY));
        String why = whyNotAccept();
        items.add(why.length() == 0 ? accept
                : accept.unavailable(StatCollector.translateToLocal(why)));
        return items;
    }

    private String whyNotAccept() {
        boolean active = this.missive != null
                && LostTalesClientQuestProgressStore.isQuestActive(this.questId);
        return MissiveActions.whyNotAcceptLetter(this.missive != null,
                active, this.accepted);
    }

    @Override
    public void barPressed(String id, int offer) {
        if (!ACCEPT.equals(id) || this.slot < 0 || this.missive == null
                || this.accepted) {
            return;
        }
        LostTalesNetworkHandler.CHANNEL.sendToServer(
                LostTalesMissiveAcceptPacket.fromPlayerInventory(this.slot,
                        this.questId));
        this.accepted = true;
        this.waitedTicks = 0;
    }
}
