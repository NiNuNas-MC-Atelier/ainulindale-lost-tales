package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.gui.tooltip.LostTalesTooltipSmoothing;
import com.ninuna.losttales.client.window.MenuWindow;
import com.ninuna.losttales.client.window.TabIcons;
import com.ninuna.losttales.client.window.WindowLists;
import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.client.window.WindowPage;
import com.ninuna.losttales.chat.ChatAccountRole;
import com.ninuna.losttales.chat.ChatNamedPlayer;
import com.ninuna.losttales.chat.ChatNames;
import com.ninuna.losttales.chat.ChatPresence;
import com.ninuna.losttales.chat.ChatPresenceIdentity;
import com.ninuna.losttales.chat.emoji.ChatEmoji;
import com.ninuna.losttales.character.model.CharacterProfile;
import com.ninuna.losttales.character.sync.CharacterAppearance;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import com.ninuna.losttales.client.character.ClientCharacterAppearanceCache;
import com.ninuna.losttales.client.character.ClientCharacterDisplayNames;
import com.ninuna.losttales.client.character.ClientCharacterProfileCache;
import com.ninuna.losttales.gui.screen.character.CharactersPage;
import com.ninuna.losttales.client.render.player.LostTalesCharacterHeadIconRenderer;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.gui.style.LostTalesUiCutName;
import com.ninuna.losttales.util.LostTalesWords;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.StatCollector;
import org.lwjgl.opengl.GL11;
import java.util.Locale;

final class LostTalesChatCard {
    private static final String ITALIC = "§o";
    private static final int HEAD_SIZE = 16;
    static final int HEAD_ROWS = 2;
    static final int MIN_WIDTH = 118;
    static final int MAX_WIDTH = 210;
    private static final int NOTE_WIDTH = 170;
    private static final int MAX_NOTE_LINES = 4;
    static final int GLANCE_STRIDE = ChatEmojiIcon.SIZE + 2;
    private static final int MAX_ROLE_MEMBER_LINES = 8;
    private static final String COMMAND_LABEL_KEY =
            "gui.losttales.chat.card.command";

    private LostTalesChatCard() {}

    static void drawForIdentity(Minecraft minecraft, WindowPage page, int mouseX,
                                int mouseY, int screenWidth, int screenHeight) {
        if (minecraft == null || minecraft.thePlayer == null
                || minecraft.fontRenderer == null) {
            return;
        }
        ClientChatSignature.Signature signature = ClientChatSignature.of(page);
        ChatPresenceIdentity speaker = ClientChatPresence.speakerOf(page);
        Laid laid = layOut(minecraft, new Target(
                        minecraft.thePlayer.getUniqueID(),
                        signature.accountLine, speaker.getCharacterId(),
                        signature.skinId, signature.identityName, "",
                        signature.accountName, signature.nameColor),
                false, 0, Math.max(40, screenWidth - 8));
        int x = cardX(mouseX, laid.width, screenWidth);
        int y = cardY(mouseY, laid.height, screenHeight);
        LostTalesTooltipSmoothing.begin(mouseX, mouseY,
                followsX(x, mouseX, laid.width),
                followsY(y, mouseY, laid.height));
        try {
            GL11.glTranslatef(0.0F, 0.0F, 300.0F);
            WindowStyle.drawPopup(x, y, x + laid.width,
                    y + laid.height, 1.0F);
            drawLaid(minecraft, laid, x, y, 255);
        } finally {
            LostTalesTooltipSmoothing.end();
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
        }
    }

    static final class Laid {
        final Target target;
        String name = "";
        String suffix = "";
        int nameWidth;
        int nameRoom;
        int suffixRoom;
        int nameColor;
        String title = "";
        final List<Row> rows = new ArrayList<Row>(8);
        List<CharacterProfile.Glance> glances =
                Collections.<CharacterProfile.Glance>emptyList();
        int glancesTop = -1;
        boolean head = true;
        int width;
        int height;
        int textWidth;

        Laid(Target target) {
            this.target = target;
        }
    }

    private enum Kind {
        DETAIL,
        NOTE,
        HEADING,
        ITEM,
        GLANCES
    }

    private static final class Row {
        final Kind kind;
        final String text;
        final String value;
        final String style;
        final boolean inline;
        final int rgb;
        List<String> lines = Collections.<String>emptyList();
        int top;

        private Row(Kind kind, String text, String value, String style,
                    boolean inline, int rgb) {
            this.kind = kind;
            this.text = text;
            this.value = value;
            this.style = style;
            this.inline = inline;
            this.rgb = rgb;
        }

        static Row detail(String label, String value, String style) {
            return new Row(Kind.DETAIL, label, value, style, false, -1);
        }

        static Row note(String text, String style, boolean inline) {
            return new Row(Kind.NOTE, text, "", style, inline, -1);
        }

        static Row heading(String text) {
            return new Row(Kind.HEADING, text, "", "", false, -1);
        }

