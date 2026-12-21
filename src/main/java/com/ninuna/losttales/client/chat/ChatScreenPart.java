package com.ninuna.losttales.client.chat;

import com.google.common.base.Splitter;
import com.google.common.collect.Lists;
import com.ninuna.losttales.chat.ChatAction;
import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatDeliveryMark;
import com.ninuna.losttales.chat.ChatMessageIds;
import com.ninuna.losttales.chat.ChatMessageValidator;
import com.ninuna.losttales.chat.ChatSpeechRange;
import com.ninuna.losttales.chat.ChatReactionSummary;
import com.ninuna.losttales.chat.ChatPageIds;
import com.ninuna.losttales.chat.emoji.ChatEmoji;
import com.ninuna.losttales.chat.emoji.ChatForeignEmoji;
import com.ninuna.losttales.chat.share.ChatShareKind;
import com.ninuna.losttales.client.gui.animation.LostTalesGuiAnimationSample;
import com.ninuna.losttales.client.input.LostTalesKeyPress;
import com.ninuna.losttales.client.mapmarker.LostTalesLotrMapGui;
import com.ninuna.losttales.client.quest.ClientQuestCatalog;
import com.ninuna.losttales.client.window.BarLead;
import com.ninuna.losttales.client.window.FirstTips;
import com.ninuna.losttales.client.window.MenuWindow;
import com.ninuna.losttales.client.window.View;
import com.ninuna.losttales.client.window.PageKeys;
import com.ninuna.losttales.client.window.OtherPage;
import com.ninuna.losttales.client.window.ScreenPart;
import com.ninuna.losttales.client.window.Settings;
import com.ninuna.losttales.client.window.SubWindow;
import com.ninuna.losttales.client.window.SubWindowAnchor;
import com.ninuna.losttales.client.window.SubWindowPlaces;
import com.ninuna.losttales.client.window.TabMark;
import com.ninuna.losttales.client.window.WheelStep;
import com.ninuna.losttales.client.window.Window;
import com.ninuna.losttales.client.window.WindowDrawing;
import com.ninuna.losttales.client.window.WindowFrame;
import com.ninuna.losttales.client.window.WindowHover;
import com.ninuna.losttales.client.window.WindowLayout;
import com.ninuna.losttales.client.window.WindowPlacement;
import com.ninuna.losttales.client.window.WindowScreen;
import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.client.window.WindowView;
import com.ninuna.losttales.client.window.WindowPage;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.gui.screen.quest.QuestJournalPage;
import com.ninuna.losttales.gui.style.LostTalesUiClip;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.LostTalesChatCommandContextPacket;
import com.ninuna.losttales.network.packet.LostTalesChatReactPacket;
import com.ninuna.losttales.network.packet.LostTalesQuestShareJoinPacket;
import com.ninuna.losttales.chat.share.QuestShareInvite;
import com.ninuna.losttales.client.quest.LostTalesQuestConversationHooks;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiConfirmOpenLink;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.event.ClickEvent;
import net.minecraft.event.HoverEvent;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.JsonToNBT;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTException;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.stats.Achievement;
import net.minecraft.stats.StatBase;
import net.minecraft.stats.StatList;
import net.minecraft.util.ChatAllowedCharacters;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.StatCollector;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

public final class ChatScreenPart extends ScreenPart {
    private static final int TYPING_BUBBLE_GAP = 3;

    private static final ScreenPart.Maker MAKER = new ScreenPart.Maker() {
        @Override
        public ScreenPart make(WindowScreen screen) {
            return new ChatScreenPart(screen);
        }
    };

    private static final ConversationPage CONSOLE =
            ConversationPage.of(ChatChannel.CONSOLE);
    private static final String COMMAND_START = "/";

    private boolean sent;
    private static final int DRAFT_SAVE_TICKS = 100;
    private int draftTicks;
    private final ChatNoticeSink notices = new ChatNoticeSink() {
        @Override
        public void showNotice(String message) {
            ChatScreenPart.this.showNotice(message);
        }
    };
    private final ChatComposer composer = new ChatComposer();
    private final ChatOutbox outbox = new ChatOutbox(this.composer,
            this.notices);
    private final ChatInputBar bar = new ChatInputBar();
    private final ChatInputCompletion completion =
            new ChatInputCompletion(this.notices);
    private final ChatPageActions pageActions = new ChatPageActions(this.bar,
            this.completion, this.composer);
    private final ChatMenus menus;
    private Minecraft mc;
    private FontRenderer fontRendererObj;
    private ChatInputField inputField;
    private URI clickedLinkUri;
    private String composingIdentityKey;
    private String composingCopy = "";
    private String liveWindowId;

    private void askToJoin(final ClientChatShowcaseStore.Quest quest) {
        WindowScreen screen = WindowScreen.current();
        if (screen == null) {
            return;
        }
        screen.askOnScreen("quest-join", StatCollector.translateToLocal(
                        "gui.losttales.quest.ask.join.title"),
                StatCollector.translateToLocalFormatted(
                        "gui.losttales.quest.ask.join.detail", quest.title),
                StatCollector.translateToLocal("gui.losttales.quest.action.join"),
                new Runnable() {
                    @Override
                    public void run() {
                        LostTalesNetworkHandler.CHANNEL.sendToServer(
                                new LostTalesQuestShareJoinPacket(
                                        quest.messageId, quest.tokenIndex));
                    }
                });
    }

    private ChatScreenPart(WindowScreen screen) {
        super(screen);
        this.menus = new ChatMenus(screen.menus(), screen.subWindows(),
                this.pageActions, this.composer, this.notices,
                new ChatMenus.Host() {
                    @Override
                    public void sendCommand(String command) {
                        ChatScreenPart.this.sendCommand(command);
                    }

                    @Override
                    public void identityChosen() {
                        syncChatIdentity();
                    }

                    @Override
                    public void forward(ConversationPage page, long messageId) {
                        ChatScreenPart.this.outbox.forward(page, messageId);
                    }
                });
    }

    public static void install() {
        PageKeys.addKind(ChatShortcuts.areas());
        ChatSubWindows.install();
        ChatWindowFields.install();
        WindowScreen.addPart(MAKER);
        Settings.addSections(ChatSettingsSections.SECTIONS);
    }

    // Also answers vanilla's hit-test hook, so LOTR's achievement card stays quiet under a menu.
    static LostTalesChatOverlayRenderer.Hit lineHitAt(WindowScreen screen,
                                                      double x, double y) {
        ChatHover under = ChatHover.of(screen.hoverAt(x, y));
        return under != null && under.is(ChatHover.Kind.LINE)
                ? under.line : null;
    }

    @Override
    public void opening(OtherPage forPage) {
        if (forPage != null || !this.screen.isOpenedForChat()) {
            return;
        }
        ConversationPage front = keyFront(this.screen.isOpenedForCommand(),
                WindowView.current());
        if (front == null) {
            return;
        }
        ClientChatChannelState.select(front);
        WindowLayout.setActiveTab(front);
        Window window = WindowLayout.windowOf(front);
        if (window != null) {
            WindowLayout.raise(window.getId());
        }
    }

    @Override
    public boolean chatKey(boolean command) {
        ConversationPage front = keyFront(command, WindowView.current());
        if (front == null) {
            return false;
        }
        this.screen.jumpToTab(front);
        if (command && front.equals(ClientChatChannelState.getSelected())) {
            this.inputField.setText(COMMAND_START);
            this.inputField.setCursorPositionEnd();
            ClientChatChannelState.setDraft(COMMAND_START);
            this.completion.refreshAfterTyping();
        }
        return true;
    }

    private static ConversationPage keyFront(boolean command, View view) {
        if (command) {
            ConversationPage console = ChatLayout.openConsoles(CONSOLE);
            return ClientChatChannelState.isSelectable(console) ? console : null;
        }
        ConversationPage front = ChatLayout.waitingInOwnWindow();
        ConversationPage last = ClientChatChannelState.lastUsed();
        if (front == null && last != null) {
            front = ConversationPage.from(WindowLayout.lastUsedIn(last, view));
        }
        if (front == null) {
            front = ChatLayout.frontIn(view);
        }
        if (front == null && last != null) {
            front = ConversationPage.from(WindowLayout.openInView(
                    ConversationPage.row(last), view));
        }
        return front;
    }

    @Override
    public void beforeInit() {
        ClientChatChannelState.ensureAvailable();
    }

    @Override
    public void init() {
        this.mc = this.screen.mc;
        this.fontRendererObj = this.screen.font();
        // The chat draws its own text. Vanilla's field would put a quarter-colour shadow under it.
        GuiTextField vanillaField = this.screen.inputField();
        ChatInputField styled = new ChatInputField(this.fontRendererObj,
                vanillaField.xPosition, vanillaField.yPosition,
                vanillaField.getWidth(), ChatInputBar.FIELD_HEIGHT)
                .rows(ChatInputBar.MAX_FIELD_ROWS);
        styled.setEnableBackgroundDrawing(false);
        styled.setCanLoseFocus(false);
        styled.setFocused(true);
        styled.setMaxStringLength(vanillaField.getMaxStringLength());
        styled.setText(vanillaField.getText());
        styled.setCursorPositionEnd();
        this.screen.setInputField(styled);
        this.inputField = styled;
        styled.mentionsFrom(this.completion);
        this.completion.bind(this.mc, this.fontRendererObj,
                this.screen.regions(), styled);
        this.outbox.bind(this.mc);
        this.bar.bind(this.mc, this.fontRendererObj, this.screen.regions(),
                styled, this.screen.height);
        this.inputField.setTextColor(LostTalesUiInk.IVORY);
        this.inputField.setDisabledTextColour(LostTalesUiInk.SHADOW);
        // Share tokens don't count toward the visible limit, so the field takes the longer raw
        // form. Sending checks it again.
        this.inputField.setMaxStringLength(
                ChatMessageValidator.MAX_RAW_CHARACTERS);
        this.bar.assignButtons();
        this.bar.updateInputBounds();
        String draft = ClientChatChannelState.getDraft();
        if (this.inputField.getText().length() == 0 && draft.length() > 0) {
            this.inputField.setText(draft);
            this.inputField.setCursorPositionEnd();
        }
        ConversationPage composing = ClientChatChannelState.getSelected();
        this.composingCopy = composing == null ? ""
                : ConversationPage.row(composing).id();
        this.composingIdentityKey = ClientChatIdentities.viewIdentityKey(composing);
        this.pageActions.bind(this.mc, styled);
        this.menus.bind(this.mc, styled, this.screen.width,
                this.screen.height);
        this.pageActions.syncSelection();
    }

