package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.chat.ChatChannelSuggester;
import com.ninuna.losttales.chat.ChatMarkdown;
import com.ninuna.losttales.chat.ChatMentionCandidate;
import com.ninuna.losttales.chat.ChatMessageIds;
import com.ninuna.losttales.chat.ChatMessageValidator;
import com.ninuna.losttales.chat.emoji.ChatEmoji;
import com.ninuna.losttales.chat.share.ChatShareKind;
import com.ninuna.losttales.chat.share.ChatShareTokenParser;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.gui.style.LostTalesUiCaret;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiItemIcon;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import com.ninuna.losttales.gui.style.LostTalesUiTheme;
import cpw.mods.fml.common.FMLLog;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import org.lwjgl.input.Keyboard;

// Vanilla's scroll offset has no getter, so it's read by reflection. Without it the field falls
// back to vanilla's drawing.
public final class ChatInputField extends GuiTextField {
    private static final Field LINE_SCROLL_OFFSET =
            resolve("lineScrollOffset", "field_146225_q");
    private static boolean fallbackLogged;
    static final int ROW_HEIGHT = LostTalesChatOverlayRenderer.LINE_HEIGHT;

    private final FontRenderer font;
    private final int fieldHeight;
    private String previewedText;
    private List<ChatMentionCandidate> previewedNames;
    private List<TokenPreview> previews = Collections.emptyList();
    private String styledText;
    private int[] styles;
    private boolean plainText;
    private boolean emojiOnly;
    private MentionSource mentions;
    private long caretNanos = System.nanoTime();
    private int maxRows = 1;
    private int rowRoom = 1;
    private int topRow;
    private int[] rowStarts = {0};
    private String rowsText;
    private int rowsWidth = -1;
    private List<TokenPreview> rowsPreviews;
    private int[] rowsStyles;

    public ChatInputField(FontRenderer font, int x, int y, int width, int height) {
        super(font, x, y, width, height);
        this.font = font;
        this.fieldHeight = height;
    }

    public ChatInputField plainText() {
        this.plainText = true;
        return this;
    }

    ChatInputField emojiOnly() {
        this.emojiOnly = true;
        return this;
    }

    interface MentionSource {
        List<ChatMentionCandidate> candidates();
    }

    void mentionsFrom(MentionSource source) {
        this.mentions = source;
    }

    MentionSource mentionSource() {
        return this.mentions;
    }

    ChatInputField rows(int rows) {
        this.maxRows = isStyled() ? Math.max(1, rows) : 1;
        return this;
    }

    boolean hasRows() {
        return this.maxRows > 1;
    }

    void roomForRows(int rows) {
        this.rowRoom = Math.max(1, Math.min(this.maxRows, rows));
    }

    int shownRows() {
        return hasRows() ? Math.min(this.rowRoom, layOutRows().length) : 1;
    }

    boolean takesParagraphs() {
        String text = getText();
        return hasRows() && (!ChatInputRules.isCommand(text)
                || ChatInputRules.isWhisperCommand(text));
    }

    void insertParagraph() {
        if (!takesParagraphs()) {
            return;
        }
        String text = getText();
        int breaks = 0;
        for (int index = 0; index < text.length(); index++) {
            if (text.charAt(index) == ChatMessageValidator.PARAGRAPH_BREAK) {
                breaks++;
            }
        }
        replaceSelection(breaks + 1 < ChatMessageValidator.MAX_PARAGRAPHS
                ? String.valueOf(ChatMessageValidator.PARAGRAPH_BREAK) : " ");
    }

    private void replaceSelection(String inserted) {
        String text = getText();
        int from = Math.min(getCursorPosition(), getSelectionEnd());
        int to = Math.max(getCursorPosition(), getSelectionEnd());
        if (text.length() - (to - from) + inserted.length()
                > getMaxStringLength()) {
            return;
        }
        setText(text.substring(0, from) + inserted + text.substring(to));
        setCursorPosition(from + inserted.length());
    }

    @Override
    public void writeText(String typed) {
        if (!hasRows() || typed == null
                || (typed.indexOf('\n') < 0 && typed.indexOf('\r') < 0)) {
            super.writeText(typed);
            return;
        }
        String[] lines = typed.replace("\r\n", "\n").replace('\r', '\n')
                .split("\n", -1);
        for (int index = 0; index < lines.length; index++) {
            if (index > 0 && takesParagraphs()) {
                insertParagraph();
            } else if (index > 0) {
                super.writeText(" ");
            }
            super.writeText(lines[index]);
        }
    }

    boolean moveRow(int direction, boolean select) {
        if (!hasRows()) {
            return false;
        }
        String text = getText();
        int[] starts = layOutRows();
        int moving = getSelectionEnd();
        int row = ChatInputRows.rowOf(starts, moving);
        int target = row + direction;
        if (target < 0 || target >= starts.length) {
            return false;
        }
        int across = displayedX(text, previewsFor(text), starts[row], moving);
        int index = indexInRow(starts, target, across);
        if (select) {
            setSelectionPos(index);
        } else {
            setCursorPosition(index);
        }
        return true;
    }

