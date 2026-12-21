package com.ninuna.losttales.client.render.player;

import com.ninuna.losttales.character.registry.CharacterBodyModelDefinition;
import com.ninuna.losttales.character.registry.CharacterBodyModelRegistry;
import com.ninuna.losttales.client.character.CharacterGearPreview;
import cpw.mods.fml.common.FMLLog;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.entity.player.EntityPlayer;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

// A renderer that fails to build is logged once and its players fall back to vanilla.
public final class LostTalesRaceAwarePlayerRenderer extends RenderPlayer {

    private final Map<String, LostTalesConfiguredPlayerRenderer> renderers =
            new HashMap<String, LostTalesConfiguredPlayerRenderer>();
    private final Set<String> failed = new HashSet<String>();

    @Override
    public void doRender(AbstractClientPlayer player,
                         double x, double y, double z,
                         float entityYaw, float partialTicks) {
        CharacterGearPreview.Dressing dressing = CharacterGearPreview.dress(player);
        try {
            LostTalesConfiguredPlayerRenderer renderer = rendererFor(player);
            if (renderer == null) {
                super.doRender(player, x, y, z, entityYaw, partialTicks);
                return;
            }
            renderer.setRenderManager(RenderManager.instance);
            renderer.doRender(player, x, y, z, entityYaw, partialTicks);
        } finally {
            CharacterGearPreview.undress(dressing);
        }
    }

    @Override
    public void renderFirstPersonArm(EntityPlayer player) {
        LostTalesConfiguredPlayerRenderer renderer = rendererFor(player);
        if (renderer == null) {
            super.renderFirstPersonArm(player);
            return;
        }
        renderer.setRenderManager(RenderManager.instance);
        renderer.renderFirstPersonArm(player);
    }

    private LostTalesConfiguredPlayerRenderer rendererFor(EntityPlayer player) {
        ResolvedPlayerAppearance appearance = PlayerAppearanceResolver.resolve(player);
        if (appearance == null) {
            return null;
        }
        String key = appearance.getRendererKey();
        LostTalesConfiguredPlayerRenderer renderer = this.renderers.get(key);
        if (renderer == null && !this.failed.contains(key)) {
            renderer = build(appearance);
            if (renderer == null) {
                this.failed.add(key);
            } else {
                this.renderers.put(key, renderer);
            }
        }
        return renderer;
    }

    private static LostTalesConfiguredPlayerRenderer build(ResolvedPlayerAppearance appearance) {
        String key = appearance.getRendererKey();
        try {
            CharacterBodyModelDefinition definition =
                    CharacterBodyModelRegistry.get(appearance.getModelId());
            LostTalesConfiguredPlayerRenderer renderer =
                    LostTalesPlayerBodyModelFactory.create(definition,
                            appearance.getLayout(), appearance.getArmsId(),
                            appearance.getChestTypeId());
            if (renderer != null && renderer.isConfigured()) {
                return renderer;
            }
            FMLLog.warning("[losttales] Could not set up player body %s", key);
        } catch (Throwable throwable) {
            FMLLog.warning("[losttales] Player body %s was turned off: %s",
                    key, throwable.toString());
        }
        return null;
    }
}
