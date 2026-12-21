package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.emoji.ChatEmoji;
import com.ninuna.losttales.client.window.WindowPlacement;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.IChatComponent;

final class LostTalesChatClipboard {
    private LostTalesChatClipboard() {}

    static boolean copy(String text) {
        if (text == null || text.length() == 0) {
            return false;
        }
        GuiScreen.setClipboardString(text);
        return true;
    }

    static String messageTextAt(GuiNewChat chat, Minecraft minecraft,
                                int mouseX, int mouseY) {
        if (chat == null || minecraft == null || !chat.getChatOpen()) {
            return "";
        }
        try {
            GuiScreen screen = minecraft.currentScreen;
            float pointerX = screen == null ? mouseX + 0.5F
                    : (float)WindowPlacement.preciseMouseX(minecraft,
                            screen.width);
            float pointerY = screen == null ? mouseY + 0.5F
                    : (float)WindowPlacement.preciseMouseY(minecraft,
                            screen.height);
            LostTalesChatOverlayRenderer.Band band =
                    LostTalesChatOverlayRenderer.bandAt(
                            minecraft, pointerX, pointerY);
            List<ChatLine> lines = band == null ? null : band.lines;
            if (band == null || lines == null
                    || band.viewIndex >= lines.size()
                    || lines.get(band.viewIndex) == null) {
                return "";
            }
            return messageTextOf(lines, band.viewIndex);
        } catch (RuntimeException ignored) {
            return "";
        }
    }

    static String messageTextOf(List<ChatLine> lines, int index) {
        if (lines == null || index < 0 || index >= lines.size()
                || lines.get(index) == null) {
            return "";
        }
        String text = resolveChannelMessage(lines, index);
        if (text.length() == 0) {
            text = wordsOfMessage(lines, index);
        }
        return text;
    }

    private static String resolveChannelMessage(List<ChatLine> lines,
                                                int clickedIndex) {
        int counter = lines.get(clickedIndex).getUpdatedCounter();
        int chatLineId = lines.get(clickedIndex).getChatLineID();
        String remembered = rememberedMessage(chatLineId);
        if (remembered.length() > 0) {
            return remembered;
        }
        ChatHeadMarker.Data direct = findMarker(
                lines.get(clickedIndex).func_151461_a());
        if (direct != null && direct.copyText.length() > 0) {
            return direct.copyText;
        }
        for (int distance = 1; distance < lines.size(); distance++) {
            int index = clickedIndex - distance;
            if (index >= 0) {
                ChatLine line = lines.get(index);
                if (sameMessage(line, chatLineId, counter)) {
                    ChatHeadMarker.Data marker = findMarker(
                            line.func_151461_a());
                    if (marker != null && marker.copyText.length() > 0) {
                        return marker.copyText;
                    }
                }
            }
            index = clickedIndex + distance;
            if (index >= lines.size()) {
                continue;
            }
            ChatLine line = lines.get(index);
            if (sameMessage(line, chatLineId, counter)) {
                ChatHeadMarker.Data marker = findMarker(
                        line.func_151461_a());
                if (marker != null && marker.copyText.length() > 0) {
                    return marker.copyText;
                }
            }
        }
        return "";
    }

    private static String rememberedMessage(int chatLineId) {
        ClientChatMessages.Remembered remembered =
                ClientChatMessages.get(
                        ClientChatMessageIds.messageIdOf(chatLineId));
        return remembered == null ? "" : remembered.packet.getMessage();
    }

    private static boolean sameMessage(ChatLine line, int chatLineId,
                                       int updateCounter) {
        return line != null && !ChatWindowLines.isFiller(line)
                && (chatLineId != 0
                        ? line.getChatLineID() == chatLineId
                        : line.getUpdatedCounter() == updateCounter);
    }

    private static ChatHeadMarker.Data findMarker(IChatComponent line) {
        for (Object value : line) {
            ChatHeadMarker.Data marker = ChatHeadMarker.decode(
                    (IChatComponent)value);
            if (marker != null) {
                return marker;
            }
        }
        return null;
    }

    private static String wordsOfMessage(List<ChatLine> lines, int index) {
        int counter = lines.get(index).getUpdatedCounter();
        int chatLineId = lines.get(index).getChatLineID();
        int top = index;
        while (top + 1 < lines.size()
                && sameMessage(lines.get(top + 1), chatLineId, counter)) {
            top++;
        }
        StringBuilder text = new StringBuilder();
        for (int row = top; row >= 0; row--) {
            if (!sameMessage(lines.get(row), chatLineId, counter)) {
                break;
            }
            String words = words(lines.get(row).func_151461_a()).trim();
            if (words.length() == 0) {
                continue;
            }
            if (text.length() > 0) {
                text.append(' ');
            }
            text.append(words);
        }
        return text.toString();
    }

    private static String words(IChatComponent line) {
        StringBuilder text = new StringBuilder();
        for (Object value : line) {
            IChatComponent part = (IChatComponent)value;
            if (ChatBodyMarker.isMarker(part)) {
                if (part.getUnformattedTextForChat().trim().equals(
                        String.valueOf(ChatLineMark.COMMAND.symbol))) {
                    text.append(ChatLineMark.COMMAND.symbol);
                }
                continue;
            }
            if (ChatPrefixMarker.isMarker(part)
                    || ChatFoldMarker.isMarker(part)) {
                continue;
            }
            ChatEmoji emoji = ChatEmojiMarker.decode(part);
            if (emoji != null) {
                if (ChatEmojiMarker.reservesFullSlot(
                        part.getUnformattedTextForChat())) {
                    text.append(':').append(emoji.getName()).append(':');
                }
                continue;
            }
            text.append(part.getUnformattedTextForChat());
        }
        return text.toString();
    }
}
