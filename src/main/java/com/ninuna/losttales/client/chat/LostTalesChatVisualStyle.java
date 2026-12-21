package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.gui.style.LostTalesDisplayPixels;
import com.ninuna.losttales.gui.style.LostTalesUiItemIcon;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import com.ninuna.losttales.gui.style.LostTalesUiFramedButton;
import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.emoji.ChatEmoji;
import com.ninuna.losttales.chat.share.ChatShareKind;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.gui.style.LostTalesUiFlatLayers;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.item.ItemStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.event.ClickEvent;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import org.lwjgl.opengl.GL11;

// Gui.drawRect turns blending off when it's done, so every draw goes through
// LostTalesUiInk#beginContent() first, otherwise it would draw opaque.
public final class LostTalesChatVisualStyle {

    public static int asideRgb() {
        return ClientChatChannelState.displayColor(ChatChannel.CONSOLE);
    }

    static int selectedLineRgb() {
        return LostTalesUiTheme.secondaryRgb();
    }

    static int mentionLineRgb() {
        return paletteRgb(LostTalesConfig.chatMentionLineColor,
                LostTalesColors.CORAL);
    }

    static int serverTextRgb() {
        return LostTalesUiTheme.accentRgb();
    }

    static int replyHighlightRgb() {
        return paletteRgb(LostTalesConfig.chatReplyHighlightColor,
                LostTalesColors.APRICOT);
    }

    static int selectedMentionLineRgb() {
        String chosen = LostTalesConfig.chatSelectedMentionColor;
        return LostTalesColors.isPaletteName(chosen)
                ? paletteRgb(chosen, LostTalesColors.CORAL)
                : automaticSelectedMentionRgb();
    }

    static int automaticSelectedMentionRgb() {
        return lighterShadeRgb(LostTalesConfig.chatMentionLineColor);
    }

    static int selectedReplyHighlightRgb() {
        return lighterShadeRgb(LostTalesConfig.chatReplyHighlightColor);
    }

    private static int lighterShadeRgb(String name) {
        String lighter = LostTalesColors.lighterStep(name);
        return lighter == null ? selectedLineRgb()
                : paletteRgb(lighter, LostTalesColors.MAUVE);
    }

    private static int paletteRgb(String name, int fallback) {
        return LostTalesColors.rgb(LostTalesColors.paletteColor(name, fallback));
    }

    private LostTalesChatVisualStyle() {}

    static int widestDigitWidth(FontRenderer font) {
        int widest = 0;
        for (char digit = '0'; digit <= '9'; digit++) {
            widest = Math.max(widest, font.getCharWidth(digit));
        }
        return widest;
    }

    static float smallTextScale(int displayScaleFactor) {
        int factor = Math.max(1, displayScaleFactor);
        return Math.max(1, factor - 1) / (float)factor;
    }

    static float smallTextTopOffset(int displayScaleFactor) {
        int factor = Math.max(1, displayScaleFactor);
        int spare = LostTalesUiInk.CAP_HEIGHT
                * (factor - Math.max(1, factor - 1));
        return (spare / 2) / (float)factor;
    }

    static float chatScale() {
        Minecraft minecraft = Minecraft.getMinecraft();
        float scale = minecraft == null || minecraft.ingameGUI == null
                ? 1.0F : minecraft.ingameGUI.getChatGUI().func_146244_h();
        return scale <= 0.0F ? 1.0F : scale;
    }

    static float stackSmallScale() {
        return stackRowScale(-1);
    }

    static float stackSmallTopOffset() {
        int factor = LostTalesDisplayPixels.scaleFactor();
        float chat = chatScale();
        return smallDrop(chat, factor) / (float)factor / chat;
    }

    static int rowPixels(float chatScale, int displayScaleFactor, int step) {
        float words = Math.max(0.0F, chatScale)
                * Math.max(1, displayScaleFactor);
        if (step > 0) {
            return (int)Math.floor(words + 0.001F) + step;
        }
        if (step < 0) {
            return Math.max(1, (int)Math.ceil(words - 0.001F) + step);
        }
        return Math.max(1, Math.round(words));
    }

    static float stackRowScale(int step) {
        if (step == 0) {
            return 1.0F;
        }
        int factor = LostTalesDisplayPixels.scaleFactor();
        float chat = chatScale();
        float scale = rowPixels(chat, factor, step) / (float)factor / chat;
        return step < 0 ? Math.min(1.0F, scale) : Math.max(1.0F, scale);
    }

    static int sizeStep(String option) {
        if (LostTalesConfig.CHAT_SIZE_SMALLER.equals(option)) {
            return -1;
        }
        return LostTalesConfig.CHAT_SIZE_LARGER.equals(option) ? 1 : 0;
    }

    static int messageStep(boolean chatOpen) {
        return chatOpen ? 0
                : sizeStep(LostTalesConfig.chatFeedMessageSize);
    }

    static float speakerRowScale(boolean chatOpen) {
        return stackRowScale(messageStep(chatOpen) + sizeStep(chatOpen
                ? LostTalesConfig.chatSpeakerSize
                : LostTalesConfig.chatFeedSpeakerSize));
    }

    static float messageRowScale(boolean chatOpen) {
        return stackRowScale(messageStep(chatOpen));
    }

    static float messageRowScale(boolean chatOpen, int distanceStep) {
        return stackRowScale(messageStep(chatOpen) + distanceStep(distanceStep));
    }

    static int distanceStep(int carried) {
        if (LostTalesConfig.CHAT_DISTANCE_OFF.equals(LostTalesConfig.chatDistanceSizes)) {
            return 0;
        }
        return Math.max(-1, Math.min(1, carried));
    }

    static final float FAR_WORDS_SHARE = 2.0F / 3.0F;

