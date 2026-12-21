package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.chat.ChatAccountRole;
import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatChannelIconSpec;
import com.ninuna.losttales.chat.ChatEpithet;
import com.ninuna.losttales.chat.ChatNames;
import com.ninuna.losttales.chat.ChatPresenceIdentity;
import com.ninuna.losttales.chat.ChatRolePresentation;
import com.ninuna.losttales.chat.emoji.ChatEmoji;
import com.ninuna.losttales.client.window.TabRow;
import com.ninuna.losttales.client.window.WindowPlacement;
import com.ninuna.losttales.client.window.WindowLists;
import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.compat.lotr.LotrCharacterAdapter;
import com.ninuna.losttales.compat.lotr.LotrFactionBannerResolver;
import com.ninuna.losttales.gui.style.LostTalesDisplayPixels;
import com.ninuna.losttales.gui.style.LostTalesUiClip;
import com.ninuna.losttales.gui.style.LostTalesUiCutName;
import com.ninuna.losttales.gui.style.LostTalesUiFading;
import com.ninuna.losttales.gui.style.LostTalesUiFlatLayers;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiItemIcon;
import com.ninuna.losttales.gui.style.LostTalesUiRules;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import com.ninuna.losttales.gui.style.LostTalesUiTheme;
import com.ninuna.losttales.network.packet.LostTalesChatMembersPacket;
import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import com.ninuna.losttales.client.motion.Motions;
import com.ninuna.losttales.client.motion.MotionIds;
import com.ninuna.losttales.util.LostTalesWords;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import org.lwjgl.opengl.GL11;

public final class ChatMemberList {
    static final int DEFAULT_WIDTH = 100;
    static final float MAX_SHARE = 1.0F / 3.0F;
    static final float EDGE_HANDLE = 4.0F;
    static final int MIN_MESSAGE_WIDTH = 160;
    static final int ROW_HEIGHT = 22;
    static final int HEADER_HEIGHT = 14;
    static final int GROUP_GAP = 6;
    static final int PAD = 4;
    static final int INSET = WindowStyle.EDGE_GAP;
    static final int NAME_GAP = 3;
    static final int HEADING_ICON_SIZE = ChatEmoji.SPRITE_SIZE;
    static final int HEADING_ICON_GAP = 3;
    static final String NPC_GROUP_PREFIX = "npc:";

    enum HeadingIcon { SERVER, ONLINE, GHOST, NPC, DISCORD, FACTION, ROLE }
    static final int TITLE_GAP = 3;
    static final int RIGHT_GAP = 3;
    static final float OFFLINE_OPACITY = 0.5F;
    private static final Charset UTF_8 = Charset.forName("UTF-8");

    static final class Row {
        final String heading;
        final LostTalesChatMembersPacket.Member groupOf;
        final boolean offline;
        final LostTalesChatMembersPacket.Member member;
        final int top;
        final int height;

        private Row(String heading, LostTalesChatMembersPacket.Member groupOf,
                    boolean offline, LostTalesChatMembersPacket.Member member,
                    int top, int height) {
            this.heading = heading;
            this.groupOf = groupOf;
            this.offline = offline;
            this.member = member;
            this.top = top;
            this.height = height;
        }
    }

    public static final class State {
        float width = DEFAULT_WIDTH;
        public float minWidth;
        public float maxWidth = DEFAULT_WIDTH;
        boolean namesShown = true;
        double hoverSeconds;
        float nameSlide;
        float titleSlide;
        ClientChatMembers.Answer laidFor;
        ConversationPage laidPage;
        float scroll;
        float scrollTarget;
        long scrollNanos;
        List<Row> rows = Collections.emptyList();
        float contentHeight;
        LostTalesChatMembersPacket.Member hovered;
        float hoverFade;
        long hoverNanos;
        LostTalesChatMembersPacket.Member lit;
        public float screenLeft;
        float screenTop;
        public float screenRight;
        float screenBottom;
        final List<float[]> memberBoxes = new ArrayList<float[]>();
        final List<LostTalesChatMembersPacket.Member> boxMembers =
                new ArrayList<LostTalesChatMembersPacket.Member>();

        void clearDrawn() {
            this.memberBoxes.clear();
            this.boxMembers.clear();
            this.screenRight = this.screenLeft;
            this.hovered = null;
        }
    }

    private ChatMemberList() {}

    static float drawnWidth(ChatFrame frame) {
        return frame == null ? 0.0F
                : frame.members.width * frame.membersShare();
    }

