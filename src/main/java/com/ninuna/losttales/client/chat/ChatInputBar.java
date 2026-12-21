package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.window.BarLead;
import com.ninuna.losttales.client.window.IconFlipbook;
import com.ninuna.losttales.client.window.PointerRegions;
import com.ninuna.losttales.client.window.SubWindowKind;
import com.ninuna.losttales.client.window.TabRow;
import com.ninuna.losttales.client.window.Window;
import com.ninuna.losttales.client.window.WindowBar;
import com.ninuna.losttales.client.window.WindowLayout;
import com.ninuna.losttales.client.window.WindowOpening;
import com.ninuna.losttales.client.window.WindowPlacement;
import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.client.window.WindowPage;
import com.ninuna.losttales.gui.style.LostTalesDisplayPixels;
import com.ninuna.losttales.gui.style.LostTalesUiCornerMark;
import com.ninuna.losttales.gui.style.LostTalesUiCaret;
import com.ninuna.losttales.gui.style.LostTalesUiClip;
import com.ninuna.losttales.gui.style.LostTalesUiButton;
import com.ninuna.losttales.gui.style.LostTalesUiButtonMotion;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import com.ninuna.losttales.gui.style.LostTalesUiFramedButton;
import com.ninuna.losttales.gui.style.LostTalesUiRules;
import com.ninuna.losttales.chat.ChatMessageValidator;
import com.ninuna.losttales.chat.ChatPresence;
import com.ninuna.losttales.client.render.player.LostTalesCharacterHeadIconRenderer;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.gui.style.LostTalesUiCutName;
import com.ninuna.losttales.client.motion.Motions;
import com.ninuna.losttales.gui.style.LostTalesUiTheme;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.util.StatCollector;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

public final class ChatInputBar {
    // Height vanilla gives the chat's field.
    static final int FIELD_HEIGHT = 12;
    static final int CLEARANCE = 2;
    static final int CONTENT_HEIGHT = LostTalesUiFramedButton.HEIGHT;
    static final int WELL_HEIGHT = LostTalesChatOverlayRenderer.LINE_HEIGHT;
    static final int MAX_FIELD_ROWS = 5;
    private static final int INPUT_ANCHOR_BELOW_BAR = 14;
    private static final int SEND_BUTTON_INDEX = 0;
    private static final int BAR_DIVIDER_HEIGHT =
            TabRow.END_CONTROL_SIZE;
    private static final int COUNTER_RGB =
            LostTalesColors.rgb(LostTalesColors.SAND);
    private static final int COUNTER_FULL_RGB =
            LostTalesColors.rgb(LostTalesColors.SALMON);
    static final float NOTICE_LIFETIME_MILLIS = 1400.0F;
    static final int BAR_GAP = 3;
    private static final int MIN_FIELD_WIDTH = 20;
    static final int COMFORTABLE_FIELD_WIDTH = 64;
    private final ChatRangeButton rangeButton = new ChatRangeButton();
    private static final int CHARACTER_HEAD_SIZE =
            LostTalesChatOverlayRenderer.HEAD_SIZE;
    private static final LostTalesUiSheet[] TOGGLE_FRAMES = {
            LostTalesUiSheet.TOGGLE_1, LostTalesUiSheet.TOGGLE_2,
            LostTalesUiSheet.TOGGLE_3, LostTalesUiSheet.TOGGLE_4,
            LostTalesUiSheet.TOGGLE_5};
    private static final LostTalesUiSheet[] TOGGLE_FRAMES_HOVER = {
            LostTalesUiSheet.TOGGLE_1_HOVER, LostTalesUiSheet.TOGGLE_2_HOVER,
            LostTalesUiSheet.TOGGLE_3_HOVER, LostTalesUiSheet.TOGGLE_4_HOVER,
            LostTalesUiSheet.TOGGLE_5_HOVER};

    private Minecraft mc;
    private FontRenderer font;
    private PointerRegions regions;
    private ChatInputField field;
    private ChatInputField restingField;
    private int screenHeight;

    private final BarLead lead = new BarLead();
    private final LostTalesUiButtonMotion sendMotion =
            new LostTalesUiButtonMotion(
                    LostTalesUiButtonMotion.Character.TURN);
    private final LostTalesUiButtonMotion toolbarToggleMotion =
            new LostTalesUiButtonMotion(
                    LostTalesUiButtonMotion.Character.LIFT);
    private final LostTalesUiButtonMotion restingMotion =
            new LostTalesUiButtonMotion(
                    LostTalesUiButtonMotion.Character.LIFT);
    private int left = 2;
    private int top;
    private int right;
    private float fractionX;
    private float fractionY;
    private float growth;
    private long noticeNanos;
    private String noticeText = "";

