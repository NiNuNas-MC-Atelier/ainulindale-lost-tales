package com.ninuna.losttales.client.render.player;

import com.ninuna.losttales.character.registry.CharacterBodyModelDefinition;
import com.ninuna.losttales.character.registry.CharacterArmsRegistry;
import com.ninuna.losttales.character.registry.CharacterChestTypeRegistry;
import com.ninuna.losttales.character.registry.CharacterSkinLayout;
import net.minecraft.client.model.ModelBiped;

final class LostTalesPlayerBodyModelFactory {

    private static final float OUTER_ARMOR_INFLATION = 1.0F;
    private static final float LEGGINGS_INFLATION = 0.5F;

    private LostTalesPlayerBodyModelFactory() {}

    static ModelBiped createMainModel(
            CharacterBodyModelDefinition definition, CharacterSkinLayout layout,
            String armsId, String chestTypeId) {
        if (definition == null || layout == null) {
            return null;
        }
        PlayerBodyShape shape = PlayerBodyShape.forModelId(definition.getId());
        if (shape == null) {
            return null;
        }
        return new LostTalesPlayerModel(0.0F,
                CharacterArmsRegistry.SLENDER.equals(armsId), shape, layout,
                CharacterChestTypeRegistry.get(chestTypeId), false);
    }

    // Inflation 0 for the body, 1.0 for armour and 0.5 for leggings, like vanilla's RenderPlayer.
    // Armour always has broad arms.
    static LostTalesConfiguredPlayerRenderer create(
            CharacterBodyModelDefinition definition, CharacterSkinLayout layout,
            String armsId, String chestTypeId) {
        if (definition == null || layout == null) {
            return null;
        }
        PlayerBodyShape shape = PlayerBodyShape.forModelId(definition.getId());
        if (shape == null) {
            return null;
        }
        ModelBiped mainModel = createMainModel(
                definition, layout, armsId, chestTypeId);
        ModelBiped chestArmorModel = new LostTalesPlayerModel(
                OUTER_ARMOR_INFLATION, false, shape, layout, null, true);
        ModelBiped armorModel = new LostTalesPlayerModel(
                LEGGINGS_INFLATION, false, shape, layout, null, true);
        return new LostTalesConfiguredPlayerRenderer(
                definition, mainModel, chestArmorModel, armorModel);
    }
}
