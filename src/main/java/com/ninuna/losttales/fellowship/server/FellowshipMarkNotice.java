package com.ninuna.losttales.fellowship.server;

import com.ninuna.losttales.chat.ChatTranslatedWords;
import com.ninuna.losttales.chat.server.LostTalesChatService;
import com.ninuna.losttales.chat.share.ChatShareKind;
import com.ninuna.losttales.chat.share.ChatShareTokenParser;
import com.ninuna.losttales.chat.share.ChatShowcase;
import com.ninuna.losttales.fellowship.model.Fellowship;
import com.ninuna.losttales.fellowship.model.FellowshipMark;
import com.ninuna.losttales.fellowship.model.FellowshipMember;
import com.ninuna.losttales.fellowship.model.FellowshipNames;
import com.ninuna.losttales.fellowship.sync.FellowshipOperationType;
import com.ninuna.losttales.gui.hud.compass.marker.LostTalesCompassMarkerIcon;

import java.util.Collections;
import java.util.List;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.StatCollector;

public final class FellowshipMarkNotice {

    private FellowshipMarkNotice() {}

    public static void tell(FellowshipOperationType operation, Fellowship fellowship,
                            FellowshipMember actor, FellowshipMark mark) {
        if (fellowship == null || actor == null || mark == null) {
            return;
        }
        String key = keyOf(operation);
        if (key == null) {
            return;
        }
        Object[] arguments = argumentsOf(operation, actor.getCharacterName(),
                mark.getName());
        Object[] spoken = arguments.clone();
        spoken[0] = FellowshipNames.shown(actor.getCharacterName());
        String words = StatCollector.translateToLocalFormatted(key, spoken);
        arguments[0] = FellowshipNames.component(actor.getCharacterName());
        LostTalesChatService.sayToFellowship(fellowship, words,
                componentJson(new ChatComponentTranslation(key, arguments)),
                operation == FellowshipOperationType.REMOVE_MARK
                        ? Collections.<ChatShowcase>emptyList()
                        : link(words, mark, actor.getColor().getTint()));
    }

    static String keyOf(FellowshipOperationType operation) {
        if (operation == FellowshipOperationType.PLACE_MARK) {
            return ChatTranslatedWords.PREFIX + "mark_placed";
        }
        if (operation == FellowshipOperationType.MOVE_MARK) {
            return ChatTranslatedWords.PREFIX + "mark_moved";
        }
        if (operation == FellowshipOperationType.REMOVE_MARK) {
            return ChatTranslatedWords.PREFIX + "mark_removed";
        }
        return null;
    }

    static Object[] argumentsOf(FellowshipOperationType operation,
                                String actor, String markName) {
        return new Object[] {actor,
                operation == FellowshipOperationType.REMOVE_MARK ? markName
                        : ChatShareTokenParser.buildToken(ChatShareKind.MARKER,
                                markName, 1)};
    }

    private static String componentJson(IChatComponent component) {
        try {
            String json = IChatComponent.Serializer.func_150696_a(component);
            return json == null ? "" : json;
        } catch (RuntimeException unwritable) {
            return "";
        }
    }

    static List<ChatShowcase> link(String text, FellowshipMark mark, String tint) {
        List<ChatShareTokenParser.Token> tokens = ChatShareTokenParser.parse(text);
        if (tokens.size() != 1 || tokens.get(0).kind != ChatShareKind.MARKER) {
            return Collections.emptyList();
        }
        return Collections.singletonList(ChatShowcase.marker(0,
                mark.getMarkerId(), mark.getName(),
                LostTalesCompassMarkerIcon.CAMP.name(), tint,
                mark.getDimensionId(), mark.getX(), mark.getZ()));
    }
}
