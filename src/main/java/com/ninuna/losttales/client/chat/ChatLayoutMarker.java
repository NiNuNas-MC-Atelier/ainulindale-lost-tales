package com.ninuna.losttales.client.chat;

import net.minecraft.event.ClickEvent;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatStyle;
import net.minecraft.util.IChatComponent;

// Zero-width markers inside a chat line. They ride on a click event on an empty component, so they
// survive vanilla's style copies and draw nothing.
final class ChatLayoutMarker {
    private static final String PREFIX = "losttales-chat-layout:";
    private static final String ANCHOR = "anchor";
    private static final String BREAK = "break";
    private static final String BODY = "body:";
    private static final String INDENT = "indent:";
    private static final String ROW = "row";
    private static final String HEADER = "header";
    private static final String BODY_ROW = "bodyrow";
    private static final String SPAN_END = "spanend";

    private ChatLayoutMarker() {}

    static ChatComponentText anchor() {
        return marker(PREFIX + ANCHOR);
    }

    static ChatComponentText lineBreak() {
        return marker(PREFIX + BREAK);
    }

    static ChatComponentText rowBreak() {
        return marker(PREFIX + ROW);
    }

    static ChatComponentText header() {
        return marker(PREFIX + HEADER);
    }

    static ChatComponentText bodyRow() {
        return bodyRow(0);
    }

    static ChatComponentText bodyRow(int step) {
        return marker(PREFIX + BODY_ROW + (step == 0 ? "" : ":" + step));
    }

    static ChatComponentText bodyBreak(int senderColor) {
        return bodyBreak(senderColor, ChatLineMark.SAID);
    }

    static ChatComponentText bodyBreak(int color, ChatLineMark mark) {
        return bodyBreak(color, mark, 0);
    }

    static ChatComponentText bodyBreak(int color, ChatLineMark mark, int step) {
        return marker(PREFIX + BODY + (color & 0xFFFFFF) + ':' + mark.symbol
                + (step == 0 ? "" : ":" + step));
    }

    static int bodyStep(IChatComponent component) {
        String payload = payloadOf(component);
        if (payload == null || !payload.startsWith(BODY)) {
            return 0;
        }
        int mark = payload.indexOf(':', BODY.length());
        int step = mark < 0 ? -1 : payload.indexOf(':', mark + 1);
        return step < 0 ? 0 : stepOf(payload.substring(step + 1));
    }

    static int bodyStepOf(IChatComponent line) {
        if (line == null) {
            return 0;
        }
        for (Object value : line) {
            if (value instanceof IChatComponent
                    && isBodyBreak((IChatComponent)value)) {
                return bodyStep((IChatComponent)value);
            }
        }
        return 0;
    }

    static int bodyRowStep(IChatComponent row) {
        if (row == null) {
            return 0;
        }
        for (Object value : row) {
            String payload = value instanceof IChatComponent
                    ? payloadOf((IChatComponent)value) : null;
            if (payload != null && payload.startsWith(BODY_ROW + ":")) {
                return stepOf(payload.substring(BODY_ROW.length() + 1));
            }
        }
        return 0;
    }

    private static int stepOf(String written) {
        if ("1".equals(written)) {
            return 1;
        }
        return "-1".equals(written) ? -1 : 0;
    }

    static ChatComponentText spanEnd() {
        return marker(PREFIX + SPAN_END);
    }

    static ChatComponentText indent(int closedWidth, int openWidth,
                                    int nameColor, int titleColor) {
        return marker(PREFIX + INDENT + Math.max(0, closedWidth) + ':'
                + Math.max(0, openWidth) + ':' + nameColor + ':'
                + titleColor);
    }

