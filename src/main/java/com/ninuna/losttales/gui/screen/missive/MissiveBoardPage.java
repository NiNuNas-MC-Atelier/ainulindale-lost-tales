package com.ninuna.losttales.gui.screen.missive;

import com.ninuna.losttales.quest.world.WorldQuestView;
import com.ninuna.losttales.quest.LostTalesQuestWords;
import com.ninuna.losttales.quest.LostTalesQuestDefinition;
import com.ninuna.losttales.client.quest.LostTalesClientQuestDefinitionStore;
import com.ninuna.losttales.client.quest.ClientWorldQuests;
import com.ninuna.losttales.client.window.PageKeys;
import com.ninuna.losttales.block.ELostTalesBlock;
import com.ninuna.losttales.block.tileentity.LostTalesTileEntityMissiveBoard;
import com.ninuna.losttales.client.motion.MotionIds;
import com.ninuna.losttales.client.motion.Motions;
import com.ninuna.losttales.client.quest.LostTalesClientQuestProgressStore;
import com.ninuna.losttales.client.window.BarItem;
import com.ninuna.losttales.client.window.MenuWindow;
import com.ninuna.losttales.client.window.PageContent;
import com.ninuna.losttales.client.window.OtherPage;
import com.ninuna.losttales.client.window.ToolStrip;
import com.ninuna.losttales.client.window.WheelStep;
import com.ninuna.losttales.client.window.Window;
import com.ninuna.losttales.client.window.WindowBar;
import com.ninuna.losttales.client.window.WindowLayout;
import com.ninuna.losttales.client.window.WindowLists;
import com.ninuna.losttales.client.window.WindowPages;
import com.ninuna.losttales.client.window.WindowScreen;
import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.client.window.WorldPageReach;
import com.ninuna.losttales.client.window.WorldPageWatch;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.gui.style.LostTalesUiRules;
import com.ninuna.losttales.gui.style.LostTalesUiCutName;
import com.ninuna.losttales.gui.style.LostTalesUiClip;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.LostTalesMissiveAcceptPacket;
import com.ninuna.losttales.network.packet.LostTalesMissiveBoardRequestPacket;
import com.ninuna.losttales.network.packet.LostTalesMissiveBoardStatePacket;
import com.ninuna.losttales.quest.LostTalesQuestTimeText;
import com.ninuna.losttales.quest.missive.LostTalesMissiveData;
import com.ninuna.losttales.quest.missive.MissiveWords;
import com.ninuna.losttales.quest.missive.MissiveAcceptance;
import com.ninuna.losttales.quest.missive.MissiveBoardStateReason;
import com.ninuna.losttales.quest.missive.MissiveNotice;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