    @Override
    public boolean textboxKeyTyped(char character, int keyCode) {
        if (hasRows() && isFocused()
                && (keyCode == Keyboard.KEY_HOME || keyCode == Keyboard.KEY_END)) {
            int[] starts = layOutRows();
            int row = ChatInputRows.rowOf(starts, getSelectionEnd());
            int target = keyCode == Keyboard.KEY_HOME ? starts[row]
                    : ChatInputRows.caretEnd(getText(), starts, row);
            if (GuiScreen.isShiftKeyDown()) {
                setSelectionPos(target);
            } else {
                setCursorPosition(target);
            }
            return true;
        }
        return super.textboxKeyTyped(character, keyCode);
    }

    private int[] layOutRows() {
        final String text = getText();
        final List<TokenPreview> resolved = previewsFor(text);
        int[] styles = stylesFor(text);
        int width = getWidth();
        if (text.equals(this.rowsText) && width == this.rowsWidth
                && resolved == this.rowsPreviews && styles == this.rowsStyles) {
            return this.rowStarts;
        }
        this.rowStarts = ChatInputRows.starts(text, new ChatInputRows.Measure() {
            @Override
            public int charWidth(int index) {
                return ChatInputField.this.charWidth(text, index);
            }

            @Override
            public int tokenEnd(int index) {
                TokenPreview preview = previewAt(resolved, index);
                return preview == null ? -1 : preview.end;
            }

            @Override
            public int tokenWidth(int index) {
                TokenPreview preview = previewAt(resolved, index);
                return preview == null ? 0 : preview.width;
            }
        }, width);
        this.rowsText = text;
        this.rowsWidth = width;
        this.rowsPreviews = resolved;
        this.rowsStyles = styles;
        return this.rowStarts;
    }

    private static TokenPreview previewAt(List<TokenPreview> previews,
                                          int index) {
        for (int at = 0; at < previews.size(); at++) {
            if (previews.get(at).start == index) {
                return previews.get(at);
            }
        }
        return null;
    }

    private int indexInRow(int[] starts, int row, int across) {
        String text = getText();
        int index = rawIndexAtX(text, previewsFor(text), starts[row],
                Math.max(0, across));
        return Math.min(index, ChatInputRows.caretEnd(text, starts, row));
    }

    private int rowTextTop(int row) {
        return this.yPosition + (row - this.topRow) * ROW_HEIGHT;
    }

    private void drawRows() {
        String text = getText();
        List<TokenPreview> resolved = previewsFor(text);
        int[] starts = layOutRows();
        int shown = Math.min(this.rowRoom, starts.length);
        int caret = getCursorPosition();
        int selection = getSelectionEnd();
        int moving = ChatInputRows.rowOf(starts, selection);
        if (moving < this.topRow) {
            this.topRow = moving;
        } else if (moving >= this.topRow + shown) {
            this.topRow = moving - shown + 1;
        }
        this.topRow = Math.max(0, Math.min(this.topRow, starts.length - shown));
        int left = this.xPosition;
        int last = this.topRow + shown;
        int caretRow = ChatInputRows.rowOf(starts, caret);
        boolean caretShown = caretLit() && caretRow >= this.topRow
                && caretRow < last;
        int caretX = left + displayedX(text, resolved, starts[caretRow], caret);
        for (int row = this.topRow; row < last; row++) {
            int from = starts[row];
            int to = ChatInputRows.drawnEnd(text, starts, row);
            for (TokenPreview preview : resolved) {
                if (preview.start >= from && preview.end <= to
                        && preview.kind != TokenKind.EMOJI) {
                    int x = left + displayedX(text, resolved, from,
                            preview.start);
                    drawBackdrop(x, x + preview.width - 1, rowTextTop(row),
                            preview.backdropRgb);
                }
            }
        }
        if (caretShown) {
            drawCaretShadow(caretX, rowTextTop(caretRow));
        }
        for (int row = this.topRow; row < last; row++) {
            drawSpan(text, resolved, starts[row],
                    ChatInputRows.drawnEnd(text, starts, row), left,
                    rowTextTop(row));
        }
        if (caretShown) {
            drawCaretBar(caretX, rowTextTop(caretRow));
        }
        if (selection == caret) {
            return;
        }
        int low = Math.min(caret, selection);
        int high = Math.max(caret, selection);
        for (int row = this.topRow; row < last; row++) {
            int from = starts[row];
            int start = Math.max(low, from);
            int end = Math.min(high, ChatInputRows.drawnEnd(text, starts, row));
            if (start < end) {
                int top = rowTextTop(row);
                drawSelection(left + displayedX(text, resolved, from, start),
                        selectionBandTop(top),
                        left + displayedX(text, resolved, from, end) - 1,
                        selectionBandBottom(top));
            }
        }
    }

