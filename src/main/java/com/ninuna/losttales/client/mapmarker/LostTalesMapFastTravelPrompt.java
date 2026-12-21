package com.ninuna.losttales.client.mapmarker;

import com.ninuna.losttales.gui.style.LostTalesUiButtonMotion;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.resources.I18n;
import org.lwjgl.input.Keyboard;

@SideOnly(Side.CLIENT)
final class LostTalesMapFastTravelPrompt {
    enum Action {
        NONE,
        YES,
        NO,
        PLACE_MARKER,
        PREVIOUS,
        NEXT
    }

    private final String destinationName;
    private final String blockedReasonKey;
    private final boolean hasAlternatives;
    private final LostTalesUiButtonMotion yesMotion =
            new LostTalesUiButtonMotion(LostTalesUiButtonMotion.Character.LIFT);
    private final LostTalesUiButtonMotion noMotion =
            new LostTalesUiButtonMotion(LostTalesUiButtonMotion.Character.LIFT);
    private final LostTalesUiButtonMotion markerMotion =
            new LostTalesUiButtonMotion(LostTalesUiButtonMotion.Character.LIFT);
    private final LostTalesUiButtonMotion previousMotion =
            new LostTalesUiButtonMotion(LostTalesUiButtonMotion.Character.LIFT);
    private final LostTalesUiButtonMotion nextMotion =
            new LostTalesUiButtonMotion(LostTalesUiButtonMotion.Character.LIFT);

    LostTalesMapFastTravelPrompt(
            String destinationName, String blockedReasonKey,
            boolean hasAlternatives) {
        String normalized = destinationName == null
                ? "" : destinationName.trim();
        this.destinationName = normalized.length() == 0
                ? I18n.format("gui.losttales.map.fast_travel.unknown")
                : normalized;
        this.blockedReasonKey =
                blockedReasonKey == null || blockedReasonKey.length() == 0
                        ? null : blockedReasonKey;
        this.hasAlternatives = hasAlternatives;
    }

    boolean isTravelOffered() {
        return this.blockedReasonKey == null;
    }

    static float focusAnchorY(int screenWidth, int screenHeight) {
        return LostTalesMapChoicePrompt.focusAnchorY(
                screenWidth, screenHeight);
    }

    void render(LostTalesLotrMapGui gui, int mouseX, int mouseY,
                boolean canPlaceMarker) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (gui == null || minecraft == null
                || minecraft.fontRenderer == null) {
            return;
        }
        FontRenderer font = minecraft.fontRenderer;
        LostTalesMapPopupAnimation.begin(this);
        LostTalesMapChoicePrompt.Layout layout =
                LostTalesMapChoicePrompt.calculateLayout(
                        gui.width, gui.height);
        int pivotX = layout.x + layout.width / 2;
        int pivotY = layout.y + layout.height / 2;
        int localMouseX = LostTalesMapPopupAnimation.inverseMouseX(
                this, mouseX, pivotX);
        int localMouseY = LostTalesMapPopupAnimation.inverseMouseY(
                this, mouseY, pivotY);
        int[] litArea = new int[4];
        int[] visibleArea = LostTalesLotrMapMarkerIconOverlay
                .getSelectedMarkerFrame(gui, litArea) ? litArea : null;
        LostTalesMapChoicePrompt.renderShadeFixed(
                gui.width, gui.height, visibleArea);
        LostTalesMapPopupAnimation.push(this, pivotX, pivotY);
        try {
            LostTalesMapChoicePrompt.renderPanelContents(font, layout,
                    I18n.format("gui.losttales.map.fast_travel.prompt",
                            this.destinationName),
                    this.blockedReasonKey == null
                            ? null : I18n.format(this.blockedReasonKey));
            LostTalesMapChoicePrompt.drawButton(font, layout.first,
                    I18n.format("gui.losttales.map.fast_travel.yes"),
                    layout.first.contains(localMouseX, localMouseY),
                    isTravelOffered(), false, this.yesMotion);
            LostTalesMapChoicePrompt.drawButton(font, layout.second,
                    I18n.format("gui.losttales.map.fast_travel.no"),
                    layout.second.contains(localMouseX, localMouseY), true,
                    false, this.noMotion);
            LostTalesMapChoicePrompt.drawButton(font, layout.third,
                    I18n.format(
                            "gui.losttales.map.fast_travel.place_marker"),
                    layout.third.contains(localMouseX, localMouseY),
                    canPlaceMarker, false, this.markerMotion);
            if (this.hasAlternatives) {
                LostTalesMapChoicePrompt.drawStepArrow(
                        layout.previous, true,
                        layout.previous.contains(
                                localMouseX, localMouseY),
                        this.previousMotion);
                LostTalesMapChoicePrompt.drawStepArrow(
                        layout.next, false,
                        layout.next.contains(localMouseX, localMouseY),
                        this.nextMotion);
            }
        } finally {
            LostTalesMapPopupAnimation.pop();
        }
    }

    Action mouseClicked(int screenWidth, int screenHeight,
                        int mouseX, int mouseY, int button,
                        boolean canPlaceMarker) {
        if (button != 0) {
            return Action.NONE;
        }
        LostTalesMapChoicePrompt.Layout layout =
                LostTalesMapChoicePrompt.calculateLayout(
                        screenWidth, screenHeight);
        int pivotX = layout.x + layout.width / 2;
        int pivotY = layout.y + layout.height / 2;
        mouseX = LostTalesMapPopupAnimation.inverseMouseX(
                this, mouseX, pivotX);
        mouseY = LostTalesMapPopupAnimation.inverseMouseY(
                this, mouseY, pivotY);
        if (layout.first.contains(mouseX, mouseY)) {
            return isTravelOffered() ? Action.YES : Action.NONE;
        }
        if (layout.second.contains(mouseX, mouseY)) {
            return Action.NO;
        }
        if (canPlaceMarker && layout.third.contains(mouseX, mouseY)) {
            return Action.PLACE_MARKER;
        }
        if (this.hasAlternatives) {
            if (layout.previous.contains(mouseX, mouseY)) {
                return Action.PREVIOUS;
            }
            if (layout.next.contains(mouseX, mouseY)) {
                return Action.NEXT;
            }
        }
        return Action.NONE;
    }

    boolean isPointerOverAction(int screenWidth, int screenHeight,
                                int mouseX, int mouseY,
                                boolean canPlaceMarker) {
        return mouseClicked(screenWidth, screenHeight, mouseX, mouseY,
                0, canPlaceMarker) != Action.NONE;
    }

    Action keyTyped(int keyCode) {
        if (keyCode == Keyboard.KEY_ESCAPE
                || keyCode == Keyboard.KEY_N) {
            return Action.NO;
        }
        if (keyCode == Keyboard.KEY_RETURN
                || keyCode == Keyboard.KEY_NUMPADENTER
                || keyCode == Keyboard.KEY_Y) {
            return isTravelOffered() ? Action.YES : Action.NONE;
        }
        // The popup takes A and D from the map while it's open.
        if (keyCode == Keyboard.KEY_LEFT || keyCode == Keyboard.KEY_A) {
            return this.hasAlternatives ? Action.PREVIOUS : Action.NONE;
        }
        if (keyCode == Keyboard.KEY_RIGHT || keyCode == Keyboard.KEY_D) {
            return this.hasAlternatives ? Action.NEXT : Action.NONE;
        }
        return Action.NONE;
    }
}