public final class MissiveBoardPage extends PageContent
        implements WorldPageWatch.Watched {
    public static final String PAGE_ID = "missive_board";

    public static final ItemStack ICON = new ItemStack(Items.sign);

    private static final String LANG = "gui.losttales.missive_board.";

    private static final ToolStrip.Panel LIST_PANEL = new ToolStrip.Panel(
            LostTalesUiSheet.QUEST, LostTalesUiSheet.QUEST_HOVER,
            LANG + "list.show", LANG + "list.hide");

    private static final String ACCEPT = "accept";
    private static final String TAKE = "take";
    private static final String PIN = "pin";
    private static final String HAND_IN = "hand_in";
    private static final int ACCEPT_KEY = Keyboard.KEY_A;
    private static final int TAKE_KEY = Keyboard.KEY_T;
    private static final int PIN_KEY = Keyboard.KEY_P;
    private static final int HAND_IN_KEY = Keyboard.KEY_H;
    private static final int ANSWER_TICKS = 100;

    private final Minecraft mc = Minecraft.getMinecraft();
    private final MissiveLetterView view = new MissiveLetterView();
    private LostTalesMissiveBoardStatePacket state;
    private long receivedAt;
    private int pickedSlot = -1;
    private String pickedQuestId = "";
    private String pinning = "";
    private boolean waiting;
    private int waitedTicks;
    private boolean requirementSaid;
    private String query = "";
    private boolean listOut = true;
    private Boolean wasWide;
    private int width = -1;
    private int height = -1;
    private int listScroll;
    private double shownListScroll;
    private long glideNanos;
    private int hoveredRow = -1;

    public static void install() {
        MissivePinMenu.install();
    }

    static MissiveBoardPage current() {
        WindowPages.Page page = WindowPages.byId(PAGE_ID);
        PageContent content = page == null ? null : page.content();
        return content instanceof MissiveBoardPage
                ? (MissiveBoardPage)content : null;
    }

    public static void accept(LostTalesMissiveBoardStatePacket packet) {
        if (packet == null || packet.isMalformed()) {
            return;
        }
        MissiveBoardPage board = current();
        if (board == null) {
            return;
        }
        if (packet.isOpening()) {
            board.open(packet);
            WindowScreen.openPage(PAGE_ID);
        } else {
            board.answer(packet);
        }
    }

    private static String word(String key) {
        return StatCollector.translateToLocal(LANG + key);
    }

    private static String word(String key, Object... args) {
        return StatCollector.translateToLocalFormatted(LANG + key, args);
    }

    private void open(LostTalesMissiveBoardStatePacket packet) {
        OtherPage tab = WindowPages.tab(PAGE_ID);
        boolean same = tab != null && WindowLayout.isOpen(tab)
                && isShown(packet);
        if (!same) {
            forget();
        }
        read(packet);
        this.waiting = false;
        clearAnswer();
    }

    private void answer(LostTalesMissiveBoardStatePacket packet) {
        if (!isShown(packet)) {
            return;
        }
        String reading = this.pickedQuestId;
        read(packet);
        MissiveBoardStateReason reason = packet.getReason();
        if (reason.isAnswer()) {
            this.waiting = false;
            if (reason == MissiveBoardStateReason.PINNED) {
                pickLetter(this.pinning);
            }
            this.pinning = "";
            String words = StatCollector.translateToLocal(
                    reason.getMessageKey());
            if (!reason.isRefusal()) {
                sayDone(words);
            } else if (reason != MissiveBoardStateReason.REQUIREMENTS
                    || !this.requirementSaid) {
                sayRefused(words);
            }
        } else if (reading.length() > 0 && !reading.equals(this.pickedQuestId)) {
            sayDone(word("said.picked_gone"));
        }
    }

    @Override
    public boolean answersLine(String key) {
        return MissiveActions.answersRequest(key);
    }

    @Override
    public void answerLine(String key, String words) {
        this.requirementSaid |= MissiveActions.saysRequirement(key);
        this.waiting = false;
        sayRefused(words);
    }

    private void read(LostTalesMissiveBoardStatePacket packet) {
        this.state = packet;
        this.receivedAt = worldTime();
        this.pickedSlot = MissiveNoticeList.keepPick(allNotices(),
                this.pickedSlot, this.pickedQuestId);
        MissiveNotice picked = picked();
        this.pickedQuestId = picked == null ? "" : picked.getQuestId();
    }

    private boolean isShown(LostTalesMissiveBoardStatePacket packet) {
        return this.state != null && packet.isAbout(
                this.state.getDimensionId(), this.state.getX(),
                this.state.getY(), this.state.getZ());
    }

    private void forget() {
        this.state = null;
        this.pickedSlot = -1;
        this.pickedQuestId = "";
        this.pinning = "";
        this.waiting = false;
        clearAnswer();
        this.listScroll = 0;
        this.shownListScroll = 0.0D;
        this.view.toTop();
    }

    boolean showsBoard() {
        return this.state != null;
    }

    private MissiveNotice picked() {
        return this.state == null ? null
                : MissiveNoticeList.inSlot(allNotices(), this.pickedSlot);
    }

    private List<MissiveNotice> allNotices() {
        if (this.state == null) {
            return Collections.emptyList();
        }
        List<MissiveNotice> all = new ArrayList<MissiveNotice>();
        long now = worldTime();
        int index = 0;
        for (WorldQuestView view : ClientWorldQuests.running()) {
            all.add(MissiveNotice.world(WORLD_SLOTS - index++,
                    Math.max(0L, view.getEndsAt() - now), view.getQuestId()));
        }
        all.addAll(this.state.getNotices());
        return all;
    }

    private static final int WORLD_SLOTS = -2;

    private void pick(int slot) {
        if (slot == this.pickedSlot || this.state == null) {
            return;
        }
        MissiveNotice notice = MissiveNoticeList.inSlot(allNotices(), slot);
        if (notice != null) {
            this.pickedSlot = slot;
            this.pickedQuestId = notice.getQuestId();
            this.view.toTop();
        }
    }

    private void pickLetter(String questId) {
        if (this.state == null || questId == null || questId.length() == 0) {
            return;
        }
        for (MissiveNotice notice : this.state.getNotices()) {
            if (questId.equals(notice.getQuestId())) {
                pick(notice.getSlot());
                return;
            }
        }
    }

    private List<MissiveNotice> listed() {
        return this.state == null ? Collections.<MissiveNotice>emptyList()
                : MissiveNoticeList.of(allNotices(), this.query);
    }

    private long worldTime() {
        World world = this.mc.theWorld;
        return world == null ? 0L : world.getTotalWorldTime();
    }

    @Override
    public void tick() {
        watch();
        if (this.waiting && ++this.waitedTicks >= ANSWER_TICKS) {
            this.waiting = false;
            sayRefused(word("said.no_answer"));
        }
    }

    @Override
    public void watch() {
        OtherPage tab = WindowPages.tab(PAGE_ID);
        if (tab == null || !WindowLayout.isOpen(tab)) {
            return;
        }
        WorldPageReach.Leave leave = leave();
        if (leave != null) {
            WorldPageWatch.close(tab, StatCollector.translateToLocal(
                    leave.messageKey("missive_board")));
            forget();
        }
    }

    private WorldPageReach.Leave leave() {
        EntityPlayer player = this.mc.thePlayer;
        World world = this.mc.theWorld;
        if (this.state == null || player == null || world == null) {
            return WorldPageReach.Leave.GONE;
        }
        int x = this.state.getX();
        int y = this.state.getY();
        int z = this.state.getZ();
        boolean standing = world.provider != null
                && world.provider.dimensionId == this.state.getDimensionId()
                && world.getBlock(x, y, z)
                        == ELostTalesBlock.MISSIVE_BOARD.getBlock();
        return WorldPageReach.check(player.dimension, player.posX,
                player.boundingBox.minY, player.posZ,
                this.state.getDimensionId(), x, y, z, standing,
                LostTalesTileEntityMissiveBoard.REACH_SQ);
    }

    @Override
    public void hidden() {
        OtherPage tab = WindowPages.tab(PAGE_ID);
        if (tab == null || !WindowLayout.isOpen(tab)) {
            forget();
        }
    }

    private void acceptPicked() {
        MissiveNotice picked = picked();
        if (this.state == null || picked == null || !picked.isReadable()
                || picked.isWorld() || this.waiting) {
            return;
        }
        send(LostTalesMissiveAcceptPacket.fromBoard(
                this.state.getDimensionId(), this.state.getX(),
                this.state.getY(), this.state.getZ(), picked.getSlot(),
                picked.getQuestId()));
    }

    private void takePicked() {
        MissiveNotice picked = picked();
        if (this.state == null || picked == null || picked.isWorld()
                || this.waiting) {
            return;
        }
        send(LostTalesMissiveBoardRequestPacket.take(
                this.state.getDimensionId(), this.state.getX(),
                this.state.getY(), this.state.getZ(), picked.getSlot(),
                picked.getQuestId()));
    }

    private void pinFromBar() {
        List<Integer> carried = carriedLetters();
        if (carried.size() == 1) {
            pin(carried.get(0).intValue());
        } else if (carried.size() > 1) {
            MissivePinMenu.show(windowId());
        }
    }

    void pin(int slot) {
        EntityPlayer player = this.mc.thePlayer;
        if (this.state == null || this.waiting || player == null) {
            return;
        }
        String questId = MissiveAcceptance.pageQuestId(
                player.inventory.getStackInSlot(slot));
        if (questId == null) {
            return;
        }
        send(LostTalesMissiveBoardRequestPacket.pin(
                this.state.getDimensionId(), this.state.getX(),
                this.state.getY(), this.state.getZ(), slot, questId));
        this.pinning = questId;
    }

    private void handIn() {
        if (this.state == null || this.waiting) {
            return;
        }
        send(LostTalesMissiveBoardRequestPacket.handIn(
                this.state.getDimensionId(), this.state.getX(),
                this.state.getY(), this.state.getZ()));
    }

    private int missivesToHandIn() {
        int count = com.ninuna.losttales.client.quest.ClientWorldQuests
                .carriesForBoard(this.mc.thePlayer) ? 1 : 0;
        for (com.ninuna.losttales.quest.progress.LostTalesQuestProgress progress
                : LostTalesClientQuestProgressStore.getActiveQuests()) {
            if (progress.isReturning() && com.ninuna.losttales.quest.LostTalesQuestRules
                    .returnsToBoard(com.ninuna.losttales.client.quest
                            .LostTalesClientQuestDefinitionStore.getQuest(
                                    progress.getQuestId()))) {
                count++;
            }
        }
        return count;
    }

    private void send(IMessage request) {
        LostTalesNetworkHandler.CHANNEL.sendToServer(request);
        this.waiting = true;
        this.waitedTicks = 0;
        this.requirementSaid = false;
        sayWorking(word("said.waiting"));
    }

    List<Integer> carriedLetters() {
        List<Integer> slots = new ArrayList<Integer>();
        EntityPlayer player = this.mc.thePlayer;
        if (player == null) {
            return slots;
        }
        int hand = player.inventory.currentItem;
        if (hand >= 0 && hand < player.inventory.mainInventory.length
                && MissiveAcceptance.isLetter(player.inventory.mainInventory[hand])) {
            slots.add(Integer.valueOf(hand));
        }
        for (int slot = 0; slot < player.inventory.mainInventory.length; slot++) {
            if (slot != hand && MissiveAcceptance.isLetter(
                    player.inventory.mainInventory[slot])) {
                slots.add(Integer.valueOf(slot));
            }
        }
        return slots;
    }

    private boolean inventoryFull() {
        EntityPlayer player = this.mc.thePlayer;
        return player == null || player.inventory.getFirstEmptyStack() < 0;
    }

    private static String windowId() {
        OtherPage tab = WindowPages.tab(PAGE_ID);
        Window window = tab == null ? null : WindowLayout.windowOf(tab);
        return window == null ? null : window.getId();
    }

    private MissiveBoardLayout layout() {
        return new MissiveBoardLayout(this.width, this.height, this.listOut,
                MenuWindow.rowHeight());
    }

    @Override
    public void draw(Minecraft minecraft, LostTalesUiHitBox box, double clipX,
                     double clipY, double pointerX, double pointerY,
                     float partialTicks, int alpha) {
        FontRenderer font = minecraft.fontRenderer;
        this.width = (int)Math.floor(box.width);
        this.height = (int)Math.floor(box.height);
        long now = System.nanoTime();
        double seconds = this.glideNanos == 0L ? 0.0D
                : Math.max(0.0D, (now - this.glideNanos) / 1.0E9D);
        this.glideNanos = now;
        MissiveBoardLayout layout = layout();
        boolean wide = layout.isWide();
        if (this.wasWide == null || wide != this.wasWide.booleanValue()) {
            this.listOut = wide;
            layout = layout();
        }
        this.wasWide = Boolean.valueOf(wide);
        List<MissiveNotice> shown = listed();
        this.listScroll = Math.max(0, Math.min(this.listScroll,
                layout.maxListScroll(shown.size())));
        this.shownListScroll = Motions.followTravel(MotionIds.WINDOW_SCROLL,
                this.shownListScroll, this.listScroll, seconds);
        this.hoveredRow = Double.isNaN(pointerX) || Double.isNaN(pointerY)
                ? -1 : layout.rowAt(pointerX - box.left, pointerY - box.top,
                        this.shownListScroll, shown.size());
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef((float)box.left, (float)box.top, 0.0F);
            drawList(minecraft, font, layout, shown, alpha);
            LostTalesUiHitBox divider = layout.divider();
            if (divider.width > 0) {
                LostTalesUiRules.drawStandingRule((float)divider.left,
                        (float)divider.right(), (float)divider.top,
                        (float)divider.bottom(), alpha);
            }
            LostTalesUiHitBox letter = layout.letter();
            if (letter.width > 0 && letter.height > 0) {
                MissiveNotice picked = picked();
                if (picked != null && picked.isWorld()) {
                    this.view.drawWorld(minecraft, letter,
                            LostTalesClientQuestDefinitionStore.getQuest(
                                    picked.getQuestId()),
                            ClientWorldQuests.view(picked.getQuestId()),
                            picked.getTicksLeft(), alpha);
                } else {
                    this.view.draw(minecraft, letter, picked == null ? null
                            : picked.getMissive(), emptyWords(picked), alpha);
                }
            }
        } finally {
            GL11.glPopMatrix();
        }
    }

    private String emptyWords(MissiveNotice picked) {
        if (this.state == null || this.state.getNotices().isEmpty()) {
            return word("empty");
        }
        if (picked == null) {
            return word("pick");
        }
        return StatCollector.translateToLocal(
                "gui.losttales.missive_letter.invalid");
    }

    private void drawList(Minecraft minecraft, FontRenderer font,
                          MissiveBoardLayout layout,
                          List<MissiveNotice> shown, int alpha) {
        LostTalesUiHitBox list = layout.list();
        LostTalesUiHitBox band = layout.band();
        if (band.width <= 0 || band.height <= 0) {
            return;
        }
        if (shown.isEmpty()) {
            String note = this.query.length() > 0 ? word("search.none")
                    : word("empty");
            int lineHeight = layout.lineHeight();
            int y = (int)band.top;
            for (Object line : font.listFormattedStringToWidth(note,
                    Math.max(1, layout.textRight() - layout.textLeft()))) {
                LostTalesUiInk.drawText(font, String.valueOf(line),
                        layout.textLeft(), y + LostTalesUiInk.centredStart(
                                lineHeight, LostTalesUiInk.CAP_HEIGHT),
                        WindowStyle.asideRgb(), alpha);
                y += lineHeight;
            }
            return;
        }
        int surfaceAlpha = WindowLists.pageSurfaceAlpha(minecraft, alpha);
        for (int index = 0; index < shown.size(); index++) {
            if (index != this.hoveredRow
                    && shown.get(index).getSlot() != this.pickedSlot) {
                continue;
            }
            LostTalesUiHitBox row = layout.row(index, this.shownListScroll);
            double litTop = Math.max(band.top, row.top);
            double litBottom = Math.min(band.bottom(), row.bottom());
            if (litBottom > litTop) {
                WindowLists.drawLitRow(0.0D, this.width, list.left, litTop,
                        list.right(), litBottom, surfaceAlpha);
            }
        }
        long now = worldTime();
        boolean clipped = LostTalesUiClip.beginLocal(minecraft,
                (float)band.left, (float)band.top, (float)band.right(),
                (float)band.bottom());
        GL11.glPushMatrix();
        try {
            int whole = (int)Math.floor(this.shownListScroll);
            GL11.glTranslatef(0.0F, (float)(whole - this.shownListScroll), 0.0F);
            for (int index = 0; index < shown.size(); index++) {
                LostTalesUiHitBox row = layout.row(index, whole);
                if (row.bottom() >= band.top - 1 && row.top <= band.bottom() + 1) {
                    drawRow(font, layout, shown.get(index), (int)row.top, now,
                            index == this.hoveredRow, alpha);
                }
            }
        } finally {
            GL11.glPopMatrix();
            LostTalesUiClip.end(clipped);
        }
        WindowLists.drawScroll(band.left, 0.0D, band.right(), this.height,
                band.top, band.bottom(), this.shownListScroll,
                layout.maxListScroll(shown.size()), alpha);
    }

    private void drawRow(FontRenderer font, MissiveBoardLayout layout,
                         MissiveNotice notice, int top, long now,
                         boolean hovered, int alpha) {
        int left = layout.textLeft();
        int right = layout.textRight();
        int lineHeight = layout.lineHeight();
        int inset = LostTalesUiInk.centredStart(lineHeight,
                LostTalesUiInk.CAP_HEIGHT);
        boolean isPicked = notice.getSlot() == this.pickedSlot;
        LostTalesMissiveData missive = notice.getMissive();
        LostTalesQuestDefinition world = notice.isWorld()
                ? LostTalesClientQuestDefinitionStore.getQuest(notice.getQuestId())
                : null;
        String title = notice.isWorld() ? word("world.title",
                world == null ? notice.getQuestId() : LostTalesQuestWords.title(world))
                : missive == null ? word("unreadable")
                : MissiveWords.title(missive);
        int titleRgb = missive == null && !notice.isWorld() ? WindowStyle.asideRgb()
                : isPicked ? LostTalesUiInk.IVORY
                : LostTalesColors.rgb(LostTalesColors.TEXT);
        int width = Math.max(0, right - left);
        LostTalesUiCutName.drawText(font, title, left, top + inset, width,
                titleRgb, alpha, this, Integer.valueOf(notice.getSlot()),
                hovered);
        int second = top + lineHeight + inset;
        long remaining = MissiveNoticeList.ticksLeft(notice, this.receivedAt,
                now);
        String time = remaining < 0L ? ""
                : LostTalesQuestTimeText.shortForm(remaining);
        int timeWidth = time.length() == 0 ? 0 : font.getStringWidth(time);
        if (timeWidth > 0) {
            LostTalesUiInk.drawText(font, time, right - timeWidth, second,
                    WindowStyle.asideRgb(), alpha);
        }
        String issuer = notice.isWorld() ? word("world.issuer")
                : MissiveWords.issuer(missive);
        if (issuer.length() > 0) {
            LostTalesUiCutName.drawText(font, issuer, left, second,
                    width - timeWidth - (timeWidth > 0 ? 6 : 0),
                    WindowStyle.asideRgb(), alpha, this,
                    Integer.valueOf(-1 - notice.getSlot()), hovered);
        }
    }

    private int rowAt(LostTalesUiHitBox box, double x, double y) {
        return this.width < 0 || this.state == null ? -1
                : layout().rowAt(x - box.left, y - box.top,
                        this.shownListScroll, listed().size());
    }

    @Override
    public boolean acts(LostTalesUiHitBox box, double x, double y) {
        return rowAt(box, x, y) >= 0;
    }

    @Override
    public boolean mousePressed(Minecraft minecraft, LostTalesUiHitBox box,
                                double x, double y, int button) {
        int row = rowAt(box, x, y);
        if (button != 0 || row < 0) {
            return false;
        }
        pick(listed().get(row).getSlot());
        if (!layout().isWide()) {
            this.listOut = false;
        }
        return true;
    }

    @Override
    public boolean scroll(LostTalesUiHitBox box, double x, double y,
                          int lines) {
        if (lines == 0 || this.width < 0 || this.state == null) {
            return false;
        }
        MissiveBoardLayout layout = layout();
        double pageX = x - box.left;
        double pageY = y - box.top;
        if (layout.list().contains(pageX, pageY)) {
            this.listScroll += WheelStep.pixels(WheelStep.menuRows(lines),
                    MenuWindow.rowHeight());
            return true;
        }
        LostTalesUiHitBox letter = layout.letter();
        return letter.contains(pageX, pageY) && this.view.scroll(letter, lines);
    }

    @Override
    public List<PageKeys.Area> keyAreas() {
        return PageKeys.pageArea("gui.losttales.page.missive_board",
                PageKeys.pageKey(PAGE_ID, "accept", Keyboard.KEY_A),
                PageKeys.pageKey(PAGE_ID, "take", Keyboard.KEY_T),
                PageKeys.pageKey(PAGE_ID, "pin", Keyboard.KEY_P),
                PageKeys.pageKey(PAGE_ID, "hand_in", Keyboard.KEY_H),
                PageKeys.pageKey(PAGE_ID, "pick",
                        Keyboard.KEY_UP, PageKeys.OR, Keyboard.KEY_DOWN),
                PageKeys.pageKey(PAGE_ID, "turn",
                        Keyboard.KEY_PRIOR, PageKeys.OR, Keyboard.KEY_NEXT),
                PageKeys.pageKey(PAGE_ID, "wheel", PageKeys.WHEEL));
    }

    @Override
    public boolean keyTyped(char typedChar, int keyCode) {
        if (this.state == null) {
            return false;
        }
        if (keyCode == ACCEPT_KEY || keyCode == TAKE_KEY
                || keyCode == PIN_KEY || keyCode == HAND_IN_KEY) {
            String why = keyCode == ACCEPT_KEY ? whyNotAccept()
                    : keyCode == TAKE_KEY ? whyNotTake()
                    : keyCode == PIN_KEY ? whyNotPin() : whyNotHandIn();
            if (why == null || why.length() == 0) {
                barPressed(keyCode == ACCEPT_KEY ? ACCEPT
                        : keyCode == TAKE_KEY ? TAKE
                        : keyCode == PIN_KEY ? PIN : HAND_IN, -1);
            }
            return true;
        }
        if (this.width < 0) {
            return false;
        }
        if (keyCode == Keyboard.KEY_UP || keyCode == Keyboard.KEY_DOWN) {
            walk(keyCode == Keyboard.KEY_UP ? -1 : 1);
            return true;
        }
        if (keyCode == Keyboard.KEY_PRIOR || keyCode == Keyboard.KEY_NEXT) {
            this.view.page(layout().letter(),
                    keyCode == Keyboard.KEY_PRIOR ? -1 : 1);
            return true;
        }
        return false;
    }

    private void walk(int step) {
        int slot = MissiveNoticeList.step(listed(), this.pickedSlot, step);
        if (slot >= 0) {
            pick(slot);
        }
    }

    @Override
    public int tone() {
        return LostTalesColors.rgb(LostTalesColors.TAN);
    }

    @Override
    public ToolStrip.Panel panel() {
        return LIST_PANEL;
    }

    @Override
    public boolean isPanelOut() {
        return this.listOut;
    }

    @Override
    public void togglePanel() {
        this.listOut = !this.listOut;
    }

    @Override
    public void resetPanel() {
        this.listOut = true;
    }

    @Override
    public String searchPrompt() {
        return word("search");
    }

    @Override
    public void search(String words) {
        String typed = words == null ? "" : words.trim();
        if (typed.equals(this.query)) {
            return;
        }
        this.query = typed;
        this.listScroll = 0;
        if (typed.length() > 0) {
            this.listOut = true;
            List<MissiveNotice> shown = listed();
            if (MissiveNoticeList.inSlot(shown, this.pickedSlot) == null
                    && !shown.isEmpty()) {
                pick(shown.get(0).getSlot());
            }
        }
    }

    @Override
    public int found() {
        return this.query.length() == 0 ? -1 : listed().size();
    }

    @Override
    public boolean searchKey(int keyCode) {
        if (keyCode == Keyboard.KEY_UP || keyCode == Keyboard.KEY_DOWN) {
            walk(keyCode == Keyboard.KEY_UP ? -1 : 1);
            return true;
        }
        if (keyCode == Keyboard.KEY_RETURN
                || keyCode == Keyboard.KEY_NUMPADENTER) {
            if (this.width >= 0 && !layout().isWide()) {
                this.listOut = false;
            }
            return true;
        }
        return false;
    }

    @Override
    public List<BarItem> barItems() {
        if (this.state == null) {
            return Collections.emptyList();
        }
        List<BarItem> items = new ArrayList<BarItem>(4);
        items.add(orWhy(BarItem.button(ACCEPT, word("accept"),
                LostTalesUiSheet.QUEST, LostTalesUiSheet.QUEST_HOVER)
                .tip(WindowBar.withKey(word("accept.tip"), ACCEPT_KEY)),
                whyNotAccept()));
        items.add(orWhy(BarItem.button(TAKE, word("take"),
                new ItemStack(Items.paper)).tip(WindowBar.withKey(
                        word("take.tip"), TAKE_KEY)),
                whyNotTake()));
        items.add(orWhy(BarItem.button(PIN, word("pin"),
                new ItemStack(Items.sign)).tip(WindowBar.withKey(
                        word("pin.tip"), PIN_KEY)),
                whyNotPin()));
        items.add(orWhy(BarItem.button(HAND_IN, word("hand_in"),
                LostTalesUiSheet.QUEST, LostTalesUiSheet.QUEST_HOVER)
                .tip(WindowBar.withKey(word("hand_in.tip"), HAND_IN_KEY)),
                whyNotHandIn()));
        items.add(BarItem.words(word("available",
                Integer.valueOf(this.state.getNotices().size()),
                Integer.valueOf(this.state.getMaxNotices()))));
        return items;
    }

    private String whyNotAccept() {
        MissiveNotice picked = picked();
        boolean active = picked != null && picked.isReadable()
                && LostTalesClientQuestProgressStore.isQuestActive(
                        picked.getQuestId());
        return MissiveActions.whyNotAccept(picked, active, this.waiting);
    }

    private String whyNotTake() {
        return MissiveActions.whyNotTake(picked(), inventoryFull(),
                this.waiting);
    }

    private String whyNotPin() {
        return MissiveActions.whyNotPin(carriedLetters().size(),
                this.state.getNotices().size(), this.state.getMaxNotices(),
                LostTalesTileEntityMissiveBoard.INVENTORY_SIZE, this.waiting);
    }

    private String whyNotHandIn() {
        return MissiveActions.whyNotHandIn(missivesToHandIn(), this.waiting);
    }

    private static BarItem orWhy(BarItem item, String whyKey) {
        return whyKey == null || whyKey.length() == 0 ? item
                : item.unavailable(StatCollector.translateToLocal(whyKey));
    }

    @Override
    public void barPressed(String id, int offer) {
        if (ACCEPT.equals(id)) {
            acceptPicked();
        } else if (TAKE.equals(id)) {
            takePicked();
        } else if (PIN.equals(id)) {
            pinFromBar();
        } else if (HAND_IN.equals(id)) {
            handIn();
        }
    }
}