    private final ChatEmojiPicker emojiPicker = new ChatEmojiPicker();
    private final ChatItemPicker itemPicker = new ChatItemPicker();
    private final ChatMapMarkerPicker markerPicker = new ChatMapMarkerPicker();
    private final ChatQuestPicker questPicker = new ChatQuestPicker();
    private final ChatPickerPanel[] pickers = new ChatPickerPanel[] {
            this.emojiPicker, this.itemPicker, this.markerPicker,
            this.questPicker};
    private final ChatPickerPanel[] insertPickers = new ChatPickerPanel[] {
            this.itemPicker, this.markerPicker, this.questPicker};
    private final ChatEmojiPicker reactionPicker = new ChatEmojiPicker();
    private int toolbarToggleIndex;
    private final IconFlipbook toolbarToggle =
            new IconFlipbook(TOGGLE_FRAMES, TOGGLE_FRAMES_HOVER);

    void bind(Minecraft mc, FontRenderer font, PointerRegions regions,
              ChatInputField field, int screenHeight) {
        this.mc = mc;
        this.font = font;
        this.regions = regions;
        this.field = field;
        this.screenHeight = screenHeight;
        this.restingField = new ChatInputField(font, 0, 0, MIN_FIELD_WIDTH,
                FIELD_HEIGHT);
        this.restingField.setEnableBackgroundDrawing(false);
        this.restingField.setMaxStringLength(
                ChatMessageValidator.MAX_RAW_CHARACTERS);
        this.restingField.mentionsFrom(field.mentionSource());
    }

    void assignButtons() {
        int index = SEND_BUTTON_INDEX + 1;
        if (LostTalesConfig.enableChatEmojis) {
            this.emojiPicker.setButtonIndex(index++);
        }
        this.toolbarToggleIndex = index++;
        this.itemPicker.setButtonIndex(index++);
        this.markerPicker.setButtonIndex(index++);
        this.questPicker.setButtonIndex(index);
    }

    ChatFrame activeFrame() {
        Window window = WindowLayout.windowOf(
                ClientChatChannelState.getSelected());
        if (WindowLayout.showsPage(window)) {
            return null;
        }
        ChatFrame frame = window == null ? null
                : ChatFrame.find(window.getId());
        if (frame != null && frame.drawn) {
            return frame;
        }
        for (ChatFrame drawn : ChatFrame.drawn()) {
            if (drawn.page == null) {
                return drawn;
            }
        }
        return null;
    }

    void updateInputBox() {
        ChatFrame frame = activeFrame();
        if (frame == null) {
            this.left = WindowPlacement.EDGE_MARGIN;
            this.top = this.screenHeight - WindowPlacement.EDGE_MARGIN
                    - WindowPlacement.BAR_STRIP_HEIGHT;
            this.right = this.left + WindowPlacement.windowWidth(this.mc);
            this.fractionX = 0.0F;
            this.fractionY = 0.0F;
            this.growth = 0.0F;
            return;
        }
        placeOn(frame);
    }

    private void placeOn(ChatFrame frame) {
        double boxLeft = frame.barLeft();
        double barTop = frame.barRestTop();
        this.growth = (float)frame.barGrowth();
        this.left = (int)Math.floor(boxLeft);
        this.top = (int)Math.floor(barTop);
        this.fractionX = (float)(boxLeft - this.left);
        this.fractionY = (float)(barTop - this.top);
        this.right = this.left + (int)Math.round(
                frame.boxRight - frame.boxLeft);
    }

    float fractionX() {
        return this.fractionX;
    }

    float fractionY() {
        return this.fractionY;
    }

    int inputBarRight() {
        updateInputBox();
        return this.right;
    }

    int inputAnchor() {
        return this.top - growthWhole() + INPUT_ANCHOR_BELOW_BAR;
    }

    private int growthWhole() {
        return (int)Math.ceil(this.growth - 1.0E-4F);
    }

    double growthWanted() {
        return (this.field.shownRows() - 1) * ChatInputField.ROW_HEIGHT;
    }

    int barControlTop() {
        return controlTopFor(this.top);
    }

    int barTextTop() {
        return textTopFor(this.top);
    }

    static int controlTopFor(int barTop) {
        int interior = WindowPlacement.BAR_STRIP_HEIGHT - 1;
        return barTop + 1 + (interior - ChatPickerPanel.BUTTON_SIZE) / 2;
    }

    static int contentTopFor(int barTop) {
        return barTop + 1 + CLEARANCE;
    }

