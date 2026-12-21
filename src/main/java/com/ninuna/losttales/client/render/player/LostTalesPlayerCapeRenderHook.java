package com.ninuna.losttales.client.render.player;

import cpw.mods.fml.common.FMLLog;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraftforge.client.event.RenderPlayerEvent;

public final class LostTalesPlayerCapeRenderHook {

    private static final Set<String> DISABLED_MODELS = new HashSet<String>();

    private LostTalesPlayerCapeRenderHook() {}

    public static void onSpecialsPre(RenderPlayerEvent.Specials.Pre event) {
        if (event == null || event.isCanceled() || !event.renderCape
                || !(event.renderer instanceof LostTalesConfiguredPlayerRenderer)
                || !(event.entityPlayer instanceof AbstractClientPlayer)) {
            return;
        }

        ResolvedPlayerAppearance appearance =
                PlayerAppearanceResolver.resolve(event.entityPlayer);
        if (appearance == null) {
            return;
        }
        LostTalesConfiguredPlayerRenderer renderer =
                (LostTalesConfiguredPlayerRenderer)event.renderer;
        // Follows the model, not the race, since a race can use more than one model.
        String modelId = appearance.getModelId();
        if (DISABLED_MODELS.contains(modelId)) {
            return;
        }

        try {
            LostTalesPlayerCapeRenderer.render(
                    renderer,
                    modelId,
                    (AbstractClientPlayer)event.entityPlayer,
                    event.partialRenderTick);
            event.renderCape = false;
        } catch (Throwable throwable) {
            DISABLED_MODELS.add(modelId);
            FMLLog.warning(
                    "[losttales] Body-adjusted cape rendering is off for %s: %s",
                    modelId,
                    throwable.toString());
            // Left true so RenderPlayer falls back to vanilla.
        }
    }
}
