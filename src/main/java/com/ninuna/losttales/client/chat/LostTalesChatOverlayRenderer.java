package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.client.window.Borderless;
import com.ninuna.losttales.client.window.OtherPage;
import com.ninuna.losttales.client.window.Window;
import com.ninuna.losttales.client.window.WindowDrawing;
import com.ninuna.losttales.client.window.WindowLayout;
import com.ninuna.losttales.client.window.WindowOpening;
import com.ninuna.losttales.client.window.WindowPlacement;
import com.ninuna.losttales.client.window.WindowScreen;
import com.ninuna.losttales.client.window.WindowSplit;
import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.client.window.WindowPage;
import com.ninuna.losttales.gui.style.LostTalesDisplayPixels;
import com.ninuna.losttales.gui.style.LostTalesUiButton;
import com.ninuna.losttales.gui.style.LostTalesUiButtonMotion;
import com.ninuna.losttales.gui.style.LostTalesUiClip;
import com.ninuna.losttales.gui.style.LostTalesUiCornerCut;
import com.ninuna.losttales.gui.style.LostTalesUiCornerMark;
import com.ninuna.losttales.gui.style.LostTalesUiCutName;
import com.ninuna.losttales.gui.style.LostTalesUiFading;
import com.ninuna.losttales.gui.style.LostTalesUiFlatLayers;
import com.ninuna.losttales.gui.style.LostTalesUiItemIcon;
import com.ninuna.losttales.gui.style.LostTalesUiRules;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import com.ninuna.losttales.gui.style.LostTalesUiFramedButton;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatDeliveryMark;
import com.ninuna.losttales.chat.ChatNames;
import com.ninuna.losttales.chat.ChatPresence;
import com.ninuna.losttales.gui.style.LostTalesUiTheme;
import com.ninuna.losttales.util.LostTalesWords;
import com.ninuna.losttales.chat.emoji.ChatEmoji;
import com.ninuna.losttales.client.gui.animation.LostTalesGuiAnimationSample;
import com.ninuna.losttales.client.gui.animation.LostTalesGuiRegionBlur;
import com.ninuna.losttales.client.render.LostTalesSilhouetteRenderState;
import com.ninuna.losttales.client.render.player.LostTalesCharacterHeadIconRenderer;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.gui.style.LostTalesColors;
import cpw.mods.fml.common.FMLLog;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.client.gui.ScaledResolution;
import com.ninuna.losttales.client.motion.Motions;
import com.ninuna.losttales.client.motion.MotionIds;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.MathHelper;
import net.minecraft.util.StatCollector;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.opengl.GL14;
import org.apache.logging.log4j.Level;

public final class LostTalesChatOverlayRenderer {
    static final float MENTION_BAR_WIDTH = 2.0F;
    static final float MENTION_BAR_INSET = 1.0F;
    private static final int UNREAD_DIVIDER_RGB =
            LostTalesColors.rgb(LostTalesColors.CRIMSON);
    // Vanilla's 9px stride can't hold the 10px emoji.
    public static final int LINE_HEIGHT = WindowStyle.LINE_HEIGHT;
    static final int GLYPH_X_TOP = 2;
    static final int GLYPH_X_HEIGHT = 5;
    static final int CONTENT_BOX_HEIGHT = (int)ChatInlineIcons.CONTENT_SIZE;
    static final int HEAD_SIZE = 8;
    static final int TEXT_OFFSET = LINE_HEIGHT - WindowStyle.ROW_TEXT_TOP;
    static final float HEAD_TOP_OFFSET = WindowStyle.centredBoxTop(HEAD_SIZE);

    private static final float HEAD_LEFT_OFFSET =
            ChatInlineIcons.HEAD_SLOT_INSET;
    private static final int BACKDROP_FADE_POWER = 5;
    private static final int BACKDROP_FADE_STEPS = 32;
    static final float[] BACKDROP_FADE_WEIGHTS = backdropFadeWeights();
    static final float[] FLAT_WEIGHTS = {1.0F, 1.0F};

    private static float[] backdropFadeWeights() {
        float[] weights = new float[BACKDROP_FADE_STEPS + 1];
        for (int step = 0; step < weights.length; step++) {
            float across = step / (float)BACKDROP_FADE_STEPS;
            float falloff = across;
            for (int power = 1; power < BACKDROP_FADE_POWER; power++) {
                falloff *= across;
            }
            weights[step] = 1.0F - falloff;
        }
        return weights;
    }
    private static final int FEED_FADE_OUT_TICKS = 20;
    private static final int FEED_TYPING_BUBBLE_GAP = 3;
    private static final int FEED_TYPING_SEGMENT_GAP = 8;
    private static final int EMPTY_HATCH_ALPHA = Math.round(255.0F / 3.0F);
    // Vanilla's wrapped lines. Same name in dev and release.
    private static final Field DRAWN_LINES = findField("field_146253_i");
    private static boolean drawFailureLogged;

    private LostTalesChatOverlayRenderer() {}

    static boolean draw(Minecraft minecraft, float partialTicks) {
        if (minecraft == null || minecraft.ingameGUI == null
                || minecraft.gameSettings.chatVisibility
                == EntityPlayer.EnumChatVisibility.HIDDEN
                || DRAWN_LINES == null) {
            return false;
        }
        GuiNewChat chat = minecraft.ingameGUI.getChatGUI();
        boolean depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        if (depthTest) {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
        }
        try {
            List<ChatLine> drawn = getDrawnLines(chat);
            boolean open = chat.getChatOpen();
            ScaledResolution resolution = new ScaledResolution(minecraft,
                    minecraft.displayWidth, minecraft.displayHeight);
            int screenWidth = resolution.getScaledWidth();
            int screenHeight = resolution.getScaledHeight();
            ChatFeedPlacement.noteHud(minecraft);
            List<Window> windows = WindowLayout.windows();
            ChatFrame.prune(windows);
            ChatWindowLines.prune(windows);
            if (!open) {
                for (int index = 0; index < windows.size(); index++) {
                    ChatFrame.of(windows.get(index)).drawn = false;
                }
                drawFeed(minecraft, chat, drawn, screenWidth, screenHeight,
                        partialTicks);
                return true;
            }
            if (minecraft.currentScreen instanceof WindowScreen) {
                ChatFrame.feed().drawn = false;
                return true;
            }
            ChatFrame.feed().drawn = false;
            LostTalesGuiAnimationSample opening =
                    WindowOpening.sample();
            List<Window> stacked = WindowLayout.stacked();
            for (int index = 0; index < stacked.size(); index++) {
                drawOpenWindow(minecraft, chat, drawn, stacked.get(index),
                        screenWidth, screenHeight, opening);
            }
            return true;
        } catch (IllegalAccessException ignored) {
            return false;
        } catch (RuntimeException failure) {
            logDrawFailureOnce(failure);
            return false;
        } finally {
            if (depthTest) {
                GL11.glEnable(GL11.GL_DEPTH_TEST);
            }
        }
    }

    private static void logDrawFailureOnce(RuntimeException failure) {
        if (drawFailureLogged) {
            return;
        }
        drawFailureLogged = true;
        try {
            FMLLog.log(Level.WARN, failure, "[%s] The chat could not draw its windows or feed."
                    + " Later failures are not logged.",
                    LostTalesMetaData.MOD_ID);
        } catch (RuntimeException unavailable) {
            // FML's logger isn't set up outside a running game.
        } catch (LinkageError unavailable) {
            // Nor are FML's classes.
        }
    }

    static void drawWindowForScreen(Minecraft minecraft, Window window,
                                    int screenWidth, int screenHeight,
                                    LostTalesGuiAnimationSample opening) {
        if (minecraft == null || minecraft.ingameGUI == null
                || window == null || opening == null) {
            return;
        }
        GuiNewChat chat = minecraft.ingameGUI.getChatGUI();
        try {
            drawOpenWindow(minecraft, chat, getDrawnLines(chat), window,
                    screenWidth, screenHeight, opening);
        } catch (IllegalAccessException ignored) {
            ChatFrame.of(window).drawn = false;
        } catch (RuntimeException failure) {
            logDrawFailureOnce(failure);
            ChatFrame.of(window).drawn = false;
        }
    }

    private static void drawOpenWindow(Minecraft minecraft, GuiNewChat chat,
                                       List<ChatLine> drawn,
                                       Window window, int screenWidth,
                                       int screenHeight,
                                       LostTalesGuiAnimationSample opening) {
        ChatFrame frame = ChatFrame.of(window);
        frame.clearMarks();
        frame.clearAvatars();
        WindowPage front = ChatFrame.activeTab(window,
                ChatFrame.visibleTabs(window));
        if (front instanceof OtherPage) {
            WindowDrawing.layOutPage(minecraft, window, frame, (OtherPage)front,
                    screenWidth, screenHeight, opening);
            return;
        }
        frame.page = null;
        frame.showSplit(null, null, null);
        WindowSplit split = window.splitOf(front);
        boolean besideOther = WindowDrawing.shows(split, front);
        boolean stacked = besideOther && split.isStacked();
        ConversationPage view = ConversationPage.from(front);
        ChatLineFilter filter = ChatLineFilter.of(view);
        frame.advanceFill(Borderless.fillOf(window));
        int chatWidth = WindowPlacement.drawnChatWidth(window, minecraft,
                screenWidth);
        if (besideOther && !stacked) {
            double boxWidth = WindowPlacement.windowBounds(window, minecraft,
                    screenWidth, screenHeight).width;
            double[] side = split.box(front.equals(split.first()), 0.0D, 0.0D,
                    boxWidth, 1.0D);
            chatWidth = WindowPlacement.chatWidthForBox(side[2] - side[0], minecraft);
        }
        float windowChatWidth = chatWidth / chat.func_146244_h() + 6.0F;
        ConversationPage frontPage = ConversationPage.from(front);
        ChatMemberList.measure(frame.members,
                ChatLayout.getMembersWidth(frontPage), windowChatWidth,
                ChatTimestampColumn.of(frame, minecraft.fontRenderer)
                        .messageX());
        frame.advancePanels(frontPage);
        Integer unread = view == null ? null
                : ClientChatChannelViews.unreadDividerLine(view);
        List<ChatLine> own = ChatWindowLines.forWindow(minecraft, chat,
                frame, filter, chatWidth,
                unread == null ? 0 : unread.intValue());
        List<ChatLine> lines = own != null ? own
                : ClientChatChannelViews.visibleLines(drawn, filter);
        frame.lines = lines;
        frame.view = view;
        if (front == null) {
            frame.drawn = false;
            frame.bands.reset(lines, 0, 1.0F);
            return;
        }
        frame.resolveDividerRow(lines, unread);
        frame.resolveRows();
        WindowPlacement.Box box = WindowPlacement.windowBounds(
                window, minecraft, screenWidth, screenHeight);
        float scale = chat.func_146244_h();
        frame.begin(box, scale, opening.getTranslationX(),
                opening.getTranslationY());
        frame.showSplit(besideOther ? split : null, front,
                besideOther ? split.other(front) : null);
        double wholeRoom = frame.room;
        if (stacked) {
            layInHalf(frame, minecraft, WindowDrawing.pageBox(frame),
                    front.equals(split.first()));
        }
        float room = (float)frame.room;
        ClientChatChannelViews.holdPosition(view, frame);
        double roomLines = frame.roomLines();
        double scrollTarget = view == null ? 0.0D
                : ClientChatChannelViews.getScroll(view, frame.contentRows(),
                        roomLines);
        double scroll = view == null ? 0.0D
                : ClientChatChannelViews.renderedScroll(view, scrollTarget);
        frame.renderedScrollLines = scroll;
        frame.historyMoving = Math.abs(scroll - scrollTarget) > 0.001D;
        frame.drawn = true;
        if (view != null) {
            String scope = ClientChatContextHistory.scopeOf(ConversationPage.viewedConversation(view));
            if (scope.length() > 0) {
                ClientChatContextHistory.request(ConversationPage.viewedConversation(view), scope);
            }
            double maximum = Math.max(0.0D,
                    frame.contentRows() - Math.max(1.0D, roomLines));
            ClientChatOlderHistory.requestIfAtTop(minecraft, view, lines,
                    maximum > 0.0D && scroll >= maximum - 0.01D);
        }
        LostTalesUiHitBox shownBox = frame.drawnBox();
        float blurOpacity = opening.getOpacity();
        WindowDrawing.cutBehind(shownBox, blurOpacity);
        int ring = WindowPlacement.FRAME_WIDTH;
        LostTalesGuiRegionBlur blur = LostTalesGuiRegionBlur.getInstance();
        double blurLeft = shownBox.left - ring;
        double blurRight = shownBox.left + shownBox.width + ring;
        double blurTop = shownBox.top - ring;
        double blurBottom = shownBox.top + shownBox.height + ring;
        double historyTop = Math.max(blurTop, Math.min(blurBottom,
                frame.drawnBaseline() - wholeRoom));
        double historyBottom = Math.max(historyTop, Math.min(blurBottom,
                frame.drawnBaseline() + WindowPlacement.lineHeight(minecraft)));
        blur.drawFramedBand(blurLeft, blurTop, blurRight, historyTop,
                blurTop, blurBottom, null, blurOpacity);
        blur.drawFramedBand(blurLeft, historyTop, blurRight, historyBottom,
                blurTop, blurBottom, BACKDROP_FADE_WEIGHTS, blurOpacity);
        blur.drawFramedBand(blurLeft, historyBottom, blurRight, blurBottom,
                blurTop, blurBottom, null, blurOpacity);
        WindowDrawing.beginStackFade(minecraft, frame, shownBox);
        // Measured from the frame, not the box, otherwise heads and emoji would sit half a pixel
        // off their texels.
        ChatTimestampColumn columns =
                ChatTimestampColumn.of(frame, minecraft.fontRenderer);
        float originX = (float)LostTalesDisplayPixels.snap(
                frame.contentLeft() + columns.messageX() * scale);
        float originY = (float)frame.linesBaseline();
        drawWindow(minecraft, chat, frame, filter, lines, scroll, room,
                originX, originY, true, opening, chatWidth, columns,
                frame.contentLeft());
        if (besideOther && frame.splitPage == null) {
            drawBeside(minecraft, window, ConversationPage.from(split.other(front)),
                    WindowDrawing.otherSideBox(frame), opening);
        }
    }

    private static void layInHalf(ChatFrame frame, Minecraft minecraft,
                                  LostTalesUiHitBox half, boolean top) {
        if (half == null) {
            return;
        }
        double reach = WindowSplit.DIVIDER / 2 + 1;
        if (top) {
            frame.layLinesIn(half.top, half.top + half.height + reach
                    - WindowPlacement.lineHeight(minecraft));
        } else {
            frame.layLinesIn(half.top - reach, frame.drawnBaseline());
        }
    }

    static void drawBeside(Minecraft minecraft, Window window, ConversationPage view,
                           LostTalesUiHitBox box,
                           LostTalesGuiAnimationSample opening) {
        if (minecraft == null || minecraft.ingameGUI == null || window == null
                || view == null || box == null) {
            return;
        }
        GuiNewChat chat = minecraft.ingameGUI.getChatGUI();
        ChatFrame front = ChatFrame.of(window);
        ChatFrame frame = front.besideFrame();
        if (frame != front) {
            frame.beginAs(front);
            frame.advancePanels(view);
        }
        WindowSplit split = front.split;
        if (split != null && split.isStacked()) {
            layInHalf(frame, minecraft, box, split.first().equals(front.splitOther));
        }
        ChatLineFilter filter = ChatLineFilter.of(view);
        float scale = chat.func_146244_h();
        int chatWidth = WindowPlacement.chatWidthForBox(box.width, minecraft);
        ChatMemberList.measure(frame.members,
                ChatLayout.getMembersWidth(view), chatWidth / scale + 6.0F,
                ChatTimestampColumn.of(frame, minecraft.fontRenderer)
                        .messageX());
        Integer unread = ClientChatChannelViews.unreadDividerLine(view);
        List<ChatLine> lines = ChatWindowLines.forWindow(minecraft, chat,
                frame, filter, chatWidth, unread == null ? 0 : unread.intValue());
        if (lines == null) {
            return;
        }
        frame.lines = lines;
        frame.view = view;
        frame.resolveDividerRow(lines, unread);
        frame.resolveRows();
        ClientChatChannelViews.holdPosition(view, frame);
        double scroll = ClientChatChannelViews.renderedScroll(view,
                ClientChatChannelViews.getScroll(view, frame.contentRows(),
                        frame.roomLines()));
        frame.renderedScrollLines = scroll;
        ChatTimestampColumn columns =
                ChatTimestampColumn.of(frame, minecraft.fontRenderer);
        float originX = (float)LostTalesDisplayPixels.snap(
                box.left + columns.messageX() * scale);
        drawWindow(minecraft, chat, frame, filter, lines, scroll,
                (float)frame.room, originX, (float)frame.linesBaseline(), true,
                opening, chatWidth, columns, box.left);
        frame.clearMarks();
        frame.clearAvatars();
        frame.members.clearDrawn();
    }

