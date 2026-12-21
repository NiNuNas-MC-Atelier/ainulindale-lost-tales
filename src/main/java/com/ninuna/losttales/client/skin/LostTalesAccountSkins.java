package com.ninuna.losttales.client.skin;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.character.registry.CharacterArmsRegistry;
import com.ninuna.losttales.config.LostTalesConfig;
import com.mojang.authlib.GameProfile;
import com.ninuna.losttales.character.skin.AccountSkinProfile;
import com.ninuna.losttales.character.skin.ProfileTexturesDecoder;
import com.ninuna.losttales.util.LostTalesIdentifiers;
import cpw.mods.fml.common.FMLLog;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.IResource;
import net.minecraft.util.ResourceLocation;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

// Vanilla's skins/<hash> texture is left at 64x32 so skulls and LOTR's map heads keep working. The
// local player's textures arrive a moment after the entity is built, so an early answer gets
// replaced.
public final class LostTalesAccountSkins {

    public static final class AccountSkin {
        private final ResourceLocation texture;
        private final String armsId;
        private final boolean awaitingProfile;

        AccountSkin(ResourceLocation texture, String armsId,
                    boolean awaitingProfile) {
            this.texture = texture;
            this.armsId = armsId;
            this.awaitingProfile = awaitingProfile;
        }

        public ResourceLocation getTexture() {
            return this.texture;
        }

        public String getArmsId() {
            return this.armsId;
        }
    }

    private static final ResourceLocation VANILLA_DEFAULT_SKIN =
            new ResourceLocation("textures/entity/steve.png");
    private static final ResourceLocation DEFAULT_TEXTURE =
            new ResourceLocation(LostTalesMetaData.MOD_ID, "skins/default");
    private static final ResourceLocation OVERRIDE_TEXTURE =
            new ResourceLocation(LostTalesMetaData.MOD_ID, "skins/dev_override");
    private static final String TEXTURE_PREFIX = "skins/";

    private static final Map<UUID, AccountSkin> RESOLVED = new HashMap<UUID, AccountSkin>();
    private static BufferedImage defaultImage;
    private static boolean defaultRegistered;
    private static boolean overrideLogged;

    private LostTalesAccountSkins() {}

    public static AccountSkin resolve(AbstractClientPlayer player) {
        UUID playerId = player == null ? null : player.getUniqueID();
        if (playerId == null) {
            return defaultSkin(false);
        }
        AccountSkin skin = RESOLVED.get(playerId);
        if (skin == null
                || (skin.awaitingProfile && hasTextures(player.getGameProfile()))) {
            skin = create(player);
            RESOLVED.put(playerId, skin);
        }
        return skin;
    }

    public static AccountSkin forAccount(Minecraft minecraft, UUID playerId) {
        AbstractClientPlayer player = loadedPlayer(minecraft, playerId);
        return player == null ? defaultSkin(false) : resolve(player);
    }

    private static AbstractClientPlayer loadedPlayer(Minecraft minecraft,
                                                     UUID playerId) {
        if (minecraft == null || playerId == null) {
            return null;
        }
        if (minecraft.thePlayer != null
                && playerId.equals(minecraft.thePlayer.getUniqueID())) {
            return minecraft.thePlayer;
        }
        if (minecraft.theWorld == null || minecraft.theWorld.playerEntities == null) {
            return null;
        }
        for (Object value : minecraft.theWorld.playerEntities) {
            if (value instanceof AbstractClientPlayer
                    && playerId.equals(((AbstractClientPlayer)value).getUniqueID())) {
                return (AbstractClientPlayer)value;
            }
        }
        return null;
    }

    private static boolean hasTextures(GameProfile profile) {
        return profile != null && profile.getProperties() != null
                && profile.getProperties().containsKey(
                        ProfileTexturesDecoder.TEXTURES_PROPERTY);
    }

