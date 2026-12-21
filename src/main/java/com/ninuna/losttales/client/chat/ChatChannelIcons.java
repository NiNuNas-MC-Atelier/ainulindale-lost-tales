package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.character.sync.CharacterAppearance;
import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatFellowship;
import com.ninuna.losttales.client.fellowship.ClientFellowshipIcons;
import com.ninuna.losttales.chat.ChatChannelIconSpec;
import com.ninuna.losttales.chat.ChatPresence;
import com.ninuna.losttales.chat.ChatPresenceIdentity;
import com.ninuna.losttales.chat.emoji.ChatEmoji;
import com.ninuna.losttales.client.window.TabIcons;
import com.ninuna.losttales.client.window.TabMark;
import com.ninuna.losttales.gui.style.LostTalesUiClip;
import com.ninuna.losttales.gui.style.LostTalesUiCornerMark;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiItemIcon;
import cpw.mods.fml.common.FMLLog;
import com.ninuna.losttales.client.character.ClientCharacterAppearanceCache;
import com.ninuna.losttales.client.render.LostTalesSilhouetteRenderState;
import com.ninuna.losttales.client.render.player.LostTalesCharacterHeadIconRenderer;
import com.ninuna.losttales.compat.lotr.LotrFactionBannerResolver;
import com.ninuna.losttales.gui.style.LostTalesUiCornerCut;
import com.ninuna.losttales.gui.style.LostTalesUiFlatLayers;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

public final class ChatChannelIcons {
    private static final float HALF = TabIcons.SIZE / 2.0F;
    static final ChatEmoji PLAIN_FACE = ChatEmoji.SLIGHT_SMILE;
    private static final float HEAD_SIZE = 8.0F;
    private static final int MAX_PORTRAITS = 64;
    private static final Map<ConversationPage, Speaker> NPC_SPEAKERS =
            new LinkedHashMap<ConversationPage, Speaker>();
    private static final Map<UUID, String> NPC_FACTIONS =
            new LinkedHashMap<UUID, String>();
    private static Map<String, ChatChannelIconSpec> CHOSEN =
            Collections.emptyMap();
    private static final Map<String, ItemStack> RESOLVED =
            new HashMap<String, ItemStack>();

    private static final class Speaker {
        final UUID id;
        final String portrait;

        Speaker(UUID id, String portrait) {
            this.id = id;
            this.portrait = portrait;
        }
    }

    private ChatChannelIcons() {}