    private static void drawFeed(Minecraft minecraft, GuiNewChat chat,
                                 List<ChatLine> drawn, int screenWidth,
                                 int screenHeight, float partialTicks) {
        ChatFrame frame = ChatFrame.feed();
        List<ConversationPage> feedPages = ChatLayout.feedPages();
        ChatLineFilter filter = ChatLayout.feedFilter();
        float typingShare = ChatFeedTyping.advance(
                ChatFeedTyping.segments(feedPages), System.nanoTime());
        List<ChatLine> own = ChatWindowLines.forFeed(minecraft, chat, filter);
        List<ChatLine> lines = own != null ? own
                : ClientChatChannelViews.visibleLines(drawn, filter);
        frame.lines = lines;
        frame.view = null;
        frame.resolveDividerRow(lines, null);
        frame.resolveRows();
        if (LostTalesConfig.windowBackgroundBlur
                && LostTalesConfig.enableGuiBackgroundBlur
                && (typingShare > 0.0F || !lines.isEmpty()
                        && lines.get(0) != null
                        && minecraft.ingameGUI.getUpdateCounter()
                                - lines.get(0).getUpdatedCounter()
                                        < ChatFeedPlacement.fadeTicks())) {
            LostTalesGuiRegionBlur.getInstance().capture(minecraft,
                    partialTicks, (float)LostTalesConfig.guiBlurStrength);
        }
        WindowPlacement.Box box = ChatFeedPlacement.bounds(
                minecraft, screenWidth, screenHeight);
        float scale = chat.func_146244_h();
        frame.begin(box, scale, 0.0F, 0.0F);
        frame.drawn = true;
        ChatTimestampColumn columns = ChatTimestampColumn.feed();
        float originX = (float)LostTalesDisplayPixels.snap(
                frame.drawnLeft() + columns.messageX() * scale);
        float baseline = (float)frame.drawnBaseline();
        float lift = snapToDisplayPixels(minecraft,
                typingShare * LINE_HEIGHT * scale);
        int chatWidth = ChatFeedPlacement.chatWidth(minecraft);
        drawWindow(minecraft, chat, frame, filter, lines, 0.0D,
                (float)frame.room, originX, baseline - lift, false,
                LostTalesGuiAnimationSample.SETTLED, chatWidth, columns,
                frame.drawnLeft());
        if (typingShare > 0.0F) {
            drawFeedTyping(minecraft, ChatFeedTyping.shown(), originX,
                    baseline, lift, scale, chatWidth, columns);
        }
    }

    private static void drawFeedTyping(Minecraft minecraft,
                                       List<ChatFeedTyping.Segment> segments,
                                       float originX, float baseline,
                                       float lift, float scale,
                                       int chatWidth,
                                       ChatTimestampColumn columns) {
        FontRenderer font = minecraft.fontRenderer;
        int alpha = Math.round(255.0F
                * WindowStyle.opacity(minecraft));
        if (segments.isEmpty() || font == null
                || alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        ChatFeedAlignment alignment = ChatFeedAlignment.current();
        float panelLeft = -columns.messageX();
        float panelRight = panelLeft
                + MathHelper.ceiling_float_int(chatWidth / scale) + 6.0F;
        int room = (int)ChatTimestampColumn.feedRowRoom(panelRight - panelLeft);
        LostTalesUiSheet bubble = LostTalesUiSheet.SPEECH_BUBBLE;
        List<String> prefixes = new ArrayList<String>();
        List<String> words = new ArrayList<String>();
        int used = 0;
        for (ChatFeedTyping.Segment segment : segments) {
            String prefix = (segment.page.isWhisper()
                    ? ChatNames.channel(LostTalesWords.LANG, ChatChannel.WHISPER)
                    : ClientChatChannelState.displayName(segment.page)) + ": ";
            String said = ChatTypingLine.words(segment.names);
            int width = font.getStringWidth(prefix) + bubble.getWidth()
                    + FEED_TYPING_BUBBLE_GAP + ChatTypingLine.width(font, said);
            int gap = prefixes.isEmpty() ? 0 : FEED_TYPING_SEGMENT_GAP;
            if (!prefixes.isEmpty() && used + gap + width > room) {
                break;
            }
            prefixes.add(prefix);
            words.add(said);
            used += gap + width;
        }
        float rowBottom = baseline - lift + LINE_HEIGHT * scale;
        boolean clipped = LostTalesUiClip.beginRows(minecraft,
                baseline - LINE_HEIGHT * scale, baseline, true);
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(originX, rowBottom, 0.0F);
            GL11.glScalef(scale, scale, 1.0F);
            LostTalesGuiRegionBlur.getInstance().drawFadedRegionInTransform(
                    panelLeft, -LINE_HEIGHT, panelRight, 0.0F,
                    alignment.bandWeights(), originX, rowBottom, scale,
                    alpha / 255.0F);
            drawChatBackdrop(panelLeft, -LINE_HEIGHT, panelRight, 0.0F,
                    alpha / 2, LostTalesUiTheme.primaryRgb(),
                    alignment.bandWeights());
            GL11.glEnable(GL11.GL_BLEND);
            int start = Math.round(floorToStackPixel(alignment.rowShift(room,
                    0.0F, Math.min(used, room) - 1.0F)));
            int x = start;
            int y = -TEXT_OFFSET;
            long now = System.nanoTime();
            for (int index = 0; index < prefixes.size(); index++) {
                if (index > 0) {
                    x += FEED_TYPING_SEGMENT_GAP;
                }
                ConversationPage page = segments.get(index).page;
                LostTalesUiInk.drawText(font,
                        prefixes.get(index), x, y,
                        ClientChatChannelState.displayColor(page), alpha);
                x += font.getStringWidth(prefixes.get(index));
                bubble.drawWithShadow(x, y + WindowStyle.centredBoxTop(bubble.getHeight()),
                        alpha);
                x += bubble.getWidth() + FEED_TYPING_BUBBLE_GAP;
                x += ChatTypingLine.draw(font, words.get(index), x, y,
                        used > room ? room - (x - start) : Integer.MAX_VALUE,
                        alpha, now);
            }
        } finally {
            GL11.glPopMatrix();
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            LostTalesUiClip.end(clipped);
        }
    }

    static List<ChatLine> getDrawnLines(GuiNewChat chat)
            throws IllegalAccessException {
        if (chat == null || DRAWN_LINES == null) {
            return null;
        }
        @SuppressWarnings("unchecked")
        List<ChatLine> lines = (List<ChatLine>)DRAWN_LINES.get(chat);
        return lines;
    }