    static int wellTopFor(int barTop) {
        return contentTopFor(barTop) + (CONTENT_HEIGHT - WELL_HEIGHT) / 2;
    }

    static int textTopFor(int barTop) {
        return wellTopFor(barTop) + WindowStyle.ROW_TEXT_TOP;
    }

    int pickerAnchor() {
        return barControlTop() + ChatPickerPanel.BUTTON_ANCHOR_OFFSET;
    }

    static int barSlotLeft(int barRight, int index) {
        return ChatPickerPanel.slotLeft(barRight, index);
    }

    private int controlsLeft(int barRight) {
        int leftmost = this.toolbarToggleIndex
                + (ChatLayout.isToolbarCollapsed()
                        ? 0 : this.insertPickers.length);
        return barSlotLeft(barRight, leftmost);
    }

    private ChatInputLine inputLine(int barRight) {
        return lineAfter(controlsRight(leadFit(barRight),
                ClientChatChannelState.getSelected()), barRight);
    }

    private static int controlsRight(BarLead.Fit fit, ConversationPage copy) {
        return fit.right + ChatRangeButton.room(copy);
    }

    private int rangeButtonLeft() {
        return ChatRangeButton.leftAfter(leadFit(this.right).right);
    }

    boolean isInsideRangeButton(double mouseX, double mouseY) {
        return ChatSpeechRanges.hasRange(ClientChatChannelState.getSelected())
                && ChatRangeButton.contains(mouseX, mouseY, rangeButtonLeft(),
                        framedButtonTop());
    }

    void drawRangeButton(double mouseX, double mouseY) {
        ConversationPage copy = ClientChatChannelState.getSelected();
        if (!ChatSpeechRanges.hasRange(copy)) {
            return;
        }
        boolean hovered = isInsideRangeButton(mouseX, mouseY);
        this.rangeButton.advance(hovered, hovered && Mouse.isButtonDown(0));
        int left = rangeButtonLeft();
        this.rangeButton.draw(left, framedButtonTop(),
                ChatSpeechRanges.of(copy), surfaceAlpha(), faded(255));
        this.regions.add(left, framedButtonTop(), left + ChatRangeButton.SIZE,
                framedButtonTop() + ChatRangeButton.SIZE);
    }

    private ChatInputLine lineAfter(int controlsRight, int barRight) {
        return ChatInputLine.between(controlsRight, controlsLeft(barRight),
                counterSlotWidth(widestCounterInk(),
                        counterScale(LostTalesDisplayPixels.scaleFactor())));
    }

    private int toolbarToggleLeft(int barRight) {
        return barSlotLeft(barRight, this.toolbarToggleIndex);
    }

    boolean isInsideToolbarToggle(double mouseX, double mouseY, int barRight) {
        int toggleLeft = toolbarToggleLeft(barRight);
        int controlTop = barControlTop();
        return LostTalesUiHitBox.contains(mouseX, mouseY, toggleLeft, controlTop,
                ChatPickerPanel.BUTTON_SIZE, ChatPickerPanel.BUTTON_SIZE);
    }

    private static float fadeShare = 1.0F;

    static void beginFade(float share) {
        fadeShare = Math.max(0.0F, Math.min(1.0F, share));
    }

    static void endFade() {
        fadeShare = 1.0F;
    }

    static int faded(int alpha) {
        return Math.round(alpha * fadeShare);
    }

    static float fadedShare(float opacity) {
        return opacity * fadeShare;
    }

    float entranceOffset() {
        return WindowOpening.barOffset();
    }

    ChatEmojiPicker reactionPicker() {
        return this.reactionPicker;
    }

    ChatMapMarkerPicker markerPicker() {
        return this.markerPicker;
    }

    void refreshPickers() {
        this.itemPicker.refresh(this.mc.thePlayer);
        this.markerPicker.refresh();
        this.questPicker.refresh();
    }

    SubWindowKind kindOf(ChatPickerPanel picker) {
        if (picker == this.reactionPicker) {
            return ChatSubWindows.REACTIONS;
        }
        if (picker == this.itemPicker) {
            return ChatSubWindows.ITEMS;
        }
        if (picker == this.markerPicker) {
            return ChatSubWindows.MARKERS;
        }
        if (picker == this.questPicker) {
            return ChatSubWindows.QUESTS;
        }
        return ChatSubWindows.EMOJI;
    }