    @Override
    public void opened() {
        ClientChatMembers.prefetch(pagesShowingMembers());
    }

    @Override
    public void tick() {
        syncChatIdentity();
        ClientChatChannelState.ensureAvailable();
        this.pageActions.syncSelection();
        if (WindowScreen.isEmpty() || !hasField()) {
            this.outbox.stopTyping();
            return;
        }
        if (!this.sent) {
            ClientChatChannelState.setDraft(this.inputField.getText());
        }
        // Saved now and then, so a crash loses a few seconds at most.
        if (++this.draftTicks >= DRAFT_SAVE_TICKS) {
            this.draftTicks = 0;
            ClientChatDrafts.save();
        }
        this.outbox.updateTyping(this.inputField.getText(),
                ClientChatChannelState.getSelected());
    }

    @Override
    public void closed() {
        if (!WindowScreen.isEmpty()) {
            ClientChatChannelState.setDraft(
                    this.sent ? "" : this.inputField.getText());
        }
        ClientChatChannelViews.setScrollEasingSuppressed(false);
        ClientChatChannelViews.dismissSeenDividers();
        ClientChatReadMarks.save();
        ClientChatDrafts.save();
        this.outbox.stopTyping();
    }

    @Override
    public String typedWindowId() {
        Window typed = WindowLayout.windowOf(
                ClientChatChannelState.getSelected());
        return typed == null || WindowLayout.showsPage(typed) ? null
                : typed.getId();
    }

    @Override
    public String inputWindowId() {
        return this.liveWindowId;
    }

    @Override
    public Window keyWindow() {
        Window window = WindowLayout.windowOf(
                ClientChatChannelState.getSelected());
        return window;
    }

    @Override
    public boolean hasField() {
        return this.bar.activeFrame() != null;
    }

    @Override
    public LostTalesUiHitBox tipTarget(String tip) {
        if (!FirstTips.Tip.IDENTITY.id.equals(tip) || !hasField()) {
            return null;
        }
        return new LostTalesUiHitBox(this.bar.characterButtonLeft()
                + this.bar.fractionX(), this.bar.characterButtonTop()
                + this.bar.fractionY() + this.bar.entranceOffset(),
                BarLead.IDENTITY_SIZE,
                BarLead.IDENTITY_SIZE);
    }

    @Override
    public BarLead.Face identityFace(WindowPage page) {
        return this.bar.faceFor(page);
    }

    @Override
    public boolean pressIdentity(WindowPage page, SubWindowAnchor anchor) {
        this.menus.toggleCharacterMenu(page, anchor);
        this.screen.syncTypingFocus();
        return true;
    }

    @Override
    public boolean identityMenuOut(WindowPage page) {
        return this.menus.isCharacterMenuOutFor(page);
    }

    @Override
    public boolean drawIdentityCard(WindowPage page, int mouseX, int mouseY) {
        LostTalesChatCard.drawForIdentity(this.mc, page, mouseX, mouseY,
                this.screen.width, this.screen.height);
        return true;
    }

    @Override
    public boolean insertText(String token) {
        this.completion.insertToken(token);
        this.screen.leavePage();
        this.inputField.setFocused(true);
        this.screen.syncTypingFocus();
        return true;
    }

    @Override
    public boolean selectWindow(Window window) {
        this.pageActions.selectWindow(window);
        return true;
    }

    @Override
    public boolean selectTab(WindowPage page) {
        this.pageActions.selectChannel(page);
        return true;
    }

    @Override
    public boolean closeTab(WindowPage page) {
        this.pageActions.closeTab(page);
        return true;
    }

    @Override
    public boolean closeWindow(Window window) {
        this.pageActions.closeWindow(window);
        return true;
    }

    @Override
    public void windowsMoved() {
        this.bar.updateInputBounds();
    }

    @Override
    public void addEveryPage(List<MenuWindow.Entry> entries, String filter) {
        ChatMenus.addEveryConversation(this.mc, entries, filter);
    }

    @Override
    public TabMark restorableMark() {
        return ChatMenus.closedMark();
    }

    @Override
    public String newPageTip() {
        int unread = ChatMenus.closedUnreadCount();
        return unread <= 0 ? null : StatCollector.translateToLocalFormatted(
                "gui.losttales.chat.page.restore_unread",
                unread > ClientChatChannelViews.MAX_UNREAD
                        ? ClientChatChannelViews.MAX_UNREAD + "+"
                        : String.valueOf(unread));
    }

    @Override
    public boolean walkSearch(Window window, boolean forward) {
        ChatFrame frame = ChatFrame.of(window);
        if (frame != null) {
            landSearch(frame, ChatSearch.walk(forward, this.mc, frame));
        }
        return true;
    }

    @Override
    public boolean keyOverAll(LostTalesKeyPress press) {
        return this.completion.handleCommandPopupKey(press.key);
    }

    @Override
    public void keyPassing(LostTalesKeyPress press) {
        if (press.key != Keyboard.KEY_TAB) {
            this.completion.onKeyNotTab();
        }
    }

    @Override
    public boolean keyForTypedWindow(LostTalesKeyPress press) {
        if (press.key != Keyboard.KEY_PRIOR && press.key != Keyboard.KEY_NEXT) {
            return false;
        }
        ChatFrame typed = this.bar.activeFrame();
        if (typed != null) {
            scrollHistory(typed, press.key == Keyboard.KEY_PRIOR
                    ? typed.pagePixels() : -typed.pagePixels());
        }
        return true;
    }

    @Override
    public boolean keyShortcut(LostTalesKeyPress press) {
        if (press.key == Keyboard.KEY_ESCAPE
                && (this.composer.isReplying() || this.composer.isEditing())) {
            this.composer.cancelComposing(this.inputField);
            return true;
        }
        return false;
    }

