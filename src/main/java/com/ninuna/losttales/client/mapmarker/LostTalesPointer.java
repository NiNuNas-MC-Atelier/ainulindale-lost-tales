package com.ninuna.losttales.client.mapmarker;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.client.render.LostTalesSilhouetteRenderState;
import com.ninuna.losttales.gui.style.LostTalesColors;
import cpw.mods.fml.common.FMLLog;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.IntBuffer;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.BufferUtils;
import org.lwjgl.LWJGLException;
import org.lwjgl.input.Cursor;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;

// The OS cursor is swapped for a blank one, not grabbed, so every control sees the same coordinate.
// Grabbing would centre it.
@SideOnly(Side.CLIENT)
public final class LostTalesPointer {
    private static final ResourceLocation TEXTURE = new ResourceLocation(
            LostTalesMetaData.MOD_ID, "textures/gui/cursor.png");
    static final int TEXTURE_WIDTH = 33;
    static final int TEXTURE_HEIGHT = 10;
    static final int SPRITE_HEIGHT = 10;
    private static final int ARROW_WIDTH = 8;
    private static final int HAND_WIDTH = 8;
    private static final int STRETCH_U = 17;
    private static final int STRETCH_WIDTH = 5;
    private static final int DIAGONAL_U = 23;
    private static final int DIAGONAL_WIDTH = 10;
    private static final int SHADOW_RGB =
            LostTalesColors.rgb(LostTalesColors.HUD_SHADOW);
    private static final int SHADOW_OFFSET = 1;

    public enum Pose {
        ARROW(0, ARROW_WIDTH, 0, 0, Turn.NONE),
        HAND(ARROW_WIDTH, HAND_WIDTH, 3, 0, Turn.NONE),
        RESIZE_VERTICAL(STRETCH_U, STRETCH_WIDTH, STRETCH_WIDTH / 2,
                SPRITE_HEIGHT / 2, Turn.NONE),
        RESIZE_HORIZONTAL(STRETCH_U, STRETCH_WIDTH, SPRITE_HEIGHT / 2,
                STRETCH_WIDTH / 2, Turn.QUARTER),
        RESIZE_DIAGONAL(DIAGONAL_U, DIAGONAL_WIDTH, DIAGONAL_WIDTH / 2,
                SPRITE_HEIGHT / 2, Turn.NONE),
        RESIZE_ANTI_DIAGONAL(DIAGONAL_U, DIAGONAL_WIDTH, DIAGONAL_WIDTH / 2,
                SPRITE_HEIGHT / 2, Turn.MIRROR);

        private enum Turn { NONE, QUARTER, MIRROR }

        private final int u;
        private final int spriteWidth;
        private final int hotspotX;
        private final int hotspotY;
        private final Turn turn;

        Pose(int u, int spriteWidth, int hotspotX, int hotspotY, Turn turn) {
            this.u = u;
            this.spriteWidth = spriteWidth;
            this.hotspotX = hotspotX;
            this.hotspotY = hotspotY;
            this.turn = turn;
        }

        int drawnWidth() {
            return this.turn == Turn.QUARTER ? SPRITE_HEIGHT
                    : this.spriteWidth;
        }

        int drawnHeight() {
            return this.turn == Turn.QUARTER ? this.spriteWidth
                    : SPRITE_HEIGHT;
        }

        boolean fitsSheet(int sheetWidth) {
            return this.u + this.spriteWidth <= sheetWidth;
        }

        int textureU() { return this.u; }

        int spriteWidth() { return this.spriteWidth; }

        int hotspotX() { return this.hotspotX; }

        int hotspotY() { return this.hotspotY; }
    }

    private static Cursor blankCursor;
    private static boolean cursorUnavailable;
    private static boolean held;
    private static int measuredWidth;

    private LostTalesPointer() {}

    public static void acquire() {
        if (!isInsideActiveClient()) {
            release();
            return;
        }
        if (held || cursorUnavailable) {
            return;
        }
        try {
            if (blankCursor == null) {
                blankCursor = createBlankCursor();
            }
            Mouse.setNativeCursor(blankCursor);
            held = true;
        } catch (Throwable throwable) {
            cursorUnavailable = true;
            held = false;
            FMLLog.warning(
                    "[%s] GUI cursor is off, keeping the system pointer (%s)",
                    LostTalesMetaData.MOD_ID, throwable.toString());
        }
    }

    public static void release() {
        if (!held) {
            return;
        }
        held = false;
        try {
            Mouse.setNativeCursor(null);
        } catch (Throwable ignored) {
            // Nothing more to do, and retrying every frame would only spam the log.
        }
    }

    public static void releaseIfUnowned(Minecraft minecraft) {
        if (!held) {
            return;
        }
        if (minecraft == null || minecraft.currentScreen == null
                || !isInsideActiveClient()) {
            release();
        }
    }

    private static boolean isInsideActiveClient() {
        return Display.isCreated() && Mouse.isCreated()
                && !Mouse.isGrabbed() && Mouse.isInsideWindow();
    }

    public static void render(Minecraft minecraft, int mouseX, int mouseY,
                              boolean interactable) {
        render(minecraft, mouseX, mouseY,
                interactable ? Pose.HAND : Pose.ARROW);
    }