    ChatPickerPanel pickerOf(SubWindowKind kind) {
        if (kind == ChatSubWindows.EMOJI) {
            return this.emojiPicker;
        }
        if (kind == ChatSubWindows.REACTIONS) {
            return this.reactionPicker;
        }
        if (kind == ChatSubWindows.ITEMS) {
            return this.itemPicker;
        }
        if (kind == ChatSubWindows.MARKERS) {
            return this.markerPicker;
        }
        return kind == ChatSubWindows.QUESTS ? this.questPicker : null;
    }

    LostTalesUiHitBox firstPickerBox(ChatPickerPanel picker) {
        return picker.firstContentBox(inputBarRight(), pickerAnchor());
    }

    boolean isPickerShown(ChatPickerPanel picker) {
        if (picker == this.emojiPicker) {
            return LostTalesConfig.enableChatEmojis;
        }
        return !ChatLayout.isToolbarCollapsed();
    }

    ChatPickerPanel pickerButtonAt(double mouseX, double mouseY, int barRight) {
        int anchor = pickerAnchor();
        for (ChatPickerPanel candidate : this.pickers) {
            if (isPickerShown(candidate) && candidate.isInsideButton(
                    mouseX, mouseY, barRight, anchor)) {
                return candidate;
            }
        }
        return null;
    }

    void showNotice(String text) {
        this.noticeText = text == null ? "" : text;
        this.noticeNanos = System.nanoTime();
    }

    void drawNotice() {
        if (this.noticeNanos <= 0L || this.noticeText.length() == 0) {
            return;
        }
        float ageMillis = (System.nanoTime() - this.noticeNanos)
                / 1000000.0F;
        if (ageMillis >= NOTICE_LIFETIME_MILLIS) {
            this.noticeNanos = 0L;
            return;
        }
        float opacity = Motions.enabled() ? noticeOpacity(ageMillis) : 1.0F;
        int popupWidth = WindowStyle.popupLineWidth(this.font,
                this.noticeText);
        int x = Math.max(2, (this.left + inputBarRight() - popupWidth) / 2);
        int y = this.top - growthWhole() - 4 - WindowStyle.POPUP_LINE_HEIGHT
                + Math.round((1.0F - opacity) * 3.0F);
        WindowStyle.drawPopupLine(this.font, this.noticeText, x,
                y, opacity);
    }

    static float noticeOpacity(float ageMillis) {
        return Math.min(1.0F, ageMillis / 100.0F)
                * Math.min(1.0F, (NOTICE_LIFETIME_MILLIS - ageMillis) / 250.0F);
    }

    void drawBar(int barRight) {
        BarLead.Fit fit = leadFit(barRight);
        ConversationPage copy = ClientChatChannelState.getSelected();
        ChatInputLine line = lineAfter(controlsRight(fit, copy), barRight);
        drawBarSurface(activeFrame(), fit, ChatRangeButton.room(copy) > 0,
                line, barRight);
        drawHint(line, this.field.getText(),
                ClientChatChannelState.getSelected());
        int whole = growthWhole();
        float lowered = whole - this.growth;
        int wellTop = wellTopFor(this.top);
        GL11.glPushMatrix();
        boolean clipped = false;
        try {
            GL11.glTranslatef(0.0F, lowered, 0.0F);
            clipped = LostTalesUiClip.beginLocal(this.mc, line.wellLeft,
                    wellTop - whole, line.wellRight,
                    wellTop + WELL_HEIGHT - lowered);
            this.field.drawTextBox();
        } finally {
            LostTalesUiClip.end(clipped);
            GL11.glPopMatrix();
        }
    }