    static void measure(State state, double chosen, float windowWidth,
                        float messageX) {
        state.minWidth = minWidth();
        state.maxWidth = Math.max(state.minWidth, Math.min(
                windowWidth * MAX_SHARE,
                windowWidth - messageX - MIN_MESSAGE_WIDTH));
        state.width = clampWidth(chosen > 0.0D ? (float)chosen
                : DEFAULT_WIDTH, state.minWidth, state.maxWidth);
    }

    public static float clampWidth(float width, float least, float most) {
        return Math.max(least, Math.min(most, width));
    }

    static float minWidth() {
        return ChatTimestampColumn.SEPARATOR_WIDTH
                + (INSET + ChatAvatar.ICON_WIDTH + INSET) * unit();
    }

    static float unit() {
        return LostTalesChatVisualStyle.stackSmallScale();
    }

    static final LostTalesChatMembersPacket.GroupNames GROUP_NAMES =
            new LostTalesChatMembersPacket.GroupNames() {
                @Override
                public String of(LostTalesChatMembersPacket.Member member) {
                    return groupNameOf(member);
                }
            };

    static List<LostTalesChatMembersPacket.Member> membersOf(ConversationPage page,
            List<LostTalesChatMembersPacket.Member> answered) {
        List<LostTalesChatMembersPacket.Member> members =
                new ArrayList<LostTalesChatMembersPacket.Member>(answered);
        boolean console = page != null && page.getChannel() == ChatChannel.CONSOLE;
        if (page != null && (page.isNpc() || console)) {
            members.add(console ? clientMember() : npcOf(page, answered));
        }
        Collections.sort(members, LostTalesChatMembersPacket.order(GROUP_NAMES));
        return members;
    }

    static LostTalesChatMembersPacket.Member clientMember() {
        int color = ChatChannel.CONSOLE.getDisplayColor();
        return new LostTalesChatMembersPacket.Member(
                LostTalesChatMessagePacket.CLIENT_SENDER_ID, "", null,
                ChatNames.client(LostTalesWords.LANG),
                color, "", "", color, "", "", 0, true);
    }

    static LostTalesChatMembersPacket.Member npcOf(ConversationPage page,
            List<LostTalesChatMembersPacket.Member> answered) {
        UUID id = ChatChannelIcons.npcId(page);
        if (id == null) {
            id = UUID.nameUUIDFromBytes(("npc:" + page.getPartnerIdentity())
                    .getBytes(UTF_8));
        }
        String faction = ChatChannelIcons.npcFaction(id);
        String groupKey = "";
        String groupName = "";
        int groupOrder = 0;
        if (faction != null && faction.trim().length() > 0) {
            groupName = faction.trim();
            groupKey = NPC_GROUP_PREFIX + groupName.toLowerCase(Locale.ROOT);
            for (LostTalesChatMembersPacket.Member member : answered) {
                if (member.isOnline()
                        && groupNameOf(member).equalsIgnoreCase(groupName)) {
                    groupKey = member.getGroupKey();
                    groupOrder = member.getGroupOrder();
                    break;
                }
            }
        }
        return LostTalesChatMembersPacket.Member.npc(id, page.getPartnerIdentity(),
                ClientChatChannelState.displayColor(page),
                ChatChannelIcons.npcPortrait(page), groupKey, groupName,
                groupOrder);
    }

    static List<Row> layOut(List<LostTalesChatMembersPacket.Member> members,
                            int unlisted) {
        List<Row> rows = new ArrayList<Row>();
        int top = PAD;
        int index = 0;
        int count = members == null ? 0 : members.size();
        boolean offlineHeaded = false;
        while (index < count) {
            LostTalesChatMembersPacket.Member first = members.get(index);
            int end = index + 1;
            while (end < count && sameGroup(first, members.get(end))) {
                end++;
            }
            if (!rows.isEmpty()) {
                top += GROUP_GAP;
            }
            boolean offline = !first.isOnline();
            offlineHeaded |= offline;
            rows.add(new Row(headingOf(first, end - index
                    + (offline ? unlisted : 0)), offline ? null : first,
                    offline, null, top, HEADER_HEIGHT));
            top += HEADER_HEIGHT;
            for (int at = index; at < end; at++) {
                rows.add(new Row(null, null, false, members.get(at), top,
                        ROW_HEIGHT));
                top += ROW_HEIGHT;
            }
            index = end;
        }
        if (unlisted > 0) {
            if (!offlineHeaded) {
                if (!rows.isEmpty()) {
                    top += GROUP_GAP;
                }
                rows.add(new Row(offlineHeading(unlisted), null, true,
                        null, top, HEADER_HEIGHT));
                top += HEADER_HEIGHT;
            }
            rows.add(new Row(StatCollector.translateToLocalFormatted(
                    "gui.losttales.chat.members.more",
                    Integer.toString(unlisted)), null, false, null, top,
                    HEADER_HEIGHT));
        }
        return rows;
    }