    static Band bandAt(Minecraft minecraft, float mouseX, float mouseY) {
        if (minecraft == null || minecraft.ingameGUI == null) {
            return null;
        }
        GuiNewChat chat = minecraft.ingameGUI.getChatGUI();
        if (chat == null || !chat.getChatOpen()) {
            return null;
        }
        try {
            // A window covered by another owns nothing under it.
            List<ChatFrame> frames = ChatFrame.drawn();
            for (int index = frames.size() - 1; index >= 0; index--) {
                ChatFrame frame = frames.get(index);
                ChatLineBands bands = frame.bands;
                List<ChatLine> lines = frame.lines;
                if (lines != null && bands.describes(lines, lines.size())) {
                    int band = bands.find(mouseX, mouseY);
                    if (band >= 0) {
                        return new Band(frame, lines, bands.viewIndexOf(band),
                                bands.localX(band, mouseX),
                                mouseX < bands.leftOf(band));
                    }
                }
                if (frame.contains(mouseX, mouseY)) {
                    return null;
                }
            }
            return null;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    // Replaces GuiNewChat.func_146236_a, whose 9px math doesn't match what's drawn.
    static Hit hitAt(Minecraft minecraft, float mouseX, float mouseY) {
        if (minecraft == null || minecraft.ingameGUI == null
                || minecraft.fontRenderer == null) {
            return null;
        }
        Hit avatar = avatarHitAt(minecraft, mouseX, mouseY);
        if (avatar != null) {
            return avatar;
        }
        Band band = bandAt(minecraft, mouseX, mouseY);
        if (band == null) {
            return null;
        }
        if (band.inArea) {
            return null;
        }
        try {
            List<ChatLine> lines = band.lines;
            if (lines == null || band.viewIndex >= lines.size()
                    || lines.get(band.viewIndex) == null) {
                return null;
            }
            ChatLine hitLine = lines.get(band.viewIndex);
            IChatComponent lineRoot = hitLine.func_151461_a();
            float localX = band.localX;
            if (ChatLayoutMarker.isBodyRow(lineRoot)
                    && !ChatReactionMarker.isReactionRow(lineRoot)) {
                ChatRowMotion motion = ChatLineHover.rowMotion(
                        hitLine.getChatLineID(), System.nanoTime());
                if (motion != null) {
                    localX -= motion.endX();
                }
            }
            int cursor = 0;
            int index = -1;
            for (Object value : lineRoot) {
                if (!(value instanceof IChatComponent)) {
                    continue;
                }
                index++;
                IChatComponent part = (IChatComponent)value;
                if (ChatPrefixMarker.isHidden(part, true)) {
                    continue;
                }
                int start = cursor;
                cursor += LostTalesChatVisualStyle.partWidth(
                        minecraft.fontRenderer, part, true);
                if (localX < cursor) {
                    return new Hit(part, lineRoot, index, band, start,
                            cursor - start);
                }
            }
            return null;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static Hit avatarHitAt(Minecraft minecraft, float mouseX,
                                   float mouseY) {
        GuiNewChat chat = minecraft.ingameGUI.getChatGUI();
        if (chat == null || !chat.getChatOpen()) {
            return null;
        }
        List<ChatFrame> frames = ChatFrame.drawn();
        for (int index = frames.size() - 1; index >= 0; index--) {
            ChatFrame frame = frames.get(index);
            int chatLineId = frame.avatarLineAt(mouseX, mouseY);
            List<ChatLine> lines = frame.lines;
            if (chatLineId != 0 && lines != null) {
                for (int at = 0; at < lines.size(); at++) {
                    ChatLine line = lines.get(at);
                    if (line == null || line.getChatLineID() != chatLineId) {
                        continue;
                    }
                    IChatComponent row = line.func_151461_a();
                    int head = ChatAvatar.headIndex(row);
                    if (head < 0) {
                        continue;
                    }
                    IChatComponent part = partAt(row, head);
                    return part == null ? null : new Hit(part, row, head,
                            new Band(frame, lines, at, 0.0F, true), 0, 0);
                }
            }
            if (frame.contains(mouseX, mouseY)) {
                return null;
            }
        }
        return null;
    }

    private static IChatComponent partAt(IChatComponent row, int place) {
        int index = -1;
        for (Object value : row) {
            if (value instanceof IChatComponent && ++index == place) {
                return (IChatComponent)value;
            }
        }
        return null;
    }

    static final class Hit {
        final IChatComponent component;
        final IChatComponent line;
        final int index;
        final Band band;
        final int partLeft;
        final int partWidth;

        private Hit(IChatComponent component, IChatComponent line,
                    int index, Band band, int partLeft, int partWidth) {
            this.component = component;
            this.line = line;
            this.index = index;
            this.band = band;
            this.partLeft = partLeft;
            this.partWidth = partWidth;
        }

        float localX() {
            return this.band.localX;
        }
    }

    static final class Band {
        final ChatFrame frame;
        final List<ChatLine> lines;
        final int viewIndex;
        final float localX;
        final boolean inArea;

        private Band(ChatFrame frame, List<ChatLine> lines,
                     int viewIndex, float localX, boolean inArea) {
            this.frame = frame;
            this.lines = lines;
            this.viewIndex = viewIndex;
            this.localX = localX;
            this.inArea = inArea;
        }
    }


    private static void drawWindow(
            Minecraft minecraft, GuiNewChat chat, ChatFrame frame,
            ChatLineFilter filter, List<ChatLine> lines,
            double scrollLines, float room, float restingX,
            float restingY, boolean open,
            LostTalesGuiAnimationSample opening, int chatWidth,
            ChatTimestampColumn columns, double sideLeft) {
        ChatReactionMarker.readAs(frame.view);
        int scrollPosition = (int)Math.floor(Math.max(0.0D, scrollLines));
        float scrollSlide = (float)(Math.max(0.0D, scrollLines)
                - scrollPosition);
        float eligibleHeight = 0.0F;
        int totalLineCount = lines.size();
        int dividerIndex = open ? frame.dividerLineIndex : -1;
        int dividerDateIndex = open ? frame.dividerDateLineIndex : -1;
        int dividerRows = dividerIndex >= 0 ? 1 : 0;
        int totalRowCount = totalLineCount + dividerRows;
        ChatStackRows rows = frame.rows;
        if (!rows.describes(lines, totalLineCount, dividerIndex, open)) {
            rows.reset(lines, dividerIndex, open);
            frame.glide.relaid(lines, rows, dividerIndex, System.nanoTime());
        }
        ChatRowGlide glide = frame.glide;
        if (scrollLines > 0.0D && !glide.isCarried()) {
            glide.halt();
        }
        glide.advance(System.nanoTime(), stackPixelsPerUnit());
        int scrollRow = Math.min(scrollPosition, totalRowCount);
        float stackBase = rows.top(scrollRow);
        float slidePixels = scrollSlide * rows.height(scrollRow);
        float totalHeight = rows.total();
        float opacity = WindowStyle.opacity(minecraft);
        float scale = chat.func_146244_h();
        ChatLineBands bands = frame.bands;
        bands.reset(lines, totalLineCount, scale);
        if (totalLineCount <= 0) {
            if (!frame.isInHalf()) {
                frame.setStackTop(restingY - room);
            }
            if (!open) {
                return;
            }
        }

        int unscaledWidth = MathHelper.ceiling_float_int(chatWidth / scale);
        FontRenderer font = minecraft.fontRenderer;
        ChatFeedAlignment alignment = open ? ChatFeedAlignment.LEFT
                : ChatFeedAlignment.current();
        float roomUnscaled = room / scale;
        boolean roomToSpare = totalHeight <= roomUnscaled + 0.01F;
        float originX = restingX;
        float originY = restingY;
        // Rounded to whole display pixels. At a fraction of a pixel the heads' and emoji's texels
        // crawl.
        float stackOffset = snapToDisplayPixels(minecraft,
                (roomToSpare ? entryDisplacement(filter, scrollPosition) : 0.0F)
                        + slidePixels * scale);
        float offset = stackOffset / scale;

        float roomTop = stackBase + roomUnscaled
                + WindowPlacement.HISTORY_TOP_MARGIN / scale
                + Math.max(0.0F, offset);
        int placedRow = Math.min(totalRowCount - 1,
                rows.lastRowBelow(roomTop));
        int lastRow = Math.min(totalRowCount - 1,
                rows.lastRowBelow(roomTop + glide.deepestDrop()));
        float plannedHeight = placedRow < scrollRow ? 0.0F
                : rows.top(placedRow + 1) - stackBase;
        float topLift = placedRow < 0 ? 0.0F
                : glide.lift(ChatStackRows.isDividerRow(placedRow,
                        dividerIndex) ? dividerIndex
                        : lineOfRow(placedRow, dividerIndex));
        float clipTop = restingY - room
                - WindowPlacement.HISTORY_TOP_MARGIN;
        float clipBottom = restingY
                + WindowPlacement.lineHeight(minecraft);
        float topEdge = -roomUnscaled
                - WindowPlacement.HISTORY_TOP_MARGIN / scale;
        float bottomEdge = LINE_HEIGHT;
        float areaLeft = -columns.messageX();
        // Edges are snapped to the display grid on screen first, otherwise rounding would make them
        // shake while the area moves.
        float panelLeft = areaLeft;
        float windowRight = areaLeft + unscaledWidth + 6.0F;
        float panelRight = windowRight;
        if (open) {
            double screenLeft = sideLeft;
            double screenRight = LostTalesDisplayPixels.snap(
                    screenLeft + (unscaledWidth + 6.0F) * scale);
            panelLeft = (float)((screenLeft - originX) / scale);
            windowRight = (float)((screenRight - originX) / scale);
            panelRight = (float)((LostTalesDisplayPixels.snap(
                    screenRight - ChatMemberList.drawnWidth(frame) * scale)
                    - originX) / scale);
        }
        float messageLeft = columns.shows()
                ? Math.max(panelLeft, areaLeft + columns.separatorX())
                : panelLeft;
        float wordsLeft = columns.shows()
                ? messageLeft + ChatTimestampColumn.SEPARATOR_WIDTH
                : panelLeft;
        double areaClipLeft = open ? sideLeft
                : originX + panelLeft * scale;
        int panelAlpha = backdropAlpha(opacity, opening) / 2;
        int columnAlpha = Math.round(WindowStyle.INSET_ALPHA
                * opacity * opening.getOpacity());
        float ringLeft = panelLeft - WindowPlacement.FRAME_WIDTH / scale;
        float ringRight = windowRight
                + WindowPlacement.FRAME_WIDTH / scale;
        boolean reachesTop = totalHeight >= roomUnscaled - 0.01F;
        boolean full = open || totalRowCount <= 0 || reachesTop;
        if (!frame.isInHalf()) {
            frame.setStackTop(full ? restingY - room
                    : LostTalesDisplayPixels.snap(
                            restingY + stackOffset - plannedHeight * scale));
        }

        int firstRow = rows.firstRowShown(scrollRow, offset,
                (clipBottom - restingY) / scale);
        int firstLine = Math.max(0, lineOfRow(firstRow, dividerIndex));
        ToolbarPlace toolbar = open ? placeToolbar(minecraft, lines,
                firstLine, lastRow, dividerIndex, rows, glide, stackBase,
                opacity, opening) : null;
        float toolbarShare = frame.toolbarShare(toolbar == null ? 0
                : toolbar.chatLineId, frame.historyMoving, System.nanoTime());
        if (toolbarShare <= 0.0F) {
            toolbar = null;
        }
        float toolbarScale = LostTalesChatVisualStyle.stackSmallScale();
        float toolbarLeft = panelRight - 1.0F - SCROLLBAR_WIDTH
                - TOOLBAR_GAP - toolbarWidth() * toolbarScale;
        boolean jumpShown = open && advanceJumpButton(frame, scrollLines);
        int jumpWidth = jumpButtonWidth(minecraft.fontRenderer);
        float jumpLeft = (float)Math.floor((panelLeft + panelRight
                - jumpWidth) / 2.0F);
        float jumpTop = jumpButtonTop(frame, bottomEdge, originY, scale);
        Holes holes = new Holes();
        if (toolbar != null) {
            holes.add(toolbarLeft, toolbar.top + offset,
                    toolbarWidth() * toolbarScale,
                    TOOLBAR_HEIGHT * toolbarScale, CONTROL_DEPTH,
                    toolbarScale);
        }
        if (jumpShown) {
            holes.add(jumpLeft, jumpTop, jumpWidth, JUMP_BUTTON_HEIGHT,
                    CONTROL_DEPTH, 1.0F);
        }
        if (open) {
            placeChipHoles(holes, minecraft, font, lines, firstLine,
                    lastRow, dividerIndex, rows, glide, stackBase, opacity,
                    opening, alignment, unscaledWidth, offset);
        }

        GL11.glPushMatrix();
        boolean clipped = false;
        boolean masked = false;
        try {
            GL11.glTranslatef(originX, originY, 0.0F);
            GL11.glScalef(scale, scale, 1.0F);
            masked = beginHoles(ringLeft, topEdge, ringRight, bottomEdge,
                    holes);
            if (open) {
                // One backdrop for the whole area. A band per line could open seams while the stack
                // scrolls.
                drawChatBackdrop(panelLeft, messageLeft, topEdge,
                        panelRight, bottomEdge, panelAlpha,
                        LostTalesUiTheme.primaryRgb());
                if (columns.shows()) {
                    LostTalesUiInk.fillRect(panelLeft, topEdge, messageLeft, bottomEdge,
                            LostTalesUiInk.argb(
                                    LostTalesUiTheme.primaryRgb(),
                                    columnAlpha));
                }
                int areaArgb = LostTalesUiInk.argb(
                        LostTalesUiTheme.primaryRgb(), columnAlpha);
                int panelArgb = LostTalesUiInk.argb(
                        LostTalesUiTheme.primaryRgb(), panelAlpha);
                LostTalesUiInk.fillRect(ringLeft, topEdge, panelLeft, bottomEdge,
                        columns.shows() ? areaArgb : panelArgb);
                LostTalesUiInk.fillRect(windowRight, topEdge, ringRight, bottomEdge,
                        panelRight < windowRight ? areaArgb
                                : LostTalesUiInk.argb(LostTalesUiTheme.primaryRgb(),
                                        panelEndAlpha(panelAlpha)));
                float panelCurveLeft = originX + panelLeft * scale;
                float panelCurveRight = originX + panelRight * scale;
                if (columns.shows()) {
                    frame.contentEdge.first(areaArgb);
                    frame.contentEdge.from(originX + messageLeft * scale,
                            panelArgb, panelCurveLeft, panelCurveRight,
                            BACKDROP_FADE_WEIGHTS);
                } else {
                    frame.contentEdge.first(panelArgb, panelCurveLeft,
                            panelCurveRight, BACKDROP_FADE_WEIGHTS);
                }
                if (panelRight < windowRight) {
                    frame.contentEdge.from(originX + panelRight * scale,
                            areaArgb);
                }
                frame.contentShade.clear();
                float hatchedHeight = plannedHeight + topLift
                        + (totalLineCount <= 0 ? LINE_HEIGHT : 0.0F);
                if (totalHeight < roomUnscaled - 0.01F) {
                    LostTalesUiSheet.EMPTY_HATCH.drawTiledFadingFromMiddle(
                            wordsLeft, topEdge, panelRight,
                            hatchBottom(offset, hatchedHeight),
                            Math.round(EMPTY_HATCH_ALPHA * opacity
                                    * opening.getOpacity()));
                }
            }
            GL11.glPushMatrix();
            try {
                GL11.glTranslatef(0.0F, offset, 0.0F);
                clipped = open && LostTalesUiClip.beginRows(minecraft, clipTop,
                        clipBottom, true);
                String dividerLabel = unreadDividerLabel(frame, lines,
                        dividerIndex, dividerDateIndex);
                RowSizes sizes = RowSizes.of(open);
                int markedLineId = 0;
                int topmostIndex = ChatStackRows.isDividerRow(placedRow,
                        dividerIndex) ? -1 : lineOfRow(placedRow, dividerIndex);
                float appliedLift = 0.0F;
                float topHeadroom = open && reachesTop
                        ? WindowPlacement.HISTORY_TOP_MARGIN / scale : 0.0F;
                for (int lineIndex = firstLine;
                     lineIndex < lines.size(); lineIndex++) {
                    int rowIndex = rowOfLine(lineIndex, dividerIndex);
                    if (rowIndex > lastRow) {
                        break;
                    }
                    ChatLine line = lines.get(lineIndex);
                    if (line == null) {
                        continue;
                    }
                    if (ChatWindowLines.isSpacer(line)
                            && !olderNeighbourShown(minecraft, lines,
                                    lineIndex, dividerIndex, lastRow, open)) {
                        continue;
                    }
                    int rowHeight = rows.height(rowIndex);
                    float headroom = open && lineIndex == topmostIndex
                            && reachesTop
                            ? WindowPlacement.HISTORY_TOP_MARGIN : 0.0F;
                    int age = minecraft.ingameGUI.getUpdateCounter()
                            - line.getUpdatedCounter();
                    int feedTicks = ChatFeedPlacement.fadeTicks();
                    if (age >= feedTicks && !open) {
                        continue;
                    }
                    double fade = Math.max(0.0D, Math.min(1.0D,
                            (feedTicks - age) / (double)FEED_FADE_OUT_TICKS));
                    fade *= fade;
                    int alpha = Math.round(lineAlpha(
                            open ? 255 : (int)(255.0D * fade), line, opacity,
                            opening) * glide.shown(lineIndex));
                    alpha = LostTalesChatVisualStyle.distanceAlpha(alpha,
                            line.func_151461_a());
                    eligibleHeight += rowHeight;
                    int y = -(rows.top(rowIndex) - Math.round(stackBase));
                    float lift = glide.lift(lineIndex);
                    if (lift != appliedLift) {
                        GL11.glTranslatef(0.0F, appliedLift - lift, 0.0F);
                        appliedLift = lift;
                    }
                    float entry = alignment.slide(entrySlide(line));
                    float rowScale = sizes.scaleOf(line.func_151461_a());
                    float rowPivot = rowPivot(line.func_151461_a(), open,
                            rowScale);
                    if (open) {
                        float bandLeft = originX + entry * scale;
                        float bandTop = Math.max(clipTop, originY
                                + stackOffset + (y - lift - rowHeight) * scale
                                - headroom);
                        float bandBottom = Math.min(clipBottom,
                                originY + stackOffset + (y - lift) * scale);
                        float bandRight = Math.min(
                                bandLeft + unscaledWidth * scale,
                                originX + panelRight * scale);
                        if (bandBottom > bandTop) {
                            bands.add(lineIndex, bandLeft, bandRight, bandTop,
                                    bandBottom, Math.max(0.0F, rowPivot),
                                    rowScale, originX + panelLeft * scale);
                        }
                    }
                    if (alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
                        continue;
                    }
                    String noticeKey = ChatWindowLines.noticeKey(line);
                    if (noticeKey != null) {
                        drawNoticeRow(font, wordsLeft, panelRight,
                                y - rowHeight, noticeKey, alpha);
                        continue;
                    }
                    String dayLabel = ChatWindowLines.dateDividerLabel(line);
                    if (dayLabel != null) {
                        boolean unreadHere = lineIndex == dividerDateIndex;
                        drawDividerRow(font, wordsLeft, panelRight,
                                y - rowHeight,
                                unreadHere ? dividerLabel : dayLabel,
                                unreadHere ? UNREAD_DIVIDER_RGB
                                        : LostTalesChatVisualStyle.asideRgb(),
                                alpha);
                        continue;
                    }
                    boolean dividerHere = lineIndex == dividerIndex;
                    int backdropRgb = LostTalesUiTheme.primaryRgb();
                    boolean pinged = LostTalesChatPresentation.isPingedIn(
                            line.getChatLineID(), frame.view);
                    int mentionRgb = LostTalesChatVisualStyle.mentionLineRgb();
                    float flash = LostTalesChatPresentation.flashStrength(
                            line.getChatLineID());
                    if (open) {
                        flash = Math.max(flash,
                                ChatSearch.litShare(line.getChatLineID()));
                    }
                    boolean hoveredLine = open
                            && LostTalesChatPresentation.isHoveredLine(
                                    line.getChatLineID());
                    float hoverFade = open
                            ? LostTalesChatPresentation.lineHoverFade(
                                    line.getChatLineID(), hoveredLine)
                            : 0.0F;
                    int surfaceRgb = backdropRgb;
                    if (open) {
                        int bandRgb = lineBandRgb(backdropRgb,
                                LostTalesChatVisualStyle.selectedLineRgb(),
                                pinged, mentionRgb,
                                LostTalesChatVisualStyle
                                        .selectedMentionLineRgb(),
                                lineShare(line), flash,
                                LostTalesChatVisualStyle.replyHighlightRgb(),
                                LostTalesChatVisualStyle
                                        .selectedReplyHighlightRgb(),
                                hoverFade);
                        if (bandRgb != backdropRgb) {
                            recolourBackdrop(panelLeft, messageLeft,
                                    y - rowHeight - headroom / scale,
                                    panelRight, y, panelAlpha, backdropRgb,
                                    bandRgb);
                        }
                        surfaceRgb = bandRgb;
                        if (columns.shows()) {
                            int areaRgb = lineBandRgb(
                                    LostTalesUiTheme.primaryRgb(),
                                    LostTalesChatVisualStyle.selectedLineRgb(),
                                    pinged, mentionRgb,
                                    LostTalesChatVisualStyle
                                            .selectedMentionLineRgb(),
                                    lineShare(line), flash,
                                    LostTalesChatVisualStyle.replyHighlightRgb(),
                                    LostTalesChatVisualStyle
                                            .selectedReplyHighlightRgb(),
                                    hoverFade);
                            if (areaRgb != LostTalesUiTheme.primaryRgb()) {
                                recolour(ringLeft, ringLeft,
                                        y - rowHeight - headroom / scale,
                                        messageLeft, y, columnAlpha,
                                        LostTalesUiTheme.primaryRgb(),
                                        areaRgb, FLAT_WEIGHTS);
                            }
                        } else if (bandRgb != backdropRgb) {
                            recolour(ringLeft, ringLeft,
                                    y - rowHeight - headroom / scale,
                                    panelLeft, y, panelAlpha, backdropRgb,
                                    bandRgb, FLAT_WEIGHTS);
                        }
                        if (bandRgb != backdropRgb
                                && panelRight >= windowRight) {
                            recolour(windowRight, windowRight,
                                    y - rowHeight - headroom / scale,
                                    ringRight, y, panelEndAlpha(panelAlpha),
                                    backdropRgb, bandRgb, FLAT_WEIGHTS);
                        }
                        if (pinged) {
                            float barLeft = panelLeft + MENTION_BAR_INSET;
                            drawMentionBar(barLeft, barLeft + MENTION_BAR_WIDTH,
                                    y - rowHeight - headroom / scale, y,
                                    mentionSpan(lines, lineIndex, dividerIndex,
                                            rows, stackBase, topmostIndex,
                                            topHeadroom),
                                    alpha, mentionRgb);
                        }
                    }
                    GL11.glPushMatrix();
                    GL11.glTranslatef(entry, 0.0F, 0.0F);
                    if (!open) {
                        LostTalesGuiRegionBlur.getInstance()
                                .drawFadedRegionInTransform(
                                        panelLeft, y - rowHeight,
                                        panelRight, y,
                                        alignment.bandWeights(),
                                        originX + entry * scale,
                                        originY + stackOffset - lift * scale,
                                        scale, alpha / 255.0F);
                    }
                    if (!open) {
                        int replyRgb =
                                LostTalesChatVisualStyle.replyHighlightRgb();
                        int color = lineBandRgb(backdropRgb, backdropRgb,
                                pinged, mentionRgb, mentionRgb,
                                lineShare(line), flash, replyRgb, replyRgb,
                                0.0F);
                        drawChatBackdrop(panelLeft,
                                y - rowHeight - headroom / scale,
                                panelRight, y, alpha / 2, color,
                                alignment.bandWeights());
                        surfaceRgb = color;
                    }
                    if (!open && pinged && alignment.hasMentionBar()) {
                        float barLeft = alignment == ChatFeedAlignment.RIGHT
                                ? panelRight - MENTION_BAR_WIDTH
                                : panelLeft;
                        drawMentionBar(barLeft, barLeft + MENTION_BAR_WIDTH,
                                y - rowHeight - headroom / scale, y,
                                mentionSpan(lines, lineIndex, dividerIndex,
                                        rows, stackBase, topmostIndex,
                                        topHeadroom),
                                alpha, mentionRgb);
                    }
                    GL11.glPopMatrix();
                    if (dividerHere) {
                        int dividerBottom = -(rows.dividerLineBottom()
                                - Math.round(stackBase));
                        drawDividerRow(font, wordsLeft,
                                panelRight, dividerBottom - LINE_HEIGHT,
                                dividerLabel, UNREAD_DIVIDER_RGB, alpha);
                    }
                    if (open && columns.shows() && hoverFade > 0.0F
                            && showsTimeInColumn(lines, lineIndex)) {
                        Long said = ClientChatChannelViews.timeOf(
                                line.getChatLineID());
                        if (said != null) {
                            boolean areaCut = LostTalesUiClip.begin(minecraft,
                                    areaClipLeft, Double.NaN, clipTop,
                                    clipBottom, true);
                            try {
                                drawColumnTime(font, columns, areaLeft,
                                        ChatTimestampFormatter.formatDrawnTime(
                                                said.longValue()),
                                        stampTextTop(y, rowHeight,
                                                messageCentreShift(lines,
                                                        lineIndex, rows,
                                                        dividerIndex),
                                                sizes.small),
                                        Math.round(alpha * hoverFade));
                            } finally {
                                LostTalesUiClip.end(areaCut);
                            }
                        }
                    }
                    GL11.glPushMatrix();
                    GL11.glTranslatef(entry, 0.0F, 0.0F);
                    GL11.glEnable(GL11.GL_BLEND);
                    IChatComponent component = line.func_151461_a();
                    float rowShift = feedRowShift(font, component, alignment,
                            ChatTimestampColumn.feedRowRoom(
                                    windowRight - panelLeft),
                            rowPivot, rowScale);
                    if (open && ChatReplyMarker.isQuoteRow(component)) {
                        drawQuoteSpine(y, rowScale, alpha);
                    }
                    boolean reactionRow =
                            ChatReactionMarker.isReactionRow(component);
                    GL11.glPushMatrix();
                    GL11.glTranslatef(rowShift, reactionRow
                            ? reactionTextTop(y, rowHeight, rowScale)
                            : y - (float)TEXT_OFFSET, 0.0F);
                    if (rowPivot >= 0.0F) {
                        GL11.glTranslatef(rowPivot * (1.0F - rowScale),
                                reactionRow ? 0.0F
                                        : LostTalesChatVisualStyle
                                                .stackRowTopOffset(rowScale),
                                0.0F);
                        GL11.glScalef(rowScale, rowScale, 1.0F);
                    }
                    ChatHeadMarker.Data marker = findMarker(component);
                    ChatRowMotion rowMotion = open && !reactionRow
                            && ChatLayoutMarker.isBodyRow(component)
                            ? ChatLineHover.rowMotion(line.getChatLineID(),
                                    System.nanoTime())
                            : null;
                    int[] quoteCut = ChatReplyMarker.cutOf(component);
                    if (quoteCut != null) {
                        drawCutQuote(font, component, marker,
                                line.getChatLineID(), surfaceRgb, alpha, open,
                                quoteCut);
                    } else {
                        ChatRunBackdrops.draw(font, component,
                                line.getChatLineID(), surfaceRgb, alpha, open,
                                rowMotion);
                        LostTalesChatVisualStyle.drawFormatted(font,
                                component, marker, 0, 0, alpha, open,
                                rowMotion, line.getChatLineID());
                    }
                    drawHead(minecraft, font, component,
                            HEAD_TOP_OFFSET, alpha, open);
                    ChatWorldMark.drawIn(font, component, open, alpha);
                    if (open && ChatLayoutMarker.isHeaderRow(component)) {
                        drawHeaderStamp(font, component, rowScale,
                                sizes.small, alpha);
                    }
                    if (open && reactionRow
                            && LostTalesChatPresentation.isReactable(
                                    line.getChatLineID())) {
                        drawReactionAddButton(font, component, alpha);
                    }
                    if (open && line.getChatLineID() != markedLineId
                            && !ChatWindowLines.isSpacer(line)
                            && !ChatReactionMarker.isReactionRow(component)
                            && !ChatLayoutMarker.isHeaderRow(component)
                            && !ChatReplyMarker.isQuoteRow(component)) {
                        markedLineId = line.getChatLineID();
                        float wordsShift = rowMotion == null ? 0.0F
                                : rowMotion.endX();
                        GL11.glPushMatrix();
                        GL11.glTranslatef(wordsShift, 0.0F, 0.0F);
                        drawDeliveryMark(frame, font, component,
                                markedLineId, alpha,
                                panelRight - entry - rowShift - wordsShift,
                                originX + (entry + rowShift + wordsShift)
                                        * scale,
                                originY + stackOffset
                                        + (y - lift - TEXT_OFFSET) * scale,
                                scale, clipTop, clipBottom);
                        GL11.glPopMatrix();
                    }
                    GL11.glPopMatrix();
                    GL11.glPopMatrix();
                    GL11.glDisable(GL11.GL_ALPHA_TEST);
                }
                if (appliedLift != 0.0F) {
                    GL11.glTranslatef(0.0F, appliedLift, 0.0F);
                }
                if (open && columns.shows()) {
                    boolean areaCut = LostTalesUiClip.begin(minecraft, areaClipLeft,
                            Double.NaN, clipTop, clipBottom, true);
                    try {
                        drawAvatars(minecraft, frame, lines, firstLine,
                                lastRow, dividerIndex, rows, glide, stackBase,
                                opacity, opening, columns, areaLeft,
                                originX, originY + stackOffset, scale,
                                clipTop, clipBottom, areaClipLeft);
                    } finally {
                        LostTalesUiClip.end(areaCut);
                    }
                }
            } finally {
                LostTalesUiClip.end(clipped);
                clipped = false;
                GL11.glPopMatrix();
            }
            if (!full) {
                frame.setStackTop(LostTalesDisplayPixels.snap(
                        restingY + stackOffset
                                - (eligibleHeight + (dividerIndex >= 0
                                        ? rows.height(dividerIndex + 1) : 0))
                                        * scale));
            }

            if (open && totalLineCount <= 0) {
                int inviteAlpha = Math.round(255.0F * opacity
                        * opening.getOpacity());
                GL11.glEnable(GL11.GL_BLEND);
                LostTalesUiCutName.drawText(font, "§o"
                                + StatCollector.translateToLocal(
                                        "gui.losttales.chat.empty"),
                        0, -TEXT_OFFSET,
                        Math.max(20, Math.round(panelRight) - 4),
                        LostTalesChatVisualStyle.asideRgb(), inviteAlpha);
                if (frame.view != null && frame.view.showsWhisperLog()) {
                    drawNoticeRow(font, 0.0F, panelRight,
                            -2.0F * LINE_HEIGHT, ConversationPage.WHISPERS_LOGGED_KEY,
                            inviteAlpha);
                }
            }
            if (open) {
                if (columns.shows() && columns.separatorX() >= 0.0F) {
                    LostTalesUiRules.drawVerticalRule(areaLeft + columns.separatorX(),
                            areaLeft + columns.separatorX()
                                    + ChatTimestampColumn.SEPARATOR_WIDTH,
                            topEdge, bottomEdge,
                            Math.round(255.0F * opening.getOpacity()));
                }
                if (panelRight < windowRight) {
                    ChatMemberList.draw(minecraft, font, frame, panelRight,
                            topEdge, bottomEdge, windowRight, clipTop,
                            clipBottom, originX, originY, scale, columnAlpha,
                            Math.round(255.0F * opacity
                                    * opening.getOpacity()));
                } else {
                    frame.members.clearDrawn();
                }
                int fadeAlpha = Math.round(LostTalesUiRules.EDGE_FADE_ALPHA * opacity
                        * opening.getOpacity());
                GL11.glPushMatrix();
                GL11.glTranslatef(0.0F, 0.0F, SHADE_DEPTH);
                drawEdgeFade(panelLeft, panelRight, topEdge, bottomEdge,
                        WindowStyle.TOP_EDGE_FADE_HEIGHT, fadeAlpha);
                drawEdgeFade(panelLeft, panelRight, bottomEdge, topEdge,
                        WindowStyle.BOTTOM_EDGE_FADE_HEIGHT, fadeAlpha);
                drawFlatEdgeFades(ringLeft, panelLeft, topEdge, bottomEdge,
                        fadeAlpha);
                if (panelRight < windowRight) {
                    drawFlatEdgeFades(panelRight, ringRight, topEdge,
                            bottomEdge, fadeAlpha);
                }
                GL11.glPopMatrix();
                int shadeArgb = LostTalesUiInk.argb(LostTalesUiTheme.primaryRgb(),
                        fadeAlpha);
                frame.contentShade.first(shadeArgb,
                        originX + panelLeft * scale,
                        originX + panelRight * scale, SHADE_RAMP);
                if (panelRight < windowRight) {
                    frame.contentShade.from(originX + panelRight * scale,
                            shadeArgb);
                }
            }
            endHoles(masked);
            masked = false;
            frame.scrollbarRight = 0.0F;
            if (open) {
                drawScrollbar(frame, panelRight, topEdge, bottomEdge,
                        totalHeight, roomUnscaled, stackBase + slidePixels,
                        opacity * opening.getOpacity(), originX, originY,
                        scale);
            }
            frame.toolbarLeft = 0.0F;
            frame.toolbarTop = 0.0F;
            frame.toolbarRight = 0.0F;
            frame.toolbarBottom = 0.0F;
            frame.toolbarKinds = new int[0];
            frame.toolbarWhy = new String[0];
            frame.toolbarChatLineId = 0;
            frame.jumpPillLeft = 0.0F;
            frame.jumpPillTop = 0.0F;
            frame.jumpPillRight = 0.0F;
            frame.jumpPillBottom = 0.0F;
            if (toolbar != null || jumpShown) {
                int controlAlpha = Math.round(255.0F * opacity
                        * opening.getOpacity());
                boolean controlsClipped = LostTalesUiClip.beginRows(minecraft,
                        clipTop, clipBottom, true);
                try {
                    if (toolbar != null) {
                        GL11.glPushMatrix();
                        try {
                            GL11.glTranslatef(0.0F, offset, 0.0F);
                            drawMessageToolbar(frame, toolbar.chatLineId,
                                    toolbarLeft, toolbar.top, toolbarScale,
                                    Math.round(controlAlpha * toolbarShare),
                                    originX, originY + stackOffset, scale);
                        } finally {
                            GL11.glPopMatrix();
                        }
                    }
                    if (jumpShown) {
                        drawJumpButton(minecraft, frame, jumpLeft, jumpTop,
                                jumpWidth, bottomEdge, controlAlpha, originX,
                                originY, scale);
                    }
                } finally {
                    LostTalesUiClip.end(controlsClipped);
                }
            }
        } finally {
            endHoles(masked);
            GL11.glPopMatrix();
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
        }
    }

    static boolean olderNeighbourShown(Minecraft minecraft,
                                       List<ChatLine> lines, int lineIndex,
                                       int dividerIndex, int lastRow,
                                       boolean open) {
        int older = lineIndex + 1;
        if (older >= lines.size() || lines.get(older) == null) {
            return false;
        }
        if (rowOfLine(older, dividerIndex) > lastRow) {
            return false;
        }
        if (open) {
            return true;
        }
        int age = minecraft.ingameGUI.getUpdateCounter()
                - lines.get(older).getUpdatedCounter();
        return age < ChatFeedPlacement.fadeTicks();
    }

    static int rowOfLine(int lineIndex, int dividerIndex) {
        return dividerIndex >= 0 && lineIndex > dividerIndex
                ? lineIndex + 1 : lineIndex;
    }

    static int lineOfRow(int row, int dividerIndex) {
        return dividerIndex >= 0 && row > dividerIndex ? row - 1 : row;
    }

    static float toolbarTop(int rowBottom, int rowHeight, int wordsPixels,
                            int smallPixels, float unitPixels) {
        int spare = LostTalesUiInk.CAP_HEIGHT * wordsPixels - TOOLBAR_HEIGHT * smallPixels;
        return rowBottom - rowHeight + WindowStyle.ROW_TEXT_TOP
                + Math.floorDiv(spare, 2) / Math.max(0.001F, unitPixels);
    }

    static float hatchBottom(float offset, float hatchedHeight) {
        return Math.min(0.0F,
                offset - hatchedHeight - ChatStackRows.SPACER_HEIGHT);
    }

    private static float feedRowShift(FontRenderer font, IChatComponent row,
                                      ChatFeedAlignment alignment,
                                      float areaWidth, float rowPivot,
                                      float rowScale) {
        if (alignment == ChatFeedAlignment.LEFT || row == null
                || font == null) {
            return 0.0F;
        }
        float inkLeft = LostTalesChatVisualStyle.contentStart(row, false);
        float inkRight = LostTalesChatVisualStyle.inkEnd(font, row, false);
        if (rowPivot >= 0.0F) {
            inkLeft = rowPivot + (inkLeft - rowPivot) * rowScale;
            inkRight = rowPivot + (inkRight - rowPivot) * rowScale;
        }
        return floorToStackPixel(alignment.rowShift(areaWidth, inkLeft,
                inkRight));
    }

    // Drawn as a fine mesh with opacity per vertex. A single shaded quad would show a seam along
    // its diagonal.
    static void drawEdgeFade(float left, float right, float edge,
                             float limit, float height, int alpha) {
        LostTalesUiRules.drawEdgeFade(left, right, left, right, edge, limit, height, alpha,
                LostTalesUiTheme.primaryRgb(), true);
    }

    private static final float[] SHADE_RAMP = {1.0F, 0.0F};

    private static void drawFlatEdgeFades(float left, float right,
                                          float topEdge, float bottomEdge,
                                          int alpha) {
        LostTalesUiRules.drawEdgeFade(left, right, left, right, topEdge,
                bottomEdge, WindowStyle.TOP_EDGE_FADE_HEIGHT, alpha,
                LostTalesUiTheme.primaryRgb(), false);
        LostTalesUiRules.drawEdgeFade(left, right, left, right, bottomEdge,
                topEdge, WindowStyle.BOTTOM_EDGE_FADE_HEIGHT, alpha,
                LostTalesUiTheme.primaryRgb(), false);
    }

    private static float snapToDisplayPixels(Minecraft minecraft,
                                             float distance) {
        try {
            ScaledResolution resolution = new ScaledResolution(minecraft,
                    minecraft.displayWidth, minecraft.displayHeight);
            float factor = Math.max(1, resolution.getScaleFactor());
            return Math.round(distance * factor) / factor;
        } catch (RuntimeException unavailable) {
            return Math.round(distance);
        }
    }


    private static String unreadDividerLabel(ChatFrame frame,
                                             List<ChatLine> lines,
                                             int dividerIndex,
                                             int dividerDateIndex) {
        if (dividerIndex < 0 && dividerDateIndex < 0) {
            return "";
        }
        int firstUnread = dividerIndex >= 0 ? dividerIndex
                : dividerDateIndex - 1;
        int count = ChatWindowLines.messagesThrough(lines, firstUnread);
        String words = count == 1
                ? StatCollector.translateToLocal(
                        "gui.losttales.chat.unread_divider.one")
                : StatCollector.translateToLocalFormatted(
                        "gui.losttales.chat.unread_divider",
                        Integer.toString(count));
        long began = ClientChatChannelViews.unreadDividerTimestamp(
                frame.view);
        if (began > 0L && !ChatTimestampFormatter.isSameDay(began,
                System.currentTimeMillis())) {
            words = StatCollector.translateToLocalFormatted(
                    "gui.losttales.chat.unread_divider.dated", words,
                    ChatTimestampFormatter.formatDay(began));
        }
        return words;
    }

    private static void drawCutQuote(final FontRenderer font,
                                     final IChatComponent component,
                                     final ChatHeadMarker.Data marker,
                                     final int chatLineId, final int surfaceRgb,
                                     final int alpha, final boolean open,
                                     int[] cut) {
        LostTalesUiCutName.draw(0.0F, cut[1], cut[0], 0.0F,
                new LostTalesUiFading.FadingPainter() {
                    @Override
                    public void paint(float share) {
                        int shown = Math.round(alpha * share);
                        ChatRunBackdrops.draw(font, component, chatLineId,
                                surfaceRgb, shown, open, null);
                        LostTalesChatVisualStyle.drawFormatted(font,
                                component, marker, 0, 0, shown, open, null,
                                chatLineId);
                    }
                });
    }

    private static void drawNoticeRow(FontRenderer font, float wordsLeft,
                                      float panelRight, float top,
                                      String key, int alpha) {
        if (alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        float left = wordsLeft + 3.0F;
        float right = panelRight - 3.0F;
        if (right <= left) {
            return;
        }
        float pixel = Math.min(1.0F, LostTalesChatVisualStyle.stackSmallScale());
        float textTop = top + WindowStyle.ROW_TEXT_TOP + (pixel < 1.0F
                ? LostTalesChatVisualStyle.stackSmallTopOffset() : 0.0F);
        String words = "\u00a7o" + StatCollector.translateToLocal(key);
        int textWidth = font.getStringWidth(words);
        float room = (right - left) / pixel;
        float textX = textWidth <= room
                ? floorToStackPixel((left + right - (textWidth - 1) * pixel)
                        / 2.0F)
                : floorToStackPixel(left);
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(textX, textTop, 0.0F);
            GL11.glScalef(pixel, pixel, 1.0F);
            LostTalesUiCutName.drawText(font, words, 0.0F, 0, room,
                    LostTalesChatVisualStyle.asideRgb(), alpha);
        } finally {
            GL11.glPopMatrix();
        }
    }

    private static void drawDividerRow(FontRenderer font, float wordsLeft,
                                       float panelRight, float top,
                                       String label, int rgb, int alpha) {
        if (alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        float left = wordsLeft + 3.0F;
        float right = panelRight - 3.0F;
        if (right <= left) {
            return;
        }
        float pixel = Math.min(1.0F, LostTalesChatVisualStyle.stackSmallScale());
        float textTop = top + WindowStyle.ROW_TEXT_TOP + (pixel < 1.0F
                ? LostTalesChatVisualStyle.stackSmallTopOffset() : 0.0F);
        float ruleTop = textTop + (LostTalesUiInk.CAP_HEIGHT / 2) * pixel;
        int textWidth = label.length() == 0 ? 0
                : font.getStringWidth(label);
        float drawnWidth = textWidth * pixel;
        if (textWidth > 0 && drawnWidth < right - left - 24.0F) {
            float inkWidth = (textWidth - 1) * pixel;
            float textX = floorToStackPixel((left + right - inkWidth)
                    / 2.0F);
            float gapLeft = textX - 3.0F * pixel;
            float gapRight = textX + inkWidth + 3.0F * pixel;
            drawHorizontalFade(left, gapLeft, ruleTop, pixel,
                    rgb, 0, alpha);
            drawHorizontalFade(gapRight, right, ruleTop, pixel,
                    rgb, alpha, 0);
            int cap = (alpha << 24) | rgb;
            LostTalesUiInk.fillRect(gapLeft - pixel, ruleTop - pixel, gapLeft, ruleTop,
                    cap);
            LostTalesUiInk.fillRect(gapLeft - pixel, ruleTop + pixel, gapLeft,
                    ruleTop + 2.0F * pixel, cap);
            LostTalesUiInk.fillRect(gapRight, ruleTop - pixel, gapRight + pixel, ruleTop,
                    cap);
            LostTalesUiInk.fillRect(gapRight, ruleTop + pixel, gapRight + pixel,
                    ruleTop + 2.0F * pixel, cap);
            GL11.glPushMatrix();
            try {
                GL11.glTranslatef(textX, textTop, 0.0F);
                GL11.glScalef(pixel, pixel, 1.0F);
                LostTalesUiInk.drawText(font, label, 0, 0, rgb,
                        alpha);
            } finally {
                GL11.glPopMatrix();
            }
        } else {
            float centre = (left + right) / 2.0F;
            drawHorizontalFade(left, centre, ruleTop, pixel,
                    rgb, 0, alpha);
            drawHorizontalFade(centre, right, ruleTop, pixel,
                    rgb, alpha, 0);
        }
    }

    private static float snapToStackPixel(float x) {
        float pixelsPerUnit = LostTalesDisplayPixels.scaleFactor()
                * LostTalesChatVisualStyle.chatScale();
        return Math.round(x * pixelsPerUnit) / pixelsPerUnit;
    }

    private static void drawHorizontalFade(float left, float right,
                                           float top, float height, int rgb,
                                           int leftAlpha, int rightAlpha) {
        if (right <= left || height <= 0.0F || Math.max(leftAlpha, rightAlpha)
                < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        Tessellator tessellator = LostTalesUiInk.beginQuads(true);
        tessellator.setColorRGBA_I(rgb, rightAlpha);
        tessellator.addVertex(right, top + height, 0.0D);
        tessellator.addVertex(right, top, 0.0D);
        tessellator.setColorRGBA_I(rgb, leftAlpha);
        tessellator.addVertex(left, top, 0.0D);
        tessellator.addVertex(left, top + height, 0.0D);
        LostTalesUiInk.endQuads(tessellator, true);
    }

    private static final float SCROLLBAR_WIDTH = 2.0F;
    private static final float SCROLLBAR_MIN_THUMB = 8.0F;

    private static void drawScrollbar(ChatFrame frame,
                                      float panelRight, float topEdge,
                                      float bottomEdge, float contentHeight,
                                      float room, float offset,
                                      float opacity, float originX,
                                      float originY, float scale) {
        float wanted = frame.scrollbarProgress;
        long now = System.nanoTime();
        double elapsed = frame.scrollbarNanos == 0L ? 0.0D
                : (now - frame.scrollbarNanos) / 1.0E9D;
        frame.scrollbarNanos = now;
        frame.scrollbarProgress = (float)Motions.follow(
                MotionIds.CHAT_SCROLLBAR_FADE, wanted,
                frame.scrollbarWanted ? 1.0D : 0.0D, elapsed);
        int alpha = Math.round(255.0F * opacity * frame.scrollbarProgress);
        if (contentHeight <= room + 0.01F || contentHeight <= 0.0F
                || alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        float right = panelRight - 1.0F;
        float left = right - SCROLLBAR_WIDTH;
        float trackHeight = bottomEdge - topEdge;
        float thumbHeight = Math.max(SCROLLBAR_MIN_THUMB,
                trackHeight * room / contentHeight);
        float reach = Math.max(1.0F, contentHeight - room);
        float travel = trackHeight - thumbHeight;
        float thumbBottom = bottomEdge - travel
                * Math.max(0.0F, Math.min(1.0F, offset / reach));
        float thumbTop = thumbBottom - thumbHeight;
        LostTalesUiInk.fillRect(left, topEdge, right, bottomEdge,
                (Math.round(alpha * 0.35F) << 24)
                        | LostTalesUiTheme.primaryRgb());
        LostTalesUiInk.fillRect(left, thumbTop, right, thumbBottom,
                (alpha << 24)
                        | LostTalesUiTheme.secondaryRgb());
        frame.scrollbarLeft = originX + (left - 2.0F) * scale;
        frame.scrollbarRight = originX + (right + 1.0F) * scale;
        frame.scrollbarTrackTop = originY + topEdge * scale;
        frame.scrollbarTrackBottom = originY + bottomEdge * scale;
        frame.scrollbarThumbTop = originY + thumbTop * scale;
        frame.scrollbarThumbBottom = originY + thumbBottom * scale;
    }

    private static final int JUMP_BUTTON_HEIGHT = LostTalesUiFramedButton.HEIGHT;
    private static final int JUMP_ICON_GAP = 2;

    private static String jumpButtonLabel() {
        return StatCollector.translateToLocal("gui.losttales.chat.jump_to_present");
    }

    private static int jumpButtonWidth(FontRenderer font) {
        int label = font == null ? 0
                : Math.max(0, font.getStringWidth(jumpButtonLabel()) - 1);
        return LostTalesUiFramedButton.WIDE_INSET + LostTalesUiSheet.CHEVRON_1.getWidth()
                + JUMP_ICON_GAP + label + LostTalesUiFramedButton.WIDE_INSET;
    }

    private static boolean advanceJumpButton(ChatFrame frame,
                                             double scrollLines) {
        boolean wanted = frame.view != null && scrollLines > 0.5D;
        float progress = frame.jumpMotion.advance(System.nanoTime(), wanted);
        return progress > 0.02F;
    }

    private static float jumpButtonTop(ChatFrame frame,
                                       float bottomEdge, float originY,
                                       float scale) {
        float slide = (1.0F - frame.jumpMotion.clamped())
                * (JUMP_BUTTON_HEIGHT + 3.0F);
        float top = bottomEdge - 1.0F - JUMP_BUTTON_HEIGHT + slide;
        return (float)((LostTalesDisplayPixels.snap(
                originY + top * scale) - originY) / scale);
    }

    private static void drawJumpButton(Minecraft minecraft,
                                       ChatFrame frame, float left,
                                       float top, int width, float bottomEdge,
                                       int alpha, float originX,
                                       float originY, float scale) {
        if (alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        frame.jumpButtonMotion.advance(System.nanoTime(), frame.jumpHovered);
        float jumpLit = frame.jumpButtonMotion.lit();
        LostTalesUiFramedButton.drawSurface(left, top, width, JUMP_BUTTON_HEIGHT,
                jumpLit, Math.round(alpha
                        * WindowStyle.INSET_ALPHA / 255.0F));
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(left, top, 0.0F);
            LostTalesUiInk.drawText(minecraft.fontRenderer,
                    jumpButtonLabel(), LostTalesUiFramedButton.WIDE_INSET
                            + LostTalesUiSheet.CHEVRON_1.getWidth()
                            + JUMP_ICON_GAP,
                    (JUMP_BUTTON_HEIGHT - LostTalesUiInk.CAP_HEIGHT) / 2,
                    LostTalesUiInk.IVORY, alpha);
            drawWaitingCount(minecraft, frame, width, 0.0F, alpha);
        } finally {
            GL11.glPopMatrix();
        }
        LostTalesUiButton.drawGlyph(LostTalesUiSheet.CHEVRON_1,
                LostTalesUiSheet.CHEVRON_1_HOVER, frame.jumpButtonMotion,
                left + LostTalesUiFramedButton.WIDE_INSET,
                top + (JUMP_BUTTON_HEIGHT
                        - LostTalesUiSheet.CHEVRON_1.getHeight()) / 2, alpha);
        LostTalesUiFramedButton.drawInk(left, top, width, JUMP_BUTTON_HEIGHT,
                jumpLit, alpha);
        frame.jumpPillLeft = originX + left * scale;
        frame.jumpPillTop = originY + top * scale;
        frame.jumpPillRight = originX + (left + width) * scale;
        frame.jumpPillBottom = Math.min(
                originY + (top + JUMP_BUTTON_HEIGHT) * scale,
                originY + bottomEdge * scale);
    }

    static final float BASE_DEPTH = -500.0F;
    static final float ITEM_FAR_DEPTH = BASE_DEPTH + 0.5F;
    static final float ITEM_NEAR_DEPTH = -0.5F;
    static final float CHIP_HOLE_DEPTH = 1.0F;
    static final float CHIP_DEPTH = 1.5F;
    static final float SHADE_DEPTH = 2.0F;
    static final float CONTROL_DEPTH = 3.0F;

    private static final FloatBuffer GL_FLOATS =
            BufferUtils.createFloatBuffer(16);
    private static final float[] MODELVIEW = new float[16];
    private static final float[] PROJECTION = new float[16];

    private static final class Holes {
        private float[] data = new float[6 * 8];
        private int count;

        void add(float left, float top, float width, float height,
                 float depth, float corner) {
            if (width <= 0.0F || height <= 0.0F) {
                return;
            }
            if ((this.count + 1) * 6 > this.data.length) {
                this.data = java.util.Arrays.copyOf(this.data,
                        this.data.length * 2);
            }
            int at = this.count * 6;
            this.data[at] = left;
            this.data[at + 1] = top;
            this.data[at + 2] = left + width;
            this.data[at + 3] = top + height;
            this.data[at + 4] = depth;
            this.data[at + 5] = corner;
            this.count++;
        }
    }

    private static boolean beginHoles(float left, float top, float right,
                                      float bottom, Holes holes) {
        if (holes.count <= 0) {
            return false;
        }
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(true);
        GL11.glDepthFunc(GL11.GL_ALWAYS);
        GL11.glColorMask(false, false, false, false);
        Tessellator tessellator = LostTalesUiInk.beginQuads(false);
        tessellator.setColorRGBA_I(0, 255);
        depthQuad(tessellator, left, top, right, bottom, BASE_DEPTH);
        for (int index = 0; index < holes.count; index++) {
            int at = index * 6;
            float holeLeft = holes.data[at];
            float holeTop = holes.data[at + 1];
            float holeRight = holes.data[at + 2];
            float holeBottom = holes.data[at + 3];
            double depth = holes.data[at + 4];
            float corner = holes.data[at + 5];
            depthQuad(tessellator, holeLeft + corner, holeTop,
                    holeRight - corner, holeTop + corner, depth);
            depthQuad(tessellator, holeLeft, holeTop + corner, holeRight,
                    holeBottom - corner, depth);
            depthQuad(tessellator, holeLeft + corner, holeBottom - corner,
                    holeRight - corner, holeBottom, depth);
        }
        LostTalesUiInk.endQuads(tessellator, false);
        GL11.glColorMask(true, true, true, true);
        GL11.glDepthMask(false);
        GL11.glDepthFunc(GL11.GL_LEQUAL);
        placeItemDepth(left, top);
        return true;
    }

    private static void endHoles(boolean began) {
        if (!began) {
            return;
        }
        LostTalesUiItemIcon.releaseDepth();
        GL11.glDepthMask(true);
        GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
        GL11.glDepthFunc(GL11.GL_LEQUAL);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
    }

    private static void placeItemDepth(float x, float y) {
        LostTalesUiItemIcon.releaseDepth();
        GL_FLOATS.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, GL_FLOATS);
        GL_FLOATS.get(MODELVIEW);
        GL_FLOATS.clear();
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, GL_FLOATS);
        GL_FLOATS.get(PROJECTION);
        GL_FLOATS.clear();
        GL11.glGetFloat(GL11.GL_DEPTH_RANGE, GL_FLOATS);
        double rangeNear = GL_FLOATS.get(0);
        double rangeFar = GL_FLOATS.get(1);
        double history = bufferDepth(MODELVIEW, PROJECTION, rangeNear,
                rangeFar, x, y, 0.0F);
        double near = bufferDepth(MODELVIEW, PROJECTION, rangeNear,
                rangeFar, x, y, ITEM_NEAR_DEPTH);
        double far = bufferDepth(MODELVIEW, PROJECTION, rangeNear,
                rangeFar, x, y, ITEM_FAR_DEPTH);
        double box = bufferDepth(MODELVIEW, PROJECTION, rangeNear,
                rangeFar, x, y, BASE_DEPTH);
        if (history < near && near < far && far < box) {
            LostTalesUiItemIcon.squeezeDepthInto(near, far);
        }
    }

    static double bufferDepth(float[] modelview, float[] projection,
                              double rangeNear, double rangeFar,
                              float x, float y, float z) {
        double eyeX = modelview[0] * (double)x + modelview[4] * (double)y
                + modelview[8] * (double)z + modelview[12];
        double eyeY = modelview[1] * (double)x + modelview[5] * (double)y
                + modelview[9] * (double)z + modelview[13];
        double eyeZ = modelview[2] * (double)x + modelview[6] * (double)y
                + modelview[10] * (double)z + modelview[14];
        double eyeW = modelview[3] * (double)x + modelview[7] * (double)y
                + modelview[11] * (double)z + modelview[15];
        double clipZ = projection[2] * eyeX + projection[6] * eyeY
                + projection[10] * eyeZ + projection[14] * eyeW;
        double clipW = projection[3] * eyeX + projection[7] * eyeY
                + projection[11] * eyeZ + projection[15] * eyeW;
        return rangeNear
                + (rangeFar - rangeNear) * (clipZ / clipW + 1.0D) / 2.0D;
    }

    private static void depthQuad(Tessellator tessellator, float left,
                                  float top, float right, float bottom,
                                  double depth) {
        if (right <= left || bottom <= top) {
            return;
        }
        tessellator.addVertex(left, bottom, depth);
        tessellator.addVertex(right, bottom, depth);
        tessellator.addVertex(right, top, depth);
        tessellator.addVertex(left, top, depth);
    }

    private static void drawWaitingCount(Minecraft minecraft,
                                         ChatFrame frame,
                                         float buttonRight, float buttonTop,
                                         int alpha) {
        int waiting = ClientChatChannelViews.waitingBelow(frame.view);
        if (waiting <= 0 || minecraft.fontRenderer == null
                || alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        String text = waiting > ClientChatChannelViews.MAX_UNREAD
                ? ClientChatChannelViews.MAX_UNREAD + "+"
                : String.valueOf(waiting);
        int textWidth = minecraft.fontRenderer.getStringWidth(text);
        float badgeRight = buttonRight + 2.0F;
        float badgeLeft = badgeRight - textWidth - 3.0F;
        float badgeTop = buttonTop - 2.0F;
        float badgeBottom = badgeTop + 9.0F;
        LostTalesUiInk.fillRect(badgeLeft, badgeTop, badgeRight, badgeBottom,
                (alpha << 24) | UNREAD_DIVIDER_RGB);
        LostTalesUiInk.drawText(minecraft.fontRenderer, text,
                Math.round(badgeLeft) + 2, Math.round(badgeTop) + 1,
                LostTalesUiInk.IVORY, alpha);
    }

    static final int TOOLBAR_CELL = LostTalesUiInk.ICON_SIZE
            + 2 * LostTalesUiFramedButton.PADDING;
    static final int TOOLBAR_HEIGHT = TOOLBAR_CELL + 2 * LostTalesUiFramedButton.EDGE;
    static final int TOOLBAR_GAP = 2;
    static final int TOOLBAR_REPLY = 1;
    public static final int TOOLBAR_COPY = 2;
    static final int TOOLBAR_REACT = 3;
    static final int TOOLBAR_LINK = 4;
    static final int TOOLBAR_MORE = 5;
    static final int TOOLBAR_FORWARD = 6;
    public static final int[] TOOLBAR_KINDS = {TOOLBAR_REACT, TOOLBAR_REPLY,
            TOOLBAR_FORWARD, TOOLBAR_COPY, TOOLBAR_LINK, TOOLBAR_MORE};
    private static final class ToolbarPlace {
        final float top;
        final int chatLineId;

        ToolbarPlace(float top, int chatLineId) {
            this.top = top;
            this.chatLineId = chatLineId;
        }
    }

    private static int lineAlpha(int base, ChatLine line, float opacity,
                                 LostTalesGuiAnimationSample opening) {
        int alpha = base;
        if (ClientChatPendingEchoes.isPending(line.getChatLineID())) {
            alpha = Math.round(alpha
                    * ClientChatPendingEchoes.PENDING_OPACITY);
        }
        alpha = (int)(alpha * opacity);
        alpha = (int)(alpha * entryOpacity(line));
        alpha = (int)(alpha * opening.getOpacity());
        return alpha;
    }

    private static ToolbarPlace placeToolbar(Minecraft minecraft,
                                             List<ChatLine> lines,
                                             int firstLine, int lastRow,
                                             int dividerIndex,
                                             ChatStackRows rows,
                                             ChatRowGlide glide,
                                             float stackBase, float opacity,
                                             LostTalesGuiAnimationSample opening) {
        ToolbarPlace place = null;
        for (int lineIndex = firstLine; lineIndex < lines.size();
             lineIndex++) {
            int rowIndex = rowOfLine(lineIndex, dividerIndex);
            if (rowIndex > lastRow) {
                break;
            }
            ChatLine line = lines.get(lineIndex);
            if (line == null || !LostTalesChatPresentation.isHoveredLine(
                    line.getChatLineID())) {
                continue;
            }
            if (ChatWindowLines.isSpacer(line) && !olderNeighbourShown(
                    minecraft, lines, lineIndex, dividerIndex, lastRow,
                    true)) {
                continue;
            }
            if (lineAlpha(255, line, opacity, opening)
                    < LostTalesUiInk.MIN_VISIBLE_ALPHA
                    || ChatWindowLines.dateDividerLabel(line) != null) {
                continue;
            }
            int rowBottom = -(rows.top(rowIndex) - Math.round(stackBase));
            int factor = LostTalesDisplayPixels.scaleFactor();
            float chat = LostTalesChatVisualStyle.chatScale();
            place = new ToolbarPlace(toolbarTop(rowBottom,
                    rows.height(rowIndex),
                    LostTalesChatVisualStyle.rowPixels(chat, factor, 0),
                    LostTalesChatVisualStyle.rowPixels(chat, factor, -1),
                    factor * chat) - glide.lift(lineIndex),
                    line.getChatLineID());
        }
        return place;
    }

    static float reactionTextTop(int rowBottom, int rowHeight,
                                 float rowScale) {
        return rowBottom - rowHeight
                + (rowHeight - ChatReactionMarker.HEIGHT * rowScale) / 2.0F
                + ChatReactionMarker.TEXT_DROP * rowScale;
    }

    private static void placeChipHoles(Holes holes, Minecraft minecraft,
                                       FontRenderer font,
                                       List<ChatLine> lines, int firstLine,
                                       int lastRow, int dividerIndex,
                                       ChatStackRows rows,
                                       ChatRowGlide glide, float stackBase,
                                       float opacity,
                                       LostTalesGuiAnimationSample opening,
                                       ChatFeedAlignment alignment,
                                       float areaWidth, float offset) {
        RowSizes sizes = RowSizes.of(true);
        for (int lineIndex = firstLine; lineIndex < lines.size();
             lineIndex++) {
            int rowIndex = rowOfLine(lineIndex, dividerIndex);
            if (rowIndex > lastRow) {
                break;
            }
            ChatLine line = lines.get(lineIndex);
            if (line == null || ChatWindowLines.isSpacer(line)) {
                continue;
            }
            IChatComponent row = line.func_151461_a();
            if (!ChatReactionMarker.isReactionRow(row)
                    || lineAlpha(255, line, opacity, opening)
                            < LostTalesUiInk.MIN_VISIBLE_ALPHA
                    || ChatWindowLines.dateDividerLabel(line) != null) {
                continue;
            }
            int[] chips = LostTalesChatVisualStyle.chipBoxes(font, row, true);
            if (chips.length == 0) {
                continue;
            }
            float rowScale = sizes.scaleOf(row);
            float pivot = rowPivot(row, true, rowScale);
            int rowBottom = -(rows.top(rowIndex) - Math.round(stackBase));
            float chipTop = reactionTextTop(rowBottom, rows.height(rowIndex),
                    rowScale) - ChatReactionMarker.TEXT_DROP * rowScale
                    + offset - glide.lift(lineIndex);
            float rowLeft = alignment.slide(entrySlide(line))
                    + feedRowShift(font, row, alignment, areaWidth, pivot,
                            rowScale)
                    + (pivot >= 0.0F ? pivot * (1.0F - rowScale) : 0.0F);
            for (int index = 0; index + 1 < chips.length; index += 2) {
                holes.add(rowLeft + chips[index] * rowScale, chipTop,
                        chips[index + 1] * rowScale,
                        ChatReactionMarker.HEIGHT * rowScale,
                        CHIP_HOLE_DEPTH, rowScale);
            }
            int[] add = LostTalesChatPresentation.isReactable(
                    line.getChatLineID())
                    ? LostTalesChatVisualStyle.addButtonBox(font, row, true)
                    : null;
            if (add != null) {
                holes.add(rowLeft + add[0] * rowScale, chipTop,
                        add[1] * rowScale,
                        ChatReactionMarker.HEIGHT * rowScale,
                        CHIP_HOLE_DEPTH, rowScale);
            }
        }
    }

    private static String[] toolbarReasons(int chatLineId) {
        String[] why = new String[TOOLBAR_KINDS.length];
        for (int index = 0; index < why.length; index++) {
            int kind = TOOLBAR_KINDS[index];
            why[index] = kind == TOOLBAR_REACT
                    ? LostTalesChatPresentation.whyNotReactable(chatLineId)
                    : kind == TOOLBAR_REPLY
                            ? LostTalesChatPresentation.whyNotRepliable(chatLineId)
                            : kind == TOOLBAR_FORWARD
                            ? LostTalesChatPresentation.whyNotForwardable(chatLineId)
                            : kind == TOOLBAR_LINK
                                    ? ChatMenus.whyNotLinkable(chatLineId)
                                    : "";
        }
        return why;
    }

    static int toolbarWidth() {
        return TOOLBAR_KINDS.length * TOOLBAR_CELL
                + 2 * LostTalesUiFramedButton.EDGE;
    }

    private static void drawMessageToolbar(ChatFrame frame,
                                           int chatLineId, float left,
                                           float top, float small,
                                           int alpha, float originX,
                                           float originY, float scale) {
        if (alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        long now = System.nanoTime();
        frame.startToolbarFades(chatLineId);
        String[] why = toolbarReasons(chatLineId);
        int width = toolbarWidth();
        int edge = LostTalesUiFramedButton.EDGE;
        int surfaceAlpha = Math.round(alpha
                * WindowStyle.INSET_ALPHA / 255.0F);
        float[] lit = new float[TOOLBAR_KINDS.length];
        LostTalesUiButtonMotion[] motions =
                new LostTalesUiButtonMotion[TOOLBAR_KINDS.length];
        float frameLit = 0.0F;
        for (int index = 0; index < TOOLBAR_KINDS.length; index++) {
            motions[index] = frame.toolbarMotion(TOOLBAR_KINDS[index], now);
            lit[index] = why[index].length() > 0 ? 0.0F : motions[index].lit();
            frameLit = Math.max(frameLit, lit[index]);
        }
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(left, top, 0.0F);
            GL11.glScalef(small, small, 1.0F);
            int edgeArgb = LostTalesUiInk.argb(
                    LostTalesUiFramedButton.surfaceRgb(frameLit), surfaceAlpha);
            LostTalesUiInk.fillRect(1.0F, 0.0F, width - 1.0F, edge, edgeArgb);
            LostTalesUiInk.fillRect(0.0F, edge, edge, TOOLBAR_HEIGHT - edge, edgeArgb);
            LostTalesUiInk.fillRect(width - edge, edge, width, TOOLBAR_HEIGHT - edge,
                    edgeArgb);
            LostTalesUiInk.fillRect(1.0F, TOOLBAR_HEIGHT - edge, width - 1.0F,
                    TOOLBAR_HEIGHT, edgeArgb);
            for (int index = 0; index < TOOLBAR_KINDS.length; index++) {
                float cellLeft = edge + index * TOOLBAR_CELL;
                LostTalesUiInk.fillRect(cellLeft, edge, cellLeft + TOOLBAR_CELL,
                        edge + TOOLBAR_CELL, LostTalesUiInk.argb(
                                LostTalesUiFramedButton.surfaceRgb(lit[index]),
                                surfaceAlpha));
            }
            for (int index = 0; index < TOOLBAR_KINDS.length; index++) {
                float cellLeft = edge + index * TOOLBAR_CELL;
                boolean open = why[index].length() == 0;
                if (!open) {
                    drawToolbarGlyph(TOOLBAR_KINDS[index], cellLeft, edge,
                            0.0F, Math.round(alpha
                                    * WindowStyle.UNAVAILABLE_OPACITY));
                    continue;
                }
                LostTalesUiButton.beginPose(motions[index], cellLeft, edge,
                        TOOLBAR_CELL, TOOLBAR_CELL);
                try {
                    drawToolbarGlyph(TOOLBAR_KINDS[index], cellLeft, edge,
                            lit[index], alpha);
                } finally {
                    LostTalesUiButton.endPose();
                }
            }
            LostTalesUiFramedButton.drawInk(0.0F, 0.0F, width,
                    TOOLBAR_HEIGHT, frameLit, alpha);
        } finally {
            GL11.glPopMatrix();
        }
        float unit = small * scale;
        frame.toolbarLeft = originX + left * scale;
        frame.toolbarTop = originY + top * scale;
        frame.toolbarRight = frame.toolbarLeft + width * unit;
        frame.toolbarBottom = frame.toolbarTop + TOOLBAR_HEIGHT * unit;
        frame.toolbarCellsLeft = frame.toolbarLeft + edge * unit;
        frame.toolbarCellWidth = TOOLBAR_CELL * unit;
        frame.toolbarKinds = TOOLBAR_KINDS;
        frame.toolbarWhy = why;
        frame.toolbarChatLineId = chatLineId;
    }

    private static void drawToolbarGlyph(int kind, float left, float top,
                                         float lit, int alpha) {
        LostTalesUiSheet resting;
        LostTalesUiSheet hovered;
        switch (kind) {
            case TOOLBAR_REACT:
                resting = LostTalesUiSheet.EMOJI;
                hovered = LostTalesUiSheet.EMOJI_HOVER;
                break;
            case TOOLBAR_REPLY:
                resting = LostTalesUiSheet.REPLY;
                hovered = LostTalesUiSheet.REPLY_HOVER;
                break;
            case TOOLBAR_FORWARD:
                resting = LostTalesUiSheet.FORWARD;
                hovered = LostTalesUiSheet.FORWARD_HOVER;
                break;
            case TOOLBAR_COPY:
                resting = LostTalesUiSheet.COPY;
                hovered = LostTalesUiSheet.COPY_HOVER;
                break;
            case TOOLBAR_LINK:
                resting = LostTalesUiSheet.COPY_LINK;
                hovered = LostTalesUiSheet.COPY_LINK_HOVER;
                break;
            default:
                resting = LostTalesUiSheet.MORE;
                hovered = LostTalesUiSheet.MORE_HOVER;
                break;
        }
        LostTalesUiSheet.drawPairWithShadow(resting, hovered, lit,
                left + LostTalesUiInk.centredStart(TOOLBAR_CELL,
                        resting.getWidth()),
                top + LostTalesUiInk.centredStart(TOOLBAR_CELL,
                        resting.getHeight()),
                alpha);
    }

    static float[] mentionSpan(List<ChatLine> lines, int lineIndex,
                               int dividerIndex, ChatStackRows rows,
                               float stackBase, int topmostIndex,
                               float topHeadroom) {
        int id = lines.get(lineIndex).getChatLineID();
        int newest = lineIndex;
        while (newest > 0 && sameMessage(lines.get(newest - 1), id)) {
            newest--;
        }
        int oldest = lineIndex;
        while (oldest + 1 < lines.size()
                && sameMessage(lines.get(oldest + 1), id)) {
            oldest++;
        }
        float base = Math.round(stackBase);
        float bottom = -(rows.top(rowOfLine(newest, dividerIndex)) - base);
        float top = -(rows.top(rowOfLine(oldest, dividerIndex) + 1) - base);
        if (oldest == topmostIndex) {
            top -= topHeadroom;
        }
        return new float[] {top, bottom};
    }

    static void drawMentionBar(float left, float right, float top,
                               float bottom, float[] span, int alpha,
                               int rgb) {
        if (alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA
                || right <= left || bottom <= top) {
            return;
        }
        float centre = (span[0] + span[1]) / 2.0F;
        float reach = Math.max(1.0F, (span[1] - span[0]) / 2.0F);
        Tessellator tessellator = LostTalesUiInk.beginQuads(true);
        if (top < centre && centre < bottom) {
            mentionBarQuad(tessellator, left, right, top, centre, centre,
                    reach, alpha, rgb);
            mentionBarQuad(tessellator, left, right, centre, bottom, centre,
                    reach, alpha, rgb);
        } else {
            mentionBarQuad(tessellator, left, right, top, bottom, centre,
                    reach, alpha, rgb);
        }
        LostTalesUiInk.endQuads(tessellator, true);
    }

    private static void mentionBarQuad(Tessellator tessellator, float left,
                                       float right, float top, float bottom,
                                       float centre, float reach, int alpha,
                                       int rgb) {
        int topAlpha = mentionBarAlpha(top, centre, reach, alpha);
        int bottomAlpha = mentionBarAlpha(bottom, centre, reach, alpha);
        tessellator.setColorRGBA_I(rgb, bottomAlpha);
        tessellator.addVertex(left, bottom, 0.0D);
        tessellator.addVertex(right, bottom, 0.0D);
        tessellator.setColorRGBA_I(rgb, topAlpha);
        tessellator.addVertex(right, top, 0.0D);
        tessellator.addVertex(left, top, 0.0D);
    }

    static int mentionBarAlpha(float y, float centre, float reach,
                               int alpha) {
        float share = 1.0F - Math.abs(y - centre) / reach;
        return Math.round(alpha * Math.max(0.0F, Math.min(1.0F, share)));
    }

    static boolean showsTimeInColumn(List<ChatLine> lines, int lineIndex) {
        ChatLine line = lines.get(lineIndex);
        if (line == null || ChatWindowLines.isFiller(line)) {
            return false;
        }
        IChatComponent row = line.func_151461_a();
        if (row == null || ChatLayoutMarker.isHeaderRow(row)
                || ChatReplyMarker.isQuoteRow(row)
                || ChatReactionMarker.isReactionRow(row)) {
            return false;
        }
        return lineIndex + 1 >= lines.size()
                || !sameMessage(lines.get(lineIndex + 1),
                        line.getChatLineID());
    }

    static int messageCentreShift(List<ChatLine> lines, int lineIndex,
                                  ChatStackRows rows, int dividerIndex) {
        ChatLine stamped = lines.get(lineIndex);
        if (stamped == null) {
            return 0;
        }
        int id = stamped.getChatLineID();
        int bodyRow = lineIndex;
        if (!opensBody(stamped)) {
            for (int index = lineIndex - 1; index >= 0; index--) {
                ChatLine newer = lines.get(index);
                if (!sameMessage(newer, id)) {
                    break;
                }
                if (opensBody(newer)) {
                    bodyRow = index;
                    break;
                }
            }
        }
        int nameHeight = 0;
        int wordsHeight = 0;
        for (int index = lineIndex; index >= 0; index--) {
            ChatLine row = lines.get(index);
            if (index != lineIndex && !sameMessage(row, id)) {
                break;
            }
            if (ChatReactionMarker.isReactionRow(row.func_151461_a())) {
                continue;
            }
            int height = rows.height(rowOfLine(index, dividerIndex));
            if (index > bodyRow) {
                nameHeight += height;
            } else {
                wordsHeight += height;
            }
        }
        int stampedHeight = rows.height(rowOfLine(lineIndex, dividerIndex));
        return Math.floorDiv(2 * nameHeight + wordsHeight - stampedHeight, 2);
    }

    private static boolean sameMessage(ChatLine row, int id) {
        return row != null && row.getChatLineID() == id
                && !ChatWindowLines.isFiller(row);
    }

    private static boolean opensBody(ChatLine row) {
        for (Object value : row.func_151461_a()) {
            if (value instanceof IChatComponent
                    && ChatBodyMarker.isMarker((IChatComponent)value)) {
                return true;
            }
        }
        return false;
    }

    private static final int DELIVERY_MARK_GAP = 3;
    private static final int DELIVERY_CLOCK_SIZE = LostTalesUiInk.CAP_HEIGHT;

    private static void drawDeliveryMark(ChatFrame frame,
                                         FontRenderer font,
                                         IChatComponent row, int chatLineId,
                                         int alpha, float textSpaceRight,
                                         float screenX, float screenTop,
                                         float scale, float clipTop,
                                         float clipBottom) {
        ChatDeliveryMark.State state =
                ClientChatDeliveryMarks.stateOf(chatLineId);
        if (state == ChatDeliveryMark.State.NONE || font == null
                || alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        boolean failed = state == ChatDeliveryMark.State.FAILED;
        int width = failed ? Math.max(1, font.getStringWidth("!") - 1)
                : DELIVERY_CLOCK_SIZE;
        int x = Math.min(LostTalesChatVisualStyle.inkEnd(font, row, true)
                        + DELIVERY_MARK_GAP,
                (int)Math.floor(textSpaceRight - 2.0F - SCROLLBAR_WIDTH)
                        - width);
        if (failed) {
            LostTalesUiInk.beginContent();
            LostTalesUiInk.drawText(font, "!", x, 0,
                    UNREAD_DIVIDER_RGB, alpha);
        } else {
            drawDeliveryClock(x, 0, alpha);
        }
        frame.recordMark(screenX + (x - 1) * scale,
                Math.max(clipTop, screenTop - scale),
                screenX + (x + width + 1) * scale,
                Math.min(clipBottom,
                        screenTop + (LostTalesUiInk.CAP_HEIGHT + 1) * scale),
                chatLineId);
    }

    private static void drawDeliveryClock(int x, int y, int alpha) {
        int shadow = LostTalesUiInk.shadowAlpha(alpha);
        if (shadow > 0) {
            drawClockPixels(x + LostTalesUiInk.SHADOW_OFFSET,
                    y + LostTalesUiInk.SHADOW_OFFSET,
                    LostTalesUiInk.argb(
                            LostTalesUiInk.SHADOW, shadow));
        }
        drawClockPixels(x, y, LostTalesUiInk.argb(
                LostTalesChatVisualStyle.asideRgb(), alpha));
    }

    private static void drawClockPixels(float x, float y, int argb) {
        LostTalesUiInk.fillRect(x + 2.0F, y, x + 5.0F, y + 1.0F, argb);
        LostTalesUiInk.fillRect(x + 1.0F, y + 1.0F, x + 2.0F, y + 2.0F, argb);
        LostTalesUiInk.fillRect(x + 5.0F, y + 1.0F, x + 6.0F, y + 2.0F, argb);
        LostTalesUiInk.fillRect(x, y + 2.0F, x + 1.0F, y + 5.0F, argb);
        LostTalesUiInk.fillRect(x + 6.0F, y + 2.0F, x + 7.0F, y + 5.0F, argb);
        LostTalesUiInk.fillRect(x + 1.0F, y + 5.0F, x + 2.0F, y + 6.0F, argb);
        LostTalesUiInk.fillRect(x + 5.0F, y + 5.0F, x + 6.0F, y + 6.0F, argb);
        LostTalesUiInk.fillRect(x + 2.0F, y + 6.0F, x + 5.0F, y + 7.0F, argb);
        LostTalesUiInk.fillRect(x + 3.0F, y + 2.0F, x + 4.0F, y + 4.0F, argb);
        LostTalesUiInk.fillRect(x + 4.0F, y + 3.0F, x + 5.0F, y + 4.0F, argb);
    }

    static final class RowSizes {
        final float speaker;
        final float quote;
        final float message;
        final float near;
        final float far;
        final float small;

        private RowSizes(float speaker, float quote, float message,
                         float near, float far, float small) {
            this.speaker = speaker;
            this.quote = quote;
            this.message = message;
            this.near = near;
            this.far = far;
            this.small = small;
        }

        static RowSizes of(boolean chatOpen) {
            return new RowSizes(
                    LostTalesChatVisualStyle.speakerRowScale(chatOpen),
                    LostTalesChatVisualStyle.quoteRowScale(chatOpen),
                    LostTalesChatVisualStyle.messageRowScale(chatOpen),
                    LostTalesChatVisualStyle.messageRowScale(chatOpen, 1),
                    LostTalesChatVisualStyle.messageRowScale(chatOpen, -1),
                    LostTalesChatVisualStyle.stackSmallScale());
        }

        float scaleOf(IChatComponent row) {
            if (row == null) {
                return 1.0F;
            }
            if (ChatLayoutMarker.isHeaderRow(row)) {
                return this.speaker;
            }
            if (ChatReactionMarker.isReactionRow(row)) {
                return this.small;
            }
            if (ChatReplyMarker.isQuoteRow(row)) {
                return this.quote;
            }
            if (!ChatLayoutMarker.isBodyRow(row)) {
                return 1.0F;
            }
            int step = ChatLayoutMarker.bodyRowStep(row);
            return step > 0 ? this.near : step < 0 ? this.far : this.message;
        }
    }

    private static float rowPivot(IChatComponent row, boolean open,
                                  float rowScale) {
        if (rowScale == 1.0F) {
            return -1.0F;
        }
        if (ChatLayoutMarker.isBodyRow(row)
                && !ChatReactionMarker.isReactionRow(row)) {
            return 0.0F;
        }
        return LostTalesChatVisualStyle.contentStart(row, open);
    }

    static float stampTextTop(int rowBottom, int rowHeight, int centreShift,
                              float smallScale) {
        float capitalsMiddle = rowBottom - rowHeight / 2.0F + centreShift
                - 0.5F;
        return floorToStackPixel(capitalsMiddle
                - LostTalesUiInk.CAP_HEIGHT * smallScale / 2.0F);
    }

    static float floorToStackPixel(float at) {
        return (float)LostTalesDisplayPixels.floor(at, stackPixelsPerUnit());
    }

    private static float stackPixelsPerUnit() {
        return LostTalesDisplayPixels.scaleFactor()
                * LostTalesChatVisualStyle.chatScale();
    }

    private static void drawColumnTime(FontRenderer font,
                                       ChatTimestampColumn columns,
                                       float areaLeft, String time,
                                       float textTop, int alpha) {
        if (font == null
                || alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        boolean colours = LostTalesChatVisualStyle.chatColoursEnabled();
        String rendered = colours ? time
                : LostTalesChatVisualStyle.stripCodes(time);
        float small = LostTalesChatVisualStyle.stackSmallScale();
        float ink = (font.getStringWidth(rendered) - 1) * small;
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(floorToStackPixel(areaLeft
                    + columns.timeX(ink)), textTop, 0.0F);
            GL11.glScalef(small, small, 1.0F);
            LostTalesUiInk.drawText(font, rendered, 0, 0,
                    colours ? LostTalesChatVisualStyle.asideRgb()
                            : LostTalesUiInk.IVORY, alpha);
        } finally {
            GL11.glPopMatrix();
        }
    }

    private static void drawHeaderStamp(FontRenderer font,
                                        IChatComponent row, float rowScale,
                                        float smallScale, int alpha) {
        if (font == null || row == null || rowScale <= 0.0F
                || alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        int x = 0;
        for (Object value : row) {
            if (!(value instanceof IChatComponent)) {
                continue;
            }
            IChatComponent part = (IChatComponent)value;
            if (ChatPrefixMarker.isHidden(part, true)) {
                continue;
            }
            String stamp = ChatStampMarker.textOf(part);
            if (stamp == null) {
                x += LostTalesChatVisualStyle.partWidth(font, part, true);
                continue;
            }
            boolean colours = LostTalesChatVisualStyle.chatColoursEnabled();
            String rendered = colours ? stamp
                    : LostTalesChatVisualStyle.stripCodes(stamp);
            float perUnit = stackPixelsPerUnit();
            int rowPixels = Math.max(1, Math.round(rowScale * perUnit));
            int smallPixels = Math.max(1, Math.round(smallScale * perUnit));
            int drop = stampDrop(rowPixels, smallPixels);
            float relative = smallScale / rowScale;
            GL11.glPushMatrix();
            try {
                GL11.glTranslatef(x, drop / (float)rowPixels, 0.0F);
                GL11.glScalef(relative, relative, 1.0F);
                LostTalesUiInk.drawText(font, rendered, 0, 0,
                        colours ? LostTalesChatVisualStyle.asideRgb()
                                : LostTalesUiInk.IVORY, alpha);
            } finally {
                GL11.glPopMatrix();
            }
            return;
        }
    }

    private static void drawReactionAddButton(FontRenderer font,
                                              IChatComponent row,
                                              int alpha) {
        int x = 0;
        int index = -1;
        for (Object value : row) {
            if (!(value instanceof IChatComponent)) {
                continue;
            }
            index++;
            IChatComponent part = (IChatComponent)value;
            if (ChatPrefixMarker.isHidden(part, true)) {
                continue;
            }
            if (ChatReactionMarker.isAddButton(part)) {
                LostTalesChatVisualStyle.drawReactionAddButton(x, alpha,
                        LostTalesChatPresentation.addButtonHoverFade(
                                ChatReactionMarker.addButtonMessageId(part),
                                LostTalesChatPresentation.isHoveredRun(row,
                                        index)));
                return;
            }
            x += LostTalesChatVisualStyle.partWidth(font, part, true);
        }
    }

    static final int QUOTE_SPINE_X = 2;
    static final int QUOTE_SPINE_GAP = 2;

    private static void drawQuoteSpine(int rowBottom, float rowScale,
                                       int alpha) {
        if (alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        float pixel = rowScale;
        float textTop = rowBottom - (float)TEXT_OFFSET + (rowScale == 1.0F
                ? 0.0F : LostTalesChatVisualStyle.stackRowTopOffset(rowScale));
        float bend = floorToStackPixel(textTop
                + (LostTalesUiInk.CAP_HEIGHT / 2) * pixel);
        float left = snapToStackPixel(QUOTE_SPINE_X);
        float right = snapToStackPixel(ChatReplyMarker.OPEN_INDENT
                - QUOTE_SPINE_GAP);
        int argb = LostTalesUiInk.argb(
                LostTalesChatVisualStyle.asideRgb(), alpha);
        LostTalesUiInk.fillRect(left + pixel, bend, right, bend + pixel, argb);
        LostTalesUiInk.fillRect(left, bend + pixel, left + pixel, rowBottom, argb);
    }

    static int stampDrop(int rowPixels, int smallPixels) {
        return Math.max(0, Math.floorDiv(
                (2 * GLYPH_X_TOP + GLYPH_X_HEIGHT) * rowPixels
                        - LostTalesUiInk.CAP_HEIGHT * smallPixels, 2));
    }

    private static int panelEndAlpha(int panelAlpha) {
        return Math.round(panelAlpha
                * BACKDROP_FADE_WEIGHTS[BACKDROP_FADE_WEIGHTS.length - 1]);
    }

    private static int backdropAlpha(float opacity,
                                     LostTalesGuiAnimationSample opening) {
        return Math.max(0, Math.min(255,
                Math.round(255.0F * opacity * opening.getOpacity())));
    }

    static int lineBandRgb(int panelRgb, int selectedRgb, boolean pinged,
                           int mentionRgb, int selectedMentionRgb,
                           float share, float flash, int flashRgb,
                           int selectedFlashRgb, float hover) {
        int resting = layeredRgb(panelRgb, pinged, mentionRgb, share, flash,
                flashRgb);
        if (hover <= 0.0F) {
            return resting;
        }
        return LostTalesUiInk.blend(resting, layeredRgb(
                selectedRgb, pinged, selectedMentionRgb, share, flash,
                selectedFlashRgb), hover);
    }

    private static int layeredRgb(int baseRgb, boolean pinged,
                                  int mentionRgb, float share, float flash,
                                  int flashRgb) {
        int rgb = baseRgb;
        if (pinged) {
            rgb = LostTalesUiInk.blend(rgb, mentionRgb, share);
        }
        if (flash > 0.0F) {
            rgb = LostTalesUiInk.blend(rgb, flashRgb,
                    flash * share);
        }
        return rgb;
    }

    private static float lineShare(ChatLine line) {
        float share = (float)entryOpacity(line);
        if (ClientChatPendingEchoes.isPending(line.getChatLineID())) {
            share *= ClientChatPendingEchoes.PENDING_OPACITY;
        }
        return Math.max(0.0F, Math.min(1.0F, share));
    }

    private static boolean canRecolour() {
        return WindowStyle.canRecolour();
    }

    // Swaps the panel's colour without a second layer, so the world behind is only darkened once.
    // Where the blend equations are missing, the colour is laid over instead.
    private static void recolourBackdrop(float curveLeft, float left,
                                         float top, float right,
                                         float bottom, int alpha,
                                         int fromRgb, int toRgb) {
        recolour(curveLeft, left, top, right, bottom, alpha, fromRgb, toRgb,
                BACKDROP_FADE_WEIGHTS);
    }

    static void recolourSurface(float left, float top, float right,
                                float bottom, int alpha, int fromRgb,
                                int toRgb) {
        WindowStyle.recolourFlat(left, top, right, bottom, alpha, fromRgb,
                toRgb);
    }

    private static void recolour(float curveLeft, float left, float top,
                                 float right, float bottom, int alpha,
                                 int fromRgb, int toRgb, float[] weights) {
        recolour(curveLeft, left, right, top, right, bottom, alpha, fromRgb,
                toRgb, weights);
    }

    private static void recolour(float curveLeft, float left, float drawRight,
                                 float top, float right, float bottom,
                                 int alpha, int fromRgb, int toRgb,
                                 float[] weights) {
        if (!canRecolour()) {
            drawChatBackdrop(curveLeft, left, drawRight, top, right, bottom,
                    alpha, toRgb, GL11.GL_ONE_MINUS_SRC_ALPHA, weights);
            return;
        }
        try {
            GL14.glBlendEquation(GL14.GL_FUNC_REVERSE_SUBTRACT);
            drawChatBackdrop(curveLeft, left, drawRight, top, right, bottom,
                    alpha, fromRgb, GL11.GL_ONE, weights);
            GL14.glBlendEquation(GL14.GL_FUNC_ADD);
            drawChatBackdrop(curveLeft, left, drawRight, top, right, bottom,
                    alpha, toRgb, GL11.GL_ONE, weights);
        } finally {
            GL14.glBlendEquation(GL14.GL_FUNC_ADD);
        }
    }

    private static void drawChatBackdrop(
            float left, float top, float right, float bottom, int alpha,
            int backdropRgb, float[] weights) {
        drawChatBackdrop(left, left, right, top, right, bottom, alpha,
                backdropRgb, GL11.GL_ONE_MINUS_SRC_ALPHA, weights);
    }

    private static void drawChatBackdrop(
            float curveLeft, float left, float top, float right,
            float bottom, int alpha, int backdropRgb) {
        drawChatBackdrop(curveLeft, left, right, top, right, bottom, alpha,
                backdropRgb, GL11.GL_ONE_MINUS_SRC_ALPHA,
                BACKDROP_FADE_WEIGHTS);
    }

    private static void drawChatBackdrop(
            float curveLeft, float left, float drawRight, float top,
            float right, float bottom, int alpha, int backdropRgb,
            int destinationFactor, float[] weights) {
        int safeAlpha = Math.max(0, Math.min(255, alpha));
        int steps = weights == null ? 0 : weights.length - 1;
        if (drawRight <= left || bottom <= top || safeAlpha <= 0
                || steps < 1) {
            return;
        }
        Tessellator tessellator = LostTalesUiInk.beginQuads(true);
        if (destinationFactor != GL11.GL_ONE_MINUS_SRC_ALPHA) {
            OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, destinationFactor,
                    GL11.GL_ZERO, GL11.GL_ONE);
        }
        float width = right - curveLeft;
        for (int step = 0; step < steps; step++) {
            float x0 = curveLeft + width * step / (float)steps;
            float x1 = curveLeft + width * (step + 1) / (float)steps;
            if (x1 <= left) {
                continue;
            }
            if (x0 >= drawRight) {
                break;
            }
            float w0 = weights[step];
            float w1 = weights[step + 1];
            if (x0 < left) {
                w0 += (w1 - w0) * (left - x0) / (x1 - x0);
                x0 = left;
            }
            if (x1 > drawRight) {
                w1 = w0 + (w1 - w0) * (drawRight - x0) / (x1 - x0);
                x1 = drawRight;
            }
            int a0 = Math.round(safeAlpha * w0);
            int a1 = Math.round(safeAlpha * w1);
            tessellator.setColorRGBA_I(backdropRgb, a1);
            tessellator.addVertex(x1, bottom, 0.0D);
            tessellator.addVertex(x1, top, 0.0D);
            tessellator.setColorRGBA_I(backdropRgb, a0);
            tessellator.addVertex(x0, top, 0.0D);
            tessellator.addVertex(x0, bottom, 0.0D);
        }
        LostTalesUiInk.endQuads(tessellator, true);
    }

    private static void drawHead(Minecraft minecraft, FontRenderer font,
                                 IChatComponent line, float y, int alpha,
                                 boolean chatOpen) {
        int x = 0;
        for (Object value : line) {
            if (!(value instanceof IChatComponent)) {
                continue;
            }
            IChatComponent part = (IChatComponent)value;
            if (ChatPrefixMarker.isHidden(part, chatOpen)) {
                continue;
            }
            ChatHeadMarker.Data marker = ChatHeadMarker.headOf(part);
            if (marker != null) {
                if (marker.avatar) {
                    return;
                }
                ChatEmoji mark = marker.mark();
                if (mark != null) {
                    float markX = x + HEAD_LEFT_OFFSET;
                    float markY = y - HEAD_TOP_OFFSET
                            + WindowStyle.centredBoxTop(CONTENT_BOX_HEIGHT);
                    drawHeadMark(minecraft, mark, markX, markY,
                            ChatEmoji.SPRITE_SIZE, alpha, statusOf(marker),
                            markX, markY, ChatEmoji.SPRITE_SIZE);
                    return;
                }
                drawFace(minecraft, marker, x + HEAD_LEFT_OFFSET, y,
                        HEAD_SIZE, alpha);
                return;
            }
            x += LostTalesChatVisualStyle.partWidth(font, part, chatOpen);
        }
    }

    private static ChatPresence statusOf(ChatHeadMarker.Data head) {
        return ChatPresenceMark.wears(head) ? ChatPresenceMark.presenceOf(head)
                : null;
    }

    private static void drawHeadMark(final Minecraft minecraft,
                                     final ChatEmoji mark, final float x,
                                     final float y, final float size,
                                     final int alpha,
                                     final ChatPresence presence,
                                     final float headX, final float headY,
                                     final float headSize) {
        final LostTalesUiCornerCut cut = presence == null
                ? LostTalesUiCornerCut.NONE
                : ChatPresenceMark.cutFor(headX, headY, headSize);
        LostTalesUiFlatLayers.draw(alpha, Math.min(x, headX),
                Math.min(y, headY),
                Math.max(x + size, headX + headSize
                        + LostTalesUiCornerMark.OVERHANG_X)
                        + LostTalesUiInk.SHADOW_OFFSET,
                Math.max(y + size, headY + headSize
                        + LostTalesUiCornerMark.OVERHANG_Y)
                        + LostTalesUiInk.SHADOW_OFFSET,
                new LostTalesUiFlatLayers.Layers() {
                    @Override
                    public void draw() {
                        ChatChannelIcons.drawEmojiLayers(minecraft, mark, x, y,
                                size, alpha, false, cut);
                        if (presence != null) {
                            LostTalesUiFlatLayers.nextLayer();
                            ChatPresenceMark.draw(headX, headY, headSize,
                                    presence, alpha);
                        }
                    }
                });
    }

    static void drawAvatarHead(Minecraft minecraft, ChatHeadMarker.Data head,
                               float x, float y, float pixelsPerUnit,
                               int alpha) {
        ChatEmoji mark = head.mark();
        if (mark == null) {
            drawFace(minecraft, head, x, y, ChatAvatar.SIZE, alpha);
            return;
        }
        float markSize = ChatAvatar.markSize(pixelsPerUnit);
        float inset = (ChatAvatar.SIZE - markSize) / 2.0F;
        drawHeadMark(minecraft, mark, x + inset, y + inset, markSize, alpha,
                statusOf(head), x, y, ChatAvatar.SIZE);
    }

    static void drawFace(final Minecraft minecraft,
                         final ChatHeadMarker.Data marker, final float x,
                         final float y, final float size, final int alpha) {
        if (marker.isUnseenVoice()) {
            return;
        }
        float reach = size * 0.125F;
        LostTalesUiFlatLayers.draw(alpha, x - reach, y - reach,
                x + size + reach + LostTalesUiCornerMark.OVERHANG_X + 1,
                y + size + reach + LostTalesUiCornerMark.OVERHANG_Y + 1,
                new LostTalesUiFlatLayers.Layers() {
                    @Override
                    public void draw() {
                        drawFaceLayers(minecraft, marker, x, y, size, alpha);
                    }
                });
    }

    private static void drawFaceLayers(Minecraft minecraft,
                                       ChatHeadMarker.Data marker, float x,
                                       float y, float size, int alpha) {
        float opacity = alpha / 255.0F;
        boolean wearsPresence = ChatPresenceMark.wears(marker);
        if (wearsPresence) {
            ChatPresenceMark.beginShadowCut(x, y, size);
        }
        try {
            drawHeadShadow(minecraft, marker, x, y, size,
                    opacity * LostTalesUiInk.SHADOW_OPACITY);
        } finally {
            if (wearsPresence) {
                ChatPresenceMark.endHeadCut();
            }
        }
        LostTalesUiFlatLayers.nextLayer();
        if (wearsPresence) {
            ChatPresenceMark.beginHeadCut(x, y, size);
        }
        try {
            if (marker.npcIdentity) {
                LostTalesCharacterHeadIconRenderer.drawNpcHead(minecraft,
                        marker.skinId, x, y, size, 1.0F, opacity);
            } else if (marker.accountIdentity) {
                LostTalesCharacterHeadIconRenderer.drawAccountHead(minecraft,
                        marker.senderId, x, y, size, 1.0F, opacity);
            } else {
                LostTalesCharacterHeadIconRenderer.drawSnapshotHead(minecraft,
                        marker.senderId, marker.skinId, x, y, size, 1.0F,
                        opacity);
            }
        } finally {
            if (wearsPresence) {
                ChatPresenceMark.endHeadCut();
            }
        }
        if (wearsPresence) {
            LostTalesUiFlatLayers.nextLayer();
            ChatPresenceMark.draw(x, y, size,
                    ChatPresenceMark.presenceOf(marker), alpha);
        }
    }

    private static void drawHeadShadow(
            Minecraft minecraft, ChatHeadMarker.Data marker,
            float x, float y, float size, float opacity) {
        drawHeadShadow(minecraft, marker.npcIdentity, marker.accountIdentity,
                marker.senderId, marker.skinId, x, y, size, opacity);
    }

    static void drawHeadShadow(Minecraft minecraft, boolean npc,
                               boolean account, UUID id, String skinId,
                               float x, float y, float size, float opacity) {
        if (opacity * 255.0F < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        float shadowX = x + LostTalesUiInk.SHADOW_OFFSET;
        float shadowY = y + LostTalesUiInk.SHADOW_OFFSET;
        LostTalesSilhouetteRenderState.begin(LostTalesUiInk.SHADOW);
        try {
            if (npc) {
                LostTalesCharacterHeadIconRenderer.drawTintedNpcHeadBase(
                        minecraft, skinId, shadowX, shadowY, size,
                        1.0F, 1.0F, 1.0F, opacity);
            } else if (account) {
                LostTalesCharacterHeadIconRenderer.drawTintedAccountHeadBase(
                        minecraft, id, shadowX, shadowY, size,
                        1.0F, 1.0F, 1.0F, opacity);
            } else {
                LostTalesCharacterHeadIconRenderer.drawTintedSnapshotHeadBase(
                        minecraft, id, skinId, shadowX, shadowY, size,
                        1.0F, 1.0F, 1.0F, opacity);
            }
        } finally {
            LostTalesSilhouetteRenderState.end();
        }
    }

    private static void drawAvatars(Minecraft minecraft,
                                    ChatFrame frame,
                                    List<ChatLine> lines, int firstLine,
                                    int lastRow, int dividerIndex,
                                    ChatStackRows rows, ChatRowGlide glide,
                                    float stackBase, float opacity,
                                    LostTalesGuiAnimationSample opening,
                                    ChatTimestampColumn columns,
                                    float panelLeft, float originX,
                                    float originY, float scale,
                                    float clipTop, float clipBottom,
                                    double clipLeft) {
        int reach = Math.min(rows.count() - 1, lastRow + 1);
        float left = panelLeft + columns.avatarX();
        for (int lineIndex = firstLine; lineIndex < lines.size();
             lineIndex++) {
            int rowIndex = rowOfLine(lineIndex, dividerIndex);
            if (rowIndex > reach) {
                break;
            }
            ChatLine line = lines.get(lineIndex);
            ChatHeadMarker.Data avatar = line == null ? null
                    : ChatAvatar.of(line.func_151461_a());
            if (avatar == null || rowIndex <= 0) {
                continue;
            }
            int alpha = Math.round(lineAlpha(255, line, opacity, opening)
                    * glide.shown(lineIndex));
            if (alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
                continue;
            }
            int rowBottom = -(rows.top(rowIndex) - Math.round(stackBase));
            int rowHeight = rows.height(rowIndex);
            float top = ChatAvatar.top(rowBottom - rowHeight, rowHeight,
                    rows.height(rowIndex - 1)) - glide.lift(lineIndex);
            drawAvatarHead(minecraft, avatar, left, top, stackPixelsPerUnit(),
                    alpha);
            float boxLeft = (float)Math.max(clipLeft, originX + left * scale);
            float boxRight = originX + (left + ChatAvatar.ICON_WIDTH) * scale;
            if (boxRight <= boxLeft) {
                continue;
            }
            frame.recordAvatar(boxLeft,
                    Math.max(clipTop, originY + top * scale),
                    boxRight,
                    Math.min(clipBottom, originY + (top + ChatAvatar.SIZE
                            + LostTalesUiCornerMark.OVERHANG_Y) * scale),
                    line.getChatLineID());
        }
    }

    private static ChatHeadMarker.Data findMarker(IChatComponent line) {
        if (line == null) {
            return null;
        }
        for (Object value : line) {
            if (!(value instanceof IChatComponent)) {
                continue;
            }
            ChatLayoutMarker.Data layout = ChatLayoutMarker.decode(
                    (IChatComponent)value);
            if (layout != null && layout.hasColors()) {
                return ChatHeadMarker.colorsOnly(layout.nameColor,
                        layout.titleColor);
            }
        }
        for (Object value : line) {
            if (value instanceof IChatComponent) {
                ChatHeadMarker.Data marker = ChatHeadMarker.decode(
                        (IChatComponent)value);
                if (marker != null) {
                    return marker;
                }
            }
        }
        return null;
    }

    private static float entryDisplacement(ChatLineFilter filter,
                                           int scrollPosition) {
        long duration = Motions.travelNanos(MotionIds.CHAT_LINE_APPEAR);
        if (duration <= 0L || scrollPosition != 0) {
            return 0.0F;
        }
        long started = LostTalesChatPresentation.getLastMessageNanos();
        if (started <= 0L) {
            return 0.0F;
        }
        ConversationPage lastPage = LostTalesChatPresentation.getLastMessagePage();
        if (filter != null && !filter.accepts(lastPage)) {
            return 0.0F;
        }
        float progress = Math.min(1.0F,
                (System.nanoTime() - started) / (float)duration);
        return LostTalesChatMotion.message(progress).stackOffsetY;
    }

    private static float entrySlide(ChatLine line) {
        long duration = Motions.travelNanos(MotionIds.CHAT_LINE_APPEAR);
        if (duration <= 0L || line == null
                || !LostTalesChatPresentation.isLastMessage(
                        line.getChatLineID())) {
            return 0.0F;
        }
        long started = LostTalesChatPresentation.getLastMessageNanos();
        if (started <= 0L) {
            return 0.0F;
        }
        return LostTalesChatMotion.message(
                (System.nanoTime() - started) / (float)duration)
                .slideOffsetX;
    }

    private static float entryOpacity(ChatLine line) {
        long duration = Motions.nanos(MotionIds.CHAT_LINE_APPEAR);
        if (duration <= 0L || line == null
                || !LostTalesChatPresentation.isLastMessage(
                        line.getChatLineID())) {
            return 1.0F;
        }
        long started = LostTalesChatPresentation.getLastMessageNanos();
        if (started <= 0L) {
            return 1.0F;
        }
        return LostTalesChatMotion.message(
                (System.nanoTime() - started) / (float)duration).opacity;
    }

    private static Field findField(String name) {
        try {
            Field field = GuiNewChat.class.getDeclaredField(name);
            if (Modifier.isStatic(field.getModifiers())
                    || !List.class.isAssignableFrom(field.getType())) {
                return null;
            }
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException ignored) {
            return null;
        } catch (RuntimeException ignored) {
            return null;
        }
    }
}
