package com.ninuna.losttales.client.chat;

import java.util.Random;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.PositionedSound;
import net.minecraft.util.ResourceLocation;

// Vanilla has no public non-positional constructor with a custom volume, hence the subclass. Pitch
// and volume vary a little each time, so a burst of mentions sounds like several chimes.
final class LostTalesChatPingSound extends PositionedSound {
    private static final float VOLUME = 0.4F;
    private static final float PITCH_VARIATION = 0.06F;
    private static final float VOLUME_VARIATION = 0.15F;
    private static final Random VARIATION = new Random();

    LostTalesChatPingSound(ResourceLocation sound) {
        super(sound);
        this.volume = VOLUME * (1.0F + spread() * VOLUME_VARIATION);
        this.field_147663_c = 1.0F + spread() * PITCH_VARIATION;
        this.repeat = false;
        this.field_147665_h = 0;
        this.field_147666_i = ISound.AttenuationType.NONE;
    }

    private static float spread() {
        return (VARIATION.nextFloat() + VARIATION.nextFloat()) - 1.0F;
    }
}
