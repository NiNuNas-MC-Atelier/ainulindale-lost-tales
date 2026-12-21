package com.ninuna.losttales.gui.hud.compass;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.client.camera.ThirdPersonCameraController;
import com.ninuna.losttales.client.diagnostics.LostTalesClientDiagnostics;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.gui.hud.HudPlacementLayout;
import com.ninuna.losttales.gui.hud.compass.marker.LostTalesCompassMarker;
import com.ninuna.losttales.gui.hud.compass.marker.LostTalesCompassMarkerBatchBuilder;
import com.ninuna.losttales.gui.hud.compass.marker.LostTalesCompassMarkerIcon;
import com.ninuna.losttales.gui.hud.compass.marker.LostTalesCompassMarkerProvider;
import com.ninuna.losttales.gui.hud.compass.marker.LostTalesCompassMarkerRenderItem;
import com.ninuna.losttales.gui.hud.compass.marker.LostTalesDirectionCompassMarkerProvider;
import com.ninuna.losttales.gui.hud.compass.marker.LostTalesHostileCompassMarkerProvider;
import com.ninuna.losttales.gui.hud.compass.marker.LostTalesFellowshipCompassMarkerProvider;
import com.ninuna.losttales.gui.hud.compass.marker.LostTalesStaticCompassMarkerProvider;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;
import org.lwjgl.opengl.GL11;

public class LostTalesCompassHudRenderer {
    public static final ResourceLocation COMPASS_HUD_TEXTURE = new ResourceLocation(LostTalesMetaData.MOD_ID, "textures/gui/compass_hud.png");

    // Real pixel size of the sprite, used as UV denominators. Must match the PNG exactly.
    public static final int COMPASS_HUD_TEXTURE_WIDTH = 257;
    public static final int COMPASS_HUD_TEXTURE_HEIGHT = 32;

    public static final int COMPASS_WIDTH = COMPASS_HUD_TEXTURE_WIDTH;

    public static final int COMPASS_HEIGHT = 24;
    public static final int MAP_MARKER_DISTANCE_LABEL_OFFSET_Y = 4;
    static final int LABEL_ROOM_ABOVE = 9 + MAP_MARKER_DISTANCE_LABEL_OFFSET_Y;
    private static final int PLACEMENT_HEIGHT = LABEL_ROOM_ABOVE + 42;
    static final int VERTICAL_ARROW_TEXTURE_V = 25;

    public static final int MAP_MARKER_OFFSET_Y = 8;
    public static final int MAP_MARKER_NAME_LABEL_OFFSET_Y = 3;
    public static final float MAP_MARKER_SCALE_MODIFIER = 0.18F;
    public static final float MAP_MARKER_DISTANCE_FADE_IN_FLOOR_ALPHA = 0.4F;
    public static final float MAP_MARKER_SHADOW_ALPHA = 1.0F;
    public static final int MAP_MARKER_VERTICAL_ARROW_INDICATOR_OFFSET_X = 2;
    public static final int MAP_MARKER_BEGIN_EDGE_FADE_OUT_OFFSET = 24;
    public static final int MAP_MARKER_BEGIN_CENTER_FOCUS_OFFSET = 26;
    public static final int MAP_MARKER_FOCUS_EDGE_FADE_OUT_WIDTH = 22;
    private static final float MAP_MARKER_FOCUS_LATCH_ALPHA = 0.98F;
    private static final int MAP_MARKER_MIN_TEXT_ALPHA = 4;
    private static final int MAP_MARKER_LABEL_COLOR =
            LostTalesColors.rgb(LostTalesColors.HUD_LABEL);

    private static final List<LostTalesCompassMarkerProvider> MARKER_PROVIDERS = createMarkerProviders();
    private static final LostTalesCompassHeightIndicatorAnimation HEIGHT_INDICATOR_ANIMATION =
            new LostTalesCompassHeightIndicatorAnimation();
    private static String focusedMarkerStateKey;
    private static boolean focusedMarkerLabelLatched;
    private static float focusedMarkerLastEffectAlpha;

    private LostTalesCompassHudRenderer() {}

    public static int getPlacementWidth() {
        return COMPASS_WIDTH;
    }

    public static int getPlacementHeight() {
        return PLACEMENT_HEIGHT;
    }