    private void drawBarSurface(ChatFrame frame, BarLead.Fit fit,
                                boolean ranged, ChatInputLine line,
                                int barRight) {
        int wellTop = wellTopFor(this.top);
        int wellBottom = wellTop + WELL_HEIGHT;
        boolean grown = this.growth > 0.0F;
        int barBottom = this.top + WindowPlacement.BAR_STRIP_HEIGHT;
        int frameTop = framedButtonTop();
        float opacity = fadedShare(WindowStyle.opacity(this.mc));
        int surface = LostTalesUiInk.argb(
                LostTalesUiTheme.secondaryRgb(),
                Math.round(WindowStyle.INSET_ALPHA * opacity));
        List<int[]> holes = new ArrayList<int[]>();
        holes.add(new int[] {fit.frameLeft, frameTop, fit.frameRight,
                frameTop + LostTalesUiFramedButton.HEIGHT, 1});
        holes.add(new int[] {fit.identityLeft, frameTop, fit.right,
                frameTop + BarLead.IDENTITY_SIZE, 1});
        if (ranged) {
            int rangeLeft = ChatRangeButton.leftAfter(fit.right);
            holes.add(new int[] {rangeLeft, frameTop,
                    rangeLeft + ChatRangeButton.SIZE,
                    frameTop + ChatRangeButton.SIZE, 1});
        }
        holes.add(new int[] {line.wellLeft, grown ? this.top + 1 : wellTop,
                line.wellRight, wellBottom, 0});
        WindowBar.fillWithHoles(this.left, this.top + 1, barRight, barBottom,
                holes, surface);
        if (grown) {
            float grownTop = this.top + 1 - this.growth;
            LostTalesUiInk.fillRect(this.left, grownTop, line.wellLeft,
                    this.top + 1, surface);
            LostTalesUiInk.fillRect(line.wellRight, grownTop, barRight,
                    this.top + 1, surface);
            LostTalesUiInk.fillRect(line.wellLeft, grownTop, line.wellRight,
                    wellTop - this.growth, surface);
        }
        drawWell(line, wellTop - this.growth, wellBottom,
                WindowStyle.insetArgb(opacity));
        WindowBar.drawFoot(this.left, this.top, this.growth, barRight,
                surface,
                frame == null ? 0.0F : (float)(frame.boxBottom - frame.boxTop),
                faded(255), frame == null || !frame.isFilledByPage());
    }

    void drawRestingBar(ChatFrame frame, Window window) {
        ConversationPage page = ConversationPage.from(ChatFrame.activeTab(window,
                ChatFrame.visibleTabs(window)));
        if (page == null || frame == null || !frame.drawn) {
            return;
        }
        beginFade(frame.shownShare());
        try {
            drawRestingBar(frame, page);
        } finally {
            endFade();
        }
    }