        static Row item(String text, int rgb) {
            return new Row(Kind.ITEM, text, "", "", false, rgb);
        }

        static Row glances() {
            return new Row(Kind.GLANCES, "", "", "", false, -1);
        }

        int height() {
            return this.kind == Kind.NOTE ? MenuWindow.NOTE_PADDING * 2
                    + this.lines.size() * MenuWindow.NOTE_LINE
                    : MenuWindow.rowHeight();
        }

        int wants(FontRenderer font, Laid laid) {
            if (this.kind == Kind.DETAIL) {
                return font.getStringWidth(this.text) + MenuWindow.VALUE_GAP
                        + font.getStringWidth(this.value);
            }
            if (this.kind == Kind.NOTE) {
                return Math.min(NOTE_WIDTH, this.inline
                        ? ChatInlineText.width(font, this.text, this.style)
                        : font.getStringWidth(this.text));
            }
            if (this.kind == Kind.GLANCES) {
                return laid.glances.size() * GLANCE_STRIDE;
            }
            return font.getStringWidth(this.text);
        }
    }

    static Laid layOut(Minecraft minecraft, Target target, boolean full,
                       int width, int maxWidth) {
        if (target.role != null) {
            return layOutRole(minecraft.fontRenderer, target, full, width,
                    maxWidth);
        }
        FontRenderer font = minecraft.fontRenderer;
        Laid laid = new Laid(target);
        CharacterAppearance details = detailsFor(target);
        String name = ChatNames.sender(LostTalesWords.LANG, target.playerId,
                target.skinId,
                LostTalesChatVisualStyle.removeColorCodes(target.identityName).trim());
        String account = target.accountName.trim();
        String suffix = ChatAccountAside.suffix(name, account,
                !target.accountIdentity);
        if (name.length() == 0) {
            name = account;
            suffix = "";
        }
        laid.name = name;
        laid.suffix = suffix;
        laid.nameColor = target.nameColor;
        laid.title = cleanBracketed(target.title);
        List<Row> rows = laid.rows;
        String statusLine = ClientChatProfanity.filter(target.statusLine())
                .trim();
        if (statusLine.length() > 0) {
            rows.add(Row.note(statusLine, ITALIC, true));
        }
        addDetail(rows, COMMAND_LABEL_KEY, target.note, ITALIC);
        if (LostTalesChatMessagePacket.isServerSender(target.playerId)) {
            addDetail(rows, "gui.losttales.chat.card.server.players",
                    ClientServerStatus.count());
            addDetail(rows, "gui.losttales.chat.card.server.address",
                    ClientServerStatus.address());
            addDetail(rows, "gui.losttales.chat.card.server.speed",
                    ClientServerStatus.speed());
            addDetail(rows, "gui.losttales.chat.card.server.up",
                    ClientServerStatus.uptime());
            addDetail(rows, "gui.losttales.chat.card.server.version",
                    LostTalesMetaData.MOD_VERSION);
            addDetail(rows, "gui.losttales.chat.card.server.discord",
                    joined(ClientChatChannelState.discordLinkedNames()));
        }
        int worn = target.accountIdentity || details == null
                ? ChatMentionColors.rolesFor(account)
                : ChatMentionColors.rolesFor(account,
                        details.getCharacterId());
        addDetail(rows, "gui.losttales.chat.card.roles", target.npcIdentity
                ? "" : roleNames(worn));
        addDetail(rows, "gui.losttales.chat.card.status",
                ChatPresenceMark.label(target.presence()));
        if (full || target.npcIdentity) {
            addDetail(rows, "gui.losttales.chat.card.faction",
                    target.npcIdentity
                            ? ChatChannelIcons.npcFaction(target.playerId)
                            : details == null ? ""
                            : ClientCharacterDisplayNames.faction(
                                    details.getFactionId()));
        }
        if (full) {
            addDetail(rows, "gui.losttales.character.race",
                    details == null ? "" : ClientCharacterDisplayNames.race(
                            details.getRaceId()));
            addDetail(rows, "gui.losttales.character.body_type",
                    details == null || details.getBodyTypeId().length() == 0
                            ? "" : ClientCharacterDisplayNames.bodyType(
                                    details.getBodyTypeId()));
            addDetail(rows, "gui.losttales.character.age",
                    details == null || details.getAge() <= 0
                            ? "" : String.valueOf(details.getAge()));
            if (target.hasProfile()) {
                ClientCharacterProfileCache.want(target.characterId);
                CharacterProfile profile = ClientCharacterProfileCache.get(
                        target.characterId);
                if (profile != null && !profile.glances().isEmpty()) {
                    laid.glances = profile.glances();
                    rows.add(Row.glances());
                }
            }
        }
        return finish(font, laid, width, maxWidth);
    }

