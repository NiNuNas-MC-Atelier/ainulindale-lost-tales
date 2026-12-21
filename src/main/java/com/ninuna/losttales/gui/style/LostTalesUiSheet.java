package com.ninuna.losttales.gui.style;

import com.ninuna.losttales.client.render.LostTalesSilhouetteRenderState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

public enum LostTalesUiSheet {
    EMOJI(0, 0, 10, 10),
    EMOJI_HOVER(11, 0, 10, 10),
    ITEM(22, 0, 10, 10),
    ITEM_HOVER(32, 0, 10, 10),
    MAP_MARKER(43, 0, 10, 10),
    MAP_MARKER_HOVER(54, 0, 10, 10),
    QUEST(65, 0, 10, 10),
    QUEST_HOVER(76, 0, 10, 10),
    SEND(87, 0, 10, 10),
    SEND_HOVER(98, 0, 10, 10),
    PLUS(0, 11, 5, 5),
    PLUS_ADD(6, 11, 5, 5),
    PLUS_LIT(12, 11, 5, 5),
    MINUS(18, 13, 5, 1),
    MINUS_LIT(30, 13, 5, 1),
    CLOSE(36, 11, 5, 5),
    CLOSE_HOVER(42, 11, 5, 5),
    COG(48, 11, 5, 5),
    COG_HOVER(54, 11, 5, 5),
    HEART(60, 11, 5, 5),
    HEART_FAVORITE(66, 11, 5, 5),
    COPY_LINK(72, 11, 7, 5),
    COPY_LINK_HOVER(80, 11, 7, 5),
    AREA(88, 11, 4, 5),
    AREA_HOVER(93, 11, 4, 5),
    // Presence marks: green sphere Online, honey crescent Away, crimson barred disc Do Not Disturb,
    // muted ring Offline (and Invisible to others). The ivory sphere is the lit look under the
    // pointer and the unread mark on tabs.
    PRESENCE_SELECTED(0, 17, 5, 5),
    PRESENCE_OFFLINE(6, 17, 5, 5),
    PRESENCE_ONLINE(12, 17, 5, 5),
    PRESENCE_AWAY(18, 17, 5, 5),
    PRESENCE_BUSY(24, 17, 5, 5),
    MEMBERS(30, 17, 7, 5),
    MEMBERS_HOVER(38, 17, 7, 5),
    FULLSCREEN_EXIT(46, 17, 5, 5),
    FULLSCREEN_EXIT_HOVER(52, 17, 5, 5),
    FULLSCREEN(58, 17, 5, 5),
    FULLSCREEN_HOVER(64, 17, 5, 5),
    DRAFT(70, 17, 4, 5),
    DRAFT_HOVER(75, 17, 4, 5),
    QUESTION(80, 17, 3, 5),
    QUESTION_LIT(84, 17, 3, 5),
    PIN(88, 17, 3, 5),
    PIN_LIT(92, 17, 3, 5),
    MORE(96, 17, 8, 2),
    MORE_HOVER(96, 20, 8, 2),
    COPY(0, 23, 4, 5),
    COPY_HOVER(5, 23, 4, 5),
    REPLY(10, 23, 4, 5),
    REPLY_HOVER(15, 23, 4, 5),
    FORWARD(20, 23, 4, 5),
    FORWARD_HOVER(25, 23, 4, 5),
    EXCLAMATION(30, 23, 1, 5),
    EXCLAMATION_REPORT(32, 23, 1, 5),
    EXCLAMATION_LIT(34, 23, 1, 5),
    TOGGLE_1(36, 23, 3, 5),
    TOGGLE_2(40, 23, 2, 5),
    TOGGLE_3(43, 23, 1, 5),
    TOGGLE_4(45, 23, 2, 5),
    TOGGLE_5(48, 23, 3, 5),
    TOGGLE_1_HOVER(52, 23, 3, 5),
    TOGGLE_2_HOVER(56, 23, 2, 5),
    TOGGLE_3_HOVER(59, 23, 1, 5),
    TOGGLE_4_HOVER(61, 23, 2, 5),
    TOGGLE_5_HOVER(64, 23, 3, 5),
    BELL(68, 23, 5, 5),
    BELL_EVERYTHING(74, 23, 5, 5),
    BELL_NOTHING(80, 23, 5, 5),
    BELL_LIT(86, 23, 5, 5),
    TRASH(92, 23, 5, 5),
    TRASH_LIT(98, 23, 5, 5),
    FEED(0, 29, 6, 5),
    FEED_EVERYTHING(7, 29, 6, 5),
    FEED_NOTHING(14, 29, 6, 5),
    FEED_LIT(21, 29, 6, 5),
    SPLIT(28, 29, 7, 5),
    SPLIT_LIT(36, 29, 7, 5),
    RESET(44, 29, 7, 5),
    RESET_DISCARD(52, 29, 7, 5),
    RESET_LIT(60, 29, 7, 5),
    INBOX(75, 29, 6, 5),
    INBOX_LIT(82, 29, 6, 5),
    COPY_ID(89, 29, 6, 5),
    COPY_ID_LIT(96, 29, 6, 5),
    GRIP(0, 35, 6, 8),
    GRIP_HOVER(7, 35, 6, 8),
    SEARCH(14, 35, 8, 8),
    SEARCH_HOVER(23, 35, 8, 8),
    SPEECH_BUBBLE(32, 36, 9, 6),
    SPEECH_BUBBLE_HOVER(42, 36, 9, 6),
    COUNT_LEFT(52, 36, 1, 5),
    COUNT_MORE(54, 35, 4, 7),
    COUNT_0(59, 35, 4, 7),
    COUNT_1(64, 35, 4, 7),
    COUNT_2(69, 35, 4, 7),
    COUNT_3(74, 35, 4, 7),
    COUNT_4(79, 35, 4, 7),
    COUNT_5(84, 35, 4, 7),
    COUNT_6(89, 35, 4, 7),
    COUNT_7(94, 35, 4, 7),
    COUNT_8(99, 35, 4, 7),
    COUNT_9(104, 35, 4, 7),
    TAB_LEFT(0, 75, 4, 19),
    TAB_RIGHT(5, 75, 4, 19),
    TAB_HOVER_LEFT(10, 75, 4, 19),
    TAB_HOVER_RIGHT(15, 75, 4, 19),
    TAB_SELECTED_LEFT(20, 74, 5, 20),
    TAB_SELECTED_RIGHT(26, 74, 5, 20),
    TAB_LIFTED_LEFT(32, 73, 5, 21),
    TAB_LIFTED_RIGHT(38, 73, 5, 21),
    FRAME_TOP_LEFT(0, 95, 6, 6),
    FRAME_TOP_RIGHT(7, 95, 6, 6),
    FRAME_BOTTOM_LEFT(0, 102, 6, 6),
    FRAME_BOTTOM_RIGHT(7, 102, 6, 6),
    FRAME_LIT_TOP_LEFT(14, 95, 6, 6),
    FRAME_LIT_TOP_RIGHT(21, 95, 6, 6),
    FRAME_LIT_BOTTOM_LEFT(14, 102, 6, 6),
    FRAME_LIT_BOTTOM_RIGHT(21, 102, 6, 6),
    EMPTY_HATCH(18, 44, 16, 16),
    CHEVRON_1(0, 44, 5, 3),
    CHEVRON_2(0, 48, 5, 2),
    CHEVRON_3(0, 51, 5, 1),
    CHEVRON_4(0, 53, 5, 2),
    CHEVRON_5(0, 56, 5, 3),
    CHEVRON_1_HOVER(6, 44, 5, 3),
    CHEVRON_2_HOVER(6, 48, 5, 2),
    CHEVRON_3_HOVER(6, 51, 5, 1),
    CHEVRON_4_HOVER(6, 53, 5, 2),
    CHEVRON_5_HOVER(6, 56, 5, 3),
    CHEVRON_1_MUTED(12, 44, 5, 3),
    CHEVRON_2_MUTED(12, 48, 5, 2),
    CHEVRON_3_MUTED(12, 51, 5, 1),
    CHEVRON_4_MUTED(12, 53, 5, 2),
    CHEVRON_5_MUTED(12, 56, 5, 3);

