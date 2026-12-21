package com.ninuna.losttales.client.camera;

import com.ninuna.losttales.character.physics.CharacterCameraHook;
import com.ninuna.losttales.config.client.LostTalesThirdPersonConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.EntityLivingBase;
import org.lwjgl.opengl.GL11;

// Lets a screen show the player's character by moving the camera, like Skyrim does. Only the view
// changes. The player's rotation and position stay as they are.
public final class ThirdPersonCameraInspection {

    private static final float VANILLA_EYE_HEIGHT = 1.62F;
    private static final double DEFAULT_FOV = 70.0D;

    private static Object owner;
    private static int previousPerspective;
    private static float yawOffset;
    private static float pitch;
    private static float zoom = 1.0F;
    private static double screenX;
    private static double screenY;
    private static double heightFraction = 0.5D;
    private static double focus = 0.5D;
    private static double lastFov = DEFAULT_FOV;
    private static Placement placement;

    private ThirdPersonCameraInspection() {}

    public static boolean isAvailable() {
        return Boolean.getBoolean(ThirdPersonCameraHooks.ACTIVE_PROPERTY);
    }

    public static synchronized void begin(Object screen, Minecraft minecraft) {
        if (screen == null || minecraft == null || minecraft.gameSettings == null) {
            return;
        }
        if (owner != screen) {
            previousPerspective = minecraft.gameSettings.thirdPersonView;
            owner = screen;
            resetFraming();
        }
        minecraft.gameSettings.thirdPersonView = 1;
    }

    private static void resetFraming() {
        placement = null;
        yawOffset = 0.0F;
        pitch = 0.0F;
        zoom = 1.0F;
        screenX = 0.0D;
        screenY = 0.0D;
        heightFraction = 0.5D;
        focus = 0.5D;
    }

    public static synchronized void frame(Object screen, float orbitYaw,
                                          float orbitPitch, float magnification,
                                          double subjectScreenX, double subjectScreenY,
                                          double subjectHeight, double subjectFocus) {
        if (screen == null || owner != screen) {
            return;
        }
        yawOffset = orbitYaw;
        pitch = orbitPitch;
        zoom = magnification;
        screenX = subjectScreenX;
        screenY = subjectScreenY;
        heightFraction = subjectHeight;
        focus = subjectFocus;
    }

    public static synchronized void end(Object screen, Minecraft minecraft) {
        if (screen == null || owner != screen) {
            return;
        }
        owner = null;
        placement = null;
        restorePerspective(minecraft);
    }

    // A screen holding the camera gets no other chance to give the perspective back, so it's given
    // back here.
    public static synchronized void reset() {
        if (owner != null) {
            restorePerspective(Minecraft.getMinecraft());
        }
        owner = null;
        resetFraming();
        lastFov = DEFAULT_FOV;
    }

    private static void restorePerspective(Minecraft minecraft) {
        if (minecraft != null && minecraft.gameSettings != null
                && minecraft.gameSettings.thirdPersonView == 1) {
            minecraft.gameSettings.thirdPersonView = previousPerspective;
        }
    }

    public static synchronized boolean isActive(Minecraft minecraft,
                                                EntityLivingBase viewEntity) {
        return owner != null && minecraft != null && viewEntity != null
                && minecraft.currentScreen == owner
                && minecraft.thePlayer != null
                && minecraft.thePlayer == viewEntity
                && minecraft.renderViewEntity == viewEntity
                && minecraft.gameSettings != null
                && minecraft.gameSettings.thirdPersonView > 0
                && !minecraft.gameSettings.debugCamEnable
                && viewEntity.isEntityAlive();
    }

    static synchronized double resolveDistance(EntityLivingBase viewEntity,
                                               float partialTicks) {
        placement = place(viewEntity, partialTicks);
        return placement.distance;
    }

    static synchronized float recordFov(float vanillaFov) {
        if (vanillaFov > 1.0F && vanillaFov < 179.0F) {
            lastFov = vanillaFov;
        }
        return vanillaFov;
    }