    private static Laid layOutRole(FontRenderer font, Target target,
                                   boolean full, int width, int maxWidth) {
        ChatAccountRole role = target.role;
        Laid laid = new Laid(target);
        laid.head = false;
        laid.name = "@" + role.getDisplayName();
        laid.nameColor = role.getColor();
        List<Row> rows = laid.rows;
        String description = role.getDisplayDescription();
        if (description.trim().length() > 0) {
            rows.add(Row.note(description, "", false));
        }
        if (full) {
            rows.add(Row.heading(StatCollector.translateToLocal(
                    "gui.losttales.chat.card.role.members")));
            List<String> members = ClientChatChannelState.roleHolders(role);
            if (members.isEmpty()) {
                rows.add(Row.item(StatCollector.translateToLocal(
                        "gui.losttales.chat.card.role.nobody"), -1));
            } else {
                int shown = Math.min(members.size(), MAX_ROLE_MEMBER_LINES);
                for (int index = 0; index < shown; index++) {
                    rows.add(Row.item(members.get(index), role.getColor()));
                }
                if (members.size() > shown) {
                    rows.add(Row.item(StatCollector.translateToLocalFormatted(
                            "gui.losttales.chat.card.role.more",
                            Integer.valueOf(members.size() - shown)), -1));
                }
            }
        }
        return finish(font, laid, width, maxWidth);
    }

    private static Laid finish(FontRenderer font, Laid laid, int width,
                               int maxWidth) {
        int lead = headLead(laid);
        if (width > 0) {
            laid.width = width;
        } else {
            int contentWidth = lead + Math.max(
                    font.getStringWidth(laid.name + laid.suffix),
                    font.getStringWidth(laid.title));
            for (Row row : laid.rows) {
                contentWidth = Math.max(contentWidth, row.wants(font, laid));
            }
            laid.width = Math.min(Math.max(MIN_WIDTH, Math.min(MAX_WIDTH,
                    MenuWindow.PADDING_X * 2 + contentWidth)), maxWidth);
        }
        laid.textWidth = Math.max(0, laid.width - MenuWindow.PADDING_X * 2);
        int room = Math.max(0, laid.textWidth - lead);
        laid.nameRoom = room;
        laid.nameWidth = (int)LostTalesUiCutName.shownWidth(
                font.getStringWidth(laid.name), room);
        laid.suffixRoom = Math.max(0, room - laid.nameWidth);
        int top = MenuWindow.PADDING_Y
                + (laid.head ? HEAD_ROWS : 1) * MenuWindow.rowHeight();
        for (Row row : laid.rows) {
            if (row.kind == Kind.NOTE) {
                row.lines = row.inline
                        ? wrapInline(font, row.text, row.style, laid.textWidth)
                        : wrapPlain(font, row.text, laid.textWidth);
            } else if (row.kind == Kind.GLANCES) {
                laid.glancesTop = top;
            }
            row.top = top;
            top += row.height();
        }
        laid.height = top + MenuWindow.PADDING_Y;
        return laid;
    }

    private static List<String> wrapPlain(FontRenderer font, String text,
                                          int room) {
        @SuppressWarnings("unchecked")
        List<String> wrapped = font.listFormattedStringToWidth(text,
                Math.max(20, room));
        List<String> lines = new ArrayList<String>(MAX_NOTE_LINES);
        for (int index = 0; index < wrapped.size()
                && index < MAX_NOTE_LINES; index++) {
            lines.add(wrapped.get(index).trim());
        }
        return lines;
    }

    private static List<String> wrapInline(FontRenderer font, String text,
                                           String style, int room) {
        int width = Math.max(20, room);
        List<String> lines = new ArrayList<String>(MAX_NOTE_LINES);
        String line = "";
        for (String word : text.trim().split(" +")) {
            String joined = line.length() == 0 ? word : line + " " + word;
            if (line.length() > 0
                    && ChatInlineText.width(font, joined, style) > width) {
                lines.add(ChatInlineText.trimToWidth(font, line, style, width));
                if (lines.size() == MAX_NOTE_LINES) {
                    return lines;
                }
                joined = word;
            }
            line = joined;
        }
        if (line.length() > 0) {
            lines.add(ChatInlineText.trimToWidth(font, line, style, width));
        }
        return lines;
    }

    static void drawLaid(Minecraft minecraft, Laid laid, int x, int y,
                         int alpha) {
        FontRenderer font = minecraft.fontRenderer;
        int rowHeight = MenuWindow.rowHeight();
        int left = x + MenuWindow.PADDING_X;
        int right = left + laid.textWidth;
        int top = y + MenuWindow.PADDING_Y;
        int textX = left + headLead(laid);
        if (laid.head) {
            drawHead(minecraft, laid.target, left, top
                    + LostTalesUiInk.centredStart(HEAD_ROWS * rowHeight,
                            HEAD_SIZE));
        }
        LostTalesUiInk.beginContent();
        int nameTop = capTop(top);
        drawCut(font, laid.name, textX, nameTop, laid.nameRoom,
                laid.nameColor, alpha);
        if (laid.suffix.length() > 0 && laid.suffixRoom > 0) {
            drawCut(font, laid.suffix, textX + laid.nameWidth, nameTop,
                    laid.suffixRoom, WindowStyle.asideRgb(), alpha);
        }
        if (laid.title.length() > 0) {
            drawCut(font, laid.title, textX, capTop(top + rowHeight),
                    right - textX, WindowStyle.asideRgb(), alpha);
        }
        for (Row row : laid.rows) {
            drawRow(minecraft, font, laid, row, left, right, y + row.top,
                    alpha);
        }
    }