    @Override
    public boolean keyIntoSubWindow(SubWindow front, LostTalesKeyPress press) {
        if ((press.key == Keyboard.KEY_RETURN
                || press.key == Keyboard.KEY_NUMPADENTER)
                && front.content instanceof ChatPickerPanel) {
            ChatPickerPanel picker = (ChatPickerPanel)front.content;
            ChatPickerPanel.Entry found = picker.firstFound();
            if (found != null) {
                choosePickerEntry(picker, found);
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean keyTyped(LostTalesKeyPress press) {
        int keyCode = press.key;
        if (press.isCommand(Keyboard.KEY_W)) {
            if (this.screen.focusedPage() != null) {
                this.screen.closeTab(this.screen.focusedPage());
            } else if (!this.screen.heldByLock(WindowLayout.windowOf(
                    ClientChatChannelState.getSelected()))) {
                this.pageActions.closeMarkedOrActiveTabs();
            }
            return true;
        }
        if (this.completion.handleSuggestionKey(keyCode)) {
            return true;
        }
        // Handled here, not by vanilla, whose single history mixes every page's lines.
        if (keyCode == Keyboard.KEY_UP || keyCode == Keyboard.KEY_DOWN) {
            if (this.inputField.moveRow(keyCode == Keyboard.KEY_UP ? -1 : 1,
                    press.shift)) {
                return true;
            }
            String recalled = ClientChatChannelState.recallSent(
                    ClientChatChannelState.getSelected(),
                    keyCode == Keyboard.KEY_UP ? -1 : 1,
                    this.inputField.getText());
            if (recalled != null) {
                this.inputField.setText(recalled);
                this.inputField.setCursorPositionEnd();
                enforceLimit();
            }
            return true;
        }
        if (this.inputField.getText().length() == 0
                && (keyCode == Keyboard.KEY_TAB || keyCode == Keyboard.KEY_RIGHT
                        || keyCode == Keyboard.KEY_LEFT)) {
            boolean back = keyCode == Keyboard.KEY_LEFT
                    || keyCode == Keyboard.KEY_TAB && press.shift;
            this.screen.walkTabs(WindowLayout.windowOf(
                    ClientChatChannelState.getSelected()), back ? -1 : 1);
            return true;
        }
        if (keyCode == Keyboard.KEY_RETURN
                || keyCode == Keyboard.KEY_NUMPADENTER) {
            if (press.shift && this.inputField.hasRows()) {
                if (this.inputField.takesParagraphs()) {
                    this.inputField.insertParagraph();
                    ClientChatChannelState.markUsed();
                    enforceLimit();
                    this.completion.refreshAfterTyping();
                }
                return true;
            }
            submitInput();
            return true;
        }
        if (keyCode == Keyboard.KEY_TAB) {
            // Handled here, not by vanilla, which would print the candidates as a stray chat line.
            this.completion.completeInput();
            return true;
        }
        if (refusesCharacter(press)) {
            return true;
        }
        this.screen.vanillaKeyTyped(press.character, keyCode);
        ClientChatChannelState.markUsed();
        maybeSpaceTypedShortcode(press.character);
        enforceLimit();
        this.completion.refreshAfterTyping();
        return true;
    }

    @Override
    public WindowHover hoverOverAll(double x, double y) {
        if (!hasField()) {
            return null;
        }
        double barX = x - this.bar.fractionX();
        double barY = y - this.bar.fractionY() - this.bar.entranceOffset();
        ChatInputCompletion.Slot slot = this.completion.slotAt(barX, barY,
                this.bar.inputAnchor(), this.inputField.xPosition);
        if (slot == null) {
            return null;
        }
        ChatHover hover = new ChatHover(slot.row >= 0
                ? ChatHover.Kind.SUGGESTION : ChatHover.Kind.SUGGESTIONS);
        hover.suggestion = slot;
        return hover;
    }

    @Override
    public WindowHover hoverUnderRows(double x, double y) {
        double barX = x - this.bar.fractionX();
        double barY = y - this.bar.fractionY() - this.bar.entranceOffset();
        int barRight = this.bar.inputBarRight();
        ChatFrame active = this.bar.activeFrame();
        boolean liveBar = hasField() && !barFilled() && (active == null
                || !WindowFrame.coveredAbove(active.windowId, x, y));
        ChatFrame otherBar = otherBarAt(x, y, barY);
        if (otherBar != null) {
            ChatHover hover = new ChatHover(ChatHover.Kind.OTHER_BAR);
            hover.frame = otherBar;
            return hover;
        }
        if (liveBar && this.bar.isInsideCharacterButton(barX, barY)) {
            return new ChatHover(ChatHover.Kind.CHARACTER_BUTTON);
        }
        if (liveBar && this.bar.isInsideRangeButton(barX, barY)) {
            return new ChatHover(ChatHover.Kind.RANGE_BUTTON);
        }
        if (liveBar && this.bar.isInsideIndicator(barX, barY, barRight)) {
            return new ChatHover(ChatHover.Kind.INDICATOR);
        }
        if (liveBar && this.bar.isInsideSendButton(barX, barY, barRight)) {
            return new ChatHover(ChatHover.Kind.SEND_BUTTON);
        }
        if (liveBar && this.bar.isInsideToolbarToggle(barX, barY,
                barRight)) {
            return new ChatHover(ChatHover.Kind.TOOLBAR_TOGGLE);
        }
        ChatPickerPanel button = !liveBar ? null
                : this.bar.pickerButtonAt(barX, barY, barRight);
        if (button != null) {
            ChatHover hover = new ChatHover(ChatHover.Kind.PICKER_BUTTON);
            hover.picker = button;
            return hover;
        }
        return null;
    }

    @Override
    public WindowHover hoverInWindows(double x, double y) {
        List<ChatFrame> frames = ChatFrame.drawn();
        for (int index = frames.size() - 1; index >= 0; index--) {
            ChatFrame frame = frames.get(index);
            if (frame.jumpPillContains(x, y)) {
                ChatHover hover = new ChatHover(ChatHover.Kind.JUMP_PILL);
                hover.frame = frame;
                return hover;
            }
            if (frame.contains(x, y)) {
                break;
            }
        }
        if (this.composer.chipContains(x, y)) {
            return new ChatHover(ChatHover.Kind.REPLY_CHIP);
        }
        for (int index = frames.size() - 1; index >= 0; index--) {
            ChatFrame frame = frames.get(index);
            int kind = frame.toolbarKindAt(x, y);
            if (kind >= 0) {
                ChatHover hover = new ChatHover(
                        ChatHover.Kind.MESSAGE_TOOLBAR);
                hover.frame = frame;
                hover.toolbarKind = kind;
                hover.greyedWhy = frame.toolbarWhy(kind);
                return hover;
            }
            if (frame.contains(x, y)) {
                break;
            }
        }
        ChatFrame listed = ChatFrame.drawnAt(x, y);
        if (listed != null && listed.membersShare() >= 1.0F
                && ChatMemberList.edgeContains(listed.members, x, y)) {
            Window listWindow = WindowLayout.window(listed.windowId);
            if (listWindow != null) {
                ChatHover hover = new ChatHover(
                        ChatHover.Kind.MEMBER_LIST_EDGE);
                hover.frame = listed;
                hover.window = listWindow;
                return hover;
            }
        }
        if (listed != null && ChatMemberList.contains(listed.members, x, y)) {
            ChatHover hover = new ChatHover(ChatHover.Kind.MEMBER_LIST);
            hover.frame = listed;
            hover.member = ChatMemberList.memberAt(listed.members, x, y);
            hover.acts = hover.member != null;
            return hover;
        }
        for (int index = frames.size() - 1; index >= 0; index--) {
            ChatFrame frame = frames.get(index);
            if (frame.scrollbarContains(x, y)) {
                ChatHover hover = new ChatHover(ChatHover.Kind.SCROLLBAR);
                hover.frame = frame;
                return hover;
            }
            if (frame.contains(x, y)) {
                break;
            }
        }
        ChatFrame under = ChatFrame.drawnAt(x, y);
        boolean focuses = under != null && bringsForward(under);
        boolean cycles = under != null && under == this.bar.activeFrame()
                && WindowScreen.cycleTargetAt(x, y) != null;
        LostTalesChatOverlayRenderer.Hit hit =
                LostTalesChatOverlayRenderer.hitAt(this.mc, (float)x, (float)y);
        if (hit != null) {
            ChatHover hover = new ChatHover(ChatHover.Kind.LINE);
            hover.line = hit;
            hover.frame = hit.band != null ? hit.band.frame : under;
            hover.person = LostTalesChatCard.locate(this.mc, hit);
            hover.acts = hover.person != null || focuses || cycles
                    || ChatInteractions.isClick(ChatInteractions.actionOf(
                            hit.component, this.mc.gameSettings.chatLinks));
            return hover;
        }
        if (under != null) {
            ChatHover hover = new ChatHover(ChatHover.Kind.WINDOW);
            hover.frame = under;
            hover.acts = focuses || cycles;
            hover.markLineId = under.markLineAt(x, y);
            return hover;
        }
        return null;
    }

    @Override
    public void hovered(WindowHover hover) {
        ChatHover chat = ChatHover.of(hover);
        boolean onToolbar = chat != null
                && chat.is(ChatHover.Kind.MESSAGE_TOOLBAR);
        ChatFrame.noteHoveredControls(
                onToolbar ? chat.chatFrame() : this.menus.toolbarMenuFrame(),
                onToolbar ? chat.toolbarKind
                        : LostTalesChatOverlayRenderer.TOOLBAR_MORE,
                chat != null && chat.is(ChatHover.Kind.JUMP_PILL)
                        ? chat.chatFrame() : null);
        for (ChatFrame frame : ChatFrame.drawn()) {
            frame.members.hovered = chat != null
                    && chat.is(ChatHover.Kind.MEMBER_LIST)
                    && chat.frame == frame ? chat.member : null;
        }
    }

    @Override
    public String tipFor(WindowHover hover) {
        ChatHover chat = ChatHover.of(hover);
        if (chat == null) {
            return null;
        }
        switch (chat.chatKind) {
            case REPLY_CHIP:
                return StatCollector.translateToLocal(
                        "gui.losttales.chat.message.cancel_reply");
            case MESSAGE_TOOLBAR:
                return StatCollector.translateToLocal(
                        toolbarLabelKey(chat.toolbarKind));
            case LINE:
                return chat.line != null
                        && ChatReactionMarker.isAddButton(chat.line.component)
                        ? StatCollector.translateToLocal(
                                "gui.losttales.chat.message.react")
                        : "";
            case WINDOW:
                return chat.markLineId != 0 ? markTip(chat.markLineId) : "";
            case MEMBER_LIST:
                return chat.member != null && chat.frame != null
                        && !chat.chatFrame().members.namesShown
                        ? chat.member.getName() : "";
            case TOOLBAR_TOGGLE:
                return StatCollector.translateToLocal(
                        ChatLayout.isToolbarCollapsed()
                                ? "gui.losttales.chat.toolbar.expand"
                                : "gui.losttales.chat.toolbar.collapse");
            case INDICATOR:
                return StatCollector.translateToLocal(
                        "gui.losttales.window.bar.page");
            case RANGE_BUTTON: {
                ChatSpeechRange range = ChatSpeechRanges.of(
                        ClientChatChannelState.getSelected());
                return ChatRangeButton.tip(range,
                        ClientChatChannelState.rangeBlocks(range));
            }
            default:
                return "";
        }
    }

    private int shadedLine(double x, double y) {
        WindowHover hover = this.screen.hover();
        ChatHover chat = ChatHover.of(hover);
        if (chat == null) {
            if (!hover.is(WindowHover.Kind.NONE)) {
                return this.menus.messageMenuChatLineId();
            }
            int line = hoveredMessageLine((float)x, (float)y);
            return line != 0 ? line : this.menus.messageMenuChatLineId();
        }
        switch (chat.chatKind) {
            case MESSAGE_TOOLBAR:
                if (chat.frame != null
                        && !this.screen.gestures().isDragging()) {
                    return chat.chatFrame().toolbarChatLineId;
                }
                return hoveredMessageLine((float)x, (float)y);
            case LINE:
            case WINDOW:
            case SCROLLBAR:
            case JUMP_PILL: {
                int line = hoveredMessageLine((float)x, (float)y);
                return line != 0 ? line : this.menus.messageMenuChatLineId();
            }
            default:
                return this.menus.messageMenuChatLineId();
        }
    }

    private static boolean isBarControl(WindowHover hover) {
        return ChatHover.is(hover, ChatHover.Kind.CHARACTER_BUTTON)
                || ChatHover.is(hover, ChatHover.Kind.RANGE_BUTTON)
                || ChatHover.is(hover, ChatHover.Kind.INDICATOR)
                || ChatHover.is(hover, ChatHover.Kind.SEND_BUTTON)
                || ChatHover.is(hover, ChatHover.Kind.TOOLBAR_TOGGLE);
    }

    @Override
    public boolean pressSubWindow(WindowHover hover, double x, double y,
                                  int button) {
        ChatHover press = ChatHover.of(hover);
        if (press == null) {
            return false;
        }
        switch (press.chatKind) {
            case PICKER_CELL:
            case PICKER_LABEL:
            case PICKER:
                clickPickerWindow(press, x, y, button);
                return true;
            default:
                return false;
        }
    }

    @Override
    public boolean pressControl(WindowHover hover, double x, double y,
                                int mouseX, int mouseY, int button) {
        ChatHover press = ChatHover.of(hover);
        if (press == null) {
            return false;
        }
        switch (press.chatKind) {
            case MEMBER_LIST_EDGE:
                if (button == 0) {
                    ChatWindowDrags.armMembersResize(this.screen.gestures(),
                            this.pageActions, press.chatFrame(), press.window,
                            WindowPlacement.preciseMouseX(this.mc,
                                    this.screen.width));
                }
                return true;
            case MEMBER_LIST:
                if (press.member != null) {
                    LostTalesChatCard.Target target =
                            LostTalesChatCard.forMember(this.mc,
                                    press.member);
                    if (button == 0) {
                        openCard(target, mouseX, mouseY);
                    } else if (button == 1) {
                        this.menus.openPersonMenu(target, mouseX, mouseY);
                    }
                }
                return true;
            case SUGGESTION:
                if (button == 0) {
                    this.completion.accept(press.suggestion);
                }
                return true;
            case SUGGESTIONS:
                return true;
            case OTHER_BAR:
                if (button == 0) {
                    focusBarOf(press.chatFrame());
                }
                return true;
            case CHARACTER_BUTTON:
                if (button == 0) {
                    this.menus.toggleCharacterMenu(null,
                            characterButtonAnchor());
                    this.screen.syncTypingFocus();
                }
                return true;
            case INDICATOR:
                if (button == 0 || button == 1) {
                    this.screen.walkTabs(WindowLayout.windowOf(
                            ClientChatChannelState.getSelected()),
                            button == 0 ? 1 : -1);
                }
                return true;
            case RANGE_BUTTON:
                if (button == 0 || button == 1) {
                    ChatSpeechRanges.step(ClientChatChannelState.getSelected(),
                            button == 1);
                }
                return true;
            case SEND_BUTTON:
                if (button == 0) {
                    submitInput();
                }
                return true;
            case TOOLBAR_TOGGLE:
                if (button == 0) {
                    ChatLayout.setToolbarCollapsed(
                            !ChatLayout.isToolbarCollapsed());
                }
                return true;
            case PICKER_BUTTON:
                if (button == 0) {
                    togglePicker(press.picker);
                }
                return true;
            default:
                return false;
        }
    }

    @Override
    public void pressWindows(WindowHover hover, double x, double y,
                             int mouseX, int mouseY, int button) {
        ChatHover press = ChatHover.of(hover);
        int adjustedMouseY = mouseY - Math.round(this.bar.entranceOffset());
        if (button == 0 && press != null) {
            switch (press.chatKind) {
                case JUMP_PILL:
                    ClientChatChannelViews.scrollHome(press.chatFrame().view);
                    return;
                case REPLY_CHIP:
                    this.composer.cancelComposing(this.inputField);
                    return;
                case MESSAGE_TOOLBAR:
                    clickMessageToolbar(press);
                    return;
                case SCROLLBAR:
                    if (ChatWindowDrags.grabScrollbar(this.screen.gestures(),
                            x, y)) {
                        return;
                    }
                    break;
                default:
                    break;
            }
        }
        if (button == 1) {
            LostTalesChatCard.Found person = press != null
                    && press.is(ChatHover.Kind.LINE) ? press.person : null;
            if (person != null) {
                if (this.menus.openPersonMenu(person.target, mouseX, mouseY)) {
                    return;
                }
            } else if (this.menus.openMessageMenu(mouseX, mouseY)) {
                return;
            }
        }
        if (button == 0) {
            ChatFrame frame = ChatFrame.drawnAt(x, y);
            Window window = frame == null ? null
                    : WindowLayout.window(frame.windowId);
            boolean alreadyInFront = frame != null
                    && frame == this.bar.activeFrame();
            if (window != null) {
                WindowLayout.raise(window.getId());
                this.pageActions.selectWindow(window);
            }
            if (clickLines(press, mouseX, adjustedMouseY, button)) {
                return;
            }
            if (alreadyInFront) {
                this.screen.cycleWindowsAt(x, y);
            }
            return;
        }
        clickLines(press, mouseX, adjustedMouseY, button);
    }

    private boolean clickLines(ChatHover press, int mouseX,
                               int adjustedMouseY, int button) {
        if (button == 0 && press != null && press.is(ChatHover.Kind.LINE)) {
            if (jumpToQuotedMessage(press.line)
                    || handleComponentClick(press.line)) {
                return true;
            }
        }
        // GuiChat's own click handling uses GuiNewChat's 9px rows, which don't match ours, so only
        // the input field gets the vanilla click.
        this.inputField.mouseClicked(mouseX, adjustedMouseY, button);
        return false;
    }

    @Override
    public boolean wheel(WindowHover under, double x, double y, int lines) {
        int wheelPixels = WheelStep.pixels(lines,
                LostTalesChatOverlayRenderer.LINE_HEIGHT);
        ChatHover chat = ChatHover.of(under);
        if (chat != null && chat.is(ChatHover.Kind.MEMBER_LIST)
                && chat.frame != null) {
            ChatMemberList.scrollBy(chat.chatFrame().members, -wheelPixels);
            return true;
        }
        ChatFrame frame = ChatFrame.drawnAt(x, y);
        if (frame == null) {
            frame = this.bar.activeFrame();
        }
        if (frame != null) {
            scrollHistory(frame, wheelPixels);
        }
        return true;
    }

    @Override
    public void beginFrame() {
        ClientChatChannelState.ensureAvailable();
        this.pageActions.syncSelection();
        this.bar.refreshPickers();
    }

    @Override
    public void beforeHover() {
        long reactTo = this.menus.takeReactionTarget();
        ConversationPage reactFrom = this.menus.takeReactionCopy();
        if (reactTo != ChatMessageIds.NONE) {
            openReactionPicker(reactTo, reactFrom);
        }
        ClientChatChannelViews.setScrollEasingSuppressed(
                this.screen.gestures().isResizing());
    }

    @Override
    public void beforeWindows(double pointerX, double pointerY) {
        ChatFrame live = this.bar.activeFrame();
        this.liveWindowId = live == null ? null : live.windowId;
        if (live != null) {
            live.growBar(this.bar.growthWanted());
        }
        ChatHover chat = ChatHover.of(this.screen.hover());
        LostTalesChatPresentation.beginFrame();
        LostTalesChatPresentation.setHoveredLine(shadedLine(pointerX,
                pointerY));
        boolean onLine = chat != null && chat.is(ChatHover.Kind.LINE);
        LostTalesChatOverlayRenderer.Hit line = onLine ? chat.line : null;
        LostTalesChatCard.Found person = onLine ? chat.person : null;
        LostTalesChatPresentation.setHoveredComponent(
                line == null ? null : line.line,
                line == null ? -1 : line.index,
                line == null ? null : line.component);
        LostTalesChatPresentation.setHoveredSenderRow(
                person != null && person.sender ? person.row : null);
        ChatWindowDrags.markScrollbarsWanted(this.screen.gestures(),
                pointerX, pointerY);
    }

    @Override
    public boolean drawWindow(Window window,
                              LostTalesGuiAnimationSample shown) {
        ChatSearch.drawingIn(window.getId());
        try {
            LostTalesChatOverlayRenderer.drawWindowForScreen(this.mc, window,
                    this.screen.width, this.screen.height, shown);
        } finally {
            ChatSearch.drawingIn(null);
        }
        return true;
    }

    @Override
    public void drawBeside(Window window, WindowFrame frame, WindowPage page,
                           LostTalesUiHitBox box,
                           LostTalesGuiAnimationSample shown) {
        ConversationPage view = ConversationPage.from(page);
        if (view != null) {
            LostTalesChatOverlayRenderer.drawBeside(this.mc, window, view, box, shown);
        }
    }

    @Override
    public void scrollBeside(WindowFrame frame, int lines) {
        ChatFrame chat = frame == null ? null : ChatFrame.find(frame.windowId);
        if (chat != null) {
            scrollHistory(chat.besideFrame(), WheelStep.pixels(lines,
                    LostTalesChatOverlayRenderer.LINE_HEIGHT));
        }
    }

    @Override
    public void searchWindow(Window window, WindowFrame frame) {
        landSearch((ChatFrame)frame, ChatSearch.scan(this.mc,
                (ChatFrame)frame));
    }

    @Override
    public void drawWindowFoot(Window window, WindowFrame frame,
                               LostTalesGuiAnimationSample shown,
                               int mouseX, int mouseY) {
        ChatFrame chatFrame = (ChatFrame)frame;
        drawTypingLine(window, chatFrame, shown, mouseX, mouseY);
        WindowDrawing.drawBottomRule(this.mc, frame, shown);
        WindowDrawing.drawFrameEdges(this.mc, frame, shown);
        if (!window.getId().equals(this.liveWindowId)) {
            this.bar.drawRestingBar(chatFrame, window);
        }
    }

    @Override
    public void afterWindows() {
        landPendingJump();
        this.bar.updateInputBounds();
    }

    @Override
    public boolean reopen(SubWindowPlaces.Reopening open) {
        if (open.kind == ChatSubWindows.CARD) {
            if (open.state instanceof LostTalesChatCard.Target) {
                this.screen.subWindows().reopen(open, new ChatPersonCard(
                        (LostTalesChatCard.Target)open.state));
            }
            return true;
        }
        if (open.kind == ChatSubWindows.REACTIONS) {
            if (open.state instanceof Long
                    && LostTalesConfig.enableChatEmojis) {
                this.screen.subWindows().reopen(open,
                        this.bar.reactionPicker());
                this.bar.reactionPicker().aimAt(
                        ((Long)open.state).longValue(),
                        ClientChatChannelState.getSelected());
            }
            return true;
        }
        ChatPickerPanel picker = this.bar.pickerOf(open.kind);
        if (picker == null) {
            return false;
        }
        if (this.bar.isPickerShown(picker)) {
            this.screen.subWindows().reopen(open, picker);
        }
        return true;
    }

    @Override
    public void drawUnderSubWindows(boolean empty, boolean typing,
                                    double pointerX, double pointerY) {
        if (empty || !typing) {
            this.bar.drawNotice();
        }
    }

    @Override
    public void drawLiveBar(double pointerX, double pointerY) {
        WindowHover hover = this.screen.hover();
        ChatFrame barFrame = this.bar.activeFrame();
        if (barFrame != null && barFrame.contentShare() >= 1.0F) {
            return;
        }
        int barRight = this.bar.inputBarRight();
        float entrance = this.bar.entranceOffset();
        double barX = pointerX - this.bar.fractionX();
        double barY = pointerY - this.bar.fractionY() - entrance;
        boolean onControl = isBarControl(hover);
        boolean onPicker = ChatHover.is(hover, ChatHover.Kind.PICKER_BUTTON);
        double controlX = onControl ? barX : WindowHover.AWAY;
        double controlY = onControl ? barY : WindowHover.AWAY;
        LostTalesUiHitBox filled = WindowDrawing.filledCut(barFrame);
        boolean cut = filled != null
                && LostTalesUiClip.beginOuter(this.mc, filled);
        GL11.glPushMatrix();
        ChatInputBar.beginFade(barFrame == null ? 1.0F
                : barFrame.shownShare());
        try {
            GL11.glTranslatef(this.bar.fractionX(),
                    this.bar.fractionY() + entrance, 0.0F);
            this.bar.drawBar(barRight);
            this.bar.drawCharacterSelectionButton(controlX, controlY,
                    this.menus.isCharacterMenuOutFor(
                            ClientChatChannelState.getSelected()));
            this.bar.drawRangeButton(controlX, controlY);
            this.bar.drawIndicator(barRight, controlX, controlY);
            this.bar.drawToolbarToggle(barRight, controlX, controlY);
            this.bar.drawPickerButtons(barRight,
                    onPicker ? barX : WindowHover.AWAY,
                    onPicker ? barY : WindowHover.AWAY);
            this.bar.drawDividers(barRight);
            this.bar.drawSendButton(barRight, controlX, controlY);
            this.bar.drawCounter(barRight);
        } finally {
            ChatInputBar.endFade();
            GL11.glPopMatrix();
            LostTalesUiClip.endOuter(cut);
        }
    }

    private boolean barFilled() {
        ChatFrame frame = this.bar.activeFrame();
        return frame != null && frame.isFilledByPage();
    }

    @Override
    public void drawOverSubWindows(boolean typing, double pointerX,
                                   double pointerY, int mouseX, int mouseY) {
        if (!typing || barFilled()) {
            return;
        }
        WindowHover hover = this.screen.hover();
        float entrance = this.bar.entranceOffset();
        double barX = pointerX - this.bar.fractionX();
        double barY = pointerY - this.bar.fractionY() - entrance;
        boolean onList = ChatHover.is(hover, ChatHover.Kind.SUGGESTION)
                || ChatHover.is(hover, ChatHover.Kind.SUGGESTIONS);
        ChatFrame barFrame = this.bar.activeFrame();
        GL11.glPushMatrix();
        ChatInputBar.beginFade(barFrame == null ? 1.0F
                : barFrame.shownShare());
        try {
            GL11.glTranslatef(this.bar.fractionX(),
                    this.bar.fractionY() + entrance, 0.0F);
            this.completion.draw(this.bar.inputAnchor(),
                    this.inputField.xPosition,
                    onList ? barX : WindowHover.AWAY,
                    onList ? barY : WindowHover.AWAY);
        } finally {
            ChatInputBar.endFade();
            GL11.glPopMatrix();
        }
        ChatHover chat = ChatHover.of(hover);
        drawChatLineHover(chat != null && chat.is(ChatHover.Kind.LINE)
                ? chat.line : null, mouseX, mouseY);
        this.bar.drawNotice();
        if (ChatHover.is(hover, ChatHover.Kind.CHARACTER_BUTTON)
                && !this.menus.isCharacterMenuOutFor(
                        ClientChatChannelState.getSelected())) {
            LostTalesChatCard.drawForIdentity(this.mc,
                    ClientChatChannelState.getSelected(), mouseX, mouseY,
                    this.screen.width, this.screen.height);
        }
    }

    @Override
    public boolean serverCompletions(String[] completions) {
        this.completion.onServerCompletions(completions);
        return true;
    }

    @Override
    public boolean send(String text) {
        String message = ChatInputRules.isCommand(text)
                && !ChatInputRules.isActionCommand(text)
                && !ChatInputRules.isWhisperCommand(text)
                ? ChatMessageValidator.oneLine(text).trim()
                : ChatMessageValidator.paragraphs(text);
        this.sent = true;
        ClientChatChannelState.setDraft("");
        ConversationPage page = ClientChatChannelState.getSelected();
        if (page != null && ChatInputRules.isAction(message, page.getChannel())) {
            String words = ChatInputRules.actionWords(message);
            if (words.length() == 0 || !ChatAction.isValid(words)
                    || !ClientChatChannelState.canSend(page)) {
                return true;
            }
            ClientChatChannelState.recordSent(page, message);
            this.outbox.sendAction(page, words);
            return true;
        }
        if (ChatInputRules.isCommand(message)) {
            ClientChatChannelState.recordSent(page, message);
            if (ChatInputRules.isWhisperCommand(message)) {
                sendWhisperCommand(message);
                return true;
            }
            this.mc.thePlayer.sendChatMessage(message);
            return true;
        }
        if (message.length() == 0
                || !ChatMessageValidator.isValid(message)
                || !ClientChatChannelState.canSend(page)) {
            return true;
        }
        ClientChatChannelState.recordSent(page, message);
        this.outbox.sendMessage(page, message);
        return true;
    }

    @Override
    public boolean confirmClicked(boolean result, int id) {
        if (id != 0) {
            return false;
        }
        if (result && this.clickedLinkUri != null) {
            browseTo(this.clickedLinkUri);
        }
        this.clickedLinkUri = null;
        this.mc.displayGuiScreen(this.screen);
        return true;
    }

    private static List<ConversationPage> pagesShowingMembers() {
        List<ConversationPage> fronts = new ArrayList<ConversationPage>();
        List<ConversationPage> rest = new ArrayList<ConversationPage>();
        for (Window window : WindowLayout.windows()) {
            ConversationPage front = ConversationPage.frontOf(window);
            if (front != null && !ChatLayout.isMembersHidden(front)) {
                fronts.add(front);
            }
            for (WindowPage each : ChatFrame.visibleTabs(window)) {
                ConversationPage page = ConversationPage.from(each);
                if (page != null && !page.equals(front)
                        && !ChatLayout.isMembersHidden(page)) {
                    rest.add(page);
                }
            }
        }
        fronts.addAll(rest);
        return fronts;
    }

    private void syncChatIdentity() {
        ConversationPage selected = ClientChatChannelState.getSelected();
        String copy = selected == null ? "" : ConversationPage.row(selected).id();
        String identity = ClientChatIdentities.viewIdentityKey(selected);
        boolean sameCopy = copy.equals(this.composingCopy);
        if (sameCopy && identity.equals(this.composingIdentityKey)) { return; }
        this.composingCopy = copy;
        this.composingIdentityKey = identity;
        if (!sameCopy) { return; }
        this.outbox.stopTyping();
        this.composer.cancelComposing(this.inputField);
        ClientChatIdentitySelection.update();
        this.pageActions.syncSelection();
    }

    private void drawTypingLine(Window window, ChatFrame frame,
                                LostTalesGuiAnimationSample opening,
                                int mouseX, int mouseY) {
        if (this.composer.drawChip(this.fontRendererObj, window, frame,
                opening, mouseX, mouseY)
                || !LostTalesConfig.showChatTypingIndicators) {
            return;
        }
        ConversationPage front = ConversationPage.from(ChatFrame.activeTab(window,
                ChatFrame.visibleTabs(window)));
        List<String> names = ClientChatTypingState.namesTyping(front);
        if (names.isEmpty()) {
            return;
        }
        float presence = 1.0F - (float)Math.min(1.0D,
                Math.max(0.0D, frame.renderedScrollLines));
        int alpha = Math.round(255.0F * opening.getOpacity() * presence);
        if (alpha < 4) {
            return;
        }
        ChatTrailingStrip strip = ChatTrailingStrip.of(frame,
                this.fontRendererObj);
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(strip.fractionX, strip.fractionY, 0.0F);
            LostTalesUiSheet bubble = LostTalesUiSheet.SPEECH_BUBBLE;
            bubble.drawWithShadow(strip.x, strip.y + WindowStyle
                    .centredBoxTop(bubble.getHeight()), alpha);
            int textX = strip.x + bubble.getWidth() + TYPING_BUBBLE_GAP;
            ChatTypingLine.draw(this.fontRendererObj,
                    ChatTypingLine.words(names), textX, strip.y,
                    strip.room - (textX - strip.x), alpha, System.nanoTime());
        } finally {
            GL11.glPopMatrix();
        }
    }

    private void submitInput() {
        if (refuseUnsendableMessage()) {
            return;
        }
        String text = this.inputField.getText().trim();
        if (text.length() > 0) {
            ConversationPage typedIn = ClientChatChannelState.getSelected();
            if (ChatInputRules.isServerCommand(text,
                    typedIn == null ? null : typedIn.getChannel())) {
                sendCommand(text);
            } else {
                send(text);
            }
            ClientChatChannelViews.dismissDivider(typedIn);
        }
        this.inputField.setText("");
        this.sent = false;
        ClientChatChannelState.setDraft("");
        ClientChatChannelState.endSentBrowse();
        this.outbox.stopTyping();
    }

    private void maybeSpaceTypedShortcode(char typedChar) {
        if (typedChar != ':' || !LostTalesConfig.enableChatEmojis
                || isCommand()) {
            return;
        }
        if (ChatInputRules.shortcodeJustClosed(this.inputField.getText(),
                this.inputField.getCursorPosition())) {
            this.inputField.writeText(" ");
        }
    }

    private void sendCommand(String typed) {
        String command = ChatMessageValidator.oneLine(typed).trim();
        ConversationPage selected = ClientChatChannelState.getSelected();
        ConversationPage typedIn = selected == null ? null : selected.conversation();
        LostTalesChatPresentation.expectCommandOutput(typedIn);
        LostTalesChatPresentation.echoCommand(typedIn, command);
        // The page goes ahead of the command on the same connection, so the console knows where it
        // was typed.
        if (typedIn != null) {
            try {
                LostTalesNetworkHandler.CHANNEL.sendToServer(
                        new LostTalesChatCommandContextPacket(typedIn.id()));
            } catch (IllegalArgumentException unsendable) {
                // The packet can't carry this page id, so the command goes out without one.
            }
        }
        send(command);
    }

    private boolean isCommand() {
        return ChatInputRules.isCommand(this.inputField.getText());
    }

    private boolean refusesCharacter(LostTalesKeyPress press) {
        if (isCommand() || !press.types
                || !ChatAllowedCharacters.isAllowedCharacter(press.character)
                || this.inputField.getSelectedText().length() > 0) {
            return false;
        }
        return ChatInputRules.atMessageLimit(this.inputField.getText());
    }

    private void enforceLimit() {
        String text = this.inputField.getText();
        String trimmed = ChatInputRules.trimToLimit(text);
        if (!trimmed.equals(text)) {
            this.inputField.setText(trimmed);
            this.inputField.setCursorPositionEnd();
        }
    }

    // Vanilla closes the screen on Enter, which would lose a message that can't go out. Refusing
    // here keeps the text.
    private boolean refuseUnsendableMessage() {
        String message = this.inputField.getText().trim();
        ConversationPage selected = ClientChatChannelState.getSelected();
        if (selected != null
                && ChatInputRules.isAction(message, selected.getChannel())) {
            message = ChatInputRules.actionWords(message);
            if (message.length() == 0) {
                showNotice(StatCollector.translateToLocal(
                        "gui.losttales.chat.action.empty"));
                return true;
            }
        } else if (message.length() == 0
                || ChatInputRules.isCommand(message)) {
            return false;
        }
        if (!ClientChatChannelState.canSend(
                ClientChatChannelState.getSelected())) {
            showNotice(StatCollector.translateToLocal(
                    "gui.losttales.chat.send_refused"));
            return true;
        }
        if (ChatMessageValidator.isValid(message)) {
            return false;
        }
        showNotice(StatCollector.translateToLocalFormatted(
                "gui.losttales.chat.too_long",
                Integer.valueOf(ChatMessageValidator.visibleLength(message)),
                Integer.valueOf(ChatMessageValidator.MAX_CHARACTERS)));
        return true;
    }

    private void sendWhisperCommand(String command) {
        String[] parts = ChatInputRules.whisperParts(command);
        if (parts.length < 2 || parts[1].length() == 0) {
            showNotice(StatCollector.translateToLocal(
                    "gui.losttales.chat.whisper.name_required"));
            return;
        }
        ConversationPage page = this.pageActions.openWhisperPage(parts[1]);
        if (page != null) {
            this.outbox.sendWhisper(page, parts.length > 2
                    ? parts[2].trim() : "");
        }
    }

    private static void scrollHistory(ChatFrame frame, double pixels) {
        if (frame.view == null) {
            return;
        }
        int rows = frame.contentRows();
        double roomLines = frame.roomLines();
        double current = ClientChatChannelViews.getScroll(frame.view, rows,
                roomLines);
        ClientChatChannelViews.scrollTo(frame.view,
                frame.rowsAfterScrolling(current, pixels), rows, roomLines);
    }

    private static void landSearch(ChatFrame frame, int chatLineId) {
        if (chatLineId == 0) {
            return;
        }
        int index = firstRowOf(frame.lines, chatLineId);
        if (index >= 0) {
            landOn(frame, index, chatLineId);
        }
    }

    private static String toolbarLabelKey(int kind) {
        switch (kind) {
            case LostTalesChatOverlayRenderer.TOOLBAR_REACT:
                return "gui.losttales.chat.message.react";
            case LostTalesChatOverlayRenderer.TOOLBAR_REPLY:
                return "gui.losttales.chat.message.reply";
            case LostTalesChatOverlayRenderer.TOOLBAR_FORWARD:
                return "gui.losttales.chat.message.forward";
            case LostTalesChatOverlayRenderer.TOOLBAR_LINK:
                return "gui.losttales.chat.message.copy_link";
            case LostTalesChatOverlayRenderer.TOOLBAR_MORE:
                return "gui.losttales.chat.message.more";
            default:
                return "gui.losttales.chat.message.copy";
        }
    }

    private static String markTip(int chatLineId) {
        ChatDeliveryMark.State state =
                ClientChatDeliveryMarks.stateOf(chatLineId);
        if (state == ChatDeliveryMark.State.NONE) {
            return "";
        }
        String tip = StatCollector.translateToLocal(state.langKey());
        String why = ClientChatDeliveryMarks.reasonOf(chatLineId).langKey();
        return why.length() == 0 ? tip
                : tip + " " + StatCollector.translateToLocal(why);
    }

    private static boolean bringsForward(ChatFrame frame) {
        Window window = WindowLayout.window(frame.windowId);
        WindowPage front = window == null ? null
                : ChatFrame.activeTab(window,
                        ChatFrame.visibleTabs(window));
        return front != null
                && !front.equals(ClientChatChannelState.getSelected());
    }

    private ChatFrame otherBarAt(double x, double y, double barY) {
        ChatFrame active = this.bar.activeFrame();
        List<ChatFrame> frames = ChatFrame.drawn();
        for (int index = frames.size() - 1; index >= 0; index--) {
            ChatFrame frame = frames.get(index);
            if (frame == active || frame.page != null
                    || frame.isFilledByPage()) {
                continue;
            }
            double top = frame.barTop();
            double left = frame.barLeft();
            if (x >= left && x < left + (frame.boxRight - frame.boxLeft)
                    && barY >= top
                    && barY < top + WindowPlacement.BAR_STRIP_HEIGHT) {
                return WindowFrame.coveredAbove(frame.windowId, x, y)
                        ? null : frame;
            }
        }
        return null;
    }

    private void focusBarOf(ChatFrame frame) {
        Window window = WindowLayout.window(frame.windowId);
        WindowPage front = window == null ? null
                : ChatFrame.activeTab(window,
                        ChatFrame.visibleTabs(window));
        if (front != null) {
            this.pageActions.selectChannel(front);
        }
    }

    private void drawChatLineHover(LostTalesChatOverlayRenderer.Hit hovered,
                                   int drawMouseX, int drawMouseY) {
        if (hovered == null || ChatInteractions.actionOf(hovered.component,
                this.mc.gameSettings.chatLinks)
                == ChatInteractions.Action.PERSON) {
            return;
        }
        ChatReactionMarker.Data chip =
                ChatReactionMarker.decode(hovered.component);
        if (chip != null) {
            drawReactionTooltip(chip, copyOf(hovered), drawMouseX, drawMouseY);
            return;
        }
        ChatShowcaseMarker.Data share =
                ChatShowcaseMarker.decode(hovered.component);
        if (share != null) {
            drawShareTooltip(share, drawMouseX, drawMouseY);
            return;
        }
        if (hovered.component.getChatStyle().getChatHoverEvent() != null) {
            drawHoverEvent(hovered.component.getChatStyle()
                    .getChatHoverEvent(), drawMouseX, drawMouseY);
            GL11.glDisable(GL11.GL_LIGHTING);
        }
    }

    private void drawShareTooltip(ChatShowcaseMarker.Data share,
                                  int mouseX, int mouseY) {
        if (share.kind == ChatShareKind.ITEM) {
            ItemStack stack = ClientChatShowcaseStore.getItem(share.showcaseId);
            if (stack != null) {
                this.screen.drawItemTooltip(stack, mouseX, mouseY);
                GL11.glDisable(GL11.GL_LIGHTING);
            }
            return;
        }
        if (share.kind == ChatShareKind.QUEST) {
            ClientChatShowcaseStore.Quest quest =
                    ClientChatShowcaseStore.getQuest(share.showcaseId);
            if (quest == null) return;
            List<String> lines = new ArrayList<String>(6);
            lines.add(EnumChatFormatting.GOLD + quest.title);
            if (quest.category.length() > 0) {
                lines.add(EnumChatFormatting.ITALIC
                        + ClientQuestCatalog.categoryName(quest.category));
            }
            if (quest.objective.length() > 0) lines.add(quest.objective);
            if (quest.reward.length() > 0) {
                lines.add(EnumChatFormatting.GRAY + StatCollector.translateToLocalFormatted(
                        "gui.losttales.chat.quest.rewards", quest.reward));
            }
            lines.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal(
                    quest.joinable ? "gui.losttales.chat.quest.join"
                            : "gui.losttales.chat.quest.view_only"));
            LostTalesChatCard.drawTextCard(this.mc, lines, mouseX, mouseY,
                    this.screen.width, this.screen.height);
            GL11.glDisable(GL11.GL_LIGHTING);
            return;
        }
        ClientChatShowcaseStore.Marker marker =
                ClientChatShowcaseStore.getMarker(share.showcaseId);
        if (marker == null) {
            return;
        }
        List<String> lines = new ArrayList<String>(4);
        lines.add(marker.name);
        lines.add(EnumChatFormatting.ITALIC + StatCollector.translateToLocal(
                "gui.losttales.chat.marker.category"));
        lines.add("X " + Math.round(marker.x) + "   Z " + Math.round(marker.z));
        lines.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal(
                "gui.losttales.chat.marker.open"));
        LostTalesChatCard.drawTextCard(this.mc, lines, mouseX, mouseY,
                this.screen.width, this.screen.height);
        GL11.glDisable(GL11.GL_LIGHTING);
    }

