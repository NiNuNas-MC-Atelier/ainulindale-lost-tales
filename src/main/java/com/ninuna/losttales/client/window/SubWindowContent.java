package com.ninuna.losttales.client.window;

import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.opengl.GL11;

public abstract class SubWindowContent {
    public String stripTitle() {
        return null;
    }

    public abstract LostTalesUiSheet stripIcon();

    public abstract int naturalWidth();

    public abstract int naturalHeight(int width);

    public abstract int minWidth();

    public abstract int minHeight();

    public abstract void draw(Minecraft minecraft, LostTalesUiHitBox box,
                       double clipX, double clipY, double pointerX,
                       double pointerY, int alpha, int surfaceAlpha);

    public PointerTip tip(FontRenderer font) {
        return null;
    }

    public WindowHover hoverAt(LostTalesUiHitBox box, double x, double y) {
        return null;
    }

    public void drawPopups(Minecraft minecraft, PointerRegions regions,
                    double pointerX, double pointerY) {}

    public WindowHover popupHoverAt(double x, double y) {
        return null;
    }

    public boolean dismissPopup() {
        return false;
    }

    public boolean pressed(WindowHover hover, double x, double y,
                           int button) {
        return false;
    }

    public void dragged(double x, double y) {}

    public void released() {}

    public void scrollBy(int lines) {}

    public boolean holdsKeys() {
        return false;
    }

    public boolean keyTyped(char typedChar, int keyCode) {
        return false;
    }

    public void takeKeys() {}

    public void releaseKeys() {}

    public boolean needsInputBar() {
        return false;
    }

    public void opened() {}

    public void closed() {}

    public Object sessionState() {
        return null;
    }

    public static boolean beginClip(Minecraft minecraft, double left, double top,
                             double width, double height) {
        try {
            ScaledResolution resolution = new ScaledResolution(minecraft,
                    minecraft.displayWidth, minecraft.displayHeight);
            int factor = Math.max(1, resolution.getScaleFactor());
            GL11.glPushAttrib(GL11.GL_SCISSOR_BIT | GL11.GL_ENABLE_BIT);
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL11.glScissor((int)Math.round(left * factor),
                    (int)Math.round((resolution.getScaledHeight() - top
                            - height) * factor),
                    Math.max(0, (int)Math.round(width * factor)),
                    Math.max(0, (int)Math.round(height * factor)));
            return true;
        } catch (RuntimeException unavailable) {
            return false;
        }
    }

    public static void endClip(boolean clipped) {
        if (clipped) {
            GL11.glPopAttrib();
        }
    }
}