    private static void drawRow(Minecraft minecraft, FontRenderer font,
                                Laid laid, Row row, int left, int right,
                                int rowY, int alpha) {
        int aside = WindowStyle.asideRgb();
        if (row.kind == Kind.HEADING) {
            WindowLists.drawHeading(font, row.text, left, left, right, rowY,
                    MenuWindow.rowHeight(), false, alpha);
            return;
        }
        if (row.kind == Kind.NOTE) {
            int lineY = rowY + MenuWindow.NOTE_PADDING;
            for (String line : row.lines) {
                int lineTop = lineY + LostTalesUiInk.centredStart(
                        MenuWindow.NOTE_LINE, LostTalesUiInk.CAP_HEIGHT);
                if (row.inline) {
                    ChatInlineText.draw(minecraft, font, line, row.style,
                            left, lineTop, aside, alpha);
                } else {
                    drawColored(font, row.style + line, left, lineTop, aside,
                            alpha);
                }
                lineY += MenuWindow.NOTE_LINE;
            }
            return;
        }
        if (row.kind == Kind.GLANCES) {
            int glanceTop = rowY + LostTalesUiInk.centredStart(
                    MenuWindow.rowHeight(), ChatEmojiIcon.SIZE);
            for (int glance = 0; glance < laid.glances.size(); glance++) {
                ChatEmojiIcon.draw(minecraft, ChatEmoji.fromName(
                        laid.glances.get(glance).getEmoji()),
                        left + glance * GLANCE_STRIDE + 1, glanceTop, alpha);
            }
            return;
        }
        int labelTop = capTop(rowY);
        if (row.kind == Kind.ITEM) {
            drawCut(font, row.text, left, labelTop, right - left,
                    row.rgb >= 0 ? row.rgb : aside, alpha);
            return;
        }
        String value = row.style + row.value;
        int valueRoom = valueRoom(font, row, right - left);
        int valueX = right - (int)LostTalesUiCutName.shownWidth(
                font.getStringWidth(value), valueRoom);
        drawCut(font, value, valueX, labelTop, valueRoom, aside, alpha);
        drawCut(font, row.text, left, labelTop,
                valueX - MenuWindow.VALUE_GAP - left, LostTalesUiInk.IVORY,
                alpha);
    }

    private static void drawCut(FontRenderer font, String text, int x, int y,
                                int room, int color, int alpha) {
        LostTalesUiCutName.drawText(font,
                LostTalesChatVisualStyle.removeColorCodes(text), x, y, room,
                color, alpha);
    }

    private static int valueRoom(FontRenderer font, Row row, int room) {
        return Math.max(room / 2, room - MenuWindow.VALUE_GAP
                - font.getStringWidth(row.text));
    }

    private static int capTop(int rowY) {
        return rowY + LostTalesUiInk.centredStart(MenuWindow.rowHeight(),
                LostTalesUiInk.CAP_HEIGHT);
    }

    private static int headLead(Laid laid) {
        return laid.head ? HEAD_SIZE + TabIcons.GAP : 0;
    }

    static String roleNames(int mask) {
        StringBuilder names = new StringBuilder();
        for (ChatAccountRole role : ChatAccountRole.fromMask(mask)) {
            if (names.length() > 0) {
                names.append(", ");
            }
            names.append(role.getDisplayName());
        }
        return names.toString();
    }

    private static String joined(List<String> names) {
        StringBuilder text = new StringBuilder();
        for (String name : names) {
            if (text.length() > 0) {
                text.append(", ");
            }
            text.append(name);
        }
        return text.toString();
    }

    private static void addDetail(List<Row> rows, String labelKey,
                                  String value) {
        addDetail(rows, labelKey, value, "");
    }

    private static void addDetail(List<Row> rows, String labelKey,
                                  String value, String style) {
        String text = value == null ? "" : value.trim();
        if (text.length() > 0) {
            rows.add(Row.detail(StatCollector.translateToLocal(labelKey),
                    text, style));
        }
    }

    static int glanceAt(Laid laid, int cardX, int cardY, double x,
                        double y) {
        if (laid.glancesTop < 0 || Double.isNaN(x) || Double.isNaN(y)) {
            return -1;
        }
        int left = cardX + MenuWindow.PADDING_X;
        int rowTop = cardY + laid.glancesTop;
        if (y < rowTop || y >= rowTop + MenuWindow.rowHeight() || x < left) {
            return -1;
        }
        int index = (int)Math.floor((x - left) / GLANCE_STRIDE);
        return index < laid.glances.size() ? index : -1;
    }