    private void drawHoverEvent(HoverEvent hoverEvent,
                                        int mouseX, int mouseY) {
        if (hoverEvent.getAction() == HoverEvent.Action.SHOW_ITEM) {
            ItemStack stack = null;
            try {
                NBTBase nbt = JsonToNBT.func_150315_a(
                        hoverEvent.getValue().getUnformattedText());
                if (nbt instanceof NBTTagCompound) {
                    stack = ItemStack.loadItemStackFromNBT(
                            (NBTTagCompound)nbt);
                }
            } catch (NBTException ignored) {
            }
            if (stack != null) {
                this.screen.drawItemTooltip(stack, mouseX, mouseY);
            } else {
                LostTalesChatCard.drawTextCard(this.mc, Collections.singletonList(
                        EnumChatFormatting.RED + StatCollector.translateToLocal(
                                "gui.losttales.chat.hover.invalid_item")),
                        mouseX, mouseY, this.screen.width, this.screen.height);
            }
        } else if (hoverEvent.getAction() == HoverEvent.Action.SHOW_TEXT) {
            LostTalesChatCard.drawTextCard(this.mc, Splitter.on("\n").splitToList(
                    hoverEvent.getValue().getFormattedText()),
                    mouseX, mouseY, this.screen.width, this.screen.height);
        } else if (hoverEvent.getAction()
                == HoverEvent.Action.SHOW_ACHIEVEMENT) {
            StatBase stat = StatList.func_151177_a(
                    hoverEvent.getValue().getUnformattedText());
            if (stat != null) {
                IChatComponent title = stat.func_150951_e();
                ChatComponentTranslation type =
                        new ChatComponentTranslation("stats.tooltip.type."
                                + (stat.isAchievement()
                                        ? "achievement" : "statistic"));
                type.getChatStyle().setItalic(Boolean.TRUE);
                String description = stat instanceof Achievement
                        ? ((Achievement)stat).getDescription() : null;
                ArrayList<String> lines = Lists.newArrayList(
                        title.getFormattedText(),
                        type.getFormattedText());
                if (description != null) {
                    @SuppressWarnings("unchecked")
                    List<String> wrapped = this.fontRendererObj
                            .listFormattedStringToWidth(description, 150);
                    lines.addAll(wrapped);
                }
                LostTalesChatCard.drawTextCard(this.mc, lines, mouseX, mouseY,
                        this.screen.width, this.screen.height);
            } else {
                LostTalesChatCard.drawTextCard(this.mc, Collections.singletonList(
                        EnumChatFormatting.RED + StatCollector.translateToLocal(
                                "gui.losttales.chat.hover.invalid_statistic")),
                        mouseX, mouseY, this.screen.width, this.screen.height);
            }
        }
    }