    static int distanceAlpha(int alpha, IChatComponent row) {
        if (!LostTalesConfig.CHAT_DISTANCE_SIZES_AND_FAINTER.equals(
                LostTalesConfig.chatDistanceSizes)
                || ChatLayoutMarker.bodyRowStep(row) >= 0) {
            return alpha;
        }
        return Math.round(alpha * FAR_WORDS_SHARE);
    }

    static float quoteRowScale(boolean chatOpen) {
        return stackRowScale(messageStep(chatOpen) + sizeStep(chatOpen
                ? LostTalesConfig.chatQuoteSize
                : LostTalesConfig.chatFeedQuoteSize));
    }

    static int smallPixels(float chatScale, int displayScaleFactor) {
        return rowPixels(chatScale, displayScaleFactor, -1);
    }

    static int smallDrop(float chatScale, int displayScaleFactor) {
        float words = Math.max(0.0F, chatScale)
                * Math.max(1, displayScaleFactor);
        float spare = LostTalesUiInk.CAP_HEIGHT
                * (words - smallPixels(chatScale, displayScaleFactor));
        return Math.max(0, (int)Math.floor(spare / 2.0F + 0.001F));
    }

    static float stackRowTopOffset(float rowScale) {
        int factor = LostTalesDisplayPixels.scaleFactor();
        float chat = chatScale();
        float words = Math.max(0.001F, factor * chat);
        return -rowRise(chat, factor,
                Math.max(1, Math.round(rowScale * words))) / words;
    }

    static int rowRise(float chatScale, int displayScaleFactor,
                       int rowPixels) {
        float words = Math.max(0.0F, chatScale)
                * Math.max(1, displayScaleFactor);
        return Math.round(LostTalesChatOverlayRenderer.TEXT_OFFSET
                * (rowPixels - words));
    }