    static final class Found {
        final Target target;
        final boolean sender;
        final IChatComponent row;

        Found(Target target, boolean sender, IChatComponent row) {
            this.target = target;
            this.sender = sender;
            this.row = row;
        }
    }

    private static Found found(Target target, boolean sender,
                               IChatComponent row) {
        return target == null ? null : new Found(target, sender, row);
    }

    static Found locate(Minecraft minecraft,
                        LostTalesChatOverlayRenderer.Hit hit) {
        if (minecraft == null || minecraft.fontRenderer == null
                || hit == null || hit.band == null
                || hit.band.lines == null) {
            return null;
        }
        try {
            List<ChatLine> lines = hit.band.lines;
            int viewIndex = hit.band.viewIndex;
            IChatComponent row = hit.line;
            List<IChatComponent> parts = new ArrayList<IChatComponent>();
            List<Integer> places = new ArrayList<Integer>();
            int index = -1;
            for (Object value : row) {
                if (!(value instanceof IChatComponent)) {
                    continue;
                }
                index++;
                IChatComponent part = (IChatComponent)value;
                if (!ChatPrefixMarker.isHidden(part, true)) {
                    parts.add(part);
                    places.add(Integer.valueOf(index));
                }
            }
            boolean identitySpan = false;
            for (int at = 0; at < parts.size(); at++) {
                IChatComponent part = parts.get(at);
                boolean atHit = places.get(at).intValue() == hit.index;
                if (ChatStampMarker.isMarker(part)) {
                    if (atHit) {
                        return null;
                    }
                    identitySpan = false;
                    continue;
                }
                if (ChatLayoutMarker.isSpanEnd(part)) {
                    identitySpan = false;
                    continue;
                }
                ChatMentionMarker.Data mention =
                        ChatMentionMarker.decode(part);
                if (mention != null) {
                    if (atHit) {
                        ChatAccountRole role = mention.role();
                        return found(role != null ? Target.forRole(role)
                                : targetForMention(minecraft, mention),
                                false, row);
                    }
                    continue;
                }
                ChatHeadMarker.Data head = ChatHeadMarker.decode(part);
                String text = head != null ? ""
                        : LostTalesChatVisualStyle.removeColorCodes(
                                part.getUnformattedTextForChat()).trim();
                boolean inSpan = identitySpan;
                if (ChatSenderSpan.isSenderName(part) && !identitySpan) {
                    identitySpan = true;
                    inSpan = true;
                }
                if (head != null) {
                    inSpan = !head.voiced;
                    if (head.npcIdentity) {
                        identitySpan = true;
                    }
                } else if (!inSpan && text.startsWith("<")
                        && at + 1 < parts.size()) {
                    ChatHeadMarker.Data next =
                            ChatHeadMarker.decode(parts.get(at + 1));
                    if (next != null && next.npcIdentity) {
                        identitySpan = true;
                        inSpan = true;
                    }
                }
                boolean closesSpan = identitySpan && head == null
                        && text.startsWith(">");
                if (atHit) {
                    if (!inSpan) {
                        return null;
                    }
                    if (ChatSpacerMarker.isMarker(part)
                            && !spanGoesOnAfter(parts, at)) {
                        return null;
                    }
                    if (closesSpan) {
                        String raw = part.getUnformattedTextForChat();
                        int trimmed = raw.length();
                        while (trimmed > 0 && raw.charAt(trimmed - 1) == ' ') {
                            trimmed--;
                        }
                        int spanWidth = hit.partWidth
                                - minecraft.fontRenderer.getCharWidth(' ')
                                        * (raw.length() - trimmed);
                        if (hit.localX() >= hit.partLeft + spanWidth) {
                            return null;
                        }
                    }
                    return found(targetForGroup(lines, viewIndex),
                            head == null, row);
                }
                if (closesSpan) {
                    identitySpan = false;
                }
            }
        } catch (RuntimeException ignored) {
            return null;
        }
        return null;
    }

    static boolean spanGoesOnAfter(List<IChatComponent> parts, int at) {
        for (int next = at + 1; next < parts.size(); next++) {
            IChatComponent part = parts.get(next);
            if (ChatSpacerMarker.isMarker(part)
                    || ChatLayoutMarker.decode(part) != null) {
                continue;
            }
            return !ChatStampMarker.isMarker(part)
                    && !ChatReactionMarker.isAddButton(part);
        }
        return false;
    }