    private boolean clickRows(int mouseX, int mouseY, int button) {
        int[] starts = layOutRows();
        int shown = Math.min(this.rowRoom, starts.length);
        int top = this.yPosition - WindowStyle.ROW_TEXT_TOP;
        if (button != 0 || !isFocused() || !LostTalesUiHitBox.contains(
                mouseX, mouseY, this.xPosition, top, getWidth(),
                shown * ROW_HEIGHT)) {
            return false;
        }
        int row = Math.min(starts.length - 1,
                this.topRow + (mouseY - top) / ROW_HEIGHT);
        setCursorPosition(indexInRow(starts, row, mouseX - this.xPosition));
        return true;
    }

    static boolean isStyled() {
        return LINE_SCROLL_OFFSET != null;
    }

    private boolean caretLit() {
        return isFocused() && LostTalesUiCaret.isLit(this.caretNanos,
                System.nanoTime());
    }

    @Override
    public void drawTextBox() {
        if (!getVisible()) {
            return;
        }
        if (!isStyled()) {
            logFallbackOnce();
            super.drawTextBox();
            return;
        }
        if (hasRows()) {
            drawRows();
            return;
        }
        int scrollOffset;
        try {
            scrollOffset = LINE_SCROLL_OFFSET.getInt(this);
        } catch (IllegalAccessException unreadable) {
            logFallbackOnce();
            super.drawTextBox();
            return;
        }
        String text = getText();
        if (scrollOffset < 0 || scrollOffset > text.length()) {
            super.drawTextBox();
            return;
        }
        List<TokenPreview> resolved = previewsFor(text);
        if (!resolved.isEmpty() || stylesFor(text) != null) {
            // Vanilla scrolls by raw character widths, but tokens draw narrower than their text, so
            // the offset is fixed from the drawn widths every frame.
            int corrected = correctedScrollOffset(text, resolved,
                    scrollOffset);
            if (corrected != scrollOffset) {
                scrollOffset = corrected;
                try {
                    LINE_SCROLL_OFFSET.setInt(this, corrected);
                } catch (IllegalAccessException ignored) {
                    // The drawn frame still uses the corrected value.
                }
            }
            drawWithPreviews(text, resolved, scrollOffset);
            return;
        }
        String visible = this.font.trimStringToWidth(
                text.substring(scrollOffset), getWidth());
        int caret = getCursorPosition() - scrollOffset;
        int selection = Math.min(getSelectionEnd() - scrollOffset,
                visible.length());
        boolean caretInside = caret >= 0 && caret <= visible.length();
        boolean caretVisible = caretLit() && caretInside;
        int left = this.xPosition;
        int top = this.yPosition;
        int headEnd = caretInside ? caret : visible.length();
        int cursorX = left + this.font.getStringWidth(
                visible.substring(0, headEnd));
        int caretX = cursorX;
        if (!caretInside) {
            caretX = caret > 0 ? left + getWidth() : left;
        }
        if (caretVisible) {
            drawCaretShadow(caretX, top);
        }
        if (headEnd > 0) {
            drawRun(visible.substring(0, headEnd), left, top);
        }
        if (caretInside && caret < visible.length()) {
            drawRun(visible.substring(caret), cursorX, top);
        }
        if (caretVisible) {
            drawCaretBar(caretX, top);
        }
        if (selection != caret && caretInside) {
            int selectionX = left + this.font.getStringWidth(
                    visible.substring(0, Math.max(0, selection)));
            drawSelection(caretX, selectionBandTop(top), selectionX - 1,
                    selectionBandBottom(top));
        }
    }

    private static final int CONTENT_HEIGHT = LostTalesUiCaret.HEIGHT;

    static int caretTop(int textTop) {
        return textTop - WindowStyle.ROW_TEXT_TOP
                + (LostTalesChatOverlayRenderer.LINE_HEIGHT
                        - CONTENT_HEIGHT) / 2;
    }

    private static int selectionBandTop(int textTop) {
        return caretTop(textTop);
    }

    private static int selectionBandBottom(int textTop) {
        return caretTop(textTop) + CONTENT_HEIGHT;
    }

    // After the last character vanilla draws an underscore that hangs out of the well, so a bar is
    // drawn instead.
    private static void drawCaretBar(int x, int textTop) {
        LostTalesUiCaret.drawBar(x, caretTop(textTop), CONTENT_HEIGHT, 0xFF);
    }

    private static void drawCaretShadow(int x, int textTop) {
        LostTalesUiCaret.drawShadow(x, caretTop(textTop), CONTENT_HEIGHT,
                0xFF);
    }

    private static void drawBackdrop(int left, int right, int top, int rgb) {
        ChatRunBackdrops.fill(left, top + ChatRunBackdrops.TOP, right,
                top + ChatRunBackdrops.BOTTOM, rgb, ChatInputBar.faded(255));
    }

