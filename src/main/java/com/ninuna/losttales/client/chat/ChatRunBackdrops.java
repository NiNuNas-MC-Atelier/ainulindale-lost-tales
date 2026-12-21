package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.event.ClickEvent;
import net.minecraft.event.HoverEvent;
import net.minecraft.util.IChatComponent;

final class ChatRunBackdrops {
    static final int PAD = 2;
    static final int TOP = -2;
    static final int BOTTOM = LostTalesUiInk.CAP_HEIGHT + 2;
    static final int PLAYER_RGB = LostTalesColors.rgb(LostTalesColors.SLATE_BLUE);
    static final float OPACITY = 2.0F / 3.0F;

    enum Kind { NONE, PLAYER, ROLE, LINK, SHARE, ACHIEVEMENT }

    private static final class Pill {
        final int left;
        final int firstWord;
        final int rgb;
        final float lit;
        int right;
        int lastWord;

        Pill(int left, int firstWord, int rgb, float lit) {
            this.left = left;
            this.firstWord = firstWord;
            this.lastWord = firstWord;
            this.rgb = rgb;
            this.lit = lit;
        }
    }

    private ChatRunBackdrops() {}

    static Kind kindOf(IChatComponent part) {
        if (part == null || part.getChatStyle() == null
                || part.getChatStyle().getObfuscated()) {
            return Kind.NONE;
        }
        ChatMentionMarker.Data mention = ChatMentionMarker.decode(part);
        if (mention != null) {
            return mention.isRole() ? Kind.ROLE : Kind.PLAYER;
        }
        if (ChatChannelLinkMarker.isMarker(part)) {
            return Kind.LINK;
        }
        if (ChatShowcaseMarker.decode(part) != null) {
            return Kind.SHARE;
        }
        return ChatInteractions.isAchievement(part) ? Kind.ACHIEVEMENT : Kind.NONE;
    }

    static int padBefore(IChatComponent part) {
        Kind kind = kindOf(part);
        return kind != Kind.NONE && opens(kind, part, textOf(part)) ? PAD : 0;
    }

    static int padAfter(IChatComponent part) {
        Kind kind = kindOf(part);
        return kind != Kind.NONE && closes(kind, part, textOf(part)) ? PAD : 0;
    }

    static int pads(IChatComponent part) {
        return pads(part, part.getUnformattedTextForChat());
    }

    static int pads(IChatComponent part, String text) {
        Kind kind = kindOf(part);
        if (kind == Kind.NONE) {
            return 0;
        }
        String plain = LostTalesChatVisualStyle.removeColorCodes(text);
        return (opens(kind, part, plain) ? PAD : 0)
                + (closes(kind, part, plain) ? PAD : 0);
    }

    private static boolean opens(Kind kind, IChatComponent part, String text) {
        switch (kind) {
            case PLAYER:
            case ROLE:
                return true;
            case LINK:
                return !ChatChannelLinkMarker.linksMessage(part)
                        || (!ChatChannelLinkMarker.ICON_SLOT.equals(text)
                                && !ChatChannelLinkMarker.MESSAGE_SEPARATOR.equals(text));
            case SHARE:
                return ChatShowcaseMarker.decode(part).icon;
            case ACHIEVEMENT:
                return true;
            default:
                return false;
        }
    }

    private static boolean closes(Kind kind, IChatComponent part, String text) {
        switch (kind) {
            case PLAYER:
            case ROLE:
                return true;
            case LINK:
                return !ChatChannelLinkMarker.linksMessage(part)
                        || ChatChannelLinkMarker.ICON_SLOT.equals(text);
            case SHARE:
                return !ChatShowcaseMarker.decode(part).icon;
            case ACHIEVEMENT:
                return true;
            default:
                return false;
        }
    }

    private static String textOf(IChatComponent part) {
        return LostTalesChatVisualStyle.removeColorCodes(part.getUnformattedTextForChat());
    }

    static int backdropRgb(IChatComponent part, int wordsRgb, int surfaceRgb,
                           boolean colours) {
        if (colours && kindOf(part) == Kind.PLAYER) {
            return PLAYER_RGB;
        }
        return LostTalesColors.darkestShade(colours ? wordsRgb
                : LostTalesUiInk.IVORY, surfaceRgb);
    }

    static String keyOf(IChatComponent part) {
        ChatShowcaseMarker.Data share = ChatShowcaseMarker.decode(part);
        if (share != null) {
            return "share:" + share.kind + ":" + share.showcaseId;
        }
        if (ChatInteractions.isAchievement(part)) {
            HoverEvent hover = part.getChatStyle().getChatHoverEvent();
            return "achievement:" + (hover.getValue() == null ? ""
                    : hover.getValue().getUnformattedText());
        }
        ClickEvent click = part.getChatStyle().getChatClickEvent();
        return click == null || click.getValue() == null ? "" : click.getValue();
    }