    static Target targetForMention(Minecraft minecraft,
                                   ChatMentionMarker.Data mention) {
        UUID recordedId = mention.recorded == null ? null
                : mention.recorded.getPlayerId();
        if (recordedId == null) {
            return targetForAccount(minecraft, mention.account);
        }
        CharacterAppearance now = ClientCharacterAppearanceCache.getAuthoritative(recordedId);
        UUID namedCharacter = mention.recorded.getCharacterId();
        if (now != null && (namedCharacter == null
                || namedCharacter.equals(now.getCharacterId()))) {
            return placedTarget(minecraft, recordedId, mention.account);
        }
        return recordedTarget(minecraft, mention.recorded);
    }

    static Target forMember(Minecraft minecraft,
                            com.ninuna.losttales.network.packet
                                    .LostTalesChatMembersPacket.Member member) {
        if (member.isNpc()) {
            return new Target(member.getPlayerId(), false, true, null,
                    member.getSkinId(), member.getName(), "", "",
                    member.getNameColor());
        }
        boolean accountIdentity = member.getCharacterId() == null;
        if (accountIdentity && minecraft != null
                && !LostTalesChatMessagePacket.isDiscordSender(member.getPlayerId())) {
            LostTalesCharacterHeadIconRenderer.rememberAccountSkin(
                    minecraft, member.getPlayerId(), member.getAccount());
        }
        return new Target(member.getPlayerId(), accountIdentity,
                member.getCharacterId(), member.getSkinId(), member.getName(),
                ChatMemberList.epithetOf(member), member.getAccount(),
                member.getNameColor());
    }

    static Target recordedTarget(Minecraft minecraft,
                                 ChatNamedPlayer recorded) {
        boolean accountIdentity = recorded.getCharacterId() == null;
        if (accountIdentity && minecraft != null
                && !LostTalesChatMessagePacket.isDiscordSender(recorded.getPlayerId())) {
            LostTalesCharacterHeadIconRenderer.rememberAccountSkin(
                    minecraft, recorded.getPlayerId(), recorded.getAccount());
        }
        return new Target(recorded.getPlayerId(), accountIdentity,
                recorded.getCharacterId(), recorded.getSkinId(),
                recorded.getIdentityName(), "", recorded.getAccount(),
                LostTalesColors.rgb(LostTalesColors.HUD_LABEL));
    }

    private static Target targetForAccount(Minecraft minecraft,
                                           String account) {
        UUID playerId = ChatChannelIcons.partnerId(minecraft, account);
        return playerId == null ? null
                : placedTarget(minecraft, playerId, account);
    }

    private static Target placedTarget(Minecraft minecraft, UUID playerId,
                                       String account) {
        CharacterAppearance appearance =
                ClientCharacterAppearanceCache.getAuthoritative(playerId);
        boolean accountIdentity = appearance == null
                || !appearance.hasCharacter()
                || appearance.getCharacterName().length() == 0;
        if (accountIdentity) {
            LostTalesCharacterHeadIconRenderer.rememberAccountSkin(
                    minecraft, playerId, account);
        }
        return new Target(playerId, accountIdentity,
                accountIdentity ? null : appearance.getCharacterId(),
                appearance == null ? "" : appearance.getSkinId(),
                accountIdentity ? account
                        : appearance.getCharacterName(),
                "", account,
                LostTalesColors.rgb(LostTalesColors.HUD_LABEL));
    }

    private static Target targetForGroup(List<ChatLine> lines,
                                         int lineIndex) {
        ChatLine selected = lines.get(lineIndex);
        if (selected == null) {
            return null;
        }
        ChatHeadMarker.Data marker = null;
        String identity = "";
        String title = "";
        String account = "";
        boolean afterHead = false;
        for (int candidateIndex = lines.size() - 1;
             candidateIndex >= 0; candidateIndex--) {
            ChatLine candidate = lines.get(candidateIndex);
            if (candidate == null
                    || candidate.getUpdatedCounter()
                    != selected.getUpdatedCounter()
                    || candidate.getChatLineID()
                    != selected.getChatLineID()) {
                continue;
            }
            for (Object value : candidate.func_151461_a()) {
                if (!(value instanceof IChatComponent)) {
                    continue;
                }
                IChatComponent part = (IChatComponent)value;
                ChatHeadMarker.Data decoded = ChatHeadMarker.decode(part);
                if (decoded != null) {
                    marker = decoded;
                    afterHead = true;
                    continue;
                }
                if (marker != null && marker.npcIdentity && afterHead
                        && identity.length() == 0) {
                    String text = LostTalesChatVisualStyle.removeColorCodes(
                            part.getUnformattedTextForChat()).trim();
                    if (text.length() > 0 && !text.startsWith("<")
                            && !text.startsWith(">")) {
                        identity = text;
                    }
                    continue;
                }
                if (ChatSenderSpan.isSenderName(part)) {
                    if (afterHead && identity.length() == 0) {
                        identity = LostTalesChatVisualStyle.removeColorCodes(
                                part.getUnformattedTextForChat()).trim();
                        account = ChatSenderSpan.accountOf(part);
                    }
                    continue;
                }
                ChatTitleMarker.Data titleData = ChatTitleMarker.decode(part);
                if (titleData != null && afterHead) {
                    title = titleData.epithet.trim();
                }
            }
        }
        if (marker == null || identity.length() == 0) {
            return null;
        }
        if (marker.npcIdentity) {
            return new Target(marker.senderId, false, true, null,
                    marker.skinId, identity, "", "", marker.nameColor);
        }
        if (account.length() == 0) {
            return null;
        }
        Target target = new Target(marker.senderId, marker.accountIdentity,
                marker.characterId, marker.skinId, identity, title, account,
                marker.nameColor);
        if (marker.isSystemSender()) {
            target = target.withNote(LostTalesChatPresentation
                    .commandAnsweredOn(selected.getChatLineID()));
        }
        return target;
    }