    static synchronized void install(Map<String, ChatChannelIconSpec> icons) {
        Map<String, ChatChannelIconSpec> chosen =
                new HashMap<String, ChatChannelIconSpec>();
        if (icons != null) {
            for (Map.Entry<String, ChatChannelIconSpec> entry
                    : icons.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    chosen.put(entry.getKey().trim().toLowerCase(Locale.ROOT),
                            entry.getValue());
                }
            }
        }
        CHOSEN = chosen;
        RESOLVED.clear();
    }

    static synchronized void forgetChannelIcons() {
        CHOSEN = Collections.emptyMap();
        RESOLVED.clear();
    }

    private static synchronized ChatChannelIconSpec chosen(ChatChannel channel) {
        return channel == null ? null
                : CHOSEN.get(channel.getId().toLowerCase(Locale.ROOT));
    }

    static synchronized ItemStack itemIconOf(ChatChannel channel) {
        ChatChannelIconSpec spec = chosen(channel);
        if (spec == null || spec.getKind() != ChatChannelIconSpec.Kind.ITEM) {
            return null;
        }
        String key = channel.getId().toLowerCase(Locale.ROOT);
        if (RESOLVED.containsKey(key)) {
            return RESOLVED.get(key);
        }
        ItemStack stack = resolveItem(spec);
        RESOLVED.put(key, stack);
        if (stack == null) {
            FMLLog.warning("[%s] Channel '%s' uses the item '%s', which this client does not"
                    + " have, showing its emoji instead",
                    LostTalesMetaData.MOD_ID, channel.getId(), spec.getName());
        }
        return stack;
    }

    private static ItemStack resolveItem(ChatChannelIconSpec spec) {
        Object registered = Item.itemRegistry.getObject(spec.getName());
        return registered instanceof Item
                ? new ItemStack((Item)registered, 1, spec.getMeta()) : null;
    }

    static synchronized void rememberNpc(ConversationPage page, UUID npcId,
                                         String texturePath) {
        if (page == null || !page.isNpc() || npcId == null) {
            return;
        }
        Speaker previous = NPC_SPEAKERS.remove(page);
        String portrait = texturePath != null && texturePath.length() > 0
                ? texturePath : previous == null ? null : previous.portrait;
        NPC_SPEAKERS.put(page, new Speaker(npcId, portrait));
        while (NPC_SPEAKERS.size() > MAX_PORTRAITS) {
            Iterator<ConversationPage> oldest = NPC_SPEAKERS.keySet().iterator();
            oldest.next();
            oldest.remove();
        }
    }

    static synchronized String npcPortrait(ConversationPage page) {
        Speaker speaker = page == null ? null : NPC_SPEAKERS.get(page);
        return speaker == null ? null : speaker.portrait;
    }

    static synchronized UUID npcId(ConversationPage page) {
        Speaker speaker = page == null ? null : NPC_SPEAKERS.get(page);
        return speaker == null ? null : speaker.id;
    }

    static synchronized void rememberNpcFaction(UUID npcId,
                                                String factionName) {
        if (npcId == null || factionName == null
                || factionName.length() == 0) {
            return;
        }
        NPC_FACTIONS.remove(npcId);
        NPC_FACTIONS.put(npcId, factionName);
        while (NPC_FACTIONS.size() > MAX_PORTRAITS) {
            Iterator<UUID> oldest = NPC_FACTIONS.keySet().iterator();
            oldest.next();
            oldest.remove();
        }
    }

    static synchronized String npcFaction(UUID npcId) {
        return npcId == null ? null : NPC_FACTIONS.get(npcId);
    }

    static synchronized void forgetPortraits() {
        NPC_SPEAKERS.clear();
        NPC_FACTIONS.clear();
    }

    public static void draw(Minecraft minecraft, ConversationPage page, float x, float y,
                     int alpha) {
        draw(minecraft, page, x, y, alpha, TabMark.NONE);
    }

    public static void draw(final Minecraft minecraft, ConversationPage page, float x, float y,
                     final int alpha, final TabMark mark) {
        if (minecraft == null || page == null) {
            return;
        }
        if (!page.isNpc() && !page.isWhisper()) {
            boolean linked = ClientChatChannelState.isLinkedToDiscord(page);
            ItemStack item = itemIconOf(page.getChannel());
            if (item == null && page.getChannel() == ChatChannel.FACTION) {
                item = LotrFactionBannerResolver.bannerFor(
                        page.getOwnerKey().length() > 0 ? page.getOwnerKey()
                                : ClientChatChannelState.playedFactionId());
            }
            if (item == null && page.isFellowship()) {
                item = ClientFellowshipIcons.stackOf(ChatFellowship.idOf(page.getOwnerKey()));
            }
            if (item != null) {
                drawItemIcon(minecraft, item, x, y, alpha, linked, mark);
                return;
            }
            drawEmojiIcon(minecraft, iconOf(page), x, y, TabIcons.SIZE, alpha, linked,
                    mark);
            return;
        }
        final float inset = (TabIcons.SIZE - HEAD_SIZE) / 2.0F;
        if (page.isNpc()) {
            final String portrait = npcPortrait(page);
            if (portrait != null) {
                final float headX = x + inset;
                final float headY = y + inset;
                LostTalesUiFlatLayers.draw(alpha, x, y, x + TabIcons.SLOT + 1,
                        y + TabIcons.SIZE + LostTalesUiCornerMark.OVERHANG_Y + 1,
                        new LostTalesUiFlatLayers.Layers() {
                            @Override
                            public void draw() {
                                drawNpcIcon(minecraft, portrait, headX, headY,
                                        alpha, mark);
                            }
                        });
                return;
            }
        } else {
            final UUID partner = partnerId(minecraft, page.getPartner());
            if (partner != null) {
                final float headX = x + (TabIcons.SIZE - HEAD_SIZE
                        - LostTalesUiCornerMark.OVERHANG_X) / 2.0F;
                final float headY = y + (float)Math.floor((TabIcons.SIZE - HEAD_SIZE
                        - LostTalesUiCornerMark.OVERHANG_Y) / 2.0F);
                final ChatPresence presence = ClientChatPresence.presenceOf(
                        partner, ChatPresenceIdentity.character(
                                ClientChatChannelState.partnerCharacterIdOf(page)));
                LostTalesUiFlatLayers.draw(alpha, x, y, x + TabIcons.SLOT + 1,
                        y + TabIcons.SIZE + LostTalesUiCornerMark.OVERHANG_Y + 1,
                        new LostTalesUiFlatLayers.Layers() {
                            @Override
                            public void draw() {
                                drawPartnerIcon(minecraft, partner, presence,
                                        headX, headY, alpha, mark);
                            }
                        });
                return;
            }
        }
        drawEmojiIcon(minecraft, iconOf(page), x, y, TabIcons.SIZE, alpha, false, mark);
    }

    static void drawChannelEmoji(Minecraft minecraft, ChatChannel channel,
                                 float x, float y, float size, int alpha) {
        drawEmojiIcon(minecraft, iconOf(channel), x, y, size, alpha,
                ClientChatChannelState.isLinkedToDiscord(ConversationPage.of(channel)),
                TabMark.NONE);
    }

    private static void drawEmojiIcon(final Minecraft minecraft,
                                      final ChatEmoji emoji, final float x,
                                      final float y, final float size,
                                      final int alpha, final boolean linked,
                                      final TabMark mark) {
        if (emoji == null) {
            return;
        }
        final LostTalesUiCornerCut cut = mark.cut(x, y, size);
        if (!linked && cut.isNone()) {
            ChatInlineIcons.drawEmoji(minecraft, emoji, x, y, size, alpha);
            return;
        }
        LostTalesUiFlatLayers.Layers layers = new LostTalesUiFlatLayers.Layers() {
            @Override
            public void draw() {
                drawEmojiLayers(minecraft, emoji, x, y, size, alpha, linked,
                        cut);
                mark.draw(x, y, size, alpha);
            }
        };
        if (alpha >= 255 || LostTalesUiFlatLayers.isActive()) {
            layers.draw();
            return;
        }
        LostTalesUiFlatLayers.draw(alpha, x, y,
                x + size + LostTalesUiCornerMark.OVERHANG_X + 1,
                y + size + LostTalesUiCornerMark.OVERHANG_Y + 1, layers);
    }

    static void drawEmojiLayers(Minecraft minecraft, ChatEmoji emoji, float x,
                                float y, float size, int alpha,
                                boolean linked, LostTalesUiCornerCut cut) {
        int shadow = LostTalesUiInk.shadowAlpha(alpha);
        float offset = LostTalesUiInk.SHADOW_OFFSET;
        if (shadow > 0) {
            drawEmojiPieces(minecraft, emoji, x + offset, y + offset, size,
                    shadow, true, linked, cut.moved(offset, offset));
            LostTalesUiFlatLayers.nextLayer();
        }
        drawEmojiPieces(minecraft, emoji, x, y, size, alpha, false, linked,
                cut);
    }

    private static void drawEmojiPieces(final Minecraft minecraft,
                                        final ChatEmoji emoji, final float x,
                                        final float y, final float size,
                                        final int alpha,
                                        final boolean silhouette,
                                        final boolean linked,
                                        LostTalesUiCornerCut cut) {
        final float half = HALF * size / TabIcons.SIZE;
        forEachBand(cut, x, y, size, new Band() {
            @Override
            public void draw(float top, float bottom, float right) {
                ChatEmojiRenderer.drawRegion(minecraft, emoji, x, y, size,
                        alpha, silhouette, 0.0F, top,
                        linked ? Math.min(half, right) : right, bottom);
                if (linked) {
                    ChatEmojiRenderer.drawRegion(minecraft, ChatEmoji.DISCORD,
                            x, y, size, alpha, silhouette, half, top, right,
                            bottom);
                }
            }
        });
    }

    private static void drawItemIcon(final Minecraft minecraft,
                                     final ItemStack item, final float x,
                                     final float y, final int alpha,
                                     final boolean linked,
                                     final TabMark mark) {
        final LostTalesUiCornerCut cut = mark.cut(x, y, TabIcons.SIZE);
        if (!linked && cut.isNone()) {
            LostTalesUiItemIcon.drawFitted(minecraft, item, x, y, TabIcons.SIZE, alpha);
            return;
        }
        int shadow = LostTalesUiInk.shadowAlpha(alpha);
        float offset = LostTalesUiInk.SHADOW_OFFSET;
        if (shadow > 0) {
            drawItemPieces(minecraft, item, x + offset, y + offset, shadow,
                    true, linked, cut.moved(offset, offset));
        }
        drawItemPieces(minecraft, item, x, y, alpha, false, linked, cut);
        mark.draw(x, y, TabIcons.SIZE, alpha);
    }

    private static void drawItemPieces(final Minecraft minecraft,
                                       final ItemStack item, final float x,
                                       final float y, final int alpha,
                                       final boolean silhouette,
                                       final boolean linked,
                                       LostTalesUiCornerCut cut) {
        forEachBand(cut, x, y, TabIcons.SIZE, new Band() {
            @Override
            public void draw(float top, float bottom, float right) {
                float clipTop = top <= 0.0F ? -TabIcons.SIZE : top;
                float clipBottom = bottom >= TabIcons.SIZE ? 2 * TabIcons.SIZE : bottom;
                float clipRight = linked ? Math.min(HALF, right)
                        : right >= TabIcons.SIZE ? 2 * TabIcons.SIZE : right;
                boolean clipped = LostTalesUiClip.beginLocal(
                        minecraft, x - TabIcons.SIZE, y + clipTop, x + clipRight,
                        y + clipBottom);
                if (clipped) {
                    try {
                        LostTalesUiItemIcon.drawFitted(minecraft, item, x, y, TabIcons.SIZE,
                                alpha, silhouette);
                    } finally {
                        LostTalesUiClip.end(true);
                    }
                }
                if (linked) {
                    ChatEmojiRenderer.drawRegion(minecraft, ChatEmoji.DISCORD,
                            x, y, TabIcons.SIZE, alpha, silhouette, HALF, top, right,
                            bottom);
                }
            }
        });
    }

    private interface Band {
        void draw(float top, float bottom, float right);
    }

    private static void forEachBand(LostTalesUiCornerCut cut, float x, float y,
                                    float size, Band band) {
        if (cut.isNone()) {
            band.draw(0.0F, size, size);
            return;
        }
        float first = Math.min(size, cut.bandTop(0) - y);
        if (first > 0.0F) {
            band.draw(0.0F, first, size);
        }
        for (int index = 0; index < cut.bands(); index++) {
            float top = Math.max(0.0F, cut.bandTop(index) - y);
            float bottom = index + 1 < cut.bands()
                    ? Math.min(size, cut.bandTop(index + 1) - y) : size;
            float right = Math.min(size, cut.bandColumn(index) - x);
            if (bottom > top && right > 0.0F) {
                band.draw(top, bottom, right);
            }
        }
    }

    private static void drawNpcIcon(Minecraft minecraft, String portrait,
                                    float headX, float headY, int alpha,
                                    TabMark mark) {
        LostTalesUiCornerCut cut = mark.cut(headX, headY, HEAD_SIZE);
        int shadow = LostTalesUiInk.shadowAlpha(alpha);
        float offset = LostTalesUiInk.SHADOW_OFFSET;
        if (shadow > 0) {
            LostTalesCharacterHeadIconRenderer.beginCorner(
                    cut.moved(offset, offset));
            LostTalesSilhouetteRenderState.begin(
                    LostTalesUiInk.SHADOW);
            try {
                LostTalesCharacterHeadIconRenderer.drawTintedNpcHeadBase(
                        minecraft, portrait, headX + offset, headY + offset,
                        HEAD_SIZE, 1.0F, 1.0F, 1.0F, shadow / 255.0F);
            } finally {
                LostTalesSilhouetteRenderState.end();
                LostTalesCharacterHeadIconRenderer.endCorner();
            }
            LostTalesUiFlatLayers.nextLayer();
        }
        LostTalesCharacterHeadIconRenderer.beginCorner(cut);
        try {
            LostTalesCharacterHeadIconRenderer.drawNpcHead(minecraft, portrait,
                    headX, headY, HEAD_SIZE, 1.0F, alpha / 255.0F);
        } finally {
            LostTalesCharacterHeadIconRenderer.endCorner();
        }
        LostTalesUiFlatLayers.nextLayer();
        mark.draw(headX, headY, HEAD_SIZE, alpha);
    }

    private static void drawPartnerIcon(Minecraft minecraft, UUID partner,
                                        ChatPresence presence, float headX,
                                        float headY, int alpha,
                                        TabMark mark) {
        LostTalesUiCornerCut cut = mark.isNone()
                ? ChatPresenceMark.cutFor(headX, headY, HEAD_SIZE)
                : mark.cut(headX, headY, HEAD_SIZE);
        int shadow = LostTalesUiInk.shadowAlpha(alpha);
        float offset = LostTalesUiInk.SHADOW_OFFSET;
        if (shadow > 0) {
            LostTalesCharacterHeadIconRenderer.beginCorner(
                    cut.moved(offset, offset));
            LostTalesSilhouetteRenderState.begin(
                    LostTalesUiInk.SHADOW);
            try {
                LostTalesCharacterHeadIconRenderer.drawTintedAccountHeadBase(
                        minecraft, partner, headX + offset, headY + offset,
                        HEAD_SIZE, 1.0F, 1.0F, 1.0F, shadow / 255.0F);
            } finally {
                LostTalesSilhouetteRenderState.end();
                LostTalesCharacterHeadIconRenderer.endCorner();
            }
            LostTalesUiFlatLayers.nextLayer();
        }
        LostTalesCharacterHeadIconRenderer.beginCorner(cut);
        try {
            LostTalesCharacterHeadIconRenderer.drawAccountHead(minecraft,
                    partner, headX, headY, HEAD_SIZE, 1.0F, alpha / 255.0F);
        } finally {
            LostTalesCharacterHeadIconRenderer.endCorner();
        }
        LostTalesUiFlatLayers.nextLayer();
        if (mark.isNone()) {
            ChatPresenceMark.draw(headX, headY, HEAD_SIZE, presence, alpha);
        } else {
            mark.draw(headX, headY, HEAD_SIZE, alpha);
        }
    }

    static UUID partnerId(Minecraft minecraft, String name) {
        if (name == null || name.length() == 0) {
            return null;
        }
        if (minecraft.theWorld != null
                && minecraft.theWorld.playerEntities != null) {
            for (Object value : minecraft.theWorld.playerEntities) {
                if (value instanceof EntityPlayer && name.equalsIgnoreCase(
                        ((EntityPlayer)value).getCommandSenderName())) {
                    return ((EntityPlayer)value).getUniqueID();
                }
            }
        }
        for (CharacterAppearance appearance
                : ClientCharacterAppearanceCache.snapshot().values()) {
            if (appearance != null
                    && (name.equalsIgnoreCase(appearance.getAccountName())
                            || (appearance.hasCharacter()
                                    && name.equalsIgnoreCase(appearance.getCharacterName())))) {
                return appearance.getPlayerId();
            }
        }
        return null;
    }

    public static ChatEmoji iconOf(ConversationPage page) {
        if (page == null) {
            return null;
        }
        if (page.isNpc()) {
            return ChatEmoji.GRINNING;
        }
        if (page.isWhisper()) {
            return ChatEmoji.BLUSH;
        }
        return iconOf(page.getChannel());
    }

    public static ChatEmoji iconOf(ChatChannel channel) {
        if (channel == null) {
            return null;
        }
        ChatChannelIconSpec chosen = chosen(channel);
        if (chosen != null
                && chosen.getKind() == ChatChannelIconSpec.Kind.EMOJI) {
            ChatEmoji named = ChatEmoji.fromName(chosen.getName());
            if (named != null) {
                return named;
            }
        }
        if (channel == ChatChannel.GLOBAL) {
            return ChatEmoji.SLIGHT_SMILE;
        }
        if (channel == ChatChannel.PROXIMITY) {
            return ChatEmoji.SMILEY;
        }
        if (channel == ChatChannel.FACTION) {
            return ChatEmoji.SMIRK;
        }
        if (channel == ChatChannel.OOC) {
            return ChatEmoji.BLUE_HEART;
        }
        if (channel == ChatChannel.FELLOWSHIP) {
            return ChatEmoji.JOY;
        }
        if (channel == ChatChannel.OPERATOR) {
            return ChatEmoji.EXPRESSIONLESS;
        }
        if (channel == ChatChannel.CONSOLE
                || channel == ChatChannel.SERVER_LOG) {
            return ChatEmoji.CONSOLE;
        }
        if (channel == ChatChannel.WHISPER) {
            return ChatEmoji.BLUSH;
        }
        return PLAIN_FACE;
    }
}