    static void drawFormatted(final FontRenderer font,
                              final IChatComponent line,
                              final ChatHeadMarker.Data metadata,
                              final int x, final int y, final int alpha,
                              final boolean chatOpen,
                              final ChatRowMotion motion,
                              final int chatLineId) {
        if (font == null || line == null || alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        LostTalesUiInk.beginContent();
        final int shadow = LostTalesUiInk.shadowAlpha(alpha);
        LostTalesUiFlatLayers.Layers layers = new LostTalesUiFlatLayers.Layers() {
            @Override
            public void draw() {
                if (shadow > 0) {
                    drawComponentPass(font, line, metadata,
                            x + LostTalesUiInk.SHADOW_OFFSET, y + LostTalesUiInk.SHADOW_OFFSET, shadow, true,
                            chatOpen, motion, chatLineId);
                    LostTalesUiFlatLayers.nextLayer();
                }
                drawComponentPass(font, line, metadata, x, y, alpha, false,
                        chatOpen, motion, chatLineId);
            }
        };
        if (alpha >= 255 || LostTalesUiFlatLayers.isActive()) {
            layers.draw();
            return;
        }
        LostTalesUiFlatLayers.draw(alpha, x - LINE_PICTURE_MARGIN,
                y - LINE_PICTURE_MARGIN,
                x + inkEnd(font, line, chatOpen) + 3 * LINE_PICTURE_MARGIN,
                y + font.FONT_HEIGHT + LINE_PICTURE_MARGIN, layers);
    }

    private static final int LINE_PICTURE_MARGIN = 4;

    static void drawPlain(FontRenderer font, String text,
                          int x, int y, int alpha) {
        LostTalesUiInk.drawText(font, text, x, y, LostTalesUiInk.IVORY, alpha);
    }

    static void drawLegacyFormatted(FontRenderer font, String text,
                                    int x, int y, int alpha) {
        if (font == null || text == null) {
            return;
        }
        int cursor = x;
        for (LegacyRun run : legacyRuns(text)) {
            LostTalesUiInk.drawText(font, run.text, cursor, y, run.rgb, alpha);
            cursor += font.getStringWidth(run.text);
        }
    }

    static List<LegacyRun> legacyRuns(String text) {
        List<LegacyRun> runs = new ArrayList<LegacyRun>();
        if (text == null || text.length() == 0) {
            return runs;
        }
        int rgb = LostTalesUiInk.IVORY;
        StringBuilder styles = new StringBuilder();
        StringBuilder pending = new StringBuilder();
        for (int index = 0; index < text.length(); index++) {
            char character = text.charAt(index);
            if (character != '\u00a7' || index + 1 >= text.length()) {
                pending.append(character);
                continue;
            }
            char code = Character.toLowerCase(text.charAt(index + 1));
            EnumChatFormatting formatting = formattingOf(code);
            index++;
            if (formatting == null) {
                continue;
            }
            if (pending.length() > 0) {
                runs.add(new LegacyRun(prefix(styles) + pending, rgb));
                pending.setLength(0);
            }
            if (formatting.isFancyStyling()) {
                styles.append('\u00a7').append(code);
                continue;
            }
            styles.setLength(0);
            rgb = formatting == EnumChatFormatting.RESET ? LostTalesUiInk.IVORY
                    : paletteRgb(formatting);
        }
        if (pending.length() > 0) {
            runs.add(new LegacyRun(prefix(styles) + pending, rgb));
        }
        return runs;
    }

    private static String prefix(StringBuilder styles) {
        return styles.length() == 0 ? "" : styles.toString();
    }

    private static EnumChatFormatting formattingOf(char code) {
        for (EnumChatFormatting formatting : EnumChatFormatting.values()) {
            String written = formatting.toString();
            if (written.length() == 2 && written.charAt(1) == code) {
                return formatting;
            }
        }
        return null;
    }

    static final class LegacyRun {
        final String text;
        final int rgb;

        LegacyRun(String text, int rgb) {
            this.text = text;
            this.rgb = rgb & 0xFFFFFF;
        }
    }

    static int paletteRgb(EnumChatFormatting formatting) {
        if (formatting == null) {
            return LostTalesUiInk.IVORY;
        }
        switch (formatting) {
            case BLACK:
                return LostTalesColors.rgb(LostTalesColors.PLUM_BLACK);
            case DARK_BLUE:
                return LostTalesColors.rgb(LostTalesColors.INDIGO);
            case DARK_GREEN:
                return LostTalesColors.rgb(LostTalesColors.SEA_GREEN);
            case DARK_AQUA:
                return LostTalesColors.rgb(LostTalesColors.TEAL);
            case DARK_RED:
                return LostTalesColors.rgb(LostTalesColors.RUST);
            case DARK_PURPLE:
                return LostTalesColors.rgb(LostTalesColors.MULBERRY);
            case GOLD:
                return LostTalesColors.rgb(LostTalesColors.APRICOT);
            case GRAY:
                return LostTalesColors.rgb(LostTalesColors.ROSE_GRAY);
            case DARK_GRAY:
                return LostTalesColors.rgb(LostTalesColors.MAUVE);
            case BLUE:
                return LostTalesColors.rgb(LostTalesColors.STEEL_BLUE);
            case GREEN:
                return LostTalesColors.rgb(LostTalesColors.MEADOW_GREEN);
            case AQUA:
                return LostTalesColors.rgb(LostTalesColors.SEAFOAM);
            case RED:
                return LostTalesColors.rgb(LostTalesColors.SALMON);
            case LIGHT_PURPLE:
                return LostTalesColors.rgb(LostTalesColors.ORCHID);
            case YELLOW:
                return LostTalesColors.rgb(LostTalesColors.HONEY);
            default:
                return LostTalesUiInk.IVORY;
        }
    }

    // Every walk over a line must advance by this, so they all ask here.
    static int partWidth(FontRenderer font, IChatComponent part,
                         boolean chatOpen) {
        ChatLayoutMarker.Data layout = ChatLayoutMarker.decode(part);
        if (layout != null) {
            return layout.indent(chatOpen);
        }
        int pads = ChatRunBackdrops.pads(part);
        int declared = ChatInlineIcons.declaredWidth(part);
        if (declared >= 0) {
            return declared + pads;
        }
        return measure(font, part.getChatStyle().getFormattingCode(),
                part.getUnformattedTextForChat(), chatColoursEnabled()) + pads;
    }

    static int runRgb(IChatComponent part) {
        ChatShowcaseMarker.Data share = ChatShowcaseMarker.decode(part);
        if (share != null) {
            return share.textColor;
        }
        ChatMentionMarker.Data mention = ChatMentionMarker.decode(part);
        if (mention != null) {
            return mention.color;
        }
        Integer link = ChatChannelLinkMarker.colorOf(part);
        if (link != null) {
            return link.intValue();
        }
        return part.getChatStyle().getColor() != null
                ? paletteRgb(part.getChatStyle().getColor()) : LostTalesUiInk.IVORY;
    }

    static int contentStart(IChatComponent row, boolean chatOpen) {
        int cursor = 0;
        if (row == null) {
            return cursor;
        }
        for (Object value : row) {
            if (!(value instanceof IChatComponent)) {
                continue;
            }
            IChatComponent part = (IChatComponent)value;
            if (ChatPrefixMarker.isHidden(part, chatOpen)) {
                continue;
            }
            ChatLayoutMarker.Data layout = ChatLayoutMarker.decode(part);
            if (layout != null) {
                cursor += layout.indent(chatOpen);
                continue;
            }
            int gap = ChatSpacerMarker.decode(part);
            if (gap >= 0) {
                cursor += gap;
                continue;
            }
            if (part.getUnformattedTextForChat().length() == 0
                    && ChatInlineIcons.declaredWidth(part) < 0) {
                continue;
            }
            return cursor;
        }
        return cursor;
    }

    static int inkEnd(FontRenderer font, IChatComponent row,
                      boolean chatOpen) {
        int cursor = 0;
        int end = 0;
        if (font == null || row == null) {
            return end;
        }
        for (Object value : row) {
            if (!(value instanceof IChatComponent)) {
                continue;
            }
            IChatComponent part = (IChatComponent)value;
            if (ChatPrefixMarker.isHidden(part, chatOpen)) {
                continue;
            }
            int width = partWidth(font, part, chatOpen);
            if (drawsSlot(part)) {
                end = cursor + width;
            } else if (ChatLayoutMarker.decode(part) == null
                    && ChatSpacerMarker.decode(part) < 0) {
                String text = part.getUnformattedTextForChat();
                if (text.trim().length() > 0) {
                    end = cursor + width - trailingSpaceWidth(font, text) - 1;
                }
            }
            cursor += width;
        }
        return Math.max(0, end);
    }

    static boolean drawsSlot(IChatComponent part) {
        ChatShowcaseMarker.Data share = ChatShowcaseMarker.decode(part);
        return ChatHeadMarker.headOf(part) != null
                || ChatStampMarker.isMarker(part)
                || ChatReactionMarker.isAddButton(part)
                || ChatReplyMarker.isIconSlot(part)
                || ChatReactionMarker.isMarker(part)
                || ChatEmojiMarker.decode(part) != null
                || ChatChannelLinkMarker.isIconSlot(part)
                || (share != null && share.icon);
    }

    static boolean chatLinksEnabled() {
        Minecraft minecraft = Minecraft.getMinecraft();
        return minecraft == null || minecraft.gameSettings == null
                || minecraft.gameSettings.chatLinks;
    }

    // Vanilla's chat colours option. Measuring and drawing both ask here, so they always agree.
    static boolean chatColoursEnabled() {
        Minecraft minecraft = Minecraft.getMinecraft();
        return minecraft == null || minecraft.gameSettings == null
                || minecraft.gameSettings.chatColours;
    }

    static String stripCodes(String text) {
        if (text == null || text.indexOf('§') < 0) {
            return text == null ? "" : text;
        }
        String stripped = EnumChatFormatting.getTextWithoutFormattingCodes(text);
        return stripped == null ? "" : stripped;
    }

    private static int measure(FontRenderer font, String formatting,
                               String text, boolean colours) {
        return font.getStringWidth(colours ? formatting + text
                : stripCodes(formatting + text));
    }

    private static String removeExplicitWhite(String text) {
        return text.replace("\u00a7f", "").replace("\u00a7F", "");
    }

    private static void drawComponentPass(
            FontRenderer font, IChatComponent line,
            ChatHeadMarker.Data metadata, int x, int y,
            int alpha, boolean shadowPass, boolean chatOpen,
            ChatRowMotion motion, int chatLineId) {
        int cursor = x;
        int words = motion == null ? 0 : countWords(line, chatOpen);
        int word = 0;
        float ruleShift = 0.0F;
        boolean afterHead = false;
        boolean identitySeen = false;
        boolean colours = chatColoursEnabled();
        boolean serverWords = LostTalesChatPresentation.isSystemLine(chatLineId)
                && !ChatReplyMarker.isQuoteRow(line);
        IChatComponent hovered = LostTalesChatPresentation.isHoveredLineRow(line)
                ? LostTalesChatPresentation.hoveredComponent() : null;
        boolean personHovered =
                LostTalesChatPresentation.isHoveredSenderRow(line);
        boolean identitySpan = false;
        int ruleStart = -1;
        int ruleEnd = 0;
        int ruleColor = 0;
        int ruleTrailing = 0;
        int index = -1;
        for (Object value : line) {
            if (!(value instanceof IChatComponent)) {
                continue;
            }
            index++;
            IChatComponent part = (IChatComponent)value;
            if (ChatPrefixMarker.isHidden(part, chatOpen)) {
                continue;
            }
            ChatLayoutMarker.Data layout = ChatLayoutMarker.decode(part);
            if (layout != null) {
                cursor += layout.indent(chatOpen);
                if (layout.spanEnd) {
                    identitySpan = false;
                }
                continue;
            }
            if (ChatStampMarker.isMarker(part)
                    || ChatReactionMarker.isAddButton(part)) {
                if (ruleStart >= 0) {
                    drawRule(ruleStart, ruleEnd - ruleTrailing, y, ruleColor,
                            alpha, ruleShift);
                    ruleStart = -1;
                }
                identitySpan = false;
                cursor += ChatInlineIcons.declaredWidth(part);
                continue;
            }
            ChatReactionMarker.Data reaction = ChatReactionMarker.decode(part);
            if (reaction != null) {
                if (ruleStart >= 0) {
                    drawRule(ruleStart, ruleEnd - ruleTrailing, y, ruleColor,
                            alpha, ruleShift);
                    ruleStart = -1;
                }
                if (!shadowPass) {
                    drawReactionChip(font, reaction, cursor, y, alpha,
                            LostTalesChatPresentation.isHoveredRun(line, index),
                            colours);
                }
                cursor += reaction.width;
                continue;
            }
            String text = part.getUnformattedTextForChat();
            String formatting = part.getChatStyle().getFormattingCode();
            if (ChatSpoilerMarker.isRevealed(part)) {
                // Only the style's obfuscation is removed. A typed &k stays in the text.
                formatting = formatting.replace("§k", "");
            }
            if (isWebLink(part)) {
                formatting = formatting.replace("§n", "");
            }
            ChatHeadMarker.Data marker = ChatHeadMarker.decode(part);
            if (marker != null) {
                afterHead = true;
            }
            boolean replyIdentity = ChatSenderSpan.isSenderName(part);
            if (!identitySpan && (replyIdentity || marker != null
                    || "<".equals(text))) {
                identitySpan = true;
            }
            boolean closesSpan = identitySpan && marker == null
                    && text.startsWith(">");
            boolean underlined = false;
            int underlineColor = LostTalesUiInk.IVORY;
            int width;
            boolean backdropped = ChatRunBackdrops.kindOf(part)
                    != ChatRunBackdrops.Kind.NONE;
            float backdropLit = backdropped && !shadowPass
                    ? ChatRunBackdrops.litShare(chatLineId, part) : 0.0F;
            cursor += ChatRunBackdrops.padBefore(part);

            ChatEmoji emoji = ChatEmojiMarker.decode(part);
            ChatShowcaseMarker.Data share = ChatShowcaseMarker.decode(part);
            float runShift = 0.0F;
            boolean icon = isIconRun(part, emoji, share);
            if (motion != null && icon) {
                runShift = motion.wordX(word++, words);
                GL11.glPushMatrix();
                GL11.glTranslatef(runShift, 0.0F, 0.0F);
            }
            if (emoji != null) {
                width = measure(font, formatting, text, colours);
                if (ChatEmojiMarker.reservesFullSlot(text)) {
                    ChatInlineIcons.drawEmoji(Minecraft.getMinecraft(), emoji,
                            ChatInlineIcons.boxLeft(cursor, width),
                            ChatInlineIcons.boxTop(y, width),
                            ChatInlineIcons.contentSize(width), alpha,
                            shadowPass);
                }
            } else if (share != null && share.icon) {
                int declared = ChatInlineIcons.declaredWidth(part);
                width = declared >= 0 ? declared
                        : measure(font, formatting, text, colours);
                if (ChatEmojiMarker.reservesFullSlot(text)) {
                    drawShareIcon(share, cursor, y, width, alpha,
                            shadowPass);
                }
                underlined = !backdropped && hovered != null
                        && ChatInteractions.answersClick(part,
                                chatLinksEnabled())
                        && sharesInteraction(part, line, index, hovered);
                underlineColor = share.textColor;
            } else if (ChatReplyMarker.isIconSlot(part)) {
                width = ChatReplyMarker.ICON_SLOT_WIDTH;
                Integer quoteColor = ChatReplyMarker.colorOf(part);
                LostTalesUiSheet bubble = ChatReplyMarker.isForwardIcon(part)
                        ? LostTalesUiSheet.FORWARD : LostTalesUiSheet.SPEECH_BUBBLE;
                bubble.drawSilhouette(shadowPass ? LostTalesUiInk.SHADOW
                                : !colours || quoteColor == null ? LostTalesUiInk.IVORY
                                        : quoteColor.intValue(),
                        cursor + (LostTalesUiSheet.SPEECH_BUBBLE.getWidth()
                                - bubble.getWidth()) / 2,
                        y + WindowStyle.centredBoxTop(bubble.getHeight()),
                        alpha);
            } else if (ChatChannelLinkMarker.isIconSlot(part)) {
                width = measure(font, formatting, text, colours);
                Integer linkColor = ChatChannelLinkMarker.colorOf(part);
                ChatInlineIcons.drawSheetSprite(LostTalesUiSheet.SPEECH_BUBBLE,
                        ChatInlineIcons.boxLeft(cursor, width),
                        ChatInlineIcons.boxTop(y, width),
                        ChatInlineIcons.contentSize(width),
                        ChatRunBackdrops.wordsRgb(!colours || linkColor == null
                                ? LostTalesUiInk.IVORY : linkColor.intValue(), backdropLit),
                        alpha, shadowPass);
            } else {
                String rendered;
                int color;
                Integer prefixColor = ChatPrefixMarker.decode(part);
                Integer explicitColor = ChatColorMarker.decode(part);
                if (explicitColor == null) {
                    explicitColor = ChatBodyMarker.decode(part);
                }
                if (explicitColor == null) {
                    ChatMentionMarker.Data mention =
                            ChatMentionMarker.decode(part);
                    explicitColor = mention == null ? null
                            : Integer.valueOf(mention.color);
                }
                if (explicitColor == null) {
                    explicitColor = ChatTitleMarker.colorOf(part);
                }
                if (explicitColor == null) {
                    explicitColor = ChatAccountMarker.colorOf(part);
                }
                if (explicitColor == null) {
                    explicitColor = ChatReplyMarker.colorOf(part);
                }
                if (explicitColor == null) {
                    explicitColor = ChatChannelLinkMarker.colorOf(part);
                }
                boolean identityBracket = "<".equals(text)
                        || (identitySeen && text.startsWith(">"));
                int glyphColor;
                if (!colours) {
                    rendered = stripCodes(formatting + text);
                    color = shadowPass ? LostTalesUiInk.SHADOW : LostTalesUiInk.IVORY;
                    glyphColor = LostTalesUiInk.IVORY;
                } else if (shadowPass) {
                    rendered = styleCodesOnly(formatting)
                            + removeColorCodes(text);
                    color = LostTalesUiInk.SHADOW;
                    glyphColor = LostTalesUiInk.SHADOW;
                } else if (share != null) {
                    rendered = styleCodesOnly(formatting)
                            + removeColorCodes(text);
                    color = share.textColor;
                    glyphColor = color;
                } else if (prefixColor != null) {
                    rendered = styleCodesOnly(formatting)
                            + removeColorCodes(text);
                    color = prefixColor.intValue();
                    glyphColor = color;
                } else if (explicitColor != null) {
                    rendered = styleCodesOnly(formatting)
                            + removeColorCodes(text);
                    color = explicitColor.intValue();
                    glyphColor = color;
                } else if (metadata != null && identityBracket) {
                    rendered = styleCodesOnly(formatting)
                            + removeColorCodes(text);
                    color = metadata.nameColor;
                    glyphColor = color;
                } else if (metadata != null && replyIdentity) {
                    rendered = styleCodesOnly(formatting)
                            + removeColorCodes(text);
                    color = metadata.nameColor;
                    glyphColor = color;
                } else if (metadata != null && afterHead
                        && !identitySeen && marker == null) {
                    rendered = styleCodesOnly(formatting)
                            + removeColorCodes(text);
                    color = metadata.titleColor;
                    glyphColor = color;
                } else if (part.getChatStyle().getColor() != null) {
                    rendered = styleCodesOnly(formatting)
                            + removeColorCodes(text);
                    EnumChatFormatting asked = part.getChatStyle().getColor();
                    color = serverWords && (asked == EnumChatFormatting.WHITE
                            || asked == EnumChatFormatting.YELLOW)
                            ? serverTextRgb() : paletteRgb(asked);
                    glyphColor = color;
                } else {
                    rendered = removeExplicitWhite(formatting + text);
                    color = serverWords ? serverTextRgb() : LostTalesUiInk.IVORY;
                    glyphColor = lastInlineColor(rendered, color);
                }
                if (backdropped && !shadowPass) {
                    color = ChatRunBackdrops.wordsRgb(color, backdropLit);
                }
                // Asked again for every run, since an inline glyph drawn in between can change the
                // GL state.
                LostTalesUiInk.beginContent();
                if (motion == null) {
                    font.drawString(rendered, cursor, y, LostTalesUiInk.argb(color, alpha));
                } else if (ChatBodyMarker.isMarker(part)) {
                    runShift = motion.chevronX();
                    int lit = shadowPass ? color : LostTalesUiInk.blend(color,
                            lighterShadeOf(color), motion.brighten());
                    GL11.glPushMatrix();
                    GL11.glTranslatef(runShift, 0.0F, 0.0F);
                    font.drawString(rendered, cursor, y, LostTalesUiInk.argb(lit, alpha));
                    GL11.glPopMatrix();
                } else {
                    runShift = motion.wordX(word, words);
                    word = drawWords(font, rendered, cursor, y,
                            LostTalesUiInk.argb(color, alpha), motion, word, words);
                }
                int declared = ChatInlineIcons.declaredWidth(part);
                width = declared >= 0 ? declared
                        : measure(font, formatting, text, colours);
                if (backdropped) {
                    underlined = false;
                } else if (personHovered && identitySpan) {
                    underlined = true;
                    underlineColor = !colours ? LostTalesUiInk.IVORY
                            : marker != null ? marker.nameColor
                            : metadata != null ? metadata.nameColor
                            : glyphColor;
                } else if (marker == null) {
                    underlined = hovered != null
                            && (rendered.trim().length() > 0
                                    || ChatReplyMarker.headOf(part) != null)
                            && ChatInteractions.answersClick(part,
                                    chatLinksEnabled())
                            && sharesInteraction(part, line, index, hovered);
                    underlineColor = glyphColor;
                }
            }

            if (motion != null && icon) {
                GL11.glPopMatrix();
            }

            boolean spacer = ChatSpacerMarker.decode(part) >= 0;
            if (underlined && width > 0 && !shadowPass && !spacer) {
                if (ruleStart < 0) {
                    ruleStart = cursor;
                    ruleColor = underlineColor;
                    ruleShift = runShift;
                }
                ruleEnd = cursor + width;
                ruleTrailing = ChatInlineIcons.declaredWidth(part) >= 0 ? 0
                        : trailingSpaceWidth(font, text);
            } else if (ruleStart >= 0 && !spacer) {
                drawRule(ruleStart, ruleEnd - ruleTrailing, y, ruleColor,
                        alpha, ruleShift);
                ruleStart = -1;
            }
            cursor += width + ChatRunBackdrops.padAfter(part);
            identitySeen |= replyIdentity;
            if (closesSpan) {
                identitySpan = false;
            }
        }
        if (ruleStart >= 0) {
            drawRule(ruleStart, ruleEnd - ruleTrailing, y, ruleColor, alpha,
                    ruleShift);
        }
    }

    private static boolean isIconRun(IChatComponent part, ChatEmoji emoji,
                                     ChatShowcaseMarker.Data share) {
        return emoji != null || share != null && share.icon
                || ChatReplyMarker.isIconSlot(part)
                || ChatChannelLinkMarker.isIconSlot(part);
    }

    static int countWords(IChatComponent line, boolean chatOpen) {
        int count = 0;
        for (Object value : line) {
            if (!(value instanceof IChatComponent)) {
                continue;
            }
            IChatComponent part = (IChatComponent)value;
            if (ChatPrefixMarker.isHidden(part, chatOpen)
                    || ChatLayoutMarker.decode(part) != null
                    || ChatStampMarker.isMarker(part)
                    || ChatReactionMarker.isAddButton(part)
                    || ChatReactionMarker.decode(part) != null) {
                continue;
            }
            count += wordsIn(part);
        }
        return count;
    }

    static int wordsIn(IChatComponent part) {
        if (isIconRun(part, ChatEmojiMarker.decode(part),
                ChatShowcaseMarker.decode(part))) {
            return 1;
        }
        if (ChatBodyMarker.isMarker(part)) {
            return 0;
        }
        String text = part.getUnformattedTextForChat();
        int count = 0;
        for (int start = 0; start < text.length();) {
            int end = pieceEnd(text, start);
            if (hasInk(text, start, end)) {
                count++;
            }
            start = end;
        }
        return count;
    }

    private static int drawWords(FontRenderer font, String rendered, int x,
                                 int y, int argb, ChatRowMotion motion,
                                 int word, int words) {
        int next = word;
        for (int start = 0; start < rendered.length();) {
            int end = pieceEnd(rendered, start);
            String before = rendered.substring(0, start);
            GL11.glPushMatrix();
            GL11.glTranslatef(motion.wordX(next, words), 0.0F, 0.0F);
            font.drawString(activeCodes(before)
                            + rendered.substring(start, end),
                    x + font.getStringWidth(before), y, argb);
            GL11.glPopMatrix();
            if (hasInk(rendered, start, end)) {
                next++;
            }
            start = end;
        }
        return next;
    }

    private static int pieceEnd(String text, int start) {
        int at = start;
        while (at < text.length() && text.charAt(at) == ' ') {
            at++;
        }
        while (at < text.length() && text.charAt(at) != ' ') {
            at += text.charAt(at) == '\u00a7' && at + 1 < text.length() ? 2 : 1;
        }
        while (at < text.length() && text.charAt(at) == ' ') {
            at++;
        }
        return at;
    }

    private static boolean hasInk(String text, int start, int end) {
        for (int at = start; at < end; at++) {
            char glyph = text.charAt(at);
            if (glyph == '\u00a7') {
                at++;
            } else if (glyph != ' ') {
                return true;
            }
        }
        return false;
    }

    static String activeCodes(String text) {
        String colour = "";
        StringBuilder styles = new StringBuilder();
        for (int at = 0; at + 1 < text.length(); at++) {
            if (text.charAt(at) != '\u00a7') {
                continue;
            }
            char code = Character.toLowerCase(text.charAt(at + 1));
            if ("0123456789abcdef".indexOf(code) >= 0) {
                colour = "\u00a7" + code;
                styles.setLength(0);
            } else if ("klmno".indexOf(code) >= 0) {
                styles.append('\u00a7').append(code);
            } else if (code == 'r') {
                colour = "";
                styles.setLength(0);
            }
            at++;
        }
        return colour + styles;
    }

    static int lighterShadeOf(int rgb) {
        int wanted = rgb & 0xFFFFFF;
        for (String name : LostTalesColors.paletteNames()) {
            if (LostTalesColors.rgb(LostTalesColors.paletteColor(name, 0))
                    == wanted) {
                String lighter = LostTalesColors.lighterStep(name);
                if (lighter != null) {
                    return LostTalesColors.rgb(
                            LostTalesColors.paletteColor(lighter, 0));
                }
                break;
            }
        }
        return LostTalesUiInk.blend(wanted, LostTalesUiInk.IVORY, LIGHTER_SHADE_SHARE);
    }

    private static final float LIGHTER_SHADE_SHARE = 0.45F;

    private static void drawReactionChip(FontRenderer font,
                                         ChatReactionMarker.Data chip,
                                         int x, int y, int alpha,
                                         boolean hovered, boolean colours) {
        int left = x;
        int top = y - ChatReactionMarker.TEXT_DROP;
        int accent = LostTalesUiTheme.accentRgb();
        float lit = chip.mineFor(ChatReactionMarker.reader()) ? 1.0F
                : LostTalesChatPresentation.chipHoverFade(chip, hovered);
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(0.0F, 0.0F,
                    LostTalesChatOverlayRenderer.CHIP_DEPTH);
            LostTalesUiFramedButton.drawSurface(left, top, chip.width,
                    ChatReactionMarker.HEIGHT, lit,
                    Math.round(alpha * WindowStyle.INSET_ALPHA / 255.0F));
            LostTalesUiInk.beginContent();
            int emojiTop = chipEmojiTop(top);
            if (chip.emoji != null) {
                ChatInlineIcons.drawEmoji(Minecraft.getMinecraft(),
                        chip.emoji, left + ChatReactionMarker.PAD, emojiTop,
                        ChatInlineIcons.CONTENT_SIZE, alpha);
            } else {
                drawUnknownEmoji(font, left + ChatReactionMarker.PAD,
                        emojiTop, y, alpha);
            }
            LostTalesUiInk.beginContent();
            LostTalesUiInk.drawText(font, chip.countText(), left + ChatReactionMarker.PAD
                    + ChatReactionMarker.ICON + ChatReactionMarker.GAP, y,
                    chip.mineFor(ChatReactionMarker.reader()) && colours
                            ? accent : LostTalesUiInk.IVORY, alpha);
            LostTalesUiFramedButton.drawInk(left, top, chip.width,
                    ChatReactionMarker.HEIGHT, lit, alpha);
        } finally {
            GL11.glPopMatrix();
        }
    }