    private static final java.util.EnumSet<LostTalesUiSheet> ACCENT_LIT =
            java.util.EnumSet.of(PLUS_LIT, MINUS_LIT,
                    COG_HOVER, COPY_LINK_HOVER, AREA_HOVER, MEMBERS_HOVER,
                    FULLSCREEN_EXIT_HOVER, FULLSCREEN_HOVER, PIN_LIT,
                    MORE_HOVER, COPY_HOVER, REPLY_HOVER, FORWARD_HOVER,
                    EXCLAMATION_LIT, TOGGLE_1_HOVER, TOGGLE_2_HOVER,
                    TOGGLE_3_HOVER, TOGGLE_4_HOVER, TOGGLE_5_HOVER, BELL_LIT,
                    FEED_LIT, SPLIT_LIT, RESET_LIT, INBOX_LIT, COPY_ID_LIT,
                    SEARCH_HOVER,
                    SPEECH_BUBBLE_HOVER,
                    CHEVRON_1_HOVER, CHEVRON_2_HOVER, CHEVRON_3_HOVER,
                    CHEVRON_4_HOVER, CHEVRON_5_HOVER);

    // The artwork previews the surface behind its ink at low alpha, but only the ink itself is
    // wanted.
    public static final float INK_THRESHOLD = 0.8F;
    public static final String TEXTURE_PATH = "textures/gui/window.png";
    public static final int SHEET_WIDTH = 108;
    public static final int SHEET_HEIGHT = 108;
    private static final ResourceLocation TEXTURE =
            new ResourceLocation("losttales", TEXTURE_PATH);