    public static void render(Minecraft minecraft, float partialTicks) {
        if (!LostTalesConfig.showLostTalesHud || !LostTalesConfig.showCompassHud || minecraft == null || minecraft.thePlayer == null || minecraft.theWorld == null || minecraft.gameSettings.hideGUI) {
            return;
        }

        ScaledResolution resolution = new ScaledResolution(minecraft, minecraft.displayWidth, minecraft.displayHeight);
        int width = resolution.getScaledWidth();
        int height = resolution.getScaledHeight();

        int displayRadiusDeg = MathHelper.clamp_int(LostTalesConfig.compassHudDisplayRadius, 45, 225);
        HudPlacementLayout.Bounds placement = HudPlacementLayout.calculate(
                width, height, COMPASS_WIDTH, PLACEMENT_HEIGHT,
                LostTalesConfig.compassHudOffsetX,
                LostTalesConfig.compassHudOffsetY);
        int compassX = placement.x;
        int compassY = placement.y + LABEL_ROOM_ABOVE;
        // COMPASS_WIDTH is odd, so integer halving would put markers half a pixel left of centre.
        float centerX = compassX + COMPASS_WIDTH / 2.0F;

        float pxPerDeg = (float) COMPASS_WIDTH / (float) displayRadiusDeg;
        float viewYaw = ThirdPersonCameraController.resolveViewYaw(
                minecraft.thePlayer.prevRotationYaw,
                minecraft.thePlayer.rotationYaw,
                partialTicks);
        float normalizedYaw = LostTalesCompassHudRenderHelper.normalizeViewYaw(viewYaw);

        GL11.glPushMatrix();
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_DEPTH_TEST);

        LostTalesCompassHudRenderHelper.drawTexturedRectNoAlphaTest(
                minecraft,
                COMPASS_HUD_TEXTURE,
                compassX,
                compassY,
                0,
                0,
                COMPASS_WIDTH,
                COMPASS_HEIGHT,
                COMPASS_HUD_TEXTURE_WIDTH,
                COMPASS_HUD_TEXTURE_HEIGHT,
                1.0F
        );

