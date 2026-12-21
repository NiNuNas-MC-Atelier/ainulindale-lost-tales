package com.ninuna.losttales.client.mapmarker;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import javax.imageio.ImageIO;
import org.junit.Test;

public final class LostTalesPointerTest {

    private static BufferedImage sheet() throws Exception {
        InputStream input = LostTalesPointerTest.class.getResourceAsStream(
                "/assets/losttales/textures/gui/cursor.png");
        assertNotNull(input);
        try {
            BufferedImage image = ImageIO.read(input);
            assertNotNull(image);
            return image;
        } finally {
            input.close();
        }
    }

    @Test
    public void theSheetIsTheSizeThePosesAreAimedAt() throws Exception {
        BufferedImage image = sheet();
        assertEquals(LostTalesPointer.TEXTURE_WIDTH, image.getWidth());
        assertEquals(LostTalesPointer.TEXTURE_HEIGHT, image.getHeight());
        assertEquals(LostTalesPointer.SPRITE_HEIGHT,
                LostTalesPointer.TEXTURE_HEIGHT);
    }

    @Test
    public void everyPoseAddressesItsOwnArtwork() throws Exception {
        BufferedImage image = sheet();
        for (LostTalesPointer.Pose pose
                : LostTalesPointer.Pose.values()) {
            assertTrue(pose + " runs past the sheet",
                    pose.fitsSheet(image.getWidth()));
            assertTrue(pose + " addresses an empty rectangle",
                    hasPixels(image, pose.textureU(), pose.spriteWidth()));
            int after = pose.textureU() + pose.spriteWidth();
            if (after < image.getWidth()) {
                assertFalse(pose + " touches the pose after it",
                        columnHasPixels(image, after - 1)
                                && columnHasPixels(image, after));
            }
        }
    }

    @Test
    public void everyHotspotLiesInsideItsPose() {
        for (LostTalesPointer.Pose pose
                : LostTalesPointer.Pose.values()) {
            assertTrue(pose + " aims outside itself",
                    pose.hotspotX() >= 0
                            && pose.hotspotX() < pose.drawnWidth());
            assertTrue(pose + " aims outside itself",
                    pose.hotspotY() >= 0
                            && pose.hotspotY() < pose.drawnHeight());
        }
    }

    private static boolean hasPixels(BufferedImage image, int u, int width) {
        for (int x = u; x < u + width; x++) {
            if (columnHasPixels(image, x)) {
                return true;
            }
        }
        return false;
    }

    private static boolean columnHasPixels(BufferedImage image, int x) {
        for (int y = 0; y < image.getHeight(); y++) {
            if ((image.getRGB(x, y) >>> 24) > 0) {
                return true;
            }
        }
        return false;
    }
}
