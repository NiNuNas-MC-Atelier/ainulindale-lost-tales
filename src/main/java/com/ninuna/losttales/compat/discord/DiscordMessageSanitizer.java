package com.ninuna.losttales.compat.discord;

import com.ninuna.losttales.chat.ChatMessageValidator;
import com.ninuna.losttales.chat.ChatStatusLine;
import com.ninuna.losttales.chat.ChatTranslatedWords;
import com.ninuna.losttales.chat.emoji.ChatEmoji;
import com.ninuna.losttales.chat.emoji.ChatEmojiParser;
import com.ninuna.losttales.chat.emoji.ChatEmojiShortcodes;
import com.ninuna.losttales.util.LostTalesWords;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class DiscordMessageSanitizer {
    private static final Pattern MENTION = Pattern.compile("<(@!?|@&|#)(\\d+)>");
    private static final Pattern CUSTOM_EMOJI =
            Pattern.compile("<a?:([A-Za-z0-9_]+):\\d+>");
    private static final Pattern CUSTOM_EMOJI_NAME =
            Pattern.compile("[A-Za-z0-9_]{1,32}");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    private static final Pattern SPACES = Pattern.compile("[^\\S\\n\\r]+");
    private static final Pattern CODE_FENCE =
            Pattern.compile("```(?:[A-Za-z0-9_+-]*\\n)?([\\s\\S]*?)```");
    private static final Pattern LINE_MARK =
            Pattern.compile("(?m)^[ \\t]*(?:#{1,3} |>>> |> |-# )");
    private static final Pattern UNDERSCORE_ITALIC =
            Pattern.compile("(?<![\\w*_])_([^_\\s](?:[^_]*?[^_\\s])?)_(?![\\w_])");
    private static final int MAX_NAME_LENGTH = 32;
    static final int MAX_NAME_BYTES = 64;
    static final int MAX_POST_CHARACTERS = 2000;

    private static final Charset UTF_8 = Charset.forName("UTF-8");

    private DiscordMessageSanitizer() {}

    static final String UNKNOWN_USER = "chat.losttales.discord.unknown_user";
    static final String UNKNOWN_ROLE = "chat.losttales.discord.unknown_role";
    static final String UNKNOWN_CHANNEL = "chat.losttales.discord.unknown_channel";
    static final String FORWARDED = ChatTranslatedWords.PREFIX + "discord_forwarded";
    static final String STICKER = ChatTranslatedWords.PREFIX + "discord_sticker";

    public interface Places {
        Places NONE = new Places() {
            @Override
            public String roleName(String roleId) {
                return "";
            }

            @Override
            public String channelName(String channelId) {
                return "";
            }
        };

        String roleName(String roleId);

        String channelName(String channelId);
    }

    static final int MAX_PLACE_NAME = 32;
    private static final String PLACE_NAME_SIGNS = "*_~|`\\[]@#<>:";

    public static String inbound(String content, Map<String, String> mentionNames,
                                 Places places, LostTalesWords words) {
        if (content == null) {
            return "";
        }
        Places named = places == null ? Places.NONE : places;
        Matcher mention = MENTION.matcher(content);
        StringBuffer mentioned = new StringBuffer();
        while (mention.find()) {
            String kind = mention.group(1);
            String id = mention.group(2);
            String said;
            if ("@&".equals(kind)) {
                String name = placeName(named.roleName(id));
                said = name.length() > 0 ? "@**" + name + "**"
                        : "@" + words.format(UNKNOWN_ROLE);
            } else if ("#".equals(kind)) {
                String name = placeName(named.channelName(id));
                said = name.length() > 0 ? "#**" + name + "**"
                        : "#" + words.format(UNKNOWN_CHANNEL);
            } else {
                String name = mentionNames == null ? null : mentionNames.get(id);
                said = "@" + (name == null || name.length() == 0
                        ? words.format(UNKNOWN_USER) : name);
            }
            mention.appendReplacement(mentioned, Matcher.quoteReplacement(said));
        }
        mention.appendTail(mentioned);
        String text = mentioned.toString();
        Matcher emoji = CUSTOM_EMOJI.matcher(text);
        StringBuffer emojis = new StringBuffer();
        while (emoji.find()) {
            ChatEmoji known = ChatEmoji.fromInputName(
                    emoji.group(1).toLowerCase(Locale.ROOT));
            emoji.appendReplacement(emojis, Matcher.quoteReplacement(
                    known != null ? known.getShortcode()
                            : ":" + emoji.group(1) + ":"));
        }
        emoji.appendTail(emojis);
        text = ChatEmojiParser.normalizeAliases(emojis.toString());
        text = unicodeToShortcodes(text);
        text = normalizeMarkdown(text);
        text = stripUnsendable(text);
        text = ChatMessageValidator.paragraphs(
                SPACES.matcher(text).replaceAll(" "));
        if (text.length() > ChatMessageValidator.MAX_CHARACTERS) {
            text = text.substring(0, ChatMessageValidator.MAX_CHARACTERS - 3)
                    .trim() + "...";
        }
        return ChatMessageValidator.isValid(text) ? text : "";
    }

    static final int MAX_ATTACHED_NAME = 32;

    static DiscordInboundLine inboundWithAttachments(LostTalesWords words,
                                                     String said, String forwarded,
                                                     List<String> stickers,
                                                     List<String> files,
                                                     String messageLink) {
        List<DiscordInboundLine.Piece> body = new ArrayList<DiscordInboundLine.Piece>();
        if ((said == null || said.length() == 0) && forwarded != null
                && forwarded.length() > 0) {
            body.add(DiscordInboundLine.Piece.mark(words, FORWARDED));
            body.add(DiscordInboundLine.Piece.plain(" " + forwarded));
        } else if (said != null) {
            body.add(DiscordInboundLine.Piece.plain(said));
        }
        List<DiscordInboundLine.Piece> extras = new ArrayList<DiscordInboundLine.Piece>();
        for (String sticker : stickers) {
            String name = attachedName(sticker);
            if (name.length() > 0) {
                extras.add(DiscordInboundLine.Piece.plain(" "));
                extras.add(DiscordInboundLine.Piece.mark(words, STICKER, name));
            }
        }
        boolean anyFile = false;
        for (String file : files) {
            String name = attachedName(file);
            if (name.length() > 0) {
                extras.add(DiscordInboundLine.Piece.plain(" *" + name + "*"));
                anyFile = true;
            }
        }
        List<DiscordInboundLine.Piece> tail =
                new ArrayList<DiscordInboundLine.Piece>(extras);
        if (anyFile && messageLink != null) {
            tail.add(DiscordInboundLine.Piece.plain(" " + messageLink));
        }
        if (DiscordInboundLine.length(tail) > ChatMessageValidator.MAX_CHARACTERS / 2) {
            tail = extras;
        }
        int room = ChatMessageValidator.MAX_CHARACTERS - DiscordInboundLine.length(tail);
        if (DiscordInboundLine.length(body) > room) {
            List<DiscordInboundLine.Piece> cut = new ArrayList<DiscordInboundLine.Piece>();
            if (room > 3) {
                cut.addAll(DiscordInboundLine.trim(
                        DiscordInboundLine.slice(body, 0, room - 3)));
                cut.add(DiscordInboundLine.Piece.plain("..."));
            }
            body = cut;
        }
        body.addAll(tail);
        DiscordInboundLine line = new DiscordInboundLine(DiscordInboundLine.trim(body));
        return ChatMessageValidator.isValid(line.getText()) ? line
                : DiscordInboundLine.EMPTY;
    }

    private static String attachedName(String name) {
        if (name == null) {
            return "";
        }
        String plain = stripUnsendable(name).replaceAll("[*_~|`\\\\\\[\\]]", "").trim();
        return plain.length() > MAX_ATTACHED_NAME
                ? plain.substring(0, MAX_ATTACHED_NAME - 3) + "..." : plain;
    }

    public static String inboundStatusLine(String state, String emojiName,
                                           boolean custom) {
        String emoji = "";
        if (emojiName != null && emojiName.length() > 0) {
            if (custom) {
                ChatEmoji known = ChatEmoji.fromInputName(
                        emojiName.toLowerCase(Locale.ROOT));
                emoji = known != null ? known.getShortcode()
                        : CUSTOM_EMOJI_NAME.matcher(emojiName).matches()
                                ? ":" + emojiName + ":" : "";
            } else {
                emoji = stripUnsendable(unicodeToShortcodes(emojiName)).trim();
            }
        }
        String words = state == null ? ""
                : stripUnsendable(unicodeToShortcodes(state)).trim();
        return ChatStatusLine.clean(emoji.length() == 0 ? words
                : words.length() == 0 ? emoji : emoji + " " + words);
    }

    static String normalizeMarkdown(String text) {
        if (text == null || text.length() == 0) {
            return text == null ? "" : text;
        }
        String folded = text;
        if (folded.indexOf("```") >= 0) {
            Matcher fence = CODE_FENCE.matcher(folded);
            StringBuffer fenced = new StringBuffer();
            while (fence.find()) {
                String inner = WHITESPACE.matcher(fence.group(1).trim())
                        .replaceAll(" ").replace('`', '\'');
                fence.appendReplacement(fenced, Matcher.quoteReplacement(
                        inner.length() == 0 ? "" : "`" + inner + "`"));
            }
            fence.appendTail(fenced);
            folded = fenced.toString();
        }
        folded = LINE_MARK.matcher(folded).replaceAll("");
        if (folded.indexOf('_') >= 0) {
            folded = UNDERSCORE_ITALIC.matcher(folded).replaceAll("*$1*");
        }
        return folded;
    }

    public static String outbound(String message) {
        if (message == null || message.indexOf(':') < 0) {
            return message == null ? "" : message;
        }
        StringBuilder result = new StringBuilder(message.length());
        for (ChatEmojiParser.Segment segment
                : ChatEmojiParser.split(message)) {
            if (segment.isEmoji()
                    && segment.getEmoji().getUnicode().length() > 0) {
                result.append(segment.getEmoji().getUnicode());
            } else if (segment.isEmoji()) {
                result.append(segment.getEmoji().getShortcode());
            } else {
                result.append(segment.getText());
            }
        }
        return result.toString();
    }

    // A zero-width space, not a backslash, because a player can't undo it with their own backslash.
    static String breakDiscordOnlyMarkup(String text) {
        if (text == null || text.length() == 0) {
            return text == null ? "" : text;
        }
        StringBuilder out = new StringBuilder(text.length() + 8);
        boolean lineStart = true;
        for (int index = 0; index < text.length(); index++) {
            char character = text.charAt(index);
            if (lineStart && !isSpace(character)) {
                lineStart = false;
                if (opensBlock(text, index)) {
                    out.append(DiscordMentions.BREAK);
                }
            }
            out.append(character);
            if (character == ']' && index + 1 < text.length()
                    && text.charAt(index + 1) == '(') {
                out.append(DiscordMentions.BREAK);
            }
            if (character == '\n') {
                lineStart = true;
            }
        }
        return out.toString();
    }

    private static boolean opensBlock(String text, int at) {
        char first = text.charAt(at);
        if (first == '#') {
            int end = at;
            while (end < text.length() && text.charAt(end) == '#') {
                end++;
            }
            return end - at <= 3 && spaceAt(text, end);
        }
        if (first == '-') {
            return spaceAt(text, at + 1) || (at + 1 < text.length()
                    && text.charAt(at + 1) == '#' && spaceAt(text, at + 2));
        }
        if (first == '*' || first == '+') {
            return spaceAt(text, at + 1);
        }
        if (first == '>') {
            return spaceAt(text, at + 1)
                    || (text.startsWith(">>>", at) && spaceAt(text, at + 3));
        }
        if (first >= '0' && first <= '9') {
            int end = at;
            while (end < text.length() && text.charAt(end) >= '0'
                    && text.charAt(end) <= '9') {
                end++;
            }
            return end < text.length() && text.charAt(end) == '.'
                    && spaceAt(text, end + 1);
        }
        return false;
    }

    private static boolean spaceAt(String text, int index) {
        return index < text.length() && isSpace(text.charAt(index));
    }

    private static boolean isSpace(char character) {
        return Character.isWhitespace(character) || Character.isSpaceChar(character);
    }

    private static String unicodeToShortcodes(String text) {
        StringBuilder result = new StringBuilder(text.length());
        int index = 0;
        while (index < text.length()) {
            ChatEmoji.UnicodeMatch match = ChatEmoji.matchUnicode(text, index);
            if (match != null && (index + match.length >= text.length()
                    || text.charAt(index + match.length) != '\u200D')) {
                result.append(match.emoji.getShortcode());
                index = pastSkinTones(text, index + match.length);
                continue;
            }
            ChatEmojiShortcodes.Named named =
                    ChatEmojiShortcodes.namedAt(text, index);
            if (named != null) {
                result.append(':').append(named.name).append(':');
                index += named.length;
                continue;
            }
            result.append(text.charAt(index));
            index++;
        }
        return result.toString();
    }

    private static int pastSkinTones(String text, int index) {
        while (index < text.length()) {
            int codePoint = text.codePointAt(index);
            if (codePoint < 0x1F3FB || codePoint > 0x1F3FF) {
                return index;
            }
            index += Character.charCount(codePoint);
        }
        return index;
    }

    static String fitted(String content) {
        if (content == null || content.length() <= MAX_POST_CHARACTERS) {
            return content == null ? "" : content;
        }
        int end = MAX_POST_CHARACTERS - 3;
        int open = content.lastIndexOf('<', end - 1);
        if (open >= 0 && content.indexOf('>', open) >= end) {
            end = open;
        }
        if (end > 0 && Character.isHighSurrogate(content.charAt(end - 1))) {
            end--;
        }
        return content.substring(0, end) + "...";
    }

    static final String ACTION_MARK = "\\* ";

    public static String outboundAction(String speaker, String message) {
        String words = outbound(message).trim();
        if (words.length() == 0) {
            return "";
        }
        String name = escapeMarkdown(outbound(speaker));
        StringBuilder action = new StringBuilder(
                words.length() + name.length() + 8);
        for (String paragraph : words.split("\n")) {
            String said = paragraph.trim();
            if (said.length() == 0) {
                continue;
            }
            if (action.length() == 0) {
                action.append(ACTION_MARK);
                if (name.length() > 0) {
                    said = name + " " + said;
                }
            } else {
                action.append('\n');
            }
            action.append(italic(said));
        }
        return action.toString();
    }

    private static String italic(String words) {
        int backslashes = 0;
        for (int at = words.length() - 1; at >= 0 && words.charAt(at) == '\\'; at--) {
            backslashes++;
        }
        // A last backslash would escape the closing mark.
        return "*" + words + (backslashes % 2 == 1 ? "\\" : "") + "*";
    }

    // Discord ignores message_reference on webhook posts, so the header says it in markdown.
    public static String replyHeader(String author, String excerpt,
                                     boolean action, String jumpUrl) {
        String name = escapeMarkdown(outbound(author));
        String quoted = escapeMarkdown(outbound(excerpt));
        String body = "**" + name + "**"
                + (quoted.length() == 0 ? ""
                        : action ? " *" + quoted + "*" : ": " + quoted);
        if (jumpUrl != null && jumpUrl.length() > 0) {
            body = "[" + body + "](" + jumpUrl + ")";
        }
        return "-# ↩ " + body + "\n";
    }

    public static String forwardHeader(LostTalesWords words, String author,
                                       String link) {
        String place = link == null ? "" : link.trim();
        int slash = place.indexOf('/');
        if (slash >= 0) {
            place = place.substring(0, slash);
        }
        return "-# ↪ " + words.format("chat.losttales.discord.forwarded",
                escapeMarkdown(place), escapeMarkdown(outbound(author))) + "\n";
    }

    public static String escapeMarkdown(String text) {
        String value = text == null ? "" : text.trim();
        StringBuilder escaped = new StringBuilder(value.length() + 4);
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            if (character == '\\' || character == '*' || character == '_'
                    || character == '~' || character == '`' || character == '|'
                    || character == '>' || character == '@' || character == '#'
                    || character == '[' || character == ']'
                    || character == '(' || character == ')') {
                escaped.append('\\');
            }
            escaped.append(character);
        }
        return escaped.toString();
    }

    public static String inboundName(String name) {
        if (name == null) {
            return "";
        }
        String clean = WHITESPACE.matcher(stripUnsendable(name))
                .replaceAll(" ").trim();
        if (clean.length() > MAX_NAME_LENGTH) {
            clean = clean.substring(0, MAX_NAME_LENGTH);
        }
        while (clean.getBytes(UTF_8).length > MAX_NAME_BYTES) {
            clean = clean.substring(0, clean.length() - 1);
        }
        return clean.trim();
    }

    static String placeName(String name) {
        if (name == null) {
            return "";
        }
        String kept = stripUnsendable(name);
        StringBuilder plain = new StringBuilder(kept.length());
        for (int index = 0; index < kept.length(); index++) {
            char character = kept.charAt(index);
            if (PLACE_NAME_SIGNS.indexOf(character) >= 0
                    || Character.getType(character) == Character.FORMAT) {
                continue;
            }
            if (isSpace(character)) {
                if (plain.length() > 0 && plain.charAt(plain.length() - 1) != ' ') {
                    plain.append(' ');
                }
                continue;
            }
            plain.append(character);
        }
        String words = plain.toString().trim();
        return words.length() > MAX_PLACE_NAME
                ? words.substring(0, MAX_PLACE_NAME).trim() : words;
    }

    // A direction mark left in a name would make the chat refuse the whole line.
    private static String stripUnsendable(String text) {
        StringBuilder kept = new StringBuilder(text.length());
        for (int index = 0; index < text.length(); index++) {
            char character = text.charAt(index);
            if (character == '§') {
                index++;
                continue;
            }
            if (Character.isISOControl(character)
                    && !Character.isWhitespace(character)) {
                continue;
            }
            if (Character.isSurrogate(character) || character == '\u200D'
                    || character == '\uFE0F'
                    || ChatMessageValidator.isDirectionMark(character)) {
                continue;
            }
            kept.append(character);
        }
        return kept.toString();
    }
}