        renderMarkers(minecraft, compassY, centerX, normalizedYaw, pxPerDeg, displayRadiusDeg, partialTicks);

        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glPopMatrix();
    }

    private static void renderMarkers(Minecraft minecraft, int compassY, float centerX, float yawDeg, float pxPerDeg, int visibleDeg, float partialTicks) {
        List<LostTalesCompassMarker> markers = collectMarkers(minecraft, partialTicks);
        if (markers.isEmpty()) {
            resetFocusedMarkerState();
            return;
        }

        LostTalesCompassHudRenderHelper.PlayerPos playerPos = LostTalesCompassHudRenderHelper.lerpPlayerPos(minecraft.thePlayer, partialTicks);
        LostTalesCompassMarkerBatchBuilder.LostTalesCompassMarkerBatch batch = LostTalesCompassMarkerBatchBuilder.build(markers, playerPos, yawDeg, pxPerDeg, visibleDeg, centerX, focusedMarkerStateKey);
        if (batch.renderItems.isEmpty()) {
            resetFocusedMarkerState();
            return;
        }

        float focusedEffectAlpha = updateFocusedMarkerEffectAlpha(batch);

        for (LostTalesCompassMarkerRenderItem item : batch.renderItems) {
            LostTalesCompassMarkerIcon icon = item.marker.getIcon();
            float scale = item.marker == batch.focusedMarker && item.marker.isScaleWithCenterFocus()
                    ? 1.0F + MAP_MARKER_SCALE_MODIFIER * focusedEffectAlpha
                    : 1.0F;
            float shadowAlpha = Math.min(MAP_MARKER_SHADOW_ALPHA, item.alpha);

            GL11.glPushMatrix();
            GL11.glTranslatef(item.x, compassY + MAP_MARKER_OFFSET_Y + LostTalesCompassMarkerIcon.HEIGHT / 2.0F, 0.0F);
            GL11.glScalef(scale, scale, 1.0F);
            LostTalesCompassHudRenderHelper.drawTexturedRectWithShadowTinted(
                    minecraft,
                    LostTalesCompassMarkerIcon.TEXTURE,
                    -LostTalesCompassMarkerIcon.ART_CENTER_X,
                    -LostTalesCompassMarkerIcon.HEIGHT,
                    icon.getU(),
                    icon.getV(),
                    LostTalesCompassMarkerIcon.WIDTH,
                    LostTalesCompassMarkerIcon.HEIGHT,
                    LostTalesCompassMarkerIcon.TEXTURE_WIDTH,
                    LostTalesCompassMarkerIcon.TEXTURE_HEIGHT,
                    item.marker.getRed(),
                    item.marker.getGreen(),
                    item.marker.getBlue(),
                    item.alpha,
                    shadowAlpha
            );
            GL11.glPopMatrix();
        }

        renderFocusedMarkerLabel(minecraft, compassY, batch, focusedEffectAlpha);
    }

    private static float updateFocusedMarkerEffectAlpha(LostTalesCompassMarkerBatchBuilder.LostTalesCompassMarkerBatch batch) {
        LostTalesCompassMarker marker = batch.focusedMarker;
        if (marker == null || batch.focusFadeOutAlpha <= 0.0F) {
            resetFocusedMarkerState();
            return 0.0F;
        }

        String stateKey = LostTalesCompassMarkerBatchBuilder.getFocusStateKey(marker);
        boolean targetChanged = focusedMarkerStateKey == null || !focusedMarkerStateKey.equals(stateKey);
        if (targetChanged) {
            focusedMarkerLabelLatched = focusedMarkerLastEffectAlpha >= (float) MAP_MARKER_MIN_TEXT_ALPHA / 255.0F;
            focusedMarkerStateKey = stateKey;
        }

        if (!focusedMarkerLabelLatched && batch.focusFadeInAlpha >= MAP_MARKER_FOCUS_LATCH_ALPHA) {
            focusedMarkerLabelLatched = true;
        }

        float alpha = focusedMarkerLabelLatched
                ? batch.focusFadeOutAlpha
                : Math.min(batch.focusFadeInAlpha, batch.focusFadeOutAlpha);
        alpha = MathHelper.clamp_float(alpha, 0.0F, 1.0F);

        if (alpha <= 0.0F) {
            resetFocusedMarkerState();
        } else {
            focusedMarkerLastEffectAlpha = alpha;
        }
        return alpha;
    }

    private static void resetFocusedMarkerState() {
        focusedMarkerStateKey = null;
        focusedMarkerLabelLatched = false;
        focusedMarkerLastEffectAlpha = 0.0F;
        HEIGHT_INDICATOR_ANIMATION.reset();
    }

    private static void renderFocusedMarkerLabel(Minecraft minecraft, int compassY, LostTalesCompassMarkerBatchBuilder.LostTalesCompassMarkerBatch batch, float focusedEffectAlpha) {
        LostTalesCompassMarker marker = batch.focusedMarker;
        if (marker == null || focusedEffectAlpha <= 0.0F || marker.getName() == null || marker.getName().length() == 0) {
            HEIGHT_INDICATOR_ANIMATION.reset();
            return;
        }

        FontRenderer fontRenderer = minecraft.fontRenderer;
        float labelAlphaF = MathHelper.clamp_float(focusedEffectAlpha * batch.focusDistanceAlpha, 0.0F, 1.0F);
        int alpha = MathHelper.clamp_int((int) (labelAlphaF * 255.0F), 0, 255);

        // FontRenderer treats alpha 0 to 3 as no alpha and draws it fully opaque. The edge fade can
        // reach those values and the label would flash, so skip the draw there.
        if (alpha < MAP_MARKER_MIN_TEXT_ALPHA) {
            HEIGHT_INDICATOR_ANIMATION.reset();
            return;
        }

        int color = (alpha << 24) | MAP_MARKER_LABEL_COLOR;
        int nameY = compassY + COMPASS_HEIGHT + MAP_MARKER_NAME_LABEL_OFFSET_Y;
        int distY = compassY - fontRenderer.FONT_HEIGHT - MAP_MARKER_DISTANCE_LABEL_OFFSET_Y;

        float labelX = batch.focusedPx;

        LostTalesCompassHudRenderHelper.drawCenteredString(fontRenderer, marker.getName(), labelX, nameY, color, true);

        if (!marker.isShowDistanceLabel()) {
            HEIGHT_INDICATOR_ANIMATION.reset();
            return;
        }

        double distBlocks = Math.sqrt(batch.dx * batch.dx
                + batch.dy * batch.dy + batch.dz * batch.dz);
        String distLabel = StatCollector.translateToLocalFormatted(
                "gui.losttales.compass.distance",
                Long.valueOf(Math.round(distBlocks)));
        LostTalesCompassHudRenderHelper.drawCenteredString(
                fontRenderer, distLabel, labelX, distY, color, true);

        double deltaY = batch.dy;
        if (Math.abs(deltaY) < 5.0D) {
            HEIGHT_INDICATOR_ANIMATION.reset();
            return;
        }

        float distLabelInkHalfWidth = Math.max(0,
                fontRenderer.getStringWidth(distLabel) - 1) / 2.0F;
        float arrowX = labelX + distLabelInkHalfWidth
                + MAP_MARKER_VERTICAL_ARROW_INDICATOR_OFFSET_X;
        int tier = Math.abs(deltaY) >= 10.0D ? 2 : 1;
        int screenDirection = deltaY > 0.0D ? -1 : 1;
        renderHeightIndicator(minecraft, marker, arrowX, distY,
                labelAlphaF, screenDirection, tier);
    }

    private static void renderHeightIndicator(
            Minecraft minecraft, LostTalesCompassMarker marker,
            float arrowX, float arrowY, float labelAlpha,
            int screenDirection, int tier) {
        final int arrowWidth = 5;
        final int arrowHeight = 3;
        final int arrowStrideY = 4;
        int textureU = screenDirection < 0 ? 0 : 6;
        String markerKey = LostTalesCompassMarkerBatchBuilder
                .getFocusStateKey(marker);
        LostTalesCompassHeightIndicatorAnimation.Frame frame =
                HEIGHT_INDICATOR_ANIMATION.frame(markerKey,
                        screenDirection, tier, System.nanoTime());

        for (int index = 0; index < frame.getArrowCount(); index++) {
            LostTalesCompassHeightIndicatorAnimation.Pose pose =
                    frame.getPose(index);
            float alpha = labelAlpha * pose.getAlpha();
            if (alpha <= 0.001F) {
                continue;
            }

            float centerY = arrowY + index * arrowStrideY
                    + arrowHeight * 0.5F + pose.getOffsetY();
            GL11.glPushMatrix();
            GL11.glTranslatef(arrowX + arrowWidth * 0.5F,
                    centerY, 0.0F);
            GL11.glScalef(pose.getScaleX(), pose.getScaleY(), 1.0F);
            LostTalesCompassHudRenderHelper.drawTexturedRectWithShadowTinted(
                    minecraft,
                    COMPASS_HUD_TEXTURE,
                    -arrowWidth * 0.5F,
                    -arrowHeight * 0.5F,
                    textureU,
                    VERTICAL_ARROW_TEXTURE_V,
                    arrowWidth,
                    arrowHeight,
                    COMPASS_HUD_TEXTURE_WIDTH,
                    COMPASS_HUD_TEXTURE_HEIGHT,
                    pose.getBrightness(),
                    pose.getBrightness(),
                    pose.getBrightness(),
                    alpha,
                    Math.min(MAP_MARKER_SHADOW_ALPHA, alpha)
            );
            GL11.glPopMatrix();
        }
    }

    private static List<LostTalesCompassMarker> collectMarkers(Minecraft minecraft, float partialTicks) {
        List<LostTalesCompassMarker> markers = new ArrayList<LostTalesCompassMarker>();
        for (LostTalesCompassMarkerProvider provider : MARKER_PROVIDERS) {
            try {
                List<LostTalesCompassMarker> collected = provider.collectMarkers(minecraft, partialTicks);
                if (collected != null && !collected.isEmpty()) {
                    markers.addAll(collected);
                }
            } catch (Throwable throwable) {
                LostTalesClientDiagnostics.warnOnce(
                        "compass-provider-" + provider.getClass().getName(),
                        "A compass marker provider failed, its markers are skipped",
                        throwable);
            }
        }
        return markers;
    }

    private static List<LostTalesCompassMarkerProvider> createMarkerProviders() {
        List<LostTalesCompassMarkerProvider> providers = new ArrayList<LostTalesCompassMarkerProvider>();
        providers.add(new LostTalesDirectionCompassMarkerProvider());
        providers.add(new LostTalesStaticCompassMarkerProvider());
        providers.add(new LostTalesFellowshipCompassMarkerProvider());
        providers.add(new LostTalesHostileCompassMarkerProvider());
        return Collections.unmodifiableList(providers);
    }
}
