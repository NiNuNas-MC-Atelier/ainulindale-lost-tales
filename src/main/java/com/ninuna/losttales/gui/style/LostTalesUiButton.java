package com.ninuna.losttales.gui.style;

import org.lwjgl.opengl.GL11;

public final class LostTalesUiButton {
    private LostTalesUiButton() {}

    // Always paired with #endPose() in a finally block. Pass the artwork's box, not the frame's, so
    // a turn pivots on the sprite's middle.
    public static void beginPose(LostTalesUiButtonMotion motion, float left,
                                 float top, float width, float height) {
        GL11.glPushMatrix();
        GL11.glTranslated(0.0D, motion.offsetY(), 0.0D);
        float turn = motion.turnDegrees();
        if (turn != 0.0F) {
            float pivotX = left + width / 2.0F;
            float pivotY = top + height / 2.0F;
            GL11.glTranslatef(pivotX, pivotY, 0.0F);
            GL11.glRotatef(turn, 0.0F, 0.0F, 1.0F);
            GL11.glTranslatef(-pivotX, -pivotY, 0.0F);
        }
    }

    public static void endPose() {
        GL11.glPopMatrix();
    }

    public static void drawGlyph(LostTalesUiSheet resting,
                                 LostTalesUiSheet lit,
                                 LostTalesUiButtonMotion motion,
                                 float left, float top, int alpha) {
        beginPose(motion, left, top, resting.getWidth(),
                resting.getHeight());
        try {
            LostTalesUiSheet.drawPairWithShadow(resting, lit, motion.lit(),
                    left, top, alpha);
        } finally {
            endPose();
        }
    }

    public static void drawCrossingGlyphs(LostTalesUiSheet resting,
                                          LostTalesUiSheet lit,
                                          LostTalesUiSheet other,
                                          LostTalesUiSheet otherLit,
                                          LostTalesUiButtonMotion motion,
                                          float share, float left, float top,
                                          int alpha) {
        float inward = Math.max(0.0F, Math.min(1.0F, share));
        beginPose(motion, left, top, resting.getWidth(),
                resting.getHeight());
        try {
            LostTalesUiSheet.drawPairWithShadow(resting, lit, motion.lit(),
                    left, top, Math.round(alpha * (1.0F - inward)));
            LostTalesUiSheet.drawPairWithShadow(other, otherLit,
                    motion.lit(), left, top, Math.round(alpha * inward));
        } finally {
            endPose();
        }
    }
}