    private static ChatComponentText marker(String value) {
        ChatComponentText marker = new ChatComponentText("");
        ChatStyle style = marker.getChatStyle().setChatClickEvent(
                new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, value));
        marker.setChatStyle(style);
        return marker;
    }

    private static String payloadOf(IChatComponent component) {
        if (component == null || component.getChatStyle() == null) {
            return null;
        }
        ClickEvent event = component.getChatStyle().getChatClickEvent();
        String value = event == null ? null : event.getValue();
        if (event == null || event.getAction()
                != ClickEvent.Action.SUGGEST_COMMAND
                || value == null || !value.startsWith(PREFIX)) {
            return null;
        }
        return value.substring(PREFIX.length());
    }

    static Data decode(IChatComponent component) {
        String payload = payloadOf(component);
        if (payload == null) {
            return null;
        }
        if (ANCHOR.equals(payload)) {
            return Data.ANCHOR;
        }
        if (BREAK.equals(payload)) {
            return Data.BREAK;
        }
        if (ROW.equals(payload)) {
            return Data.ROW;
        }
        if (HEADER.equals(payload)) {
            return Data.HEADER;
        }
        if (BODY_ROW.equals(payload) || payload.startsWith(BODY_ROW + ":")) {
            return Data.BODY_ROW;
        }
        if (SPAN_END.equals(payload)) {
            return Data.SPAN_END;
        }
        if (payload.startsWith(BODY)) {
            return Data.BODY;
        }
        if (!payload.startsWith(INDENT)) {
            return null;
        }
        String[] fields = payload.substring(INDENT.length()).split(":", -1);
        if (fields.length != 2 && fields.length != 4) {
            return null;
        }
        try {
            return new Data(Integer.parseInt(fields[0]),
                    Integer.parseInt(fields[1]),
                    fields.length == 4 ? Integer.parseInt(fields[2]) : -1,
                    fields.length == 4 ? Integer.parseInt(fields[3]) : -1);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    static boolean isMarker(IChatComponent component) {
        return payloadOf(component) != null;
    }

    static boolean isAnchor(IChatComponent component) {
        Data data = decode(component);
        return data != null && data.anchor;
    }

    static boolean isLineBreak(IChatComponent component) {
        Data data = decode(component);
        return data != null && data.lineBreak;
    }

    static boolean isBodyBreak(IChatComponent component) {
        Data data = decode(component);
        return data != null && data.bodyBreak;
    }

    static boolean isRowBreak(IChatComponent component) {
        Data data = decode(component);
        return data != null && data.rowBreak;
    }

    static boolean isSpanEnd(IChatComponent component) {
        Data data = decode(component);
        return data != null && data.spanEnd;
    }

    static boolean isHeaderRow(IChatComponent row) {
        return marked(row, HEADER);
    }

    static boolean isBodyRow(IChatComponent row) {
        return marked(row, BODY_ROW);
    }

    private static boolean marked(IChatComponent row, String kind) {
        if (row == null) {
            return false;
        }
        for (Object value : row) {
            String payload = value instanceof IChatComponent
                    ? payloadOf((IChatComponent)value) : null;
            if (payload != null && (kind.equals(payload)
                    || payload.startsWith(kind + ":"))) {
                return true;
            }
        }
        return false;
    }

    static int bodyColor(IChatComponent component) {
        String payload = payloadOf(component);
        if (payload == null || !payload.startsWith(BODY)) {
            return -1;
        }
        String fields = payload.substring(BODY.length());
        int colon = fields.indexOf(':');
        try {
            return Integer.parseInt(colon < 0 ? fields
                    : fields.substring(0, colon)) & 0xFFFFFF;
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    static ChatLineMark bodyMark(IChatComponent component) {
        String payload = payloadOf(component);
        if (payload == null || !payload.startsWith(BODY)) {
            return ChatLineMark.SAID;
        }
        int colon = payload.indexOf(':', BODY.length());
        return colon < 0 || colon + 1 >= payload.length() ? ChatLineMark.SAID
                : ChatLineMark.of(payload.charAt(colon + 1));
    }

    static final class Data {
        static final Data ANCHOR =
                new Data(true, false, false, 0, 0, -1, -1);
        static final Data BREAK =
                new Data(false, true, false, 0, 0, -1, -1);
        static final Data BODY =
                new Data(false, false, true, 0, 0, -1, -1);
        static final Data ROW =
                new Data(false, false, false, 0, 0, -1, -1, true);
        static final Data HEADER =
                new Data(false, false, false, 0, 0, -1, -1, false);
        static final Data BODY_ROW =
                new Data(false, false, false, 0, 0, -1, -1, false);
        static final Data SPAN_END = new Data(false, false, false, 0, 0, -1,
                -1, false, true);

        final boolean anchor;
        final boolean lineBreak;
        final boolean bodyBreak;
        final boolean rowBreak;
        final boolean spanEnd;
        private final int closedIndent;
        private final int openIndent;
        final int nameColor;
        final int titleColor;

        private Data(int closedIndent, int openIndent, int nameColor,
                     int titleColor) {
            this(false, false, false, closedIndent, openIndent, nameColor,
                    titleColor);
        }

        private Data(boolean anchor, boolean lineBreak, boolean bodyBreak,
                     int closedIndent, int openIndent, int nameColor,
                     int titleColor) {
            this(anchor, lineBreak, bodyBreak, closedIndent, openIndent,
                    nameColor, titleColor, false);
        }

        private Data(boolean anchor, boolean lineBreak, boolean bodyBreak,
                     int closedIndent, int openIndent, int nameColor,
                     int titleColor, boolean rowBreak) {
            this(anchor, lineBreak, bodyBreak, closedIndent, openIndent,
                    nameColor, titleColor, rowBreak, false);
        }

        private Data(boolean anchor, boolean lineBreak, boolean bodyBreak,
                     int closedIndent, int openIndent, int nameColor,
                     int titleColor, boolean rowBreak, boolean spanEnd) {
            this.spanEnd = spanEnd;
            this.rowBreak = rowBreak;
            this.anchor = anchor;
            this.lineBreak = lineBreak;
            this.bodyBreak = bodyBreak;
            this.closedIndent = Math.max(0, closedIndent);
            this.openIndent = Math.max(0, openIndent);
            this.nameColor = nameColor;
            this.titleColor = titleColor;
        }

        boolean hasColors() {
            return this.nameColor >= 0;
        }

        int indent(boolean chatOpen) {
            return chatOpen ? this.openIndent : this.closedIndent;
        }
    }
}
