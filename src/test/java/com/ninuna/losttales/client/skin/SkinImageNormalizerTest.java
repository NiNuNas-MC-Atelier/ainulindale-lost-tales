package com.ninuna.losttales.client.skin;

import org.junit.Test;

import java.awt.image.BufferedImage;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

public final class SkinImageNormalizerTest {

    private static final int RED = 0xFFFF0000;
    private static final int GREEN = 0xFF00FF00;
    private static final int BLUE = 0xFF0000FF;
    private static final int GREY = 0xFF808080;

    @Test
    public void rejectsAnythingThatIsNotASkin() {
        assertNull(SkinImageNormalizer.normalize(null));
        assertNull(SkinImageNormalizer.normalize(
                new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB)));
        assertNull(SkinImageNormalizer.normalize(
                new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB)));
    }

    @Test
    public void onlyAPictureOfASkinsSizeIsDecoded() throws java.io.IOException {
        assertNotNull(SkinImageNormalizer.readSkin(new java.io.ByteArrayInputStream(
                png(new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB)))));
        assertNotNull(SkinImageNormalizer.readSkin(new java.io.ByteArrayInputStream(
                png(new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB)))));
        assertNull(SkinImageNormalizer.readSkin(new java.io.ByteArrayInputStream(
                png(new BufferedImage(2048, 64, BufferedImage.TYPE_INT_ARGB)))));
        assertNull("what is no picture at all is no skin",
                SkinImageNormalizer.readSkin(new java.io.ByteArrayInputStream(
                        new byte[] {1, 2, 3})));
    }

    private static byte[] png(BufferedImage image) throws java.io.IOException {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    @Test
    public void legacySkinGetsMirroredLeftLimbs() {
        BufferedImage legacy = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB);
        fill(legacy, 0, 16, 64, 16, GREY);
        legacy.setRGB(4, 20, RED);
        legacy.setRGB(0, 20, GREEN);
        legacy.setRGB(44, 20, BLUE);
        legacy.setRGB(5, 16, RED);

        BufferedImage image = SkinImageNormalizer.normalize(legacy);
        assertNotNull(image);
        assertEquals(64, image.getWidth());
        assertEquals(64, image.getHeight());
        assertEquals(RED, image.getRGB(23, 52));
        assertEquals(GREEN, image.getRGB(27, 52));
        assertEquals(BLUE, image.getRGB(39, 52));
        assertEquals(RED, image.getRGB(22, 48));
        assertEquals(GREY, image.getRGB(16, 63));
        assertEquals(RED, image.getRGB(4, 20));
        assertEquals(BLUE, image.getRGB(44, 20));
        assertEquals(0, image.getRGB(20, 36) >>> 24);
        assertEquals(0, image.getRGB(50, 52) >>> 24);
    }

    @Test
    public void modernSkinKeepsItsOverlaysAndForcesTheBodyOpaque() {
        BufferedImage modern = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        fill(modern, 0, 0, 64, 64, 0);
        modern.setRGB(20, 36, RED);
        modern.setRGB(50, 52, BLUE);
        modern.setRGB(20, 20, 0x80123456);

        BufferedImage image = SkinImageNormalizer.normalize(modern);
        assertNotNull(image);
        assertEquals(RED, image.getRGB(20, 36));
        assertEquals(BLUE, image.getRGB(50, 52));
        assertEquals(0xFF123456, image.getRGB(20, 20));
        assertEquals(0xFF000000, image.getRGB(33, 50));
    }

    @Test
    public void solidOverlayRegionsAreClearedAsUnintended() {
        BufferedImage modern = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        fill(modern, 0, 0, 64, 64, GREY);
        modern.setRGB(0, 33, 0x00000000);

        BufferedImage image = SkinImageNormalizer.normalize(modern);
        assertNotNull(image);
        assertEquals(0, image.getRGB(40, 8) >>> 24);
        assertEquals(0, image.getRGB(20, 36) >>> 24);
        assertEquals(0xFF, image.getRGB(8, 40) >>> 24);
        assertEquals(GREY, image.getRGB(8, 8));
    }

    private static void fill(BufferedImage image, int x, int y, int width, int height, int argb) {
        for (int column = x; column < x + width; column++) {
            for (int row = y; row < y + height; row++) {
                image.setRGB(column, row, argb);
            }
        }
    }
}
