package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatSpeechRange;
import com.ninuna.losttales.chat.emoji.ChatEmojiParser;
import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.core.LostTalesClassTransformer;
import com.ninuna.losttales.gui.style.LostTalesUiFading;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiTheme;
import java.util.Collections;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import org.lwjgl.opengl.GL11;

// Drawn in the entity's render pass like a nameplate, so it lands over the head whatever the camera
// does.
@SideOnly(Side.CLIENT)
public final class LostTalesSpeechBubbleRenderer {
    // LOTR's speech scale.
    private static final float BUBBLE_SCALE = 0.015F;
    // LOTR's wrap width, in font pixels.
    private static final int MAX_WIDTH = 150;
    private static final double BUBBLE_Y_OFFSET = 0.5D;
    private static final double UNSTATED_RANGE = 48.0D;
    private static final int MAX_ROWS = 4;
    private static final String BOLD = "\u00a7l";
    private static final int ROW_STRIDE = 10;
    private static final int NAME_GAP = 4;
    private static final String ITALIC = "§o";
    private static final int PADDING_X = 3;
    private static final int PADDING_Y = 1;
    private static final float EMOJI_SIZE = 8.0F;
    private static final int EMOJI_ADVANCE = 9;
    private static final int BACKDROP_ALPHA =
            WindowStyle.SURFACE_ALPHA;
    // The alignment is an effect with its own position, so it's lifted for everyone by enough to
    // clear the tallest speech.
    private static final double ALIGNMENT_LIFT = BUBBLE_Y_OFFSET
            + (MAX_ROWS + 1) * (ROW_STRIDE + NAME_GAP) * BUBBLE_SCALE + 0.15D;

    private LostTalesSpeechBubbleRenderer() {}

    // Coremod hook in the alignment effect's renderer.
    public static double liftAlignment(double y) {
        return LostTalesConfig.showChatSpeechBubbles
                ? y + ALIGNMENT_LIFT : y;
    }

    // Coremod hook in vanilla's label draw. Hides the account name while speech over the head
    // already shows the character's name.
    public static boolean hidesNameplate(EntityLivingBase speaker) {
        try {
            if (!LostTalesConfig.showChatSpeechBubbles
                    || !(speaker instanceof EntityPlayer)
                    || speaker == Minecraft.getMinecraft().thePlayer
                    || ChatSpeechBubbles.isEmpty()) {
                return false;
            }
            ChatSpeechBubbles.Speech speech = ChatSpeechBubbles.speechOf(
                    speaker.getUniqueID(), System.nanoTime());
            return speech != null && speech.name.length() > 0;
        } catch (Throwable ignored) {
            // Vanilla drawing its own name is always safe.
            return false;
        }
    }

    private static double bubbleRange(ChatSpeechRange range) {
        int radius = ClientChatChannelState.rangeBlocks(range);
        return radius > 0 ? radius : UNSTATED_RANGE;
    }

