package com.ninuna.losttales.client.character;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;

import java.util.UUID;

public final class LostTalesClientAccount {

    private LostTalesClientAccount() {}

    public static UUID id() {
        Minecraft minecraft = Minecraft.getMinecraft();
        return minecraft == null || minecraft.thePlayer == null ? null
                : minecraft.thePlayer.getUniqueID();
    }

    public static UUID signedInId() {
        Minecraft minecraft = Minecraft.getMinecraft();
        return minecraft == null ? null : sessionId(minecraft);
    }

    private static UUID sessionId(Minecraft minecraft) {
        try {
            if (minecraft.getSession() == null) {
                return null;
            }
            GameProfile profile = minecraft.getSession().func_148256_e();
            return profile == null ? null : profile.getId();
        } catch (RuntimeException unavailable) {
            return null;
        }
    }
}