    static float litShare(int chatLineId, IChatComponent part) {
        IChatComponent hovered = LostTalesChatPresentation.hoveredComponent();
        String key = keyOf(part);
        boolean lit = chatLineId != 0 && hovered != null
                && LostTalesChatPresentation.isHoveredLine(chatLineId)
                && kindOf(hovered) != Kind.NONE && key.equals(keyOf(hovered));
        return LostTalesChatPresentation.backdropHoverFade(chatLineId, key, lit);
    }

    static int wordsRgb(int rgb, float lit) {
        return lit <= 0.0F ? rgb
                : LostTalesUiInk.blend(rgb, LostTalesUiInk.IVORY, lit);
    }

    static void draw(FontRenderer font, IChatComponent row, int chatLineId,
                     int surfaceRgb, int wordsAlpha, boolean chatOpen,
                     ChatRowMotion motion) {
        if (font == null || row == null || wordsAlpha <= 0) {
            return;
        }
        boolean colours = LostTalesChatVisualStyle.chatColoursEnabled();
        int words = motion == null ? 0 : LostTalesChatVisualStyle.countWords(row, chatOpen);
        int word = 0;
        int cursor = 0;
        Pill pill = null;
        for (Object value : row) {
            if (!(value instanceof IChatComponent)) {
                continue;
            }
            IChatComponent part = (IChatComponent)value;
            if (ChatPrefixMarker.isHidden(part, chatOpen)) {
                continue;
            }
            ChatLayoutMarker.Data layout = ChatLayoutMarker.decode(part);
            if (layout != null) {
                cursor += layout.indent(chatOpen);
                continue;
            }
            if (ChatStampMarker.isMarker(part) || ChatReactionMarker.isAddButton(part)) {
                pill = finish(pill, wordsAlpha, motion, words);
                cursor += ChatInlineIcons.declaredWidth(part);
                continue;
            }
            ChatReactionMarker.Data reaction = ChatReactionMarker.decode(part);
            if (reaction != null) {
                pill = finish(pill, wordsAlpha, motion, words);
                cursor += reaction.width;
                continue;
            }
            int before = padBefore(part);
            int after = padAfter(part);
            int width = LostTalesChatVisualStyle.partWidth(font, part, chatOpen)
                    - before - after;
            int firstWord = word;
            if (motion != null) {
                word += LostTalesChatVisualStyle.wordsIn(part);
            }
            if (kindOf(part) == Kind.NONE) {
                pill = finish(pill, wordsAlpha, motion, words);
            } else {
                if (pill == null || before > 0) {
                    pill = finish(pill, wordsAlpha, motion, words);
                    int wordsRgb = LostTalesChatVisualStyle.runRgb(part);
                    pill = new Pill(cursor + before - PAD, firstWord,
                            backdropRgb(part, wordsRgb, surfaceRgb, colours),
                            litShare(chatLineId, part));
                }
                int ink = LostTalesChatVisualStyle.drawsSlot(part) ? width
                        : width - LostTalesChatVisualStyle.trailingSpaceWidth(font,
                                part.getUnformattedTextForChat()) - 1;
                pill.right = cursor + before + ink + PAD;
                pill.lastWord = Math.max(pill.firstWord, word - 1);
                if (after > 0) {
                    pill = finish(pill, wordsAlpha, motion, words);
                }
            }
            cursor += before + width + after;
        }
        finish(pill, wordsAlpha, motion, words);
    }

    private static Pill finish(Pill pill, int wordsAlpha, ChatRowMotion motion,
                               int words) {
        if (pill == null || pill.right <= pill.left) {
            return null;
        }
        float left = pill.left;
        float right = pill.right;
        if (motion != null) {
            left += motion.wordX(pill.firstWord, words);
            right += motion.wordX(pill.lastWord, words);
        }
        fill(left, TOP, right, BOTTOM, LostTalesUiInk.blend(pill.rgb,
                LostTalesChatVisualStyle.lighterShadeOf(pill.rgb), pill.lit),
                wordsAlpha);
        return null;
    }

    static void fill(float left, float top, float right, float bottom,
                     int rgb, int wordsAlpha) {
        int alpha = Math.round(Math.max(0, Math.min(255, wordsAlpha)) * OPACITY);
        if (right - left < 2.0F || bottom - top < 2.0F || alpha <= 0) {
            return;
        }
        Tessellator tessellator = LostTalesUiInk.beginQuads(false);
        tessellator.setColorRGBA_I(rgb & 0xFFFFFF, alpha);
        quad(tessellator, left + 1.0F, top, right - 1.0F, bottom);
        quad(tessellator, left, top + 1.0F, left + 1.0F, bottom - 1.0F);
        quad(tessellator, right - 1.0F, top + 1.0F, right, bottom - 1.0F);
        LostTalesUiInk.endQuads(tessellator, false);
    }

    private static void quad(Tessellator tessellator, float left, float top,
                             float right, float bottom) {
        tessellator.addVertex(left, bottom, 0.0D);
        tessellator.addVertex(right, bottom, 0.0D);
        tessellator.addVertex(right, top, 0.0D);
        tessellator.addVertex(left, top, 0.0D);
    }
}