    private void drawRestingBar(ChatFrame frame, ConversationPage page) {
        int liveLeft = this.left;
        int liveTop = this.top;
        int liveRight = this.right;
        float liveFractionX = this.fractionX;
        float liveFractionY = this.fractionY;
        float liveGrowth = this.growth;
        placeOn(frame);
        int barRight = this.right;
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(this.fractionX, this.fractionY + entranceOffset(),
                    0.0F);
            String draft = ClientChatChannelState.getDraft(page);
            BarLead.Fit fit = leadFit(barRight, page);
            ChatInputLine line = lineAfter(controlsRight(fit, page), barRight);
            drawBarSurface(frame, fit, ChatRangeButton.room(page) > 0, line,
                    barRight);
            drawHint(line, draft, page);
            drawDraft(line, draft);
            BarLead.drawIdentityAtRest(fit, framedButtonTop(), faceFor(page),
                    surfaceAlpha(), faded(255));
            if (ChatRangeButton.room(page) > 0) {
                ChatRangeButton.drawAtRest(ChatRangeButton.leftAfter(fit.right),
                        framedButtonTop(), ChatSpeechRanges.of(page),
                        surfaceAlpha(), faded(255));
            }
            BarLead.drawTabAtRest(this.mc, this.font, fit, framedButtonTop(),
                    barTextTop(), surfaceAlpha(), faded(255));
            int toggleLeft = toolbarToggleLeft(barRight);
            this.toolbarToggle.drawSettled(ChatLayout.isToolbarCollapsed(),
                    toggleLeft, barControlTop() + 1, ChatPickerPanel.BUTTON_SIZE,
                    ChatPickerPanel.BUTTON_SIZE, faded(255));
            for (ChatPickerPanel picker : this.pickers) {
                if (isPickerShown(picker)) {
                    picker.drawRestingButton(barRight, pickerAnchor());
                }
            }
            drawDividers(line, barRight);
            drawSendGlyph(barRight, this.restingMotion);
            drawCounter(line, draft);
        } finally {
            GL11.glPopMatrix();
            this.regions.addWindow(this.left, this.top - growthWhole(),
                    barRight, this.top + WindowPlacement.BAR_STRIP_HEIGHT);
            this.left = liveLeft;
            this.top = liveTop;
            this.right = liveRight;
            this.fractionX = liveFractionX;
            this.fractionY = liveFractionY;
            this.growth = liveGrowth;
        }
    }

    private void drawDraft(ChatInputLine line, String draft) {
        if (draft.length() == 0 || this.restingField == null) {
            return;
        }
        this.restingField.xPosition = line.fieldLeft;
        this.restingField.yPosition = barTextTop();
        this.restingField.width = Math.max(MIN_FIELD_WIDTH,
                line.fieldRight - line.fieldLeft);
        String shown = ChatMessageValidator.oneLine(draft);
        if (!shown.equals(this.restingField.getText())) {
            this.restingField.setText(shown);
        }
        this.restingField.setCursorPosition(0);
        this.restingField.drawTextBox();
    }

    private static void drawWell(ChatInputLine line, float top, int bottom,
                                 int argb) {
        if (line.wellRight > line.wellLeft) {
            LostTalesUiInk.fillRect(line.wellLeft, top, line.wellRight,
                    bottom, argb);
        }
    }

    private void drawHint(ChatInputLine line, String typed, ConversationPage page) {
        if (typed.length() > 0) {
            return;
        }
        String key = ClientChatChannelState.canSend(page)
                ? "gui.losttales.chat.input.hint"
                : "gui.losttales.chat.input.hint.read_only";
        int x = line.fieldLeft + LostTalesUiCaret.WIDTH + 1;
        LostTalesUiCutName.drawText(this.font,
                "§o" + StatCollector.translateToLocal(key), x, barTextTop(),
                line.fieldRight - x, LostTalesChatVisualStyle.asideRgb(),
                faded(255));
    }

    void drawToolbarToggle(int barRight, double mouseX, double mouseY) {
        boolean collapsed = ChatLayout.isToolbarCollapsed();
        boolean hovered = isInsideToolbarToggle(mouseX, mouseY, barRight);
        int toggleLeft = toolbarToggleLeft(barRight);
        this.toolbarToggle.advance(collapsed, hovered);
        this.toolbarToggleMotion.advance(System.nanoTime(), hovered);
        LostTalesUiButton.beginPose(this.toolbarToggleMotion, toggleLeft,
                barControlTop(), ChatPickerPanel.BUTTON_SIZE,
                ChatPickerPanel.BUTTON_SIZE);
        try {
            this.toolbarToggle.draw(toggleLeft, barControlTop(),
                    ChatPickerPanel.BUTTON_SIZE, ChatPickerPanel.BUTTON_SIZE,
                    faded(255));
        } finally {
            LostTalesUiButton.endPose();
        }
        this.regions.add(toggleLeft, barControlTop(),
                toggleLeft + ChatPickerPanel.BUTTON_SIZE,
                barControlTop() + ChatPickerPanel.BUTTON_SIZE);
    }

    void drawPickerButtons(int barRight, double mouseX, double mouseY) {
        for (ChatPickerPanel picker : this.pickers) {
            if (isPickerShown(picker)) {
                picker.drawButton(this.regions, barRight, pickerAnchor(),
                        mouseX, mouseY);
            }
        }
    }

    void drawIndicator(int barRight, double mouseX, double mouseY) {
        BarLead.Fit fit = leadFit(barRight);
        this.lead.advanceTab(fit, fit.onTab(mouseX, mouseY, framedButtonTop()));
        this.lead.drawTab(this.mc, this.font, fit, framedButtonTop(),
                barTextTop(), surfaceAlpha(), faded(255));
        this.regions.add(fit.frameLeft, this.top,
                ChatInputLine.dividerAfter(controlsRight(fit,
                        ClientChatChannelState.getSelected())),
                this.top + WindowPlacement.BAR_STRIP_HEIGHT);
    }

    int characterButtonLeft() {
        return leadFit(this.right).identityLeft;
    }

    int characterButtonTop() {
        return framedButtonTop();
    }

    private int framedButtonTop() {
        return contentTopFor(this.top);
    }

    private int surfaceAlpha() {
        return Math.round(WindowStyle.INSET_ALPHA
                * fadedShare(WindowStyle.opacity(this.mc)));
    }

    private BarLead.Fit leadFit(int barRight) {
        return leadFit(barRight, ClientChatChannelState.getSelected());
    }

    private BarLead.Fit leadFit(int barRight, ConversationPage channel) {
        WindowBar.Measure measure = WindowBar.measure(this.font);
        int left = this.left + WindowStyle.EDGE_GAP;
        int whole = BarLead.wholeWidth(channel, measure);
        ChatInputLine wholeLine = lineAfter(left + whole
                + ChatRangeButton.room(channel), barRight);
        return BarLead.fit(channel, left, leadWidth(whole,
                wholeLine.fieldRight - wholeLine.fieldLeft), measure);
    }

    static int leadWidth(int whole, int fieldWidth) {
        int lack = COMFORTABLE_FIELD_WIDTH - fieldWidth;
        return lack <= 0 ? whole : whole - lack;
    }

    boolean isInsideCharacterButton(double mouseX, double mouseY) {
        return leadFit(this.right).onIdentity(mouseX, mouseY,
                framedButtonTop());
    }

    void drawCharacterSelectionButton(double mouseX, double mouseY,
                                      boolean menuOpen) {
        BarLead.Fit fit = leadFit(this.right);
        boolean hovered = isInsideCharacterButton(mouseX, mouseY);
        this.lead.advanceIdentity(hovered, menuOpen,
                hovered && Mouse.isButtonDown(0));
        this.lead.drawIdentity(fit, framedButtonTop(),
                faceFor(ClientChatChannelState.getSelected()), surfaceAlpha(),
                faded(255));
        this.regions.add(fit.identityLeft, framedButtonTop(), fit.right,
                framedButtonTop() + BarLead.IDENTITY_SIZE);
    }

    BarLead.Face faceFor(final WindowPage page) {
        if (this.mc == null || this.mc.thePlayer == null) {
            return null;
        }
        final Minecraft minecraft = this.mc;
        final UUID self = minecraft.thePlayer.getUniqueID();
        final boolean narrating = ClientChatIdentities.narratesOn(page);
        final ClientChatIdentities.Identity shown =
                ClientChatIdentities.effectiveFor(page);
        return new BarLead.Face() {
            @Override
            public int width() {
                return narrating ? CHARACTER_HEAD_SIZE
                        : CHARACTER_HEAD_SIZE + LostTalesUiCornerMark.OVERHANG_X;
            }

            @Override
            public int height() {
                return narrating ? CHARACTER_HEAD_SIZE
                        : CHARACTER_HEAD_SIZE + LostTalesUiCornerMark.OVERHANG_Y;
            }

            @Override
            public void draw(float x, float y, int alpha) {
                if (narrating) {
                    drawNarratorMark(minecraft, x, y, alpha);
                    return;
                }
                boolean account = shown.account || shown.skinId.length() == 0;
                float share = alpha / 255.0F;
                ChatPresence presence = ClientChatPresence.presenceOf(self,
                        ClientChatPresence.speakerOf(page));
                ChatPresenceMark.beginShadowCut(x, y, CHARACTER_HEAD_SIZE);
                try {
                    LostTalesChatOverlayRenderer.drawHeadShadow(minecraft,
                            false, account, self, shown.skinId, x, y,
                            CHARACTER_HEAD_SIZE,
                            LostTalesUiInk.SHADOW_OPACITY * share);
                } finally {
                    ChatPresenceMark.endHeadCut();
                }
                ChatPresenceMark.beginHeadCut(x, y, CHARACTER_HEAD_SIZE);
                try {
                    if (account) {
                        LostTalesCharacterHeadIconRenderer.drawAccountHead(
                                minecraft, self, x, y, CHARACTER_HEAD_SIZE,
                                1.0F, share);
                    } else {
                        LostTalesCharacterHeadIconRenderer.drawSnapshotHead(
                                minecraft, self, shown.skinId, x, y,
                                CHARACTER_HEAD_SIZE, 1.0F, share);
                    }
                } finally {
                    ChatPresenceMark.endHeadCut();
                }
                ChatPresenceMark.draw(x, y, CHARACTER_HEAD_SIZE, presence,
                        alpha);
            }
        };
    }

    private static void drawNarratorMark(Minecraft minecraft, float x,
                                         float y, int alpha) {
        ChatInlineIcons.drawEmoji(minecraft, ChatHeadMarker.NARRATOR_MARK,
                x + LostTalesUiInk.SHADOW_OFFSET,
                y + LostTalesUiInk.SHADOW_OFFSET, CHARACTER_HEAD_SIZE,
                LostTalesUiInk.shadowAlpha(alpha), true);
        ChatInlineIcons.drawEmoji(minecraft, ChatHeadMarker.NARRATOR_MARK,
                x, y, CHARACTER_HEAD_SIZE, alpha, false);
    }

    boolean isInsideIndicator(double mouseX, double mouseY, int barRight) {
        return leadFit(barRight).onTab(mouseX, mouseY, framedButtonTop());
    }

    private static int sendButtonLeft(int barRight) {
        return barSlotLeft(barRight, SEND_BUTTON_INDEX);
    }

    boolean isInsideSendButton(double mouseX, double mouseY, int barRight) {
        int buttonLeft = sendButtonLeft(barRight);
        int controlTop = barControlTop();
        return LostTalesUiHitBox.contains(mouseX, mouseY, buttonLeft, controlTop,
                ChatPickerPanel.BUTTON_SIZE, ChatPickerPanel.BUTTON_SIZE);
    }

    void drawDividers(int barRight) {
        drawDividers(inputLine(barRight), barRight);
    }

    private void drawDividers(ChatInputLine line, int barRight) {
        int insertRight = barSlotLeft(barRight, SEND_BUTTON_INDEX + 1)
                + ChatPickerPanel.BUTTON_SIZE;
        int sendLeft = barSlotLeft(barRight, SEND_BUTTON_INDEX);
        float wellTop = wellTopFor(this.top) - this.growth;
        drawBarDivider(line.leftDividerX, wellTop, WELL_HEIGHT + this.growth);
        drawBarDivider(line.rightDividerX, wellTop, WELL_HEIGHT + this.growth);
        drawBarDivider(insertRight + LostTalesUiInk.centredStart(
                        sendLeft - insertRight, 1),
                barControlTop() + (ChatPickerPanel.BUTTON_SIZE
                        - BAR_DIVIDER_HEIGHT) / 2, BAR_DIVIDER_HEIGHT);
    }

    private void drawBarDivider(int x, float top, float height) {
        LostTalesUiRules.drawVerticalRule(x, x + WindowStyle.DIVIDER_WIDTH,
                top, top + height, faded(WindowStyle.DIVIDER_ALPHA));
    }

    void drawSendButton(int barRight, double mouseX, double mouseY) {
        int buttonLeft = sendButtonLeft(barRight);
        int controlTop = barControlTop();
        boolean hovered = isInsideSendButton(mouseX, mouseY, barRight);
        this.sendMotion.advance(System.nanoTime(), hovered);
        drawSendGlyph(barRight, this.sendMotion);
        this.regions.add(buttonLeft, controlTop,
                buttonLeft + ChatPickerPanel.BUTTON_SIZE,
                controlTop + ChatPickerPanel.BUTTON_SIZE);
    }

    private void drawSendGlyph(int barRight,
                               LostTalesUiButtonMotion motion) {
        int x = sendButtonLeft(barRight) + (ChatPickerPanel.BUTTON_SIZE
                - LostTalesUiSheet.SEND.getWidth()) / 2;
        int y = barControlTop() + (ChatPickerPanel.BUTTON_SIZE
                - LostTalesUiSheet.SEND.getHeight()) / 2;
        LostTalesUiButton.drawGlyph(LostTalesUiSheet.SEND,
                LostTalesUiSheet.SEND_HOVER, motion, x, y, faded(255));
    }

    private static String counterText(String text) {
        if (ChatInputRules.isCommand(text)) {
            return "";
        }
        return ChatMessageValidator.visibleLength(text)
                + "/" + ChatMessageValidator.MAX_CHARACTERS;
    }

    static float counterScale(int displayScaleFactor) {
        return LostTalesChatVisualStyle.smallTextScale(displayScaleFactor);
    }

    private int widestCounterInk() {
        String limit = String.valueOf(ChatMessageValidator.MAX_CHARACTERS);
        return LostTalesChatVisualStyle.widestDigitWidth(this.font)
                * limit.length() + this.font.getCharWidth('/')
                + this.font.getStringWidth(limit) - 1;
    }

    static int counterSlotWidth(int widestInk, float scale) {
        return (int)Math.ceil(Math.max(0, widestInk) * scale);
    }

    void drawCounter(int barRight) {
        drawCounter(inputLine(barRight), this.field.getText());
    }

    private void drawCounter(ChatInputLine line, String typed) {
        String text = counterText(typed);
        if (text.length() == 0) {
            return;
        }
        boolean full = ChatInputRules.atMessageLimit(typed);
        int factor = LostTalesDisplayPixels.scaleFactor();
        float scale = counterScale(factor);
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(line.counterLeft, barTextTop()
                    + LostTalesChatVisualStyle.smallTextTopOffset(factor),
                    0.0F);
            GL11.glScalef(scale, scale, 1.0F);
            LostTalesUiInk.drawText(this.font, text,
                    0, 0, full ? COUNTER_FULL_RGB : COUNTER_RGB, faded(255));
        } finally {
            GL11.glPopMatrix();
        }
    }

    // Whole and fractional parts must come from the same reading of the window box, or the text
    // jumps while the window is dragged.
    public void updateInputBounds() {
        if (this.field == null) {
            return;
        }
        ChatInputLine line = inputLine(inputBarRight());
        ChatFrame frame = activeFrame();
        this.field.roomForRows(frame == null ? 1 : 1 + (int)Math.floor(
                frame.barGrowthLimit() / ChatInputField.ROW_HEIGHT + 1.0E-6D));
        this.field.xPosition = line.fieldLeft;
        this.field.yPosition = barTextTop() - growthWhole();
        this.field.width = Math.max(MIN_FIELD_WIDTH,
                line.fieldRight - line.fieldLeft);
    }
}