    static int heightOf(List<Row> rows) {
        if (rows == null || rows.isEmpty()) {
            return 0;
        }
        Row last = rows.get(rows.size() - 1);
        return last.top + last.height + PAD;
    }

    private static boolean sameGroup(LostTalesChatMembersPacket.Member one,
                                     LostTalesChatMembersPacket.Member other) {
        return one.isOnline() == other.isOnline()
                && (!one.isOnline()
                        || one.getGroupKey().equals(other.getGroupKey()));
    }

    static String headingOf(LostTalesChatMembersPacket.Member first,
                            int count) {
        if (!first.isOnline()) {
            return offlineHeading(count);
        }
        return StatCollector.translateToLocalFormatted(
                "gui.losttales.chat.members.heading", groupNameOf(first),
                Integer.toString(count));
    }

    // The server sends only keys, so each player reads the group names in their own language.
    static String groupNameOf(LostTalesChatMembersPacket.Member member) {
        String key = member.getGroupKey();
        if (LostTalesChatMembersPacket.SERVER_GROUP.equals(key)) {
            return ChatNames.server(LostTalesWords.LANG);
        }
        if (LostTalesChatMembersPacket.GHOST_GROUP.equals(key)) {
            return StatCollector.translateToLocal("gui.losttales.character.ghost");
        }
        if (key.length() == 0) {
            return StatCollector.translateToLocal("gui.losttales.chat.members.online");
        }
        if (member.getGroupName().length() > 0) {
            return member.getGroupName();
        }
        if (LotrCharacterAdapter.normalizeFactionId(key).length() > 0) {
            return ClientChatChannelState.factionName(key, key);
        }
        ChatAccountRole role = ChatAccountRole.byId(key);
        return role.isNone() ? key : role.getDisplayName();
    }

    static String epithetOf(LostTalesChatMembersPacket.Member member) {
        String title = ChatEpithet.titleName(member.getTitle());
        if (title.length() == 0) {
            return "";
        }
        String key = member.getGroupKey();
        String people = member.isOnline()
                && LotrCharacterAdapter.normalizeFactionId(key).length() > 0
                ? ClientChatChannelState.factionPeople(key) : "";
        return ChatEpithet.epithet(people, title);
    }

    private static String offlineHeading(int count) {
        return StatCollector.translateToLocalFormatted(
                "gui.losttales.chat.members.heading",
                StatCollector.translateToLocal("gui.losttales.chat.members.offline"),
                Integer.toString(count));
    }

    static String nameOf(LostTalesChatMembersPacket.Member member) {
        return ChatNames.sender(LostTalesWords.LANG, member.getPlayerId(),
                "", member.getName());
    }

    static int rowAlpha(LostTalesChatMembersPacket.Member member, int alpha,
                        float lit) {
        if (member.isOnline() && !LostTalesChatMembersPacket.GHOST_GROUP
                .equals(member.getGroupKey())) {
            return alpha;
        }
        float light = Math.max(0.0F, Math.min(1.0F, lit));
        return Math.round(alpha * (OFFLINE_OPACITY
                + (1.0F - OFFLINE_OPACITY) * light));
    }

    static void advanceScroll(State state, float room) {
        long now = System.nanoTime();
        double elapsed = state.scrollNanos == 0L ? 0.0D
                : (now - state.scrollNanos) / 1.0E9D;
        state.scrollNanos = now;
        float most = Math.max(0.0F, state.contentHeight - room);
        state.scrollTarget = Math.max(0.0F, Math.min(most, state.scrollTarget));
        state.scroll = (float)Motions.followTravel(MotionIds.WINDOW_SCROLL,
                state.scroll, state.scrollTarget, elapsed);
        if (Math.abs(state.scroll - state.scrollTarget) < 0.05F) {
            state.scroll = state.scrollTarget;
        }
    }