    private void clickPickerWindow(ChatHover press, double x, double y,
                                   int button) {
        SubWindow window = press.subWindow;
        ChatPickerPanel picker = press.picker;
        LostTalesUiHitBox box = window.wholeContentBox();
        double pickerX = x - window.fractionX;
        double pickerY = y - window.fractionY;
        if (picker.mouseClicked(box, (int)Math.floor(pickerX),
                (int)Math.floor(pickerY), pickerX, pickerY, button)) {
            return;
        }
        ChatPickerPanel.Entry entry = press.pickerEntry;
        if (button == 0 && entry != null) {
            choosePickerEntry(picker, entry);
        } else if (button == 1 && picker instanceof ChatEmojiPicker) {
            ((ChatEmojiPicker)picker).toggleFavoriteAt(box, pickerX, pickerY);
        } else if (button == 1 && picker == this.bar.markerPicker()) {
            this.bar.markerPicker().toggleFavoriteAt(box, pickerX, pickerY);
        }
    }

    private void choosePickerEntry(ChatPickerPanel picker,
                                   ChatPickerPanel.Entry entry) {
        if (picker == this.bar.reactionPicker()) {
            long target = this.bar.reactionPicker().reactionTarget();
            if (target != ChatMessageIds.NONE) {
                ChatEmoji emoji = (ChatEmoji)entry.value;
                sendReaction(this.bar.reactionPicker().reactionCopy(), target,
                        emoji, true);
                ChatEmojiUsageStore.recordUse(emoji);
            }
        } else {
            this.completion.insertToken(picker.insertionText(entry));
            picker.releaseKeys();
            this.inputField.setFocused(true);
        }
        if (!GuiScreen.isShiftKeyDown()) {
            this.screen.subWindows().close(this.screen.subWindows().find(
                    this.bar.kindOf(picker), ""));
            this.screen.syncTypingFocus();
        }
    }