    private final int u;
    private final int v;
    private final int width;
    private final int height;

    LostTalesUiSheet(int u, int v, int width, int height) {
        this.u = u;
        this.v = v;
        this.width = width;
        this.height = height;
    }

    public boolean isAccentLit() {
        return ACCENT_LIT.contains(this);
    }

    private static ResourceLocation texture(Minecraft minecraft) {
        return LostTalesUiThemedSheet.location(minecraft, TEXTURE);
    }

    public int getTextureU() { return this.u; }
    public int getTextureV() { return this.v; }
    public int getWidth() { return this.width; }
    public int getHeight() { return this.height; }

    public void drawWithShadow(float x, float y, int alpha) {
        drawWithShadow(this.u, this.v, this.width, this.height, x, y, alpha);
    }

    public void drawSilhouette(int rgb, float x, float y, int alpha) {
        LostTalesSilhouetteRenderState.begin(rgb);
        try {
            draw(x, y, alpha);
        } finally {
            LostTalesSilhouetteRenderState.end();
        }
    }

    // One shadow from the resting sprite, since both are the same shape and a second would darken
    // it twice.
    public static void drawPairWithShadow(final LostTalesUiSheet resting,
                                          final LostTalesUiSheet hovered,
                                          final float progress, final float x,
                                          final float y, final int alpha) {
        drawFlatWithShadow(x, y, resting.width, resting.height,
                new LostTalesUiFlatLayers.Layers() {
                    @Override
                    public void draw() {
                        drawShadow(resting.u, resting.v, resting.width,
                                resting.height, x, y, alpha);
                        LostTalesUiFlatLayers.nextLayer();
                        int over = Math.round(alpha * Math.max(0.0F,
                                Math.min(1.0F, progress)));
                        if (over < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
                            LostTalesUiSheet.draw(resting.u, resting.v,
                                    resting.width, resting.height, x, y,
                                    alpha);
                            return;
                        }
                        drawSplit(resting.u, resting.v, resting.width,
                                resting.height, x, y, alpha, alpha - over);
                        LostTalesUiSheet.draw(hovered.u, hovered.v,
                                hovered.width, hovered.height, x, y, over);
                    }
                });
    }