    // An old chat line must not borrow the sender's newer character after a switch.
    private static CharacterAppearance detailsFor(Target target) {
        if (target.npcIdentity || target.accountIdentity) {
            return null;
        }
        CharacterAppearance appearance =
                ClientCharacterAppearanceCache.getAuthoritative(
                        target.playerId);
        if (appearance == null || !appearance.hasCharacter()) {
            return null;
        }
        if (!LostTalesChatVisualStyle.removeColorCodes(
                target.identityName).trim().equals(
                appearance.getCharacterName())) {
            return null;
        }
        return appearance;
    }

    private static void drawHead(Minecraft minecraft, Target target,
                                 float x, float y) {
        if (target.accountIdentity
                && (LostTalesChatMessagePacket.isDiscordSender(
                        target.playerId)
                        || LostTalesChatMessagePacket.isSystemSender(
                                target.playerId))) {
            float inset = (HEAD_SIZE - ChatEmoji.SPRITE_SIZE) / 2.0F;
            ChatEmojiRenderer.draw(minecraft,
                    LostTalesChatMessagePacket.isSystemSender(target.playerId)
                            ? ChatEmoji.CONSOLE : ChatEmoji.DISCORD,
                    x + inset, y + inset, ChatEmoji.SPRITE_SIZE, 255);
        } else if (target.npcIdentity) {
            LostTalesCharacterHeadIconRenderer.drawNpcHead(minecraft,
                    target.skinId, x, y, HEAD_SIZE, 1.0F, 1.0F);
        } else if (target.accountIdentity) {
            LostTalesCharacterHeadIconRenderer.drawAccountHead(
                    minecraft, target.playerId, x, y,
                    HEAD_SIZE, 1.0F, 1.0F);
        } else {
            LostTalesCharacterHeadIconRenderer.drawSnapshotHead(
                    minecraft, target.playerId, target.skinId,
                    x, y, HEAD_SIZE, 1.0F, 1.0F);
        }
    }

    private static void drawColored(FontRenderer font, String text,
                                    int x, int y, int color, int alpha) {
        LostTalesUiInk.drawText(font,
                LostTalesChatVisualStyle.removeColorCodes(text),
                x, y, color, alpha);
    }

    static void drawTextCard(Minecraft minecraft, List<String> lines,
                             int mouseX, int mouseY,
                             int screenWidth, int screenHeight) {
        if (minecraft == null || minecraft.fontRenderer == null
                || lines == null || lines.isEmpty()) {
            return;
        }
        FontRenderer font = minecraft.fontRenderer;
        int contentWidth = 0;
        for (int index = 0; index < lines.size(); index++) {
            contentWidth = Math.max(contentWidth,
                    font.getStringWidth(lines.get(index) == null ? "" : lines.get(index)));
        }
        int width = Math.min(contentWidth + WindowStyle.POPUP_INSET * 2,
                Math.max(40, screenWidth - 8));
        int height = WindowStyle.popupLinesHeight(lines.size());
        int x = cardX(mouseX, width, screenWidth);
        int y = cardY(mouseY, height, screenHeight);
        LostTalesTooltipSmoothing.begin(mouseX, mouseY,
                followsX(x, mouseX, width), followsY(y, mouseY, height));
        try {
            GL11.glTranslatef(0.0F, 0.0F, 300.0F);
            WindowStyle.drawPopup(x, y, x + width, y + height,
                    1.0F);
            int textY = y + WindowStyle.POPUP_INSET;
            for (int index = 0; index < lines.size(); index++) {
                LostTalesChatVisualStyle.drawLegacyFormatted(font,
                        lines.get(index) == null ? "" : lines.get(index),
                        x + WindowStyle.POPUP_INSET, textY, 255);
                textY += WindowStyle.LINE_HEIGHT;
            }
        } finally {
            LostTalesTooltipSmoothing.end();
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
        }
    }

    static int cardX(int mouseX, int width, int screenWidth) {
        int candidate = mouseX + 12;
        if (candidate + width > screenWidth - 4) {
            candidate = mouseX - width - 12;
        }
        return Math.max(4, Math.min(candidate,
                Math.max(4, screenWidth - width - 4)));
    }

