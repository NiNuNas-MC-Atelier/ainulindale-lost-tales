package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatMarkdown;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import java.util.Arrays;
import net.minecraft.util.EnumChatFormatting;

final class ChatInputStyles {
    private static final int MARK_RGB =
            LostTalesColors.rgb(LostTalesColors.TEXT_DIM);
    private static final int SPOILER_RGB =
            LostTalesColors.rgb(LostTalesColors.TEXT_MUTED);

    private ChatInputStyles() {}

    static int[] layout(String text) {
        int codeEnd = commandCodeLength(text);
        if (codeEnd == 0) {
            return ChatMarkdown.hasMarkup(text)
                    ? ChatMarkdown.layout(text) : null;
        }
        int[] styles = new int[text.length()];
        Arrays.fill(styles, 0, codeEnd, ChatMarkdown.Span.CODE);
        String words = text.substring(codeEnd);
        if (ChatMarkdown.hasMarkup(words)) {
            System.arraycopy(ChatMarkdown.layout(words), 0, styles, codeEnd,
                    words.length());
        }
        return styles;
    }

    static int commandCodeLength(String text) {
        if (!ChatInputRules.isCommand(text)) {
            return 0;
        }
        return ChatInputRules.isWhisperCommand(text)
                ? ChatInputRules.whisperMessageStart(text) : text.length();
    }

    static int styleAt(int[] styles, int index) {
        return styles == null || index < 0 || index >= styles.length
                ? ChatMarkdown.Span.PLAIN : styles[index];
    }

    static boolean isBold(int[] styles, int index) {
        return (styleAt(styles, index) & ChatMarkdown.Span.BOLD) != 0;
    }

    static boolean isCode(int[] styles, int index) {
        return (styleAt(styles, index) & ChatMarkdown.Span.CODE) != 0;
    }

    static String prefixOf(int style) {
        StringBuilder prefix = new StringBuilder();
        if ((style & ChatMarkdown.Span.BOLD) != 0) {
            prefix.append(EnumChatFormatting.BOLD);
        }
        if ((style & (ChatMarkdown.Span.ITALIC
                | ChatMarkdown.Span.CODE)) != 0) {
            prefix.append(EnumChatFormatting.ITALIC);
        }
        if ((style & ChatMarkdown.Span.UNDERLINE) != 0) {
            prefix.append(EnumChatFormatting.UNDERLINE);
        }
        if ((style & ChatMarkdown.Span.STRIKETHROUGH) != 0) {
            prefix.append(EnumChatFormatting.STRIKETHROUGH);
        }
        return prefix.toString();
    }

    static int colorOf(int style) {
        if ((style & ChatMarkdown.Span.MARK) != 0) {
            return MARK_RGB;
        }
        if ((style & ChatMarkdown.Span.CODE) != 0) {
            return LostTalesChatVisualStyle.asideRgb();
        }
        if ((style & ChatMarkdown.Span.SPOILER) != 0) {
            return SPOILER_RGB;
        }
        return LostTalesUiInk.IVORY;
    }
}