    static void drawReactionAddButton(int x, int alpha, float lit) {
        if (alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        int top = -ChatReactionMarker.TEXT_DROP;
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(0.0F, 0.0F,
                    LostTalesChatOverlayRenderer.CHIP_DEPTH);
            LostTalesUiFramedButton.drawSurface(x, top,
                    ChatReactionMarker.ADD_WIDTH, ChatReactionMarker.HEIGHT,
                    lit, Math.round(alpha * WindowStyle.INSET_ALPHA / 255.0F));
            LostTalesUiInk.beginContent();
            LostTalesUiSheet.drawPairWithShadow(LostTalesUiSheet.EMOJI,
                    LostTalesUiSheet.EMOJI_HOVER, lit,
                    x + ChatReactionMarker.PAD, chipEmojiTop(top), alpha);
            LostTalesUiFramedButton.drawInk(x, top,
                    ChatReactionMarker.ADD_WIDTH, ChatReactionMarker.HEIGHT,
                    lit, alpha);
        } finally {
            GL11.glPopMatrix();
        }
    }

    static int[] addButtonBox(FontRenderer font, IChatComponent row,
                              boolean chatOpen) {
        if (font == null || row == null) {
            return null;
        }
        int cursor = 0;
        for (Object value : row) {
            if (!(value instanceof IChatComponent)) {
                continue;
            }
            IChatComponent part = (IChatComponent)value;
            if (ChatPrefixMarker.isHidden(part, chatOpen)) {
                continue;
            }
            if (ChatReactionMarker.isAddButton(part)) {
                return new int[] {cursor, ChatReactionMarker.ADD_WIDTH};
            }
            cursor += partWidth(font, part, chatOpen);
        }
        return null;
    }