    private void togglePicker(ChatPickerPanel picker) {
        this.screen.subWindows().toggle(this.bar.kindOf(picker), "", picker,
                typedWindowId(), this.bar.firstPickerBox(picker));
        this.screen.syncTypingFocus();
    }

    private void openCard(LostTalesChatCard.Target target, int mouseX,
                          int mouseY) {
        if (target == null) {
            return;
        }
        ChatPersonCard card = new ChatPersonCard(target);
        int width = card.naturalWidth();
        int height = card.naturalHeight(width) + SubWindow.STRIP_HEIGHT;
        int x = LostTalesChatCard.cardX(mouseX, width, this.screen.width);
        int y = LostTalesChatCard.cardY(mouseY, height, this.screen.height);
        this.screen.subWindows().toggle(ChatSubWindows.CARD, target.key(), card,
                windowIdAt(mouseX, mouseY),
                new LostTalesUiHitBox(x, y + SubWindow.STRIP_HEIGHT,
                        width, height - SubWindow.STRIP_HEIGHT));
    }

    private boolean clickMessageToolbar(ChatHover press) {
        ChatFrame frame = press.chatFrame();
        if (frame == null || press.toolbarKind < 0) {
            return false;
        }
        if (frame.toolbarWhy(press.toolbarKind).length() > 0) {
            return true;
        }
        int chatLineId = frame.toolbarChatLineId;
        String copied = null;
        switch (press.toolbarKind) {
            case LostTalesChatOverlayRenderer.TOOLBAR_REACT:
                openReactionPicker(ClientChatMessageIds.messageIdOf(chatLineId),
                        frame.view);
                break;
            case LostTalesChatOverlayRenderer.TOOLBAR_REPLY:
                replyToLine(frame, chatLineId);
                break;
            case LostTalesChatOverlayRenderer.TOOLBAR_FORWARD: {
                float cellLeft = frame.toolbarCellLeft(press.toolbarKind);
                this.menus.toggleForward(
                        ClientChatMessageIds.messageIdOf(chatLineId),
                        SubWindowAnchor.inward((int)Math.floor(cellLeft),
                                (int)Math.floor(frame.toolbarTop),
                                (int)Math.ceil(cellLeft
                                        + frame.toolbarCellWidth),
                                (int)Math.ceil(frame.toolbarBottom),
                                frame, this.screen.width, this.screen.height));
                break;
            }
            case LostTalesChatOverlayRenderer.TOOLBAR_LINK:
                copied = ChatMenus.messageLinkFor(chatLineId);
                break;
            case LostTalesChatOverlayRenderer.TOOLBAR_MORE: {
                float cellLeft = frame.toolbarCellLeft(press.toolbarKind);
                this.menus.toggleToolbarMessageMenu(frame, chatLineId,
                        firstRowOf(frame.lines, chatLineId),
                        SubWindowAnchor.inward((int)Math.floor(cellLeft),
                                (int)Math.floor(frame.toolbarTop),
                                (int)Math.ceil(cellLeft
                                        + frame.toolbarCellWidth),
                                (int)Math.ceil(frame.toolbarBottom),
                                frame, this.screen.width, this.screen.height));
                break;
            }
            default:
                copied = messageTextOf(frame, chatLineId);
                break;
        }
        if (copied != null && LostTalesChatClipboard.copy(copied)) {
            showNotice(StatCollector.translateToLocal(
                    "gui.losttales.chat.copied"));
        }
        return true;
    }