    public static void clear() {
        RESOLVED.clear();
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft != null && minecraft.getTextureManager() != null
                && minecraft.getTextureManager().getTexture(OVERRIDE_TEXTURE) != null) {
            minecraft.getTextureManager().deleteTexture(OVERRIDE_TEXTURE);
        }
    }

    private static AccountSkin create(AbstractClientPlayer player) {
        Minecraft minecraft = Minecraft.getMinecraft();
        AccountSkin override = resolveOverride(minecraft, player);
        if (override != null) {
            return override;
        }

        return resolveProfile(player.getGameProfile());
    }

    private static AccountSkin resolveProfile(GameProfile gameProfile) {
        Minecraft minecraft = Minecraft.getMinecraft();
        AccountSkinProfile profile = ProfileTexturesDecoder.decode(gameProfile);
        BufferedImage placeholder = defaultImage(minecraft);
        if (profile == null || placeholder == null) {
            return defaultSkin(!hasTextures(gameProfile));
        }

        ResourceLocation location = new ResourceLocation(
                LostTalesMetaData.MOD_ID, TEXTURE_PREFIX + profile.getHash());
        TextureManager textures = minecraft.getTextureManager();
        if (textures.getTexture(location) == null) {
            textures.loadTexture(location, new AccountSkinTexture(
                    placeholder,
                    new RemoteSkinSource(profile.getUrl(),
                            vanillaCachedCopy(minecraft, profile.getHash())),
                    "account skin " + profile.getHash()));
        }
        return new AccountSkin(location,
                profile.isSlim() ? CharacterArmsRegistry.SLENDER
                        : CharacterArmsRegistry.BROAD,
                false);
    }

    private static AccountSkin resolveOverride(Minecraft minecraft,
                                               AbstractClientPlayer player) {
        String path = LostTalesConfig.devSkinOverridePath;
        if (path == null || path.trim().length() == 0
                || minecraft == null || minecraft.thePlayer != player) {
            return null;
        }
        String configured = LostTalesIdentifiers.normalize(
                LostTalesConfig.devSkinOverrideArms);
        if (configured.indexOf(':') < 0) {
            configured = LostTalesMetaData.MOD_ID + ":" + configured;
        }
        String armsId = CharacterArmsRegistry.normalizeOrBroad(configured);
        TextureManager textures = minecraft.getTextureManager();
        if (textures.getTexture(OVERRIDE_TEXTURE) == null) {
            BufferedImage image = readOverride(new File(path.trim()));
            if (image == null) {
                return null;
            }
            textures.loadTexture(OVERRIDE_TEXTURE, new AccountSkinTexture(
                    image, null, "developer skin override"));
            if (!overrideLogged) {
                overrideLogged = true;
                FMLLog.info("[%s] Drawing the local player with the developer skin "
                        + "override %s (%s)", LostTalesMetaData.MOD_ID, path, armsId);
            }
        }
        return new AccountSkin(OVERRIDE_TEXTURE, armsId, false);
    }

    private static BufferedImage readOverride(File file) {
        try {
            BufferedImage image = file.isFile() ? SkinImageNormalizer.readSkin(file) : null;
            BufferedImage normalized = SkinImageNormalizer.normalize(image);
            if (normalized == null) {
                FMLLog.warning("[%s] Developer skin override %s is not a 64x32 or 64x64 PNG",
                        LostTalesMetaData.MOD_ID, file);
            }
            return normalized;
        } catch (IOException failure) {
            FMLLog.warning("[%s] Developer skin override %s could not be read: %s",
                    LostTalesMetaData.MOD_ID, file, failure.toString());
            return null;
        }
    }

    private static AccountSkin defaultSkin(boolean awaitingProfile) {
        Minecraft minecraft = Minecraft.getMinecraft();
        BufferedImage image = defaultImage(minecraft);
        if (image == null) {
            // The vanilla default is 64x32. The model samples it wrong, but the player still shows.
            return new AccountSkin(VANILLA_DEFAULT_SKIN,
                    CharacterArmsRegistry.BROAD, awaitingProfile);
        }
        if (!defaultRegistered) {
            defaultRegistered = true;
            minecraft.getTextureManager().loadTexture(DEFAULT_TEXTURE,
                    new AccountSkinTexture(image, null, "default skin"));
        }
        return new AccountSkin(DEFAULT_TEXTURE, CharacterArmsRegistry.BROAD,
                awaitingProfile);
    }

    private static BufferedImage defaultImage(Minecraft minecraft) {
        if (defaultImage != null) {
            return defaultImage;
        }
        if (minecraft == null || minecraft.getResourceManager() == null) {
            return null;
        }
        InputStream stream = null;
        try {
            IResource resource = minecraft.getResourceManager().getResource(VANILLA_DEFAULT_SKIN);
            stream = resource.getInputStream();
            defaultImage = SkinImageNormalizer.normalize(ImageIO.read(stream));
        } catch (IOException failure) {
            FMLLog.warning("[%s] Could not read the default player skin: %s",
                    LostTalesMetaData.MOD_ID, failure.toString());
        } finally {
            if (stream != null) {
                try {
                    stream.close();
                } catch (IOException ignored) {
                    // Nothing left to release.
                }
            }
        }
        return defaultImage;
    }

    // Vanilla's own download cache. Read only, never written.
    private static File vanillaCachedCopy(Minecraft minecraft, String hash) {
        return VanillaSkinCacheAccess.cachedCopy(minecraft, hash);
    }
}