    static int chipEmojiTop(int chipTop) {
        return chipTop
                + (ChatReactionMarker.HEIGHT - ChatReactionMarker.ICON) / 2;
    }

    static int[] chipBoxes(FontRenderer font, IChatComponent row,
                           boolean chatOpen) {
        if (font == null || row == null) {
            return new int[0];
        }
        int[] boxes = new int[8];
        int count = 0;
        int cursor = 0;
        for (Object value : row) {
            if (!(value instanceof IChatComponent)) {
                continue;
            }
            IChatComponent part = (IChatComponent)value;
            if (ChatPrefixMarker.isHidden(part, chatOpen)) {
                continue;
            }
            ChatReactionMarker.Data reaction = ChatReactionMarker.decode(part);
            if (reaction != null) {
                if (count + 2 > boxes.length) {
                    boxes = java.util.Arrays.copyOf(boxes, boxes.length * 2);
                }
                boxes[count++] = cursor;
                boxes[count++] = reaction.width;
                cursor += reaction.width;
                continue;
            }
            cursor += partWidth(font, part, chatOpen);
        }
        return java.util.Arrays.copyOf(boxes, count);
    }

    private static final String UNKNOWN_EMOJI_GLYPH = "?";

    private static void drawUnknownEmoji(FontRenderer font, int x, int top,
                                         int y, int alpha) {
        int size = ChatReactionMarker.ICON;
        int tile = LostTalesUiInk.argb(LostTalesUiTheme.secondaryRgb(), alpha);
        Gui.drawRect(x + 1, top, x + size - 1, top + size, tile);
        Gui.drawRect(x, top + 1, x + 1, top + size - 1, tile);
        Gui.drawRect(x + size - 1, top + 1, x + size, top + size - 1, tile);
        if (font == null) {
            return;
        }
        int ink = Math.max(0, font.getStringWidth(UNKNOWN_EMOJI_GLYPH) - 1);
        LostTalesUiInk.drawText(font, UNKNOWN_EMOJI_GLYPH, x + (size - ink) / 2, y, LostTalesUiInk.IVORY,
                alpha);
    }