    private void drawRun(String run, int x, int y) {
        LostTalesUiInk.drawText(this.font, run, x, y,
                LostTalesUiInk.IVORY, ChatInputBar.faded(255));
    }

    private static final int SELECTION_ARGB = LostTalesUiInk.argb(
            LostTalesColors.rgb(LostTalesColors.STEEL_BLUE), 0x66);

    // Uses a tint instead of vanilla's colour inversion, which turned sprites into negatives.
    private void drawSelection(int left, int top, int right, int bottom) {
        int fromX = Math.min(left, right);
        int toX = Math.max(left, right);
        int fromY = Math.min(top, bottom);
        int toY = Math.max(top, bottom);
        toX = Math.min(toX, this.xPosition + getWidth());
        fromX = Math.min(fromX, this.xPosition + getWidth());
        Gui.drawRect(fromX, fromY, toX, toY, SELECTION_ARGB);
    }

    private enum TokenKind { EMOJI, SHARE, MENTION, CHANNEL }

    private static final class TokenPreview {
        final int start;
        final int end;
        final TokenKind kind;
        final ChatShareKind shareKind;
        final ItemStack stack;
        final String markerIcon;
        final ChatEmoji emoji;
        final String label;
        final int rgb;
        final int iconRgb;
        final int backdropRgb;
        final boolean bubble;
        final int width;

        TokenPreview(int start, int end, TokenKind kind,
                     ChatShareKind shareKind, ItemStack stack,
                     String markerIcon, ChatEmoji emoji, String label,
                     int rgb, int iconRgb, int backdropRgb, boolean bubble,
                     int width) {
            this.start = start;
            this.end = end;
            this.kind = kind;
            this.shareKind = shareKind;
            this.stack = stack;
            this.markerIcon = markerIcon;
            this.emoji = emoji;
            this.label = label;
            this.rgb = rgb;
            this.iconRgb = iconRgb;
            this.backdropRgb = backdropRgb;
            this.bubble = bubble;
            this.width = width;
        }

        static TokenPreview emoji(int start, int end, ChatEmoji emoji) {
            return new TokenPreview(start, end, TokenKind.EMOJI, null, null,
                    "", emoji, "", 0, 0, 0, false, ChatInlineIcons.SLOT_WIDTH);
        }
    }

    private static final Comparator<TokenPreview> BY_START =
            new Comparator<TokenPreview>() {
                @Override
                public int compare(TokenPreview left, TokenPreview right) {
                    return left.start - right.start;
                }
            };

    private List<TokenPreview> previewsFor(String text) {
        if (this.plainText) {
            return Collections.emptyList();
        }
        List<ChatMentionCandidate> names = this.mentions == null
                || this.emojiOnly ? Collections.<ChatMentionCandidate>emptyList()
                : this.mentions.candidates();
        if (text.equals(this.previewedText) && names == this.previewedNames) {
            return this.previews;
        }
        this.previewedText = text;
        this.previewedNames = names;
        this.previews = buildPreviews(text, names);
        return this.previews;
    }

    private List<TokenPreview> buildPreviews(String text,
                                             List<ChatMentionCandidate> names) {
        List<TokenPreview> found = new ArrayList<TokenPreview>();
        if (!this.emojiOnly) {
            found.addAll(buildSharePreviews(text));
        }
        if (LostTalesConfig.enableChatEmojis && text.indexOf(':') >= 0) {
            addEmojiPreviews(text, found);
        }
        if (!this.emojiOnly) {
            addChannelPreviews(text, found);
            if (LostTalesConfig.enableChatPings && text.indexOf('@') >= 0) {
                addMentionPreviews(text, names, found);
            }
        }
        Collections.sort(found, BY_START);
        return outsideCode(found, stylesFor(text));
    }

    private static List<TokenPreview> outsideCode(List<TokenPreview> previews,
                                                  int[] styles) {
        if (styles == null || previews.isEmpty()) {
            return previews;
        }
        List<TokenPreview> kept = new ArrayList<TokenPreview>(previews.size());
        for (int index = 0; index < previews.size(); index++) {
            TokenPreview preview = previews.get(index);
            if (!ChatInputStyles.isCode(styles, preview.start)) {
                kept.add(preview);
            }
        }
        return kept;
    }