    // Undoes vanilla's third-person pull-back and puts the camera on the orbit. The steps are in
    // OpenGL's order.
    static synchronized void applyCameraOffset(EntityLivingBase viewEntity,
                                               float partialTicks,
                                               double actualDistance) {
        Placement current = placement != null
                ? placement : place(viewEntity, partialTicks);
        float entityYaw = viewEntity.prevRotationYaw
                + (viewEntity.rotationYaw - viewEntity.prevRotationYaw) * partialTicks;
        float entityPitch = viewEntity.prevRotationPitch
                + (viewEntity.rotationPitch - viewEntity.prevRotationPitch) * partialTicks;
        GL11.glTranslatef((float)-current.side, (float)-current.vertical, 0.0F);
        GL11.glTranslatef(0.0F, 0.0F, (float)-current.distance);
        GL11.glRotatef((float)current.pitch, 1.0F, 0.0F, 0.0F);
        GL11.glRotatef((float)(current.yaw + 180.0D), 0.0F, 1.0F, 0.0F);
        GL11.glTranslatef(0.0F, (float)current.drop, 0.0F);
        GL11.glRotatef(-(entityYaw + 180.0F), 0.0F, 1.0F, 0.0F);
        GL11.glRotatef(-entityPitch, 1.0F, 0.0F, 0.0F);
        GL11.glTranslatef(0.0F, 0.0F, (float)actualDistance);
    }

    private static Placement place(EntityLivingBase viewEntity, float partialTicks) {
        Minecraft minecraft = Minecraft.getMinecraft();
        double partial = Math.max(0.0D, Math.min(1.0D, partialTicks));
        float cameraOffset = CharacterCameraHook.resolveCameraOffset(
                viewEntity, viewEntity.yOffset - VANILLA_EYE_HEIGHT);
        double eyeX = viewEntity.prevPosX + (viewEntity.posX - viewEntity.prevPosX) * partial;
        double eyeY = viewEntity.prevPosY + (viewEntity.posY - viewEntity.prevPosY) * partial
                - cameraOffset;
        double eyeZ = viewEntity.prevPosZ + (viewEntity.posZ - viewEntity.prevPosZ) * partial;
        double eyeAboveFeet = viewEntity.yOffset - cameraOffset;
        double drop = InspectionCameraMath.pivotDropBelowEye(
                viewEntity.height, eyeAboveFeet, focus);
        double bodyYaw = viewEntity.prevRenderYawOffset
                + CameraMath.wrapDegrees(viewEntity.renderYawOffset
                        - viewEntity.prevRenderYawOffset) * partial;
        double yaw = CameraMath.wrapDegrees(bodyYaw + 180.0D + yawOffset);
        double aspect = minecraft == null || minecraft.displayHeight <= 0
                ? 16.0D / 9.0D
                : minecraft.displayWidth / (double)minecraft.displayHeight;
        double distance = InspectionCameraMath.distanceFor(
                viewEntity.height, heightFraction, lastFov, zoom);
        double side = InspectionCameraMath.sideOffsetFor(distance, lastFov, aspect, screenX);
        double vertical = InspectionCameraMath.verticalOffsetFor(distance, lastFov, screenY);
        double allowed = distance;
        if (viewEntity.worldObj != null) {
            allowed = CameraCollisionResolver.resolveAllowedDistance(
                    ThirdPersonCameraHooks.createWorldRaycaster(viewEntity),
                    eyeX, eyeY - drop, eyeZ, yaw, pitch, distance, side, vertical,
                    Math.max(0.0D, LostTalesThirdPersonConfig.collisionPadding));
            allowed = Math.max(0.0D, Math.min(distance, allowed));
        }
        double share = distance <= 0.0D ? 0.0D : allowed / distance;
        return new Placement(yaw, pitch, allowed, side * share, vertical * share, drop);
    }

    private static final class Placement {
        final double yaw;
        final double pitch;
        final double distance;
        final double side;
        final double vertical;
        final double drop;

        Placement(double yaw, double pitch, double distance, double side,
                  double vertical, double drop) {
            this.yaw = yaw;
            this.pitch = pitch;
            this.distance = distance;
            this.side = side;
            this.vertical = vertical;
            this.drop = drop;
        }
    }
}
