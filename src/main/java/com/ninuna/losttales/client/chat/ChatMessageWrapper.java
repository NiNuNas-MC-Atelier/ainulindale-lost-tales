package com.ninuna.losttales.client.chat;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.IChatComponent;

// Keep this in step with vanilla's wrapping. The same message in two windows should only differ in
// where it breaks.
final class ChatMessageWrapper {

    private ChatMessageWrapper() {}

    static List<IChatComponent> wrap(final FontRenderer font,
                                     IChatComponent root, int width,
                                     final boolean colours,
                                     boolean chatOpen, String stamp,
                                     ChatLineWrapper.Fold fold) {
        List<IChatComponent> lines = null;
        if (font != null && root != null && width > 0) {
            ChatLineWrapper.TextMetrics metrics =
                    new ChatLineWrapper.TextMetrics() {
                        @Override
                        public int width(String text) {
                            return font.getStringWidth(colours ? text
                                    : LostTalesChatVisualStyle.stripCodes(
                                            text));
                        }
                    };
            float speakerScale =
                    LostTalesChatVisualStyle.speakerRowScale(chatOpen);
            lines = ChatLineWrapper.wrap(metrics, root, width, chatOpen,
                    speakerScale,
                    LostTalesChatVisualStyle.messageRowScale(chatOpen,
                            ChatLayoutMarker.bodyStepOf(root)),
                    LostTalesChatVisualStyle.quoteRowScale(chatOpen),
                    stamp == null ? null : ChatStampMarker.of(stamp,
                            stampWidth(metrics.width(stamp),
                                    LostTalesChatVisualStyle.stackSmallScale(),
                                    speakerScale)), fold);
        }
        if (lines != null && !lines.isEmpty()) {
            return lines;
        }
        return vanillaWrap(font, root, width, colours);
    }

    static int stampWidth(int textWidth, float smallScale,
                          float headerScale) {
        if (headerScale <= 0.0F) {
            return textWidth;
        }
        return (int)Math.ceil(textWidth * smallScale / headerScale - 1.0E-4F);
    }

    // Copies GuiNewChat.func_146237_a's layout, so a line that isn't ours breaks where the game
    // would break it.
    private static List<IChatComponent> vanillaWrap(FontRenderer font,
                                                    IChatComponent root,
                                                    int width,
                                                    boolean colours) {
        List<IChatComponent> lines = new ArrayList<IChatComponent>();
        if (font == null || root == null) {
            lines.add(root == null ? new ChatComponentText("") : root);
            return lines;
        }
        int room = Math.max(1, width);
        List<IChatComponent> parts = new ArrayList<IChatComponent>();
        for (Object part : root) {
            if (part instanceof IChatComponent) {
                parts.add((IChatComponent)part);
            }
        }
        if (parts.isEmpty()) {
            parts.add(root);
        }
        ChatComponentText line = new ChatComponentText("");
        int used = 0;
        for (int index = 0; index < parts.size(); index++) {
            IChatComponent part = parts.get(index);
            String text = colours ? part.getUnformattedTextForChat()
                    : LostTalesChatVisualStyle.stripCodes(
                            part.getUnformattedTextForChat());
            String measured = part.getChatStyle().getFormattingCode() + text;
            int partWidth = font.getStringWidth(
                    colours ? measured
                            : LostTalesChatVisualStyle.stripCodes(measured));
            ChatComponentText piece = new ChatComponentText(text);
            piece.setChatStyle(part.getChatStyle().createShallowCopy());
            boolean breaks = false;
            if (used + partWidth > room) {
                String head = font.trimStringToWidth(text, room - used, false);
                String tail = head.length() < text.length()
                        ? text.substring(head.length()) : null;
                if (tail != null && tail.length() > 0) {
                    int space = head.lastIndexOf(' ');
                    if (space >= 0 && font.getStringWidth(
                            text.substring(0, space)) > 0) {
                        head = text.substring(0, space);
                        tail = text.substring(space);
                    }
                    ChatComponentText rest = new ChatComponentText(tail);
                    rest.setChatStyle(part.getChatStyle().createShallowCopy());
                    parts.add(index + 1, rest);
                }
                partWidth = font.getStringWidth(head);
                piece = new ChatComponentText(head);
                piece.setChatStyle(part.getChatStyle().createShallowCopy());
                breaks = true;
            }
            if (used + partWidth <= room) {
                used += partWidth;
                line.appendSibling(piece);
            } else {
                breaks = true;
            }
            if (breaks) {
                lines.add(line);
                used = 0;
                line = new ChatComponentText("");
            }
        }
        lines.add(line);
        return lines;
    }
}