    public static void render(EntityLivingBase speaker, double x, double y,
                              double z) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (!LostTalesConfig.showChatSpeechBubbles || speaker == null
                || minecraft == null || minecraft.fontRenderer == null
                || minecraft.currentScreen instanceof GuiChat
                || speaker.isInvisible()
                || (ChatSpeechBubbles.isEmpty() && !typingShown())) {
            return;
        }
        double range = bubbleRange(ChatSpeechRange.SHOUT);
        double distanceSquared = minecraft.thePlayer != null
                ? speaker.getDistanceSqToEntity(minecraft.thePlayer)
                : x * x + y * y + z * z;
        if (distanceSquared > range * range) {
            return;
        }
        // If the coremod didn't take over LOTR's pass, stay out of the way. Two sets of words over
        // one head would be worse.
        if (!(speaker instanceof EntityPlayer)
                && !Boolean.getBoolean(LostTalesClassTransformer
                        .NPC_SPEECH_RENDER_ACTIVE_PROPERTY)) {
            return;
        }
        long now = System.nanoTime();
        ChatSpeechBubbles.Speech speech =
                ChatSpeechBubbles.speechOf(speaker.getUniqueID(), now);
        List<Row> rows = speech == null ? new ArrayList<Row>(1)
                : layOut(minecraft.fontRenderer, speech, now, distanceSquared);
        if (typingShown() && isTyping(speaker, now)) {
            rows.add(Row.dots());
        }
        if (rows.isEmpty()) {
            return;
        }

        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_DEPTH_BUFFER_BIT);
        GL11.glPushMatrix();
        try {
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            RenderManager renderManager = RenderManager.instance;
            GL11.glTranslated(x, y + speaker.height + BUBBLE_Y_OFFSET, z);
            GL11.glNormal3f(0.0F, 1.0F, 0.0F);
            GL11.glRotatef(-renderManager.playerViewY, 0.0F, 1.0F, 0.0F);
            GL11.glRotatef(renderManager.playerViewX, 1.0F, 0.0F, 0.0F);
            GL11.glScalef(-BUBBLE_SCALE, -BUBBLE_SCALE, BUBBLE_SCALE);
            draw(minecraft, minecraft.fontRenderer, rows, now);
        } finally {
            GL11.glPopMatrix();
            GL11.glDepthMask(true);
            GL11.glPopAttrib();
        }
    }

    // The name goes with the newest line, otherwise it would fade with the first and come back with
    // the second.
    private static List<Row> layOut(FontRenderer font,
                                    ChatSpeechBubbles.Speech speech,
                                    long nowNanos, double distanceSquared) {
        List<ChatSpeechBubbles.Line> lines = speech.lines;
        List<Row> rows = new ArrayList<Row>(MAX_ROWS + 1);
        float newest = 0.0F;
        for (int index = 0; index < lines.size(); index++) {
            ChatSpeechBubbles.Line line = lines.get(index);
            float opacity = line.opacity(nowNanos);
            double reach = bubbleRange(line.range);
            if (opacity <= 0.0F || distanceSquared > reach * reach) {
                continue;
            }
            boolean bold = line.range == ChatSpeechRange.SHOUT;
            if (line.action) {
                addActionRows(font, rows, speech, line, opacity, bold);
                continue;
            }
            newest = Math.max(newest, opacity);
            boolean italic = line.range == ChatSpeechRange.WHISPER;
            addWordRows(font, rows, wrap(font, format(italic, bold) + line.text),
                    line.cut, opacity, italic, bold);
        }
        while (rows.size() > MAX_ROWS) {
            rows.remove(0);
        }
        if (!rows.isEmpty() && speech.name.length() > 0 && newest > 0.0F) {
            rows.add(0, Row.of(font, speech.name, newest, speech.nameColor,
                    NAME_GAP));
        }
        return rows;
    }

    private static void addActionRows(FontRenderer font, List<Row> rows,
                                      ChatSpeechBubbles.Speech speech,
                                      ChatSpeechBubbles.Line line,
                                      float opacity, boolean bold) {
        String lead = ITALIC + speech.name;
        String format = format(true, bold);
        List<?> raw = font.listFormattedStringToWidth(
                lead + " " + format + line.text, MAX_WIDTH);
        List<String> wrapped = new ArrayList<String>(raw.size());
        for (Object row : raw) {
            wrapped.add(LostTalesChatVisualStyle.removeColorCodes(
                    String.valueOf(row)));
        }
        if (wrapped.isEmpty()) {
            return;
        }
        String first = String.valueOf(raw.get(0));
        if (speech.name.length() > 0 && first.startsWith(lead)) {
            List<String> rest = new ArrayList<String>(wrapped);
            rest.set(0, LostTalesChatVisualStyle.removeColorCodes(
                    first.substring(lead.length())));
            boolean fades = line.cut && rest.size() == 1;
            rows.add(Row.led(font, lead, speech.nameColor, rest.get(0),
                    opacity, LostTalesUiInk.IVORY, bold, fades));
            rest.remove(0);
            addWordRows(font, rows, rest, line.cut, opacity, true, bold);
            return;
        }
        addWordRows(font, rows, wrapped, line.cut, opacity, true, bold);
    }

    private static String format(boolean italic, boolean bold) {
        return (italic ? ITALIC : "") + (bold ? BOLD : "");
    }

    private static List<String> wrap(FontRenderer font, String text) {
        List<?> wrapped = font.listFormattedStringToWidth(text, MAX_WIDTH);
        List<String> rows = new ArrayList<String>(wrapped.size());
        for (Object row : wrapped) {
            rows.add(LostTalesChatVisualStyle.removeColorCodes(
                    String.valueOf(row)));
        }
        return rows;
    }

    private static void addWordRows(FontRenderer font, List<Row> rows,
                                    List<String> wrapped, boolean cut,
                                    float opacity, boolean italic,
                                    boolean bold) {
        int kept = Math.min(wrapped.size(), MAX_ROWS);
        for (int part = 0; part < kept; part++) {
            boolean last = part == kept - 1;
            String text = wrapped.get(part);
            boolean fades = last && (cut || wrapped.size() > MAX_ROWS);
            if (last && wrapped.size() > MAX_ROWS) {
                StringBuilder rest = new StringBuilder(text);
                for (int more = part + 1; more < wrapped.size(); more++) {
                    rest.append(' ').append(wrapped.get(more));
                }
                text = rest.toString();
            }
            rows.add(Row.of(font, text, opacity, LostTalesUiInk.IVORY, 0,
                    italic, bold, fades));
        }
    }

    private static void draw(Minecraft minecraft, FontRenderer font,
                             List<Row> rows, long nowNanos) {
        int height = 0;
        for (int index = 0; index < rows.size(); index++) {
            height += ROW_STRIDE + rows.get(index).gapBelow;
        }
        int y = -height;
        for (int index = 0; index < rows.size(); index++) {
            Row row = rows.get(index);
            int alpha = Math.round(255.0F * row.opacity);
            // FontRenderer treats an alpha under four as opaque, so a line at the end of its fade
            // would flash. Nothing is drawn there.
            if (alpha >= LostTalesUiInk.MIN_VISIBLE_ALPHA) {
                int half = row.width / 2;
                drawBackdrop(-half - PADDING_X, y - PADDING_Y,
                        half + PADDING_X, y + ROW_STRIDE - 1 - PADDING_Y,
                        row.opacity);
                if (row.dots) {
                    drawDots(-half, y, alpha, nowNanos);
                } else if (row.fades) {
                    drawFadingRow(minecraft, font, row, -half, y, alpha);
                } else {
                    drawRow(minecraft, font, row, -half, y, alpha);
                }
            }
            y += ROW_STRIDE + row.gapBelow;
        }
    }

    private static void drawRow(Minecraft minecraft, FontRenderer font,
                                Row row, int left, int y, int alpha) {
        int x = left;
        if (row.lead.length() > 0) {
            x += drawRun(font, row.lead, x, y, row.leadRgb, alpha);
        }
        for (int index = 0; index < row.parts.size(); index++) {
            ChatEmojiParser.Segment part = row.parts.get(index);
            if (part.isEmoji()) {
                ChatInlineIcons.drawEmoji(minecraft, part.getEmoji(), x,
                        y - 1.0F, EMOJI_SIZE, alpha);
                x += EMOJI_ADVANCE;
                continue;
            }
            x += drawRun(font, row.textOf(part), x, y, row.rgb, alpha);
        }
    }

    private static void drawFadingRow(Minecraft minecraft, FontRenderer font,
                                      Row row, int left, int y, int alpha) {
        float room = row.width;
        float depth = LostTalesUiFading.sideFadeDepth(room);
        int x = left;
        int end = left + row.width;
        if (row.lead.length() > 0) {
            x += drawRun(font, row.lead, x, y, row.leadRgb, alpha);
        }
        for (int index = 0; index < row.parts.size(); index++) {
            ChatEmojiParser.Segment part = row.parts.get(index);
            if (part.isEmoji()) {
                if (x + EMOJI_ADVANCE > end) {
                    return;
                }
                int share = Math.round(alpha * fadeShare(end - x
                        - EMOJI_ADVANCE / 2.0F, depth));
                if (share >= LostTalesUiInk.MIN_VISIBLE_ALPHA) {
                    ChatInlineIcons.drawEmoji(minecraft, part.getEmoji(), x,
                            y - 1.0F, EMOJI_SIZE, share);
                }
                x += EMOJI_ADVANCE;
                continue;
            }
            String text = part.getText();
            for (int at = 0; at < text.length(); at++) {
                String glyph = row.format + text.charAt(at);
                int advance = font.getStringWidth(glyph);
                if (x + advance > end) {
                    return;
                }
                int share = Math.round(alpha * fadeShare(end - x
                        - advance / 2.0F, depth));
                if (share >= LostTalesUiInk.MIN_VISIBLE_ALPHA) {
                    drawRun(font, glyph, x, y, row.rgb, share);
                }
                x += advance;
            }
        }
    }

    static float fadeShare(float fromEnd, float depth) {
        if (!(depth > 0.0F)) {
            return 1.0F;
        }
        return Math.max(0.0F, Math.min(1.0F, fromEnd / depth));
    }

    private static int drawRun(FontRenderer font, String text, int x, int y,
                               int rgb, int alpha) {
        int shadowAlpha = LostTalesUiInk.shadowAlpha(alpha);
        if (shadowAlpha >= LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            font.drawString(text,
                    x + LostTalesUiInk.SHADOW_OFFSET,
                    y + LostTalesUiInk.SHADOW_OFFSET,
                    LostTalesUiInk.argb(LostTalesUiInk.SHADOW, shadowAlpha));
        }
        font.drawString(text, x, y, LostTalesUiInk.argb(rgb, alpha));
        return font.getStringWidth(text);
    }

    private static boolean typingShown() {
        return LostTalesConfig.showChatTypingIndicators
                && ClientChatTypingState.anyTypingNearby(System.nanoTime());
    }

    private static boolean isTyping(EntityLivingBase speaker, long nowNanos) {
        return speaker instanceof EntityPlayer
                && ClientChatTypingState.isTypingNearby(speaker.getUniqueID(),
                        nowNanos);
    }

    private static final int DOTS_TOP = 2;

    private static void drawDots(int left, int y, int alpha, long nowNanos) {
        int top = y + DOTS_TOP;
        for (int index = 0; index < ChatTypingDots.COUNT; index++) {
            int x = left + index * (ChatTypingDots.DOT_SIZE + ChatTypingDots.GAP);
            int dotAlpha = Math.round(alpha * ChatTypingDots.opacity(index, nowNanos));
            int shadowAlpha = LostTalesUiInk.shadowAlpha(dotAlpha);
            if (shadowAlpha >= LostTalesUiInk.MIN_VISIBLE_ALPHA) {
                fillQuad(x + LostTalesUiInk.SHADOW_OFFSET,
                        top + LostTalesUiInk.SHADOW_OFFSET,
                        x + ChatTypingDots.DOT_SIZE + LostTalesUiInk.SHADOW_OFFSET,
                        top + ChatTypingDots.DOT_SIZE + LostTalesUiInk.SHADOW_OFFSET,
                        LostTalesUiInk.SHADOW, shadowAlpha);
            }
            fillQuad(x, top, x + ChatTypingDots.DOT_SIZE, top + ChatTypingDots.DOT_SIZE,
                    LostTalesUiInk.IVORY, dotAlpha);
        }
    }

    private static void drawBackdrop(float left, float top, float right,
                                     float bottom, float opacity) {
        fillQuad(left, top, right, bottom, LostTalesUiTheme.primaryRgb(),
                Math.round(BACKDROP_ALPHA * opacity));
    }

    private static void fillQuad(float left, float top, float right, float bottom,
                                 int rgb, int alpha) {
        if (alpha <= 0) {
            return;
        }
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        tessellator.setColorRGBA_I(rgb, alpha);
        tessellator.addVertex(left, bottom, 0.0D);
        tessellator.addVertex(right, bottom, 0.0D);
        tessellator.addVertex(right, top, 0.0D);
        tessellator.addVertex(left, top, 0.0D);
        tessellator.draw();
        GL11.glEnable(GL11.GL_TEXTURE_2D);
    }

    private static final class Row {
        private final List<ChatEmojiParser.Segment> parts;
        private final int width;
        private final float opacity;
        private final int rgb;
        private final int gapBelow;
        private final boolean dots;
        private final String format;
        private final String lead;
        private final int leadRgb;
        private final boolean fades;

        private Row(List<ChatEmojiParser.Segment> parts, int width,
                    float opacity, int rgb, int gapBelow, boolean dots,
                    String format, String lead, int leadRgb, boolean fades) {
            this.parts = parts;
            this.width = width;
            this.opacity = opacity;
            this.rgb = rgb;
            this.gapBelow = gapBelow;
            this.dots = dots;
            this.format = format;
            this.lead = lead;
            this.leadRgb = leadRgb;
            this.fades = fades;
        }

        static Row dots() {
            return new Row(Collections.<ChatEmojiParser.Segment>emptyList(),
                    ChatTypingDots.WIDTH, 1.0F, LostTalesUiInk.IVORY, 0,
                    true, "", "", 0, false);
        }

        static Row of(FontRenderer font, String text, float opacity,
                      int rgb, int gapBelow) {
            return build(font, "", 0, text, opacity, rgb, gapBelow, "", false);
        }

        static Row of(FontRenderer font, String text, float opacity,
                      int rgb, int gapBelow, boolean italic, boolean bold,
                      boolean fades) {
            return build(font, "", 0, text, opacity, rgb, gapBelow,
                    format(italic, bold), fades);
        }

        static Row led(FontRenderer font, String lead, int leadRgb,
                       String rest, float opacity, int rgb, boolean bold,
                       boolean fades) {
            return build(font, lead, leadRgb, rest, opacity, rgb, 0,
                    format(true, bold), fades);
        }

        private static Row build(FontRenderer font, String lead, int leadRgb,
                                 String text, float opacity, int rgb,
                                 int gapBelow, String format, boolean fades) {
            List<ChatEmojiParser.Segment> parts = ChatEmojiParser.split(text);
            int width = font.getStringWidth(lead);
            for (int index = 0; index < parts.size(); index++) {
                ChatEmojiParser.Segment part = parts.get(index);
                width += part.isEmoji() ? EMOJI_ADVANCE
                        : font.getStringWidth(format + part.getText());
            }
            if (fades) {
                width = Math.min(width, MAX_WIDTH);
            }
            return new Row(parts, width, opacity, rgb, gapBelow, false,
                    format, lead, leadRgb, fades);
        }

        String textOf(ChatEmojiParser.Segment part) {
            return this.format + part.getText();
        }
    }
}
