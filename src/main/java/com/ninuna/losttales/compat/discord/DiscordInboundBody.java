package com.ninuna.losttales.compat.discord;

import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import com.ninuna.losttales.util.LostTalesLangFile;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;

public final class DiscordInboundBody {
    private static final Charset UTF_8 = Charset.forName("UTF-8");

    private DiscordInboundBody() {}

    public static String jsonOf(DiscordInboundLine line) {
        if (line == null || !line.hasMarks()) {
            return "";
        }
        ChatComponentText root = new ChatComponentText("");
        for (DiscordInboundLine.Piece piece : line.getPieces()) {
            root.appendSibling(piece.isMark()
                    ? new ChatComponentTranslation(piece.key,
                            piece.arguments.toArray())
                    : new ChatComponentText(piece.words));
        }
        String json;
        try {
            json = IChatComponent.Serializer.func_150696_a(root);
        } catch (RuntimeException unwritable) {
            return "";
        }
        return json != null && json.getBytes(UTF_8).length
                <= LostTalesChatMessagePacket.MAX_BODY_BYTES ? json : "";
    }

    public static DiscordInboundLine lineOf(String json) {
        if (json == null || json.length() == 0
                || json.length() > LostTalesChatMessagePacket.MAX_BODY_BYTES) {
            return null;
        }
        IChatComponent root;
        try {
            root = IChatComponent.Serializer.func_150699_a(json);
        } catch (RuntimeException unreadable) {
            return null;
        }
        if (!(root instanceof ChatComponentText)
                || root.getUnformattedTextForChat().length() > 0) {
            return null;
        }
        List<DiscordInboundLine.Piece> pieces = new ArrayList<DiscordInboundLine.Piece>();
        for (Object sibling : root.getSiblings()) {
            if (sibling instanceof ChatComponentTranslation) {
                ChatComponentTranslation mark = (ChatComponentTranslation)sibling;
                Object[] arguments = mark.getFormatArgs();
                String[] said = new String[arguments == null ? 0 : arguments.length];
                for (int index = 0; index < said.length; index++) {
                    said[index] = arguments[index] instanceof IChatComponent
                            ? ((IChatComponent)arguments[index]).getUnformattedText()
                            : String.valueOf(arguments[index]);
                }
                pieces.add(DiscordInboundLine.Piece.mark(LostTalesLangFile.ENGLISH_WORDS,
                        mark.getKey(), said));
            } else if (sibling instanceof ChatComponentText) {
                pieces.add(DiscordInboundLine.Piece.plain(
                        ((ChatComponentText)sibling).getUnformattedTextForChat()));
            } else {
                return null;
            }
        }
        return new DiscordInboundLine(pieces);
    }
}