    public static void render(Minecraft minecraft, int mouseX, int mouseY,
                              Pose asked) {
        if (minecraft == null || minecraft.currentScreen == null
                || minecraft.getTextureManager() == null) {
            release();
            return;
        }
        acquire();
        if (!held) {
            return;
        }
        int sheetWidth = sheetWidth(minecraft);
        Pose pose = asked != null && asked.fitsSheet(sheetWidth)
                ? asked : Pose.ARROW;
        // The sub-pixel remainder is added back so the cursor doesn't step at high GUI scales. Hit
        // tests keep the whole pixel.
        float x = preciseMouseX(minecraft, mouseX) - pose.hotspotX;
        float y = preciseMouseY(minecraft, mouseY) - pose.hotspotY;
        float minU = pose.u / (float)sheetWidth;
        float maxU = (pose.u + pose.spriteWidth) / (float)sheetWidth;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_CURRENT_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        GL11.glPushMatrix();
        try {
            GL11.glLoadIdentity();
            GL11.glTranslatef(0.0F, 0.0F, -2000.0F);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA,
                    GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            minecraft.getTextureManager().bindTexture(TEXTURE);
            // Nearest filtering, since anything else blurs the pixel art.
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D,
                    GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D,
                    GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            LostTalesSilhouetteRenderState.begin(SHADOW_RGB);
            try {
                GL11.glColor4f(1.0F, 1.0F, 1.0F, LostTalesColors.SHADOW_OPACITY);
                drawSprite(pose, x + SHADOW_OFFSET, y + SHADOW_OFFSET,
                        minU, maxU);
            } finally {
                LostTalesSilhouetteRenderState.end();
            }
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            drawSprite(pose, x, y, minU, maxU);
        } catch (Throwable ignored) {
            // A pointer that can't be drawn must not leave an invisible one.
            release();
        } finally {
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    private static float preciseMouseX(Minecraft minecraft, int mouseX) {
        if (!Mouse.isCreated() || minecraft.displayWidth <= 0
                || minecraft.currentScreen == null) {
            return mouseX;
        }
        int raw = Mouse.getX();
        int width = minecraft.currentScreen.width;
        double exact = raw * (double)width / minecraft.displayWidth;
        int whole = raw * width / minecraft.displayWidth;
        return (float)(mouseX + exact - whole);
    }

    private static float preciseMouseY(Minecraft minecraft, int mouseY) {
        if (!Mouse.isCreated() || minecraft.displayHeight <= 0
                || minecraft.currentScreen == null) {
            return mouseY;
        }
        int raw = Mouse.getY();
        int height = minecraft.currentScreen.height;
        double exact = height - raw * (double)height
                / minecraft.displayHeight - 1.0D;
        int whole = height - raw * height / minecraft.displayHeight - 1;
        return (float)(mouseY + exact - whole);
    }

    private static void drawSprite(Pose pose, float x, float y,
                                   float minU, float maxU) {
        int width = pose.drawnWidth();
        int height = pose.drawnHeight();
        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        if (pose.turn == Pose.Turn.QUARTER) {
            tessellator.addVertexWithUV(x, y + height, 0.0D, maxU, 1.0D);
            tessellator.addVertexWithUV(x + width, y + height, 0.0D,
                    maxU, 0.0D);
            tessellator.addVertexWithUV(x + width, y, 0.0D, minU, 0.0D);
            tessellator.addVertexWithUV(x, y, 0.0D, minU, 1.0D);
            tessellator.draw();
            return;
        }
        float left = pose.turn == Pose.Turn.MIRROR ? maxU : minU;
        float right = pose.turn == Pose.Turn.MIRROR ? minU : maxU;
        tessellator.addVertexWithUV(x, y + height, 0.0D, left, 1.0D);
        tessellator.addVertexWithUV(x + width, y + height, 0.0D, right, 1.0D);
        tessellator.addVertexWithUV(x + width, y, 0.0D, right, 0.0D);
        tessellator.addVertexWithUV(x, y, 0.0D, left, 0.0D);
        tessellator.draw();
    }

    private static int sheetWidth(Minecraft minecraft) {
        if (measuredWidth > 0) {
            return measuredWidth;
        }
        measuredWidth = ARROW_WIDTH + HAND_WIDTH;
        if (minecraft == null || minecraft.getResourceManager() == null) {
            return measuredWidth;
        }
        InputStream stream = null;
        try {
            stream = minecraft.getResourceManager()
                    .getResource(TEXTURE).getInputStream();
            BufferedImage image = ImageIO.read(stream);
            if (image != null && image.getWidth() > 0) {
                measuredWidth = image.getWidth();
            }
        } catch (IOException failure) {
            warnUnmeasured(failure);
        } catch (RuntimeException failure) {
            warnUnmeasured(failure);
        } finally {
            if (stream != null) {
                try {
                    stream.close();
                } catch (IOException ignored) {
                    // Nothing useful to do while closing.
                }
            }
        }
        return measuredWidth;
    }

    private static void warnUnmeasured(Throwable failure) {
        FMLLog.warning("[%s] Could not measure the cursor sheet, keeping the plain poses (%s)",
                LostTalesMetaData.MOD_ID,
                failure.toString());
    }

    // LWJGL refuses cursor sizes the platform doesn't support, so it's asked for the right size
    // first.
    private static Cursor createBlankCursor() throws LWJGLException {
        int width = Math.max(1, Cursor.getMinCursorSize());
        int height = width;
        IntBuffer pixels = BufferUtils.createIntBuffer(width * height);
        while (pixels.hasRemaining()) {
            pixels.put(0);
        }
        pixels.flip();
        return new Cursor(width, height, 0, 0, 1, pixels, null);
    }
}