    public static void drawWithShadow(final int u, final int v,
                                      final int width, final int height,
                                      final float x, final float y,
                                      final int alpha) {
        drawFlatWithShadow(x, y, width, height,
                new LostTalesUiFlatLayers.Layers() {
                    @Override
                    public void draw() {
                        drawShadow(u, v, width, height, x, y, alpha);
                        LostTalesUiFlatLayers.nextLayer();
                        LostTalesUiSheet.draw(u, v, width, height, x, y,
                                alpha);
                    }
                });
    }

    private static void drawFlatWithShadow(float x, float y, int width,
                                           int height,
                                           LostTalesUiFlatLayers.Layers layers) {
        LostTalesUiFlatLayers.drawFlat(x, y,
                x + width + LostTalesUiInk.SHADOW_OFFSET,
                y + height + LostTalesUiInk.SHADOW_OFFSET, layers);
    }

    public static void drawSplit(int u, int v, int width, int height,
                                 float x, float y, int inkAlpha,
                                 int hollowAlpha) {
        int hollow = Math.max(0, Math.min(inkAlpha, hollowAlpha));
        if (hollow >= LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            draw(u, v, width, height, x, y, hollow);
        } else {
            hollow = 0;
        }
        int ink = inkOver(inkAlpha, hollow);
        if (ink < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        boolean alphaTest = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        int alphaFunc = GL11.glGetInteger(GL11.GL_ALPHA_TEST_FUNC);
        float alphaRef = GL11.glGetFloat(GL11.GL_ALPHA_TEST_REF);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        try {
            GL11.glAlphaFunc(GL11.GL_GREATER, INK_THRESHOLD * ink / 255.0F);
            draw(u, v, width, height, x, y, ink);
        } finally {
            GL11.glAlphaFunc(alphaFunc, alphaRef);
            if (!alphaTest) {
                GL11.glDisable(GL11.GL_ALPHA_TEST);
            }
        }
    }

    static int inkOver(int alpha, int under) {
        float whole = Math.max(0, Math.min(255, alpha)) / 255.0F;
        float laid = Math.max(0, Math.min(255, under)) / 255.0F;
        if (laid >= 1.0F) {
            return 0;
        }
        return Math.round(255.0F * Math.max(0.0F,
                1.0F - (1.0F - whole) / (1.0F - laid)));
    }

    public static final int COUNT_MOST = 99;

    public static String countText(int count) {
        return count > COUNT_MOST ? COUNT_MOST + "+"
                : String.valueOf(Math.max(1, count));
    }

    public static int countTileWidth(int count) {
        return COUNT_LEFT.width + countText(count).length() * COUNT_0.width;
    }

    public static void drawCountTile(int count, float x, float y, int alpha) {
        String text = countText(count);
        int[][] pieces = new int[1 + text.length() * 3][];
        int laid = 0;
        pieces[laid++] = new int[] {COUNT_LEFT.u, COUNT_LEFT.v, 1, 5, 0, 1};
        int left = COUNT_LEFT.width;
        for (int index = 0; index < text.length(); index++) {
            char figure = text.charAt(index);
            LostTalesUiSheet cell = figure == '+' ? COUNT_MORE
                    : values()[COUNT_0.ordinal() + figure - '0'];
            pieces[laid++] = new int[] {cell.u, cell.v, 4, 7, left, 0};
            if (index < text.length() - 1) {
                pieces[laid++] = new int[] {cell.u + 2, cell.v, 1, 1,
                        left + 3, 0};
                pieces[laid++] = new int[] {cell.u + 2, cell.v + 6, 1, 1,
                        left + 3, 6};
            }
            left += COUNT_0.width;
        }
        for (int index = 0; index < laid; index++) {
            int[] piece = pieces[index];
            drawShadow(piece[0], piece[1], piece[2], piece[3], x + piece[4],
                    y + piece[5], alpha);
        }
        LostTalesUiFlatLayers.nextLayer();
        for (int index = 0; index < laid; index++) {
            int[] piece = pieces[index];
            draw(piece[0], piece[1], piece[2], piece[3], x + piece[4],
                    y + piece[5], alpha);
        }
    }

    private static void drawShadow(int u, int v, int width, int height,
                                   float x, float y, int alpha) {
        int shadowAlpha = LostTalesUiInk.shadowAlpha(alpha);
        if (shadowAlpha <= 0) {
            return;
        }
        LostTalesSilhouetteRenderState.begin(LostTalesUiInk.SHADOW);
        try {
            draw(u, v, width, height,
                    x + LostTalesUiInk.SHADOW_OFFSET,
                    y + LostTalesUiInk.SHADOW_OFFSET, shadowAlpha);
        } finally {
            LostTalesSilhouetteRenderState.end();
        }
    }

    public void drawTiledFadingFromMiddle(float left, float top, float right,
                                   float bottom, int alpha) {
        Minecraft minecraft = Minecraft.getMinecraft();
        int safeAlpha = Math.max(0, Math.min(255, alpha));
        if (minecraft == null || right <= left || bottom <= top
                || safeAlpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        minecraft.getTextureManager().bindTexture(texture(minecraft));
        LostTalesUiInk.beginContent();
        GL11.glShadeModel(GL11.GL_SMOOTH);
        // The GUI's alpha test drops nearly transparent fragments, which would cut the fade off at
        // a hard edge.
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        try {
            float middle = (top + bottom) / 2.0F;
            float half = (bottom - top) / 2.0F;
            float u0 = this.u / (float)SHEET_WIDTH;
            Tessellator tessellator = Tessellator.instance;
            tessellator.startDrawingQuads();
            float y = top;
            while (y < bottom) {
                float inCell = (y - top) % this.height;
                float y1 = Math.min(bottom, y + this.height - inCell);
                if (y < middle && y1 > middle) {
                    y1 = middle;
                }
                float v0 = (this.v + inCell) / (float)SHEET_HEIGHT;
                float v1 = (this.v + inCell + (y1 - y))
                        / (float)SHEET_HEIGHT;
                int topAlpha = rampAlpha(safeAlpha, y, middle, half);
                int bottomAlpha = rampAlpha(safeAlpha, y1, middle, half);
                for (float x = left; x < right; x += this.width) {
                    float x1 = Math.min(right, x + this.width);
                    float u1 = (this.u + (x1 - x)) / (float)SHEET_WIDTH;
                    tessellator.setColorRGBA_I(LostTalesUiInk.UNTINTED,bottomAlpha);
                    tessellator.addVertexWithUV(x, y1, 0.0D, u0, v1);
                    tessellator.addVertexWithUV(x1, y1, 0.0D, u1, v1);
                    tessellator.setColorRGBA_I(LostTalesUiInk.UNTINTED,topAlpha);
                    tessellator.addVertexWithUV(x1, y, 0.0D, u1, v0);
                    tessellator.addVertexWithUV(x, y, 0.0D, u0, v0);
                }
                y = y1;
            }
            tessellator.draw();
        } finally {
            GL11.glShadeModel(GL11.GL_FLAT);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    private static int rampAlpha(int alpha, float y, float middle,
                                 float half) {
        if (half <= 0.0F) {
            return alpha;
        }
        float ramp = 1.0F - Math.abs(y - middle) / half;
        return Math.round(alpha * Math.max(0.0F, Math.min(1.0F, ramp)));
    }

    public void draw(float x, float y, int alpha) {
        draw(this.u, this.v, this.width, this.height, x, y, alpha);
    }

    public static void drawStretched(int u, int v, int width, int height, float x,
                              float y, float regionWidth, float regionHeight,
                              int alpha) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null || regionWidth <= 0.0F || regionHeight <= 0.0F
                || alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        minecraft.getTextureManager().bindTexture(texture(minecraft));
        LostTalesUiInk.beginContent();
        GL11.glColor4f(1.0F, 1.0F, 1.0F,
                MathHelper.clamp_float(alpha / 255.0F, 0.0F, 1.0F));
        try {
            float u0 = u / (float)SHEET_WIDTH;
            float u1 = (u + width) / (float)SHEET_WIDTH;
            float v0 = v / (float)SHEET_HEIGHT;
            float v1 = (v + height) / (float)SHEET_HEIGHT;
            Tessellator tessellator = Tessellator.instance;
            tessellator.startDrawingQuads();
            tessellator.addVertexWithUV(x, y + regionHeight, 0.0D, u0, v1);
            tessellator.addVertexWithUV(x + regionWidth, y + regionHeight,
                    0.0D, u1, v1);
            tessellator.addVertexWithUV(x + regionWidth, y, 0.0D, u1, v0);
            tessellator.addVertexWithUV(x, y, 0.0D, u0, v0);
            tessellator.draw();
        } finally {
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    public static void drawFading(int u, int v, int texels, boolean column,
                                  float x, float y, float length,
                                  int startAlpha, int endAlpha) {
        Minecraft minecraft = Minecraft.getMinecraft();
        int start = Math.max(0, Math.min(255, startAlpha));
        int end = Math.max(0, Math.min(255, endAlpha));
        if (minecraft == null || texels <= 0 || length <= 0.0F
                || Math.max(start, end) < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        minecraft.getTextureManager().bindTexture(texture(minecraft));
        LostTalesUiInk.beginContent();
        GL11.glShadeModel(GL11.GL_SMOOTH);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        try {
            float width = column ? 1.0F : length;
            float height = column ? length : 1.0F;
            float u0 = u / (float)SHEET_WIDTH;
            float u1 = (u + (column ? 1 : texels)) / (float)SHEET_WIDTH;
            float v0 = v / (float)SHEET_HEIGHT;
            float v1 = (v + (column ? texels : 1)) / (float)SHEET_HEIGHT;
            Tessellator tessellator = Tessellator.instance;
            tessellator.startDrawingQuads();
            tessellator.setColorRGBA_I(LostTalesUiInk.UNTINTED,column ? end : start);
            tessellator.addVertexWithUV(x, y + height, 0.0D, u0, v1);
            tessellator.setColorRGBA_I(LostTalesUiInk.UNTINTED,end);
            tessellator.addVertexWithUV(x + width, y + height, 0.0D, u1, v1);
            tessellator.setColorRGBA_I(LostTalesUiInk.UNTINTED,column ? start : end);
            tessellator.addVertexWithUV(x + width, y, 0.0D, u1, v0);
            tessellator.setColorRGBA_I(LostTalesUiInk.UNTINTED,start);
            tessellator.addVertexWithUV(x, y, 0.0D, u0, v0);
            tessellator.draw();
        } finally {
            GL11.glShadeModel(GL11.GL_FLAT);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    public static void draw(int u, int v, int width, int height,
                     float x, float y, int alpha) {
        drawRows(u, v, width, height, x, y, alpha, false);
    }

    public static void drawFlipped(LostTalesUiSheet sprite, float x, float y,
                                   int alpha) {
        drawRows(sprite.getTextureU(), sprite.getTextureV(), sprite.getWidth(),
                sprite.getHeight(), x, y, alpha, true);
    }

    private static void drawRows(int u, int v, int width, int height,
                                 float x, float y, int alpha,
                                 boolean flipped) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null
                || alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        minecraft.getTextureManager().bindTexture(texture(minecraft));
        LostTalesUiInk.beginContent();
        GL11.glColor4f(1.0F, 1.0F, 1.0F,
                MathHelper.clamp_float(alpha / 255.0F, 0.0F, 1.0F));
        try {
            float u0 = u / (float)SHEET_WIDTH;
            float u1 = (u + width) / (float)SHEET_WIDTH;
            float top = v / (float)SHEET_HEIGHT;
            float bottom = (v + height) / (float)SHEET_HEIGHT;
            float v0 = flipped ? bottom : top;
            float v1 = flipped ? top : bottom;
            Tessellator tessellator = Tessellator.instance;
            tessellator.startDrawingQuads();
            tessellator.addVertexWithUV(x, y + height, 0.0D, u0, v1);
            tessellator.addVertexWithUV(x + width, y + height, 0.0D, u1, v1);
            tessellator.addVertexWithUV(x + width, y, 0.0D, u1, v0);
            tessellator.addVertexWithUV(x, y, 0.0D, u0, v0);
            tessellator.draw();
        } finally {
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }
}
