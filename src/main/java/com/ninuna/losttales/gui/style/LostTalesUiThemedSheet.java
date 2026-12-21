package com.ninuna.losttales.gui.style;

import com.ninuna.losttales.LostTalesMetaData;
import cpw.mods.fml.common.FMLLog;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;

public final class LostTalesUiThemedSheet {
    private static final ResourceLocation THEMED =
            new ResourceLocation("losttales", "themed/window");
    private static String madeFor;
    private static String failedFor;

    private LostTalesUiThemedSheet() {}

    static ResourceLocation location(Minecraft minecraft, ResourceLocation painted) {
        String accent = LostTalesUiTheme.accentName();
        if (minecraft == null || accent == null || "HONEY".equals(accent)
                || accent.equals(failedFor)) {
            return painted;
        }
        if (!accent.equals(madeFor) && !make(minecraft, painted, accent)) {
            return painted;
        }
        return THEMED;
    }

    private static boolean make(Minecraft minecraft, ResourceLocation painted,
                                String accent) {
        InputStream stream = null;
        try {
            stream = minecraft.getResourceManager().getResource(painted)
                    .getInputStream();
            BufferedImage image = ImageIO.read(stream);
            if (image == null) {
                throw new java.io.IOException("not an image");
            }
            int width = image.getWidth();
            int height = image.getHeight();
            int[] pixels = image.getRGB(0, 0, width, height, null, 0, width);
            LostTalesUiAccentInk.repaintSheet(pixels, width, accent);
            BufferedImage repainted = new BufferedImage(width, height,
                    BufferedImage.TYPE_INT_ARGB);
            repainted.setRGB(0, 0, width, height, pixels, 0, width);
            forget(minecraft);
            minecraft.getTextureManager().loadTexture(THEMED,
                    new DynamicTexture(repainted));
            madeFor = accent;
            failedFor = null;
            return true;
        } catch (Exception failure) {
            failedFor = accent;
            FMLLog.warning("[%s] Could not recolour the window sheet for accent %s, using the"
                    + " original: %s",
                    LostTalesMetaData.MOD_ID, accent, failure.toString());
            return false;
        } finally {
            if (stream != null) {
                try {
                    stream.close();
                } catch (java.io.IOException ignored) {
                    // Nothing more to read either way.
                }
            }
        }
    }

    public static void forget(Minecraft minecraft) {
        if (madeFor != null && minecraft != null) {
            minecraft.getTextureManager().deleteTexture(THEMED);
        }
        madeFor = null;
        failedFor = null;
    }
}