    private static boolean followsX(int x, int mouseX, int width) {
        return x == mouseX + 12 || x == mouseX - width - 12;
    }

    private static boolean followsY(int y, int mouseY, int height) {
        return y == mouseY + 8 || y == mouseY - height - 8;
    }

    static int cardY(int mouseY, int height, int screenHeight) {
        int candidate = mouseY + 8;
        if (candidate + height > screenHeight - 4) {
            candidate = mouseY - height - 8;
        }
        return Math.max(4, Math.min(candidate,
                Math.max(4, screenHeight - height - 4)));
    }

    private static String cleanBracketed(String value) {
        String result = value == null ? "" : value.trim();
        if (result.startsWith("[") && result.endsWith("]")
                && result.length() > 1) {
            result = result.substring(1, result.length() - 1).trim();
        }
        return result;
    }

    static final class Target {
        final UUID playerId;
        final boolean accountIdentity;
        final UUID characterId;
        final boolean npcIdentity;
        final String skinId;
        final String identityName;

        boolean hasProfile() {
            return this.role == null && !this.npcIdentity
                    && !this.accountIdentity && this.characterId != null
                    && this.playerId != null
                    && !LostTalesChatMessagePacket.isDiscordSender(this.playerId)
                    && !LostTalesChatMessagePacket.isSystemSender(this.playerId);
        }

        CharactersPage.Visit visit() {
            return new CharactersPage.Visit(this.playerId, this.characterId,
                    LostTalesChatVisualStyle.removeColorCodes(
                            this.identityName).trim(), this.skinId);
        }
        final String title;
        final String accountName;
        final int nameColor;
        final ChatAccountRole role;
        final String note;

        Target(UUID playerId, boolean accountIdentity, UUID characterId,
               String skinId, String identityName, String title,
               String accountName, int nameColor) {
            this(playerId, accountIdentity, false, characterId, skinId,
                    identityName, title, accountName, nameColor);
        }

        Target(UUID playerId, boolean accountIdentity, boolean npcIdentity,
               UUID characterId, String skinId, String identityName,
               String title, String accountName, int nameColor) {
            this(playerId, accountIdentity, npcIdentity, characterId, skinId,
                    identityName, title, accountName, nameColor, null, "");
        }

        private Target(UUID playerId, boolean accountIdentity,
                       boolean npcIdentity, UUID characterId, String skinId,
                       String identityName, String title,
                       String accountName, int nameColor,
                       ChatAccountRole role, String note) {
            this.playerId = playerId;
            this.accountIdentity = accountIdentity;
            this.npcIdentity = npcIdentity;
            this.characterId = characterId;
            this.skinId = skinId == null ? "" : skinId;
            this.identityName = identityName;
            this.title = title;
            this.accountName = accountName;
            this.nameColor = nameColor;
            this.role = role;
            this.note = note == null ? "" : note;
        }

        Target withNote(String value) {
            return new Target(this.playerId, this.accountIdentity,
                    this.npcIdentity, this.characterId, this.skinId,
                    this.identityName, this.title, this.accountName,
                    this.nameColor, this.role, value);
        }

        static Target forRole(ChatAccountRole role) {
            return new Target(null, false, false, null, "", "", "", "",
                    role.getColor(), role, "");
        }

        String key() {
            if (this.role != null) {
                return "role:" + this.role.getId();
            }
            String who = this.playerId == null ? "" : this.playerId.toString();
            if (this.npcIdentity) {
                return "npc:" + who + "|" + this.skinId;
            }
            if (this.accountIdentity) {
                return "account:" + who;
            }
            return "character:" + who + "|" + (this.characterId != null
                    ? this.characterId.toString()
                    : LostTalesChatVisualStyle.removeColorCodes(
                            this.identityName).trim().toLowerCase(Locale.ROOT));
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Target
                    && ((Target)other).key().equals(key());
        }

        @Override
        public int hashCode() {
            return key().hashCode();
        }

        String windowTitle() {
            if (this.role != null) {
                return "@" + this.role.getDisplayName();
            }
            String name = LostTalesChatVisualStyle.removeColorCodes(
                    this.identityName).trim();
            return name.length() > 0 ? name : this.accountName.trim();
        }

        String statusLine() {
            if (presence() == null) {
                return "";
            }
            return ClientChatPresence.lineOf(this.playerId,
                    this.accountIdentity ? ChatPresenceIdentity.ACCOUNT
                            : ChatPresenceIdentity.character(this.characterId));
        }

        ChatPresence presence() {
            if (this.role != null || !ChatPresenceMark.hasStatus(this.playerId,
                    this.npcIdentity, false)
                    || (!this.accountIdentity && this.characterId == null)) {
                return null;
            }
            return ChatPresenceMark.statusOf(this.playerId,
                    this.accountIdentity, this.characterId);
        }
    }
}