    private static String messageTextOf(ChatFrame frame,
                                        int chatLineId) {
        int index = firstRowOf(frame.lines, chatLineId);
        return index < 0 ? ""
                : LostTalesChatClipboard.messageTextOf(frame.lines, index);
    }

    private static int firstRowOf(List<ChatLine> lines, int chatLineId) {
        if (lines == null) {
            return -1;
        }
        for (int index = 0; index < lines.size(); index++) {
            if (lines.get(index) != null
                    && lines.get(index).getChatLineID() == chatLineId) {
                return index;
            }
        }
        return -1;
    }

    private void replyToLine(ChatFrame frame, int chatLineId) {
        ConversationPage page = ClientChatChannelViews.pageOf(chatLineId);
        if (!LostTalesChatPresentation.isRepliable(chatLineId)
                || page == null) {
            return;
        }
        long id = ClientChatMessageIds.messageIdOf(chatLineId);
        String name = "";
        String excerpt = "";
        int index = firstRowOf(frame.lines, chatLineId);
        if (index >= 0) {
            name = ChatMenus.messageAccount(frame.lines, index,
                    chatLineId);
            excerpt = LostTalesChatClipboard.messageTextOf(frame.lines,
                    index);
        }
        ClientChatMessages.Remembered remembered = ClientChatMessages.get(id);
        if (remembered != null) {
            name = remembered.packet.getIdentityName();
        }
        if (!ChatMessageIds.isServerId(id)) {
            name = LostTalesChatPresentation.quoteAuthorFor(name);
        }
        this.pageActions.selectChannel(page);
        this.composer.startReply(page, id, name, excerpt,
                LostTalesChatPresentation.headOfLine(chatLineId));
    }

    private int hoveredMessageLine(float pointerX, float pointerY) {
        if (this.screen.gestures().isDragging()) {
            return 0;
        }
        LostTalesChatOverlayRenderer.Band band =
                LostTalesChatOverlayRenderer.bandAt(this.mc, pointerX,
                        pointerY);
        if (band == null || band.lines == null
                || band.viewIndex >= band.lines.size()
                || band.lines.get(band.viewIndex) == null) {
            return 0;
        }
        return band.lines.get(band.viewIndex).getChatLineID();
    }

    private boolean jumpToQuotedMessage(LostTalesChatOverlayRenderer.Hit hit) {
        if (hit == null || !ChatReplyMarker.isMarker(hit.component)) {
            return false;
        }
        LostTalesChatOverlayRenderer.Band band = hit.band;
        if (band == null || band.lines == null) {
            showNotice(StatCollector.translateToLocal(
                    "gui.losttales.chat.message.gone"));
            return true;
        }
        long messageId = ChatReplyMarker.messageIdOf(hit.component);
        Integer target = messageId == 0L ? null
                : ClientChatMessageIds.chatLineIdOf(messageId);
        if (target == null) {
            target = LostTalesChatPresentation.quotedLineByWords(
                    band.lines, band.viewIndex);
        }
        if (target == null || !jumpToLine(band, target.intValue())) {
            showNotice(StatCollector.translateToLocal(
                    "gui.losttales.chat.message.gone"));
        }
        return true;
    }

    private boolean jumpToLine(LostTalesChatOverlayRenderer.Band band,
                               int chatLineId) {
        int index = firstRowOf(band.lines, chatLineId);
        if (index >= 0) {
            landOn(band.frame, index, chatLineId);
            return true;
        }
        ConversationPage page = ClientChatChannelViews.pageOf(chatLineId);
        if (page == null) {
            return false;
        }
        if (!ChatLayout.isOpen(page)) {
            page = ChatLayout.openHere(page, band.frame.windowId);
            if (page == null) {
                return false;
            }
        }
        this.pageActions.selectChannel(page);
        LostTalesChatPresentation.requestJump(chatLineId);
        return true;
    }

    void jumpFromInbox(int chatLineId) {
        ConversationPage page = ClientChatChannelViews.pageOf(chatLineId);
        if (page != null) {
            page = ChatLayout.openReader(page,
                    LostTalesChatPresentation.windowIdOfSelection(), true);
        }
        WindowScreen screen = WindowScreen.current();
        if (page == null || screen == null) {
            showNotice(StatCollector.translateToLocal(
                    "gui.losttales.chat.message.gone"));
            return;
        }
        screen.jumpToTab(page);
        LostTalesChatPresentation.requestJump(chatLineId);
    }

    private static void landOn(ChatFrame frame, int index,
                               int chatLineId) {
        double roomLines = frame.roomLines();
        ClientChatChannelViews.scrollTo(frame.view,
                LostTalesChatOverlayRenderer.rowOfLine(index,
                        frame.dividerLineIndex) - roomLines / 2.0D,
                frame.contentRows(), roomLines);
        LostTalesChatPresentation.flashLine(chatLineId);
    }

    private static void landPendingJump() {
        int chatLineId = LostTalesChatPresentation.pendingJump();
        if (chatLineId == 0) {
            return;
        }
        for (ChatFrame frame : ChatFrame.drawn()) {
            int index = firstRowOf(frame.lines, chatLineId);
            if (index >= 0) {
                LostTalesChatPresentation.clearPendingJump();
                landOn(frame, index, chatLineId);
                return;
            }
        }
    }