    static final int UNDERLINE_ROW = 8;

    private static void drawRule(int start, int end, int y, int color,
                                 int alpha, float shift) {
        if (shift == 0.0F) {
            drawRule(start, end, y, color, alpha);
            return;
        }
        GL11.glPushMatrix();
        GL11.glTranslatef(shift, 0.0F, 0.0F);
        drawRule(start, end, y, color, alpha);
        GL11.glPopMatrix();
    }

    private static void drawRule(int start, int end, int y, int color,
                                 int alpha) {
        if (end - 1 <= start) {
            return;
        }
        int shadow = LostTalesUiInk.shadowAlpha(alpha);
        if (shadow > 0) {
            LostTalesUiInk.fillRect(start + LostTalesUiInk.SHADOW_OFFSET,
                    y + UNDERLINE_ROW + LostTalesUiInk.SHADOW_OFFSET,
                    end - 1 + LostTalesUiInk.SHADOW_OFFSET,
                    y + UNDERLINE_ROW + 1 + LostTalesUiInk.SHADOW_OFFSET,
                    LostTalesUiInk.argb(LostTalesUiInk.SHADOW, shadow));
        }
        LostTalesUiInk.fillRect(start, y + UNDERLINE_ROW,
                end - 1, y + UNDERLINE_ROW + 1, LostTalesUiInk.argb(color, alpha));
    }

