package com.ninuna.losttales.client.skin;

import java.awt.Graphics;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.IOException;
import java.util.Iterator;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

public final class SkinImageNormalizer {

    public static final int WIDTH = 64;
    public static final int HEIGHT = 64;
    public static final int LEGACY_HEIGHT = 32;

    private static final int OPAQUE = 0xFF << 24;
    private static final int COLOR_MASK = ~OPAQUE;
    private static final int TRANSPARENT_THRESHOLD = 128;

    private SkinImageNormalizer() {}

    public static boolean isSkinSized(BufferedImage image) {
        return image != null && isSkinSized(image.getWidth(), image.getHeight());
    }

    static boolean isSkinSized(int width, int height) {
        return width == WIDTH && (height == LEGACY_HEIGHT || height == HEIGHT);
    }

    public static BufferedImage readSkin(Object input) throws IOException {
        ImageInputStream stream = ImageIO.createImageInputStream(input);
        if (stream == null) {
            return null;
        }
        try {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) {
                return null;
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(stream, true, true);
                if (!isSkinSized(reader.getWidth(0), reader.getHeight(0))) {
                    return null;
                }
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        } finally {
            stream.close();
        }
    }

    public static BufferedImage normalize(BufferedImage source) {
        if (!isSkinSized(source)) {
            return null;
        }
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
        Graphics graphics = image.getGraphics();
        graphics.drawImage(source, 0, 0, null);
        graphics.dispose();
        int[] pixels = ((DataBufferInt)image.getRaster().getDataBuffer()).getData();

        if (source.getHeight() == LEGACY_HEIGHT) {
            copyMirrored(pixels, 4, 16, 4, 4, 20, 48);
            copyMirrored(pixels, 8, 16, 4, 4, 24, 48);
            copyMirrored(pixels, 8, 20, 4, 12, 16, 52);
            copyMirrored(pixels, 4, 20, 4, 12, 20, 52);
            copyMirrored(pixels, 0, 20, 4, 12, 24, 52);
            copyMirrored(pixels, 12, 20, 4, 12, 28, 52);
            copyMirrored(pixels, 44, 16, 4, 4, 36, 48);
            copyMirrored(pixels, 48, 16, 4, 4, 40, 48);
            copyMirrored(pixels, 48, 20, 4, 12, 32, 52);
            copyMirrored(pixels, 44, 20, 4, 12, 36, 52);
            copyMirrored(pixels, 40, 20, 4, 12, 40, 52);
            copyMirrored(pixels, 52, 20, 4, 12, 44, 52);
        }

        setAreaOpaque(pixels, 0, 0, 32, 16);
        clearIfFullyOpaque(pixels, 32, 0, 64, 32);
        setAreaOpaque(pixels, 0, 16, 64, 32);
        clearIfFullyOpaque(pixels, 0, 32, 16, 48);
        clearIfFullyOpaque(pixels, 16, 32, 40, 48);
        clearIfFullyOpaque(pixels, 40, 32, 56, 48);
        clearIfFullyOpaque(pixels, 0, 48, 16, 64);
        setAreaOpaque(pixels, 16, 48, 48, 64);
        clearIfFullyOpaque(pixels, 48, 48, 64, 64);
        return image;
    }

    private static void copyMirrored(int[] pixels, int sourceX, int sourceY,
                                     int width, int height,
                                     int targetX, int targetY) {
        for (int row = 0; row < height; row++) {
            for (int column = 0; column < width; column++) {
                int source = (sourceX + width - 1 - column) + (sourceY + row) * WIDTH;
                int target = (targetX + column) + (targetY + row) * WIDTH;
                pixels[target] = pixels[source];
            }
        }
    }

    private static void setAreaOpaque(int[] pixels, int x0, int y0, int x1, int y1) {
        for (int x = x0; x < x1; x++) {
            for (int y = y0; y < y1; y++) {
                pixels[x + y * WIDTH] |= OPAQUE;
            }
        }
    }

    private static void clearIfFullyOpaque(int[] pixels, int x0, int y0, int x1, int y1) {
        for (int x = x0; x < x1; x++) {
            for (int y = y0; y < y1; y++) {
                if ((pixels[x + y * WIDTH] >>> 24) < TRANSPARENT_THRESHOLD) {
                    return;
                }
            }
        }
        for (int x = x0; x < x1; x++) {
            for (int y = y0; y < y1; y++) {
                pixels[x + y * WIDTH] &= COLOR_MASK;
            }
        }
    }
}