    private List<TokenPreview> buildSharePreviews(String text) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null || minecraft.thePlayer == null
                || text.indexOf('[') < 0) {
            return Collections.emptyList();
        }
        List<ChatShareTokenParser.Token> tokens =
                ChatShareTokenParser.parse(text);
        if (tokens.isEmpty()) {
            return Collections.emptyList();
        }
        List<ChatShareCandidates.ItemEntry> items =
                ChatShareCandidates.items(minecraft.thePlayer);
        List<ChatShareCandidates.MarkerEntry> markers =
                ChatShareCandidates.markers();
        List<ChatShareCandidates.QuestEntry> quests =
                ChatShareCandidates.quests();
        List<TokenPreview> result = new ArrayList<TokenPreview>();
        int index = 0;
        for (ChatShareTokenParser.Token token : tokens) {
            if (index++ >= ChatShareTokenParser.MAX_TOKENS) {
                break;
            }
            if (token.kind == ChatShareKind.ITEM) {
                for (ChatShareCandidates.ItemEntry entry : items) {
                    if (entry.matchesToken(token)) {
                        result.add(itemPreview(token, entry.stack));
                        break;
                    }
                }
            } else if (token.kind == ChatShareKind.QUEST) {
                for (ChatShareCandidates.QuestEntry entry : quests) {
                    if (entry.matchesToken(token)) {
                        result.add(sharePreview(token, null, "", entry.name,
                                LostTalesChatPresentation.QUEST_RGB,
                                LostTalesChatPresentation.QUEST_RGB));
                        break;
                    }
                }
            } else {
                for (ChatShareCandidates.MarkerEntry entry : markers) {
                    if (entry.matchesToken(token)) {
                        result.add(sharePreview(token, null,
                                entry.marker.getIconName(),
                                ChatShareTokenParser.plainName(
                                        entry.marker.getName()),
                                ChatInlineIcons.markerTextRgb(
                                        entry.marker.getColorName()),
                                ChatInlineIcons.markerRgb(
                                        entry.marker.getColorName())));
                        break;
                    }
                }
            }
        }
        return result;
    }

    private static void addEmojiPreviews(String text,
                                         List<TokenPreview> found) {
        int index = 0;
        int length = text.length();
        while (index < length) {
            if (text.charAt(index) != ':') {
                index++;
                continue;
            }
            int nameEnd = scanEmojiName(text, index + 1);
            ChatEmoji emoji = nameEnd > index + 1 && nameEnd < length
                    && text.charAt(nameEnd) == ':'
                    ? ChatEmoji.fromName(text.substring(index + 1, nameEnd))
                    : null;
            if (emoji == null || overlapsAny(found, index, nameEnd + 1)) {
                index++;
                continue;
            }
            found.add(TokenPreview.emoji(index, nameEnd + 1, emoji));
            index = nameEnd + 1;
        }
    }

    private void addChannelPreviews(String text, List<TokenPreview> found) {
        int cursor = 0;
        while (cursor < text.length()) {
            int hash = text.indexOf('#', cursor);
            if (hash < 0) {
                return;
            }
            boolean opensWord = hash == 0
                    || Character.isWhitespace(text.charAt(hash - 1));
            ChatChannelSuggester.Link link = opensWord
                    ? ChatChannelSuggester.linkAt(text, hash) : null;
            if (link == null || overlapsAny(found, hash, link.end)) {
                cursor = hash + 1;
                continue;
            }
            boolean toMessage = ChatMessageIds.isServerId(link.messageId);
            String label = "#" + ClientChatChannelState.displayName(
                    link.channel, link.scope)
                    + (toMessage ? ChatChannelLinkMarker.MESSAGE_SEPARATOR : "");
            int rgb = ClientChatChannelState.displayColor(link.channel,
                    link.scope);
            found.add(new TokenPreview(hash, link.end, TokenKind.CHANNEL,
                    null, null, "", null, label, rgb, rgb,
                    LostTalesColors.darkestShade(rgb,
                            LostTalesUiTheme.primaryRgb()),
                    toMessage, ChatRunBackdrops.PAD
                            + this.font.getStringWidth(label)
                            + (toMessage ? ChatInlineIcons.SLOT_WIDTH : 0)
                            + ChatRunBackdrops.PAD));
            cursor = link.end;
        }
    }

    private void addMentionPreviews(String text,
                                    List<ChatMentionCandidate> names,
                                    List<TokenPreview> found) {
        for (ChatInputMentions.Found mention
                : ChatInputMentions.find(text, names)) {
            if (overlapsAny(found, mention.start, mention.end)) {
                continue;
            }
            String label = text.substring(mention.start, mention.end);
            boolean role = mention.candidate.isRole();
            int rgb = role ? mention.candidate.getRoleColor()
                    : ChatMentionColors.PLAYER_RGB;
            found.add(new TokenPreview(mention.start, mention.end,
                    TokenKind.MENTION, null, null, "", null, label, rgb, rgb,
                    role ? LostTalesColors.darkestShade(rgb,
                            LostTalesUiTheme.primaryRgb())
                            : ChatRunBackdrops.PLAYER_RGB,
                    false, ChatRunBackdrops.PAD
                            + this.font.getStringWidth(label)
                            + ChatRunBackdrops.PAD));
        }
    }

    private static int scanEmojiName(String text, int start) {
        int limit = Math.min(text.length(),
                start + ChatEmoji.longestName());
        int index = start;
        while (index < limit && isEmojiNameCharacter(text.charAt(index))) {
            index++;
        }
        return index;
    }

    private static boolean isEmojiNameCharacter(char character) {
        return (character >= 'a' && character <= 'z')
                || (character >= '0' && character <= '9')
                || character == '_';
    }

    private static boolean overlapsAny(List<TokenPreview> previews,
                                       int start, int end) {
        for (int index = 0; index < previews.size(); index++) {
            TokenPreview preview = previews.get(index);
            if (start < preview.end && end > preview.start) {
                return true;
            }
        }
        return false;
    }

    private TokenPreview itemPreview(ChatShareTokenParser.Token token,
                                     ItemStack stack) {
        EnumRarity rarity = stack.getRarity();
        EnumChatFormatting formatting = rarity == null
                || rarity.rarityColor == null
                ? EnumChatFormatting.WHITE : rarity.rarityColor;
        int rgb = LostTalesChatPresentation.rarityRgb(formatting);
        return sharePreview(token, stack, "",
                ChatShareTokenParser.plainName(stack.getDisplayName()),
                rgb, rgb);
    }

    private TokenPreview sharePreview(ChatShareTokenParser.Token token,
                                      ItemStack stack, String markerIcon,
                                      String name, int rgb, int iconRgb) {
        int width = ChatRunBackdrops.PAD + slotWidth(token.kind)
                + this.font.getStringWidth(" " + name) + ChatRunBackdrops.PAD;
        return new TokenPreview(token.start, token.end, TokenKind.SHARE,
                token.kind, stack, markerIcon, null, name, rgb, iconRgb,
                LostTalesColors.darkestShade(rgb,
                        LostTalesUiTheme.primaryRgb()), false, width);
    }

    private static int slotWidth(ChatShareKind kind) {
        return kind == ChatShareKind.ITEM ? ChatInlineIcons.itemSlotWidth()
                : ChatInlineIcons.SLOT_WIDTH;
    }

    private void drawWithPreviews(String text, List<TokenPreview> resolved,
                                  int scrollOffset) {
        int visibleEnd = scrollOffset + fittingRawCount(text, resolved,
                scrollOffset, getWidth());
        int left = this.xPosition;
        int top = this.yPosition;
        int caret = getCursorPosition();
        boolean caretInside = caret >= scrollOffset && caret <= visibleEnd;
        boolean caretVisible = caretLit() && caretInside;
        int caretX = left + displayedX(text, resolved, scrollOffset,
                Math.max(scrollOffset, Math.min(caret, visibleEnd)));
        for (TokenPreview preview : resolved) {
            if (preview.start >= scrollOffset && preview.end <= visibleEnd
                    && preview.kind != TokenKind.EMOJI) {
                int x = left + displayedX(text, resolved, scrollOffset,
                        preview.start);
                drawBackdrop(x, x + preview.width - 1, top,
                        preview.backdropRgb);
            }
        }
        if (caretVisible) {
            drawCaretShadow(caretX, top);
        }
        drawSpan(text, resolved, scrollOffset, visibleEnd, left, top);

        if (caretVisible) {
            drawCaretBar(caretX, top);
        }
        int selection = getSelectionEnd();
        if (selection != caret && caretInside) {
            int clamped = Math.max(scrollOffset,
                    Math.min(selection, visibleEnd));
            int selectionX = left + displayedX(text, resolved, scrollOffset,
                    clamped);
            drawSelection(caretX, selectionBandTop(top), selectionX - 1,
                    selectionBandBottom(top));
        }
    }

    private void drawSpan(String text, List<TokenPreview> resolved,
                          int from, int to, int left, int top) {
        int x = left;
        int cursor = from;
        for (TokenPreview preview : resolved) {
            if (preview.start < cursor) {
                continue;
            }
            if (preview.end > to) {
                break;
            }
            x = drawPlainRuns(text, cursor, preview.start, x, top);
            x = drawPreview(preview, x, top);
            cursor = preview.end;
        }
        drawPlainRuns(text, cursor, to, x, top);
    }

    private int drawPlainRuns(String text, int from, int to, int x, int y) {
        int[] styles = stylesFor(text);
        int cursor = x;
        int start = from;
        while (start < to) {
            int end = start + 1;
            while (end < to && ChatInputStyles.styleAt(styles, end)
                    == ChatInputStyles.styleAt(styles, start)) {
                end++;
            }
            int style = ChatInputStyles.styleAt(styles, start);
            String run = ChatInputStyles.prefixOf(style)
                    + text.substring(start, end);
            LostTalesUiInk.drawText(this.font, run, cursor, y,
                    ChatInputStyles.colorOf(style), ChatInputBar.faded(255));
            cursor += rawWidth(text, start, end);
            start = end;
        }
        return cursor;
    }

    private int[] stylesFor(String text) {
        if (this.plainText || this.emojiOnly) {
            return null;
        }
        if (text.equals(this.styledText)) {
            return this.styles;
        }
        this.styledText = text;
        this.styles = ChatInputStyles.layout(text);
        return this.styles;
    }

    private int charWidth(String text, int index) {
        int width = this.font.getCharWidth(text.charAt(index));
        return width > 0 && ChatInputStyles.isBold(stylesFor(text), index)
                ? width + 1 : width;
    }

    private int rawWidth(String text, int from, int to) {
        int width = 0;
        for (int index = from; index < to; index++) {
            width += charWidth(text, index);
        }
        return width;
    }

    private int drawPreview(TokenPreview preview, int x, int y) {
        Minecraft minecraft = Minecraft.getMinecraft();
        int alpha = ChatInputBar.faded(255);
        if (preview.kind == TokenKind.EMOJI) {
            ChatInlineIcons.drawEmoji(minecraft, preview.emoji,
                    ChatInlineIcons.boxLeft(x, ChatInlineIcons.SLOT_WIDTH),
                    ChatInlineIcons.boxTop(y, ChatInlineIcons.SLOT_WIDTH),
                    ChatInlineIcons.contentSize(ChatInlineIcons.SLOT_WIDTH),
                    alpha);
            return x + preview.width;
        }
        int cursor = x + ChatRunBackdrops.PAD;
        if (preview.kind == TokenKind.SHARE) {
            int slot = slotWidth(preview.shareKind);
            float boxX = ChatInlineIcons.boxLeft(cursor, slot);
            float boxY = ChatInlineIcons.boxTop(y, slot);
            float size = ChatInlineIcons.contentSize(slot);
            if (preview.shareKind == ChatShareKind.ITEM) {
                LostTalesUiItemIcon.drawFitted(minecraft, preview.stack, boxX, boxY,
                        size, alpha);
            } else if (preview.shareKind == ChatShareKind.QUEST) {
                LostTalesUiSheet.QUEST.drawWithShadow(boxX, boxY, alpha);
            } else {
                ChatInlineIcons.drawMarker(minecraft, preview.markerIcon,
                        preview.iconRgb, boxX, boxY, size, alpha);
            }
            LostTalesUiInk.drawText(this.font,
                    " " + preview.label, cursor + slot, y, preview.rgb, alpha);
            return x + preview.width;
        }
        LostTalesUiInk.drawText(this.font, preview.label, cursor,
                y, preview.rgb, alpha);
        if (preview.bubble) {
            int slotX = cursor + this.font.getStringWidth(preview.label);
            int slot = ChatInlineIcons.SLOT_WIDTH;
            ChatInlineIcons.drawSheetSprite(LostTalesUiSheet.SPEECH_BUBBLE,
                    ChatInlineIcons.boxLeft(slotX, slot),
                    ChatInlineIcons.boxTop(y, slot),
                    ChatInlineIcons.contentSize(slot), preview.rgb, alpha);
        }
        return x + preview.width;
    }

    private int fittingRawCount(String text, List<TokenPreview> resolved,
                                int from, int room) {
        int x = 0;
        int cursor = from;
        for (TokenPreview preview : resolved) {
            if (preview.start < cursor) {
                continue;
            }
            while (cursor < preview.start) {
                int width = charWidth(text, cursor);
                if (x + width > room) {
                    return cursor - from;
                }
                x += width;
                cursor++;
            }
            if (x + preview.width > room) {
                return cursor - from;
            }
            x += preview.width;
            cursor = preview.end;
        }
        while (cursor < text.length()) {
            int width = charWidth(text, cursor);
            if (x + width > room) {
                return cursor - from;
            }
            x += width;
            cursor++;
        }
        return cursor - from;
    }

    private int displayedX(String text, List<TokenPreview> resolved,
                           int from, int index) {
        int x = 0;
        int cursor = from;
        for (TokenPreview preview : resolved) {
            if (preview.start < cursor) {
                continue;
            }
            if (preview.start >= index) {
                break;
            }
            x += rawWidth(text, cursor, preview.start);
            if (preview.end <= index) {
                x += preview.width;
                cursor = preview.end;
                continue;
            }
            return x + preview.width * (index - preview.start)
                    / (preview.end - preview.start);
        }
        return x + rawWidth(text, cursor, index);
    }

    private int rawIndexAtX(String text, List<TokenPreview> resolved,
                            int from, int x) {
        int cx = 0;
        int cursor = from;
        for (TokenPreview preview : resolved) {
            if (preview.start < cursor) {
                continue;
            }
            while (cursor < preview.start) {
                int width = charWidth(text, cursor);
                if (cx + width > x) {
                    return cursor;
                }
                cx += width;
                cursor++;
            }
            if (cx + preview.width > x) {
                return (x - cx) * 2 > preview.width
                        ? preview.end : preview.start;
            }
            cx += preview.width;
            cursor = preview.end;
        }
        while (cursor < text.length()) {
            int width = charWidth(text, cursor);
            if (cx + width > x) {
                return cursor;
            }
            cx += width;
            cursor++;
        }
        return text.length();
    }

    private static int snapScrollOutsideTokens(List<TokenPreview> previews,
                                               int offset) {
        for (int index = 0; index < previews.size(); index++) {
            TokenPreview preview = previews.get(index);
            if (offset > preview.start && offset < preview.end) {
                return preview.start;
            }
        }
        return offset;
    }

    private int correctedScrollOffset(String text,
                                      List<TokenPreview> resolved,
                                      int scrollOffset) {
        int offset = snapScrollOutsideTokens(resolved, Math.max(0,
                Math.min(scrollOffset, text.length())));
        int room = getWidth();
        if (displayedX(text, resolved, 0, text.length()) <= room) {
            return 0;
        }
        int caret = Math.max(0,
                Math.min(getCursorPosition(), text.length()));
        if (caret < offset) {
            offset = snapScrollOutsideTokens(resolved, caret);
        }
        while (offset < text.length() && caret > offset
                + fittingRawCount(text, resolved, offset, room)) {
            offset = stepOverTokens(resolved, offset + 1, true);
        }
        while (offset > 0) {
            int previous = stepOverTokens(resolved, offset - 1, false);
            if (displayedX(text, resolved, previous, text.length())
                    <= room) {
                offset = previous;
            } else {
                break;
            }
        }
        return offset;
    }

    private static int stepOverTokens(List<TokenPreview> previews,
                                      int position, boolean forward) {
        for (int index = 0; index < previews.size(); index++) {
            TokenPreview preview = previews.get(index);
            if (position > preview.start && position < preview.end) {
                return forward ? preview.end : preview.start;
            }
        }
        return position;
    }

    private int snapOutsideTokens(int position, int from) {
        List<TokenPreview> resolved = previewsFor(getText());
        for (int index = 0; index < resolved.size(); index++) {
            TokenPreview preview = resolved.get(index);
            if (position > preview.start && position < preview.end) {
                if (position > from) {
                    return preview.end;
                }
                if (position < from) {
                    return preview.start;
                }
                return (position - preview.start) * 2
                        > preview.end - preview.start
                        ? preview.end : preview.start;
            }
        }
        return position;
    }

    @Override
    public void setCursorPosition(int position) {
        super.setCursorPosition(
                snapOutsideTokens(position, getCursorPosition()));
        this.caretNanos = System.nanoTime();
    }

    @Override
    public void setSelectionPos(int position) {
        super.setSelectionPos(
                snapOutsideTokens(position, getSelectionEnd()));
        this.caretNanos = System.nanoTime();
    }

    @Override
    public void setFocused(boolean focused) {
        if (focused && !isFocused()) {
            this.caretNanos = System.nanoTime();
        }
        super.setFocused(focused);
    }

    @Override
    public void deleteFromCursor(int amount) {
        int adjusted = amount;
        if (getCursorPosition() == getSelectionEnd()) {
            int cursor = getCursorPosition();
            List<TokenPreview> resolved = previewsFor(getText());
            for (int index = 0; index < resolved.size(); index++) {
                TokenPreview preview = resolved.get(index);
                if (adjusted < 0 && cursor == preview.end) {
                    adjusted = preview.start - preview.end;
                    break;
                }
                if (adjusted > 0 && cursor == preview.start) {
                    adjusted = preview.end - preview.start;
                    break;
                }
            }
        }
        super.deleteFromCursor(adjusted);
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int button) {
        if (hasRows()) {
            if (!clickRows(mouseX, mouseY, button)) {
                super.mouseClicked(mouseX, mouseY, button);
            }
            return;
        }
        String text = getText();
        List<TokenPreview> resolved = previewsFor(text);
        boolean inside = LostTalesUiHitBox.contains(mouseX, mouseY, this.xPosition,
                this.yPosition, getWidth(), this.fieldHeight);
        if (resolved.isEmpty() || !isStyled() || !inside || button != 0
                || !isFocused()) {
            super.mouseClicked(mouseX, mouseY, button);
            return;
        }
        int scrollOffset;
        try {
            scrollOffset = LINE_SCROLL_OFFSET.getInt(this);
        } catch (IllegalAccessException unreadable) {
            super.mouseClicked(mouseX, mouseY, button);
            return;
        }
        setCursorPosition(rawIndexAtX(text, resolved, scrollOffset,
                mouseX - this.xPosition));
    }

    private static void logFallbackOnce() {
        if (fallbackLogged) {
            return;
        }
        fallbackLogged = true;
        FMLLog.warning("[%s] The chat input field keeps vanilla's drawing, so its text shadow"
                + " will not match the rest of the chat",
                LostTalesMetaData.MOD_ID);
    }

    // Looks a vanilla field up by its dev or obfuscated name.
    private static Field resolve(String... names) {
        for (String name : names) {
            try {
                Field field = GuiTextField.class.getDeclaredField(name);
                if (field.getType() != int.class
                        || Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException missing) {
                continue;
            } catch (RuntimeException inaccessible) {
                return null;
            }
        }
        return null;
    }
}