    private boolean handleComponentClick(
            LostTalesChatOverlayRenderer.Hit hit) {
        if (hit == null) {
            return false;
        }
        IChatComponent part = hit.component;
        ChatInteractions.Action action = ChatInteractions.actionOf(part,
                this.mc.gameSettings.chatLinks);
        switch (action) {
            case SPOILER:
                ChatSpoilerMarker.reveal(part);
                return true;
            case FOLD: {
                int chatLineId = ChatFoldMarker.lineIdOf(part).intValue();
                boolean open = ChatFoldMarker.flip(chatLineId);
                ChatFrame frame = hit.band.frame;
                if (frame != null) {
                    ClientChatChannelViews.keepInPlace(frame.view, frame,
                            chatLineId, open);
                }
                return true;
            }
            case CHANNEL_LINK:
                openChannelLink(ChatChannelLinkMarker.decode(part));
                return true;
            case PERSON:
                openPersonCard(personOf(hit));
                return true;
            case REPLY_JUMP:
                return true;
            case REACTION: {
                ChatReactionMarker.Data chip = ChatReactionMarker.decode(part);
                ConversationPage copy = copyOf(hit);
                if (chip != null) {
                    sendReaction(copy, chip.messageId, chip.key,
                            !chip.mineFor(copy));
                }
                return true;
            }
            case ADD_REACTION:
                openReactionPicker(ChatReactionMarker.addButtonMessageId(part),
                        copyOf(hit));
                return true;
            case ACHIEVEMENT:
                ChatAchievementScreens.open(this.mc, part);
                return true;
            case MARKER_SHARE: {
                ChatShowcaseMarker.Data share = ChatShowcaseMarker.decode(part);
                ClientChatShowcaseStore.Marker marker = share == null ? null
                        : ClientChatShowcaseStore.getMarker(share.showcaseId);
                if (marker != null) {
                    LostTalesLotrMapGui.openFocusedOn(marker.id,
                            marker.dimensionId, marker.x, marker.z);
                }
                return true;
            }
            case QUEST_SHARE: {
                ChatShowcaseMarker.Data share = ChatShowcaseMarker.decode(part);
                ClientChatShowcaseStore.Quest quest = share == null ? null
                        : ClientChatShowcaseStore.getQuest(share.showcaseId);
                if (quest != null) {
                    if (quest.joinable) {
                        askToJoin(quest);
                    } else {
                        WindowScreen.openPage(QuestJournalPage.PAGE_ID);
                    }
                }
                return true;
            }
            case FELLOWSHIP_INVITATION:
                ChatFellowshipInvitationAnswers.answer(
                        ChatInteractions.invitationAnswer(part));
                return true;
            case QUEST_ANSWER:
                LostTalesQuestConversationHooks.answerFromChat(
                        ChatInteractions.questAnswer(part));
                return true;
            case QUEST_INVITE: {
                QuestShareInvite.Answer invite = ChatInteractions.questInvite(part);
                if (invite != null && invite.join) {
                    LostTalesNetworkHandler.CHANNEL.sendToServer(
                            new LostTalesQuestShareJoinPacket(invite.messageId,
                                    invite.tokenIndex));
                }
                return true;
            }
            case CONSUMED:
                return true;
            case LINK:
            case SUGGESTION:
            case COMMAND:
                break;
            default:
                return false;
        }
        ClickEvent event = part.getChatStyle().getChatClickEvent();
        if (GuiScreen.isShiftKeyDown()) {
            this.inputField.writeText(part.getUnformattedTextForChat());
            return true;
        }
        if (action == ChatInteractions.Action.SUGGESTION) {
            this.inputField.setText(event.getValue());
        } else if (action == ChatInteractions.Action.COMMAND) {
            String value = event.getValue() == null ? ""
                    : event.getValue().trim();
            ConversationPage typedIn = ClientChatChannelState.getSelected();
            if (ChatInputRules.isServerCommand(value,
                    typedIn == null ? null : typedIn.getChannel())) {
                sendCommand(value);
            } else if (value.length() > 0) {
                send(value);
            }
        } else {
            openChatLink(event.getValue());
        }
        return true;
    }

    private void openPersonCard(LostTalesChatCard.Found person) {
        if (person == null) {
            return;
        }
        openCard(person.target,
                (int)WindowPlacement.preciseMouseX(this.mc, this.screen.width),
                (int)WindowPlacement.preciseMouseY(this.mc, this.screen.height));
    }

    private static String windowIdAt(double x, double y) {
        ChatFrame frame = ChatFrame.drawnAt(x, y);
        return frame == null ? null : frame.windowId;
    }

    private LostTalesChatCard.Found personOf(
            LostTalesChatOverlayRenderer.Hit hit) {
        return LostTalesChatCard.locate(this.mc, hit);
    }

    private void openReactionPicker(long messageId, ConversationPage copy) {
        if (!ChatMessageIds.isServerId(messageId)
                || !LostTalesConfig.enableChatEmojis) {
            return;
        }
        ChatEmojiPicker picker = this.bar.reactionPicker();
        String at = windowIdAt(this.screen.pointerX(), this.screen.pointerY());
        this.screen.subWindows().open(ChatSubWindows.REACTIONS, "", picker,
                at != null ? at : typedWindowId(),
                this.bar.firstPickerBox(picker));
        picker.aimAt(messageId, copy != null ? copy
                : ClientChatChannelState.getSelected());
    }

    private static void sendReaction(ConversationPage copy, long messageId,
                                     ChatEmoji emoji, boolean add) {
        if (emoji != null) {
            sendReaction(copy, messageId, emoji.getName(), add);
        }
    }

    private static void sendReaction(ConversationPage copy, long messageId,
                                     String emoji, boolean add) {
        if (!ChatForeignEmoji.isReactionKey(emoji)
                || !ChatMessageIds.isServerId(messageId)) {
            return;
        }
        LostTalesNetworkHandler.CHANNEL.sendToServer(
                new LostTalesChatReactPacket(messageId, emoji, add,
                        ClientChatIdentities.wireKind(copy),
                        ClientChatIdentities.wireCharacterId(copy)));
    }

    private static ConversationPage copyOf(LostTalesChatOverlayRenderer.Hit hit) {
        ConversationPage copy = hit == null || hit.band == null
                || hit.band.frame == null ? null : hit.band.frame.view;
        return copy != null ? copy : ClientChatChannelState.getSelected();
    }

    private void drawReactionTooltip(ChatReactionMarker.Data chip,
                                     ConversationPage copy,
                                     int mouseX, int mouseY) {
        List<String> lines = new ArrayList<String>(3);
        lines.add(chip.label());
        ClientChatMessages.Remembered held =
                ClientChatMessages.get(chip.messageId);
        ChatReactionSummary.Reaction reaction = held == null ? null
                : held.packet.getReactions().find(chip.key);
        if (reaction != null && !reaction.names.isEmpty()) {
            StringBuilder names = new StringBuilder();
            for (int index = 0; index < reaction.names.size(); index++) {
                if (index > 0) {
                    names.append(", ");
                }
                String reactor = reaction.names.get(index);
                names.append(com.ninuna.losttales.chat.ChatUnseenVoice.NAME
                        .equals(reactor) ? com.ninuna.losttales.chat.ChatNames
                                .unseenVoice(com.ninuna.losttales.util.LostTalesWords.LANG)
                        : reactor);
            }
            lines.add(reaction.others() > 0
                    ? StatCollector.translateToLocalFormatted(
                            "gui.losttales.chat.reaction.by_more",
                            names.toString(),
                            Integer.toString(reaction.others()))
                    : StatCollector.translateToLocalFormatted(
                            "gui.losttales.chat.reaction.by",
                            names.toString()));
        }
        lines.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal(
                chip.mineFor(copy) ? "gui.losttales.chat.reaction.remove"
                        : "gui.losttales.chat.reaction.add"));
        LostTalesChatCard.drawTextCard(this.mc, lines, mouseX, mouseY,
                this.screen.width, this.screen.height);
        GL11.glDisable(GL11.GL_LIGHTING);
    }

    private void openChannelLink(ChatChannelLinkMarker.Data link) {
        int chatLineId = link.chatLineId;
        ConversationPage page = ConversationPage.fromId(link.pageId);
        if (link.messageId != ChatMessageIds.NONE) {
            Integer held = ClientChatMessageIds.chatLineIdOf(link.messageId);
            chatLineId = held == null ? 0 : held.intValue();
            ConversationPage filedUnder = held == null ? null
                    : ClientChatChannelViews.pageOf(chatLineId);
            if (filedUnder != null) {
                page = filedUnder;
            } else if (link.pageId.startsWith(ChatPageIds.WHISPER_PREFIX)) {
                showNotice(StatCollector.translateToLocal(
                        "gui.losttales.chat.message.gone"));
                return;
            }
        }
        if (page == null) {
            showNotice(StatCollector.translateToLocal(
                    "gui.losttales.chat.channel.gone"));
            return;
        }
        if (page.getChannel() == ChatChannel.FACTION
                && page.getOwnerKey().length() > 0
                && !ClientChatChannelState.isAvailable(page)) {
            showNotice(StatCollector.translateToLocalFormatted(
                    "gui.losttales.chat.channel.not_yours",
                    "#" + ClientChatChannelState.displayName(page)));
            return;
        }
        page = ChatLayout.openReader(page,
                LostTalesChatPresentation.windowIdOfSelection(), true);
        if (page == null) {
            showNotice(StatCollector.translateToLocal(
                    "gui.losttales.chat.channel.gone"));
            return;
        }
        this.pageActions.selectChannel(page);
        if (chatLineId != 0) {
            LostTalesChatPresentation.requestJump(chatLineId);
        } else if (link.messageId != ChatMessageIds.NONE) {
            showNotice(StatCollector.translateToLocal(
                    "gui.losttales.chat.message.gone"));
        }
    }

    private void openChatLink(String value) {
        try {
            URI uri = new URI(value);
            String scheme = uri.getScheme() == null ? ""
                    : uri.getScheme().toLowerCase(Locale.ROOT);
            if (!"http".equals(scheme) && !"https".equals(scheme)) {
                return;
            }
            if (this.mc.gameSettings.chatLinksPrompt) {
                this.clickedLinkUri = uri;
                this.mc.displayGuiScreen(
                        new GuiConfirmOpenLink(this.screen, value, 0, false));
            } else {
                browseTo(uri);
            }
        } catch (URISyntaxException ignored) {
        }
    }

    private static void browseTo(URI uri) {
        try {
            Class<?> desktop = Class.forName("java.awt.Desktop");
            Object instance = desktop.getMethod("getDesktop").invoke(null);
            desktop.getMethod("browse", URI.class).invoke(instance, uri);
        } catch (Throwable ignored) {
        }
    }

    void showNotice(String text) {
        this.bar.showNotice(text);
    }

    private SubWindowAnchor characterButtonAnchor() {
        int left = this.bar.characterButtonLeft();
        int top = this.bar.characterButtonTop();
        Window window = WindowLayout.windowOf(
                ClientChatChannelState.getSelected());
        return SubWindowAnchor.inward(left, top,
                left + BarLead.IDENTITY_SIZE,
                top + BarLead.IDENTITY_SIZE,
                window == null ? null : ChatFrame.find(window.getId()),
                this.screen.width, this.screen.height);
    }
}