    private static boolean isWebLink(IChatComponent part) {
        ClickEvent click = part.getChatStyle() == null ? null
                : part.getChatStyle().getChatClickEvent();
        return click != null && click.getAction() == ClickEvent.Action.OPEN_URL;
    }

    static int trailingSpaceWidth(FontRenderer font, String text) {
        int spaces = 0;
        for (int at = text.length() - 1; at >= 0 && text.charAt(at) == ' ';
             at--) {
            spaces++;
        }
        return spaces * font.getCharWidth(' ');
    }

    private static int lastInlineColor(String rendered, int fallback) {
        int color = fallback;
        for (int at = 0; at + 1 < rendered.length(); at++) {
            if (rendered.charAt(at) != '\u00a7') {
                continue;
            }
            char code = Character.toLowerCase(rendered.charAt(at + 1));
            for (EnumChatFormatting formatting : EnumChatFormatting.values()) {
                if (formatting.isColor()
                        && formatting.getFormattingCode() == code) {
                    color = paletteRgb(formatting);
                    break;
                }
            }
            at++;
        }
        return color;
    }

    private static boolean sharesInteraction(IChatComponent part,
                                             IChatComponent line, int index,
                                             IChatComponent hovered) {
        if (part == null || hovered == null) {
            return false;
        }
        return LostTalesChatPresentation.isHoveredRun(line, index)
                || ChatInteractions.sameElement(part, hovered);
    }