    static void scrollBy(State state, float pixels) {
        state.scrollTarget += pixels;
    }

    static LostTalesChatMembersPacket.Member memberAt(State state, double x,
                                                     double y) {
        for (int index = 0; index < state.memberBoxes.size(); index++) {
            float[] box = state.memberBoxes.get(index);
            if (x >= box[0] && x < box[2] && y >= box[1] && y < box[3]) {
                return state.boxMembers.get(index);
            }
        }
        return null;
    }

    static boolean contains(State state, double x, double y) {
        return state.screenRight > state.screenLeft && x >= state.screenLeft
                && x < state.screenRight && y >= state.screenTop
                && y < state.screenBottom;
    }

    static boolean edgeContains(State state, double x, double y) {
        return contains(state, x, y)
                && x < state.screenLeft + EDGE_HANDLE;
    }

    static ChatHeadMarker.Data headOf(LostTalesChatMembersPacket.Member member) {
        if (member.isNpc()) {
            return ChatHeadMarker.Data.npc(member.getPlayerId(),
                    member.getSkinId());
        }
        return ChatHeadMarker.Data.member(member.getPlayerId(),
                member.getCharacterId() == null,
                member.isOnline() ? member.getCharacterId() : null,
                member.getSkinId());
    }

    static void draw(Minecraft minecraft, FontRenderer font,
                     ChatFrame frame, float left, float top,
                     float bottom, float windowRight, float clipTop,
                     float clipBottom, float originX, float originY,
                     float scale, int surfaceAlpha, int alpha) {
        State state = frame.members;
        state.memberBoxes.clear();
        state.boxMembers.clear();
        state.screenLeft = originX + left * scale;
        state.screenRight = originX + windowRight * scale;
        state.screenTop = clipTop;
        state.screenBottom = clipBottom;
        if (windowRight <= left + 1.0F) {
            state.clearDrawn();
            return;
        }
        ConversationPage page = frame.view;
        ClientChatMembers.requestIfDue(page);
        ClientChatMembers.Answer answer = ClientChatMembers.of(page);
        if (answer == null) {
            state.rows = Collections.emptyList();
            state.laidFor = null;
            state.laidPage = null;
        } else if (state.laidFor != answer || !page.equals(state.laidPage)) {
            state.rows = layOut(membersOf(page, answer.members), answer.unlisted);
            state.laidFor = answer;
            state.laidPage = page;
        }
        float unit = unit();
        state.contentHeight = heightOf(state.rows) * unit;
        advanceScroll(state, bottom - top);
        long now = System.nanoTime();
        double elapsed = state.hoverNanos == 0L ? 0.0D
                : (now - state.hoverNanos) / 1.0E9D;
        state.hoverNanos = now;
        if (state.hovered != null && state.hovered != state.lit) {
            state.hoverSeconds = 0.0D;
            state.nameSlide = 0.0F;
            state.titleSlide = 0.0F;
        }
        if (state.hovered != null) {
            state.lit = state.hovered;
            state.hoverSeconds += elapsed;
        } else {
            state.hoverSeconds = 0.0D;
        }
        state.hoverFade = WindowStyle.hoverFade(state.hoverFade,
                state.hovered != null, elapsed);
        LostTalesUiInk.fillRect(left, top, windowRight, bottom,
                LostTalesUiInk.argb(LostTalesUiTheme.primaryRgb(),
                        surfaceAlpha));
        float rowsLeft = LostTalesChatOverlayRenderer.floorToStackPixel(
                left + ChatTimestampColumn.SEPARATOR_WIDTH);
        float roomRight = (left + state.width - rowsLeft) / unit - RIGHT_GAP;
        state.namesShown = roomRight > INSET + ChatAvatar.ICON_WIDTH + NAME_GAP;
        float rowsOriginX = originX + rowsLeft * scale;
        boolean clipped = LostTalesUiClip.begin(minecraft,
                state.screenLeft, state.screenRight, clipTop, clipBottom,
                true);
        float litTop = 0.0F;
        float litBottom = 0.0F;
        int litRgb = -1;
        try {
            for (Row row : state.rows) {
                float rowTop = LostTalesChatOverlayRenderer.floorToStackPixel(
                        top + row.top * unit - state.scroll);
                float rowBottom = rowTop + row.height * unit;
                if (rowBottom < top || rowTop > bottom) {
                    continue;
                }
                if (row.member == null) {
                    drawHeading(minecraft, font, page, row, rowsLeft, rowTop,
                            unit, roomRight, rowsOriginX, scale,
                            state.screenRight, clipTop, clipBottom, alpha);
                    continue;
                }
                float lit = row.member == state.lit ? state.hoverFade : 0.0F;
                if (lit > 0.0F) {
                    litRgb = LostTalesUiInk.blend(LostTalesUiTheme.primaryRgb(),
                            LostTalesChatVisualStyle.selectedLineRgb(), lit);
                    litTop = rowTop;
                    litBottom = rowBottom;
                    LostTalesChatOverlayRenderer.recolourSurface(rowsLeft,
                            rowTop, windowRight, rowBottom, surfaceAlpha,
                            LostTalesUiTheme.primaryRgb(), litRgb);
                }
                drawMember(minecraft, font, state, row.member, rowsLeft,
                        rowTop, unit, roomRight, rowsOriginX, scale, clipTop,
                        clipBottom, rowAlpha(row.member, alpha, lit), elapsed);
                float boxTop = Math.max(clipTop, originY + rowTop * scale);
                float boxBottom = Math.min(clipBottom, originY + rowBottom * scale);
                if (boxBottom > boxTop) {
                    state.memberBoxes.add(new float[] {state.screenLeft,
                            boxTop, state.screenRight, boxBottom});
                    state.boxMembers.add(row.member);
                }
            }
        } finally {
            LostTalesUiClip.end(clipped);
        }
        if (litRgb >= 0) {
            boolean ringClipped = LostTalesUiClip.begin(minecraft,
                    state.screenRight,
                    state.screenRight + WindowPlacement.FRAME_WIDTH,
                    clipTop, clipBottom, true);
            try {
                LostTalesChatOverlayRenderer.recolourSurface(windowRight,
                        litTop, windowRight + WindowPlacement.FRAME_WIDTH / scale,
                        litBottom, surfaceAlpha, LostTalesUiTheme.primaryRgb(),
                        litRgb);
            } finally {
                LostTalesUiClip.end(ringClipped);
            }
        }
        WindowLists.drawScroll(rowsLeft, top, windowRight, bottom, top,
                bottom, state.scroll, Math.max(0.0F,
                        state.contentHeight - (bottom - top)), alpha);
        LostTalesUiRules.drawVerticalRule(left, left
                        + ChatTimestampColumn.SEPARATOR_WIDTH, top, bottom,
                alpha);
    }

