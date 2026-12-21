package com.ninuna.losttales.client.render.player;

import com.ninuna.losttales.character.registry.CharacterBodyModelDefinition;
import com.ninuna.losttales.character.registry.CharacterBodyModelRegistry;
import com.ninuna.losttales.character.registry.CharacterArmsRegistry;
import com.ninuna.losttales.character.registry.CharacterChestTypeRegistry;
import com.ninuna.losttales.character.registry.CharacterRaceDefinition;
import com.ninuna.losttales.character.registry.CharacterRaceRegistry;
import com.ninuna.losttales.character.registry.CharacterSkinDefinition;
import com.ninuna.losttales.character.registry.CharacterSkinLayout;
import com.ninuna.losttales.character.registry.CharacterSkinRegistry;
import com.ninuna.losttales.character.sync.CharacterAppearance;
import com.ninuna.losttales.client.character.ClientCharacterAppearanceCache;
import com.ninuna.losttales.client.skin.LostTalesAccountSkins;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

// Cached per player, recomputed only when the appearance cache hands out a new instance or the
// account skin is replaced. Render thread only.
public final class PlayerAppearanceResolver {

    private static final Map<UUID, Entry> RESOLVED = new HashMap<UUID, Entry>();
    private static final Map<String, ResourceLocation> TEXTURES =
            new HashMap<String, ResourceLocation>();

    private PlayerAppearanceResolver() {}

    public static ResolvedPlayerAppearance resolve(EntityPlayer player) {
        UUID playerId = player == null ? null : player.getUniqueID();
        if (playerId == null) {
            return null;
        }
        CharacterAppearance appearance = ClientCharacterAppearanceCache.get(playerId);
        Entry entry = RESOLVED.get(playerId);
        boolean rebuild = entry == null || entry.source != appearance;
        LostTalesAccountSkins.AccountSkin skin = null;
        if (rebuild || entry.skin != null) {
            skin = accountSkin(player);
            rebuild = rebuild || entry.skin != skin;
        }
        if (rebuild) {
            ResolvedPlayerAppearance resolved = appearance == null
                    ? resolveDefault(skin)
                    : resolve(playerId, appearance);
            if (resolved == null && appearance != null) {
                resolved = resolveDefault(skin);
            } else if (resolved != null && resolved.usesAccountSkin()
                    && skin != null) {
                resolved = resolved.withTexture(skin.getTexture());
            }
            entry = new Entry(appearance, resolved,
                    resolved != null && resolved.usesAccountSkin() ? skin : null);
            RESOLVED.put(playerId, entry);
        }
        return entry.resolved;
    }

    private static LostTalesAccountSkins.AccountSkin accountSkin(EntityPlayer player) {
        return player instanceof AbstractClientPlayer
                ? LostTalesAccountSkins.resolve((AbstractClientPlayer)player)
                : null;
    }

    static ResolvedPlayerAppearance resolve(UUID playerId, CharacterAppearance appearance) {
        if (appearance == null || !appearance.isPresent()) {
            return null;
        }
        if (appearance.isAccount()) {
            return new ResolvedPlayerAppearance(
                    CharacterBodyModelRegistry.LOSTTALES_PLAYER,
                    CharacterSkinLayout.MINECRAFT_64X64,
                    CharacterArmsRegistry.normalizeOrBroad(appearance.getArmsId()),
                    CharacterChestTypeRegistry.NONE,
                    1.0F, true, null);
        }
        String raceId = appearance.getRaceId();
        CharacterRaceDefinition race = CharacterRaceRegistry.get(raceId);
        if (race == null) {
            return null;
        }

        CharacterSkinDefinition skin = resolveSkin(playerId, appearance);
        String modelId = skin == null
                ? CharacterBodyModelRegistry.getDefaultModelId(raceId)
                : skin.getModelId();
        CharacterBodyModelDefinition model = CharacterBodyModelRegistry.get(modelId);
        if (model == null) {
            return null;
        }

        String chestTypeId = model.hasChestVariant()
                ? CharacterChestTypeRegistry.normalizeOrNone(appearance.getChestTypeId())
                : CharacterChestTypeRegistry.NONE;
        String armsId = model.supportsArms()
                ? CharacterArmsRegistry.normalizeOrBroad(appearance.getArmsId())
                : "";
        boolean accountSkin = skin != null && skin.isAccountSkin();
        ResourceLocation texture = skin == null || accountSkin ? null : textureFor(skin);
        CharacterSkinLayout layout = skin == null ? model.getLayout() : skin.getLayout();
        return new ResolvedPlayerAppearance(
                model.getId(), layout, armsId, chestTypeId,
                race.getRendererScale(), accountSkin, texture);
    }

    private static ResolvedPlayerAppearance resolveDefault(
            LostTalesAccountSkins.AccountSkin skin) {
        if (skin == null) {
            return null;
        }
        return new ResolvedPlayerAppearance(
                CharacterBodyModelRegistry.LOSTTALES_PLAYER,
                CharacterSkinLayout.MINECRAFT_64X64,
                skin.getArmsId(),
                CharacterChestTypeRegistry.NONE,
                1.0F,
                true,
                skin.getTexture());
    }

    public static void clear() {
        RESOLVED.clear();
    }

    // Picked by the character's id, so the same character always falls back to the same skin.
    private static CharacterSkinDefinition resolveSkin(
            UUID playerId, CharacterAppearance appearance) {
        CharacterSkinDefinition selected = CharacterSkinRegistry.get(appearance.getSkinId());
        if (selected != null && selected.isCompatibleWith(
                appearance.getRaceId(), appearance.getBodyTypeId())) {
            return selected;
        }
        UUID seed = appearance.getCharacterId() != null
                ? appearance.getCharacterId() : playerId;
        String fallbackId = CharacterSkinRegistry.getDefaultSkinId(
                appearance.getRaceId(), appearance.getBodyTypeId(), seed);
        return CharacterSkinRegistry.get(fallbackId);
    }

    private static ResourceLocation textureFor(CharacterSkinDefinition skin) {
        ResourceLocation texture = TEXTURES.get(skin.getId());
        if (texture == null) {
            texture = new ResourceLocation(skin.getTextureLocation());
            TEXTURES.put(skin.getId(), texture);
        }
        return texture;
    }

    private static final class Entry {
        private final CharacterAppearance source;
        private final ResolvedPlayerAppearance resolved;
        private final LostTalesAccountSkins.AccountSkin skin;

        private Entry(CharacterAppearance source, ResolvedPlayerAppearance resolved,
                      LostTalesAccountSkins.AccountSkin skin) {
            this.source = source;
            this.resolved = resolved;
            this.skin = skin;
        }
    }
}