    private static void drawShareIcon(ChatShowcaseMarker.Data share,
                                      int cursor, int y, int slotWidth,
                                      int alpha, boolean shadowPass) {
        Minecraft minecraft = Minecraft.getMinecraft();
        float boxX = ChatInlineIcons.boxLeft(cursor, slotWidth);
        float boxY = ChatInlineIcons.boxTop(y, slotWidth);
        float size = ChatInlineIcons.contentSize(slotWidth);
        if (share.kind == ChatShareKind.ITEM) {
            ItemStack stack = ClientChatShowcaseStore.getItem(share.showcaseId);
            if (stack != null) {
                LostTalesUiItemIcon.drawFitted(minecraft, stack, boxX, boxY, size,
                        alpha, shadowPass);
            }
            return;
        }
        if (share.kind == ChatShareKind.QUEST) {
            if (ClientChatShowcaseStore.getQuest(share.showcaseId) != null) {
                LostTalesUiSheet.QUEST.drawWithShadow(boxX, boxY, alpha);
            }
            return;
        }
        ClientChatShowcaseStore.Marker marker =
                ClientChatShowcaseStore.getMarker(share.showcaseId);
        if (marker != null) {
            ChatInlineIcons.drawMarker(minecraft, marker.iconName,
                    ChatInlineIcons.markerRgb(marker.colorName),
                    boxX, boxY, size, alpha, shadowPass);
        }
    }

    static String styleCodesOnly(String formatting) {
        if (formatting == null || formatting.length() == 0) {
            return "";
        }
        StringBuilder kept = new StringBuilder(formatting.length());
        for (int index = 0; index + 1 < formatting.length(); index++) {
            if (formatting.charAt(index) != '\u00a7') {
                continue;
            }
            char code = Character.toLowerCase(
                    formatting.charAt(index + 1));
            if (code >= 'k' && code <= 'o') {
                kept.append('\u00a7').append(code);
            }
            index++;
        }
        return kept.toString();
    }

    // LOTR titles can hold their own colour code, which would override the RGB for the rest of the
    // component, shadow included.
    static String removeColorCodes(String text) {
        if (text == null || text.length() == 0) {
            return "";
        }
        StringBuilder kept = new StringBuilder(text.length());
        for (int index = 0; index < text.length(); index++) {
            char character = text.charAt(index);
            if (character == '\u00a7' && index + 1 < text.length()) {
                char code = Character.toLowerCase(text.charAt(index + 1));
                if (code >= 'k' && code <= 'o') {
                    kept.append(character).append(code);
                }
                // FontRenderer treats an unknown section-sign code as white, so every
                // non-decoration pair is consumed.
                index++;
                continue;
            }
            kept.append(character);
        }
        return kept.toString();
    }
}