    private static void drawHeading(Minecraft minecraft, FontRenderer font,
                                    ConversationPage page, Row row, float rowsLeft,
                                    float rowTop, float unit, float roomRight,
                                    float rowsOriginX, float scale,
                                    float listRight, float clipTop,
                                    float clipBottom, int alpha) {
        int textTop = LostTalesUiInk.centredStart(HEADER_HEIGHT,
                LostTalesUiInk.CAP_HEIGHT);
        int textLeft = INSET;
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(rowsLeft, rowTop, 0.0F);
            GL11.glScalef(unit, unit, 1.0F);
            if (row.offline) {
                drawHeadingMark(LostTalesUiSheet.PRESENCE_OFFLINE, INSET,
                        textTop, alpha);
                textLeft += HEADING_ICON_SIZE + HEADING_ICON_GAP;
            } else if (row.groupOf != null) {
                drawHeadingIcon(minecraft, page, row.groupOf, INSET, textTop,
                        alpha);
                textLeft += HEADING_ICON_SIZE + HEADING_ICON_GAP;
            }
            drawCutText(minecraft, font, row.heading, textLeft, textTop,
                    LostTalesChatVisualStyle.asideRgb(), alpha, roomRight,
                    rowsOriginX, scale * unit, listRight, clipTop,
                    clipBottom);
        } finally {
            GL11.glPopMatrix();
        }
    }

    static HeadingIcon headingIconOf(String groupKey, boolean inCharacter) {
        String group = groupKey == null ? "" : groupKey;
        if (LostTalesChatMembersPacket.SERVER_GROUP.equals(group)) {
            return HeadingIcon.SERVER;
        }
        if (group.length() == 0) {
            return HeadingIcon.ONLINE;
        }
        if (LostTalesChatMembersPacket.GHOST_GROUP.equals(group)) {
            return HeadingIcon.GHOST;
        }
        if (group.startsWith(NPC_GROUP_PREFIX)) {
            return HeadingIcon.NPC;
        }
        if (LostTalesChatMembersPacket.isDiscordGroup(group)) {
            return HeadingIcon.DISCORD;
        }
        return inCharacter ? HeadingIcon.FACTION : HeadingIcon.ROLE;
    }

    private static void drawHeadingIcon(Minecraft minecraft, ConversationPage page,
                                        LostTalesChatMembersPacket.Member first,
                                        int x, int textTop, int alpha) {
        int boxTop = textTop - WindowStyle.ROW_TEXT_TOP;
        String group = first.getGroupKey();
        ChatChannel channel = page == null ? null : page.getChannel();
        switch (headingIconOf(group, channel != null
                && ChatRolePresentation.isInCharacter(channel))) {
            case SERVER:
                ChatInlineIcons.drawEmoji(minecraft, ChatEmoji.CONSOLE, x,
                        boxTop, HEADING_ICON_SIZE, alpha);
                return;
            case ONLINE:
                drawHeadingMark(LostTalesUiSheet.PRESENCE_ONLINE, x, textTop,
                        alpha);
                return;
            case GHOST:
                drawHeadingMark(LostTalesUiSheet.PRESENCE_ONLINE, x, textTop,
                        Math.round(alpha * OFFLINE_OPACITY));
                return;
            case NPC:
                ChatInlineIcons.drawEmoji(minecraft, ChatEmoji.GRINNING, x,
                        boxTop, HEADING_ICON_SIZE, alpha);
                return;
            case DISCORD:
                ChatInlineIcons.drawEmoji(minecraft, ChatEmoji.DISCORD, x,
                        boxTop, HEADING_ICON_SIZE, alpha);
                return;
            case FACTION:
                ItemStack banner = LotrFactionBannerResolver.bannerFor(group);
                if (banner != null) {
                    LostTalesUiItemIcon.drawFitted(minecraft, banner, x, boxTop,
                            HEADING_ICON_SIZE, alpha);
                } else {
                    ChatInlineIcons.drawEmoji(minecraft,
                            ChatChannelIcons.iconOf(ChatChannel.FACTION), x,
                            boxTop, HEADING_ICON_SIZE, alpha);
                }
                return;
            default:
                drawRoleIcon(minecraft, ChatAccountRole.byId(group), x, boxTop,
                        alpha);
        }
    }

    private static void drawHeadingMark(LostTalesUiSheet mark, int x,
                                        int textTop, int alpha) {
        mark.drawWithShadow(x + LostTalesUiInk.centredStart(HEADING_ICON_SIZE,
                        mark.getWidth()),
                textTop + LostTalesUiInk.centredStart(
                        LostTalesUiInk.CAP_HEIGHT,
                        mark.getHeight()), alpha);
    }

    private static void drawRoleIcon(Minecraft minecraft, ChatAccountRole role,
                                     int x, int boxTop, int alpha) {
        ChatChannelIconSpec icon = role.getIcon();
        ChatChannel worn = icon != null
                && icon.getKind() == ChatChannelIconSpec.Kind.CHANNEL
                ? ChatChannel.fromId(icon.getName()) : null;
        if (worn != null) {
            ItemStack item = ChatChannelIcons.itemIconOf(worn);
            if (item != null) {
                LostTalesUiItemIcon.drawFitted(minecraft, item, x, boxTop,
                        HEADING_ICON_SIZE, alpha);
            } else {
                ChatInlineIcons.drawEmoji(minecraft,
                        ChatChannelIcons.iconOf(worn), x, boxTop,
                        HEADING_ICON_SIZE, alpha);
            }
            return;
        }
        if (icon != null && icon.getKind() == ChatChannelIconSpec.Kind.ITEM) {
            Object item = Item.itemRegistry.getObject(icon.getName());
            if (item instanceof Item) {
                LostTalesUiItemIcon.drawFitted(minecraft,
                        new ItemStack((Item)item, 1, icon.getMeta()), x, boxTop,
                        HEADING_ICON_SIZE, alpha);
                return;
            }
        }
        ChatEmoji emoji = icon != null && icon.getKind()
                == ChatChannelIconSpec.Kind.EMOJI ? ChatEmoji.fromName(icon.getName())
                : null;
        ChatInlineIcons.drawEmoji(minecraft, emoji != null ? emoji
                        : ChatChannelIcons.PLAIN_FACE, x, boxTop,
                HEADING_ICON_SIZE, alpha);
    }

    private static void drawMember(final Minecraft minecraft,
                                   final FontRenderer font, State state,
                                   final LostTalesChatMembersPacket.Member member,
                                   float rowsLeft, float rowTop, float unit,
                                   final float roomRight,
                                   final float rowsOriginX, float scale,
                                   final float clipTop, final float clipBottom,
                                   final int alpha, double elapsed) {
        final int capitals = LostTalesUiInk.CAP_HEIGHT;
        final List<Part> nameLine = new ArrayList<Part>(2);
        nameLine.add(new Part(nameOf(member), "", member.getNameColor()));
        String epithet = epithetOf(member);
        if (epithet.length() > 0) {
            nameLine.add(new Part(ChatEpithet.titleSuffix(false, epithet), "",
                    member.getTitleColor()));
        }
        String account = LostTalesConfig.chatShowAccounts && !member.isNpc()
                ? ChatAccountAside.suffix(nameOf(member), member.getAccount(),
                        member.getCharacterId() != null) : "";
        if (account.length() > 0) {
            nameLine.add(new Part(account, "", LostTalesChatVisualStyle.asideRgb()));
        }
        ChatPresenceIdentity identity = member.getCharacterId() == null
                ? ChatPresenceIdentity.ACCOUNT
                : ChatPresenceIdentity.character(member.getCharacterId());
        String statusLine = !member.isOnline() ? ""
                : LostTalesChatMessagePacket.isServerSender(member.getPlayerId())
                        ? ClientServerStatus.line()
                        : ClientChatProfanity.filter(ClientChatPresence.lineOf(
                                member.getPlayerId(), identity));
        final boolean notInWorld = member.isNotInWorld();
        final float nameRight = notInWorld
                ? roomRight - ChatWorldMark.SIZE - ChatWorldMark.GAP
                : roomRight;
        final List<Part> statusRun = statusLine.length() == 0
                ? Collections.<Part>emptyList()
                : Collections.singletonList(new Part(statusLine, "\u00a7o",
                        LostTalesChatVisualStyle.asideRgb()));
        final boolean said = !statusRun.isEmpty();
        final int nameTop = LostTalesUiInk.centredStart(ROW_HEIGHT,
                said ? capitals + TITLE_GAP + capitals : capitals);
        final int textLeft = INSET + ChatAvatar.ICON_WIDTH + NAME_GAP;
        final float unitScale = scale * unit;
        final float listRight = state.screenRight;
        final float pixelsPerUnit = unitScale
                * LostTalesDisplayPixels.scaleFactor();
        boolean lit = member == state.lit;
        boolean rested = member == state.hovered;
        final float nameSlide = lit ? slide(state, rested, true,
                width(font, nameLine), nameRight - textLeft,
                unitScale, elapsed) : 0.0F;
        final float statusSlide = lit && said ? slide(state, rested, false,
                width(font, statusRun), roomRight - textLeft,
                unitScale, elapsed) : 0.0F;
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(rowsLeft, rowTop, 0.0F);
            GL11.glScalef(unit, unit, 1.0F);
            LostTalesUiFlatLayers.draw(alpha, 0.0F, 0.0F, roomRight
                    + RIGHT_GAP, ROW_HEIGHT, new LostTalesUiFlatLayers.Layers() {
                        @Override
                        public void draw() {
                            LostTalesChatOverlayRenderer.drawAvatarHead(
                                    minecraft, headOf(member), INSET,
                                    LostTalesUiInk.centredStart(ROW_HEIGHT,
                                            ChatAvatar.SIZE),
                                    pixelsPerUnit, alpha);
                            LostTalesUiFlatLayers.nextLayer();
                            drawCutParts(minecraft, font, nameLine,
                                    textLeft, nameTop, alpha, nameRight,
                                    nameSlide, rowsOriginX, unitScale,
                                    listRight, clipTop, clipBottom);
                            if (notInWorld) {
                                LostTalesUiFlatLayers.nextLayer();
                                ChatWorldMark.draw(roomRight - ChatWorldMark.SIZE,
                                        nameTop + (capitals
                                                - ChatWorldMark.SIZE) / 2,
                                        alpha);
                            }
                            if (said) {
                                LostTalesUiFlatLayers.nextLayer();
                                drawCutParts(minecraft, font, statusRun,
                                        textLeft, nameTop + capitals
                                                + TITLE_GAP, alpha,
                                        roomRight, statusSlide, rowsOriginX,
                                        unitScale, listRight, clipTop,
                                        clipBottom);
                            }
                        }
                    });
        } finally {
            GL11.glPopMatrix();
        }
    }

    private static float slide(State state, boolean rested, boolean name,
                               int width, float room, float unitScale,
                               double elapsed) {
        int overflow = (int)Math.ceil(width - room);
        float current = name ? state.nameSlide : state.titleSlide;
        float next;
        if (rested && overflow > 0 && room > 0.0F && Motions.enabled()) {
            next = (float)LostTalesUiCutName.slideOffset(state.hoverSeconds,
                    overflow);
        } else {
            next = LostTalesUiCutName.glideHome(current, elapsed);
        }
        if (name) {
            state.nameSlide = next;
        } else {
            state.titleSlide = next;
        }
        double step = TabRow.displayStep() / unitScale;
        return (float)TabRow.snapped(next, step);
    }

    private static final class Part {
        final String text;
        final String style;
        final int rgb;

        Part(String text, String style, int rgb) {
            this.text = text == null ? "" : text;
            this.style = style;
            this.rgb = rgb;
        }
    }

    private static int width(FontRenderer font, List<Part> parts) {
        int width = 0;
        for (Part part : parts) {
            width += ChatInlineText.width(font, part.text, part.style);
        }
        return width;
    }

    private static void drawCutParts(final Minecraft minecraft,
                                     final FontRenderer font,
                                     final List<Part> parts, final int x,
                                     final int y, final int alpha,
                                     float right, final float slide,
                                     float originX, float scale,
                                     float listRight, float clipTop,
                                     float clipBottom) {
        int width = width(font, parts);
        float room = right - x;
        if (room <= 0.0F) {
            return;
        }
        if (width <= room) {
            drawParts(minecraft, font, parts, x, y, alpha);
            return;
        }
        float depth = LostTalesUiFading.sideFadeDepth(room * scale);
        LostTalesUiFading.drawFadingWithin(minecraft, originX + x * scale,
                originX + right * scale, listRight, clipTop, clipBottom,
                depth,
                LostTalesUiFading.sideFadeStrength(slide * scale,
                        depth),
                LostTalesUiFading.sideFadeStrength(
                        (width - slide - room) * scale, depth),
                new LostTalesUiFading.FadingPainter() {
                    @Override
                    public void paint(float share) {
                        int sliceAlpha = Math.round(alpha * share);
                        if (sliceAlpha < LostTalesUiInk
                                .MIN_VISIBLE_ALPHA) {
                            return;
                        }
                        GL11.glPushMatrix();
                        try {
                            GL11.glTranslatef(-slide, 0.0F, 0.0F);
                            drawParts(minecraft, font, parts, x, y,
                                    sliceAlpha);
                        } finally {
                            GL11.glPopMatrix();
                        }
                    }
                });
    }

    private static void drawParts(Minecraft minecraft, FontRenderer font,
                                  List<Part> parts, int x, int y, int alpha) {
        int cursor = x;
        for (Part part : parts) {
            ChatInlineText.draw(minecraft, font, part.text, part.style, cursor,
                    y, part.rgb, alpha);
            cursor += ChatInlineText.width(font, part.text, part.style);
        }
    }

    private static void drawCutText(Minecraft minecraft,
                                    final FontRenderer font,
                                    final String text, final int x,
                                    final int y, final int rgb,
                                    final int alpha, float right,
                                    float originX, float scale,
                                    float listRight, float clipTop,
                                    float clipBottom) {
        int width = font.getStringWidth(text);
        float room = right - x;
        if (room <= 0.0F) {
            return;
        }
        if (width <= room) {
            LostTalesUiInk.drawText(font, text, x, y, rgb, alpha);
            return;
        }
        float depth = LostTalesUiFading.sideFadeDepth(room * scale);
        LostTalesUiFading.drawFadingWithin(minecraft, originX + x * scale,
                originX + right * scale, listRight, clipTop, clipBottom,
                depth, 0.0F, LostTalesUiFading.sideFadeStrength(
                        (width - room) * scale, depth),
                new LostTalesUiFading.FadingPainter() {
                    @Override
                    public void paint(float share) {
                        int sliceAlpha = Math.round(alpha * share);
                        if (sliceAlpha >= LostTalesUiInk.MIN_VISIBLE_ALPHA) {
                            LostTalesUiInk.drawText(font, text, x, y, rgb,
                                    sliceAlpha);
                        }
                    }
                });
    }
}
