package com.ninuna.losttales.client.event;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.accessory.inventory.LostTalesContainerPlayer;
import com.ninuna.losttales.accessory.player.AccessoryInventory;
import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatRoleCatalog;
import com.ninuna.losttales.client.LostTalesClientThread;
import com.ninuna.losttales.client.chat.ChatFeedPlacement;
import com.ninuna.losttales.client.chat.ChatLayout;
import com.ninuna.losttales.client.quest.ClientQuestNews;
import com.ninuna.losttales.client.window.PinnedWindows;
import com.ninuna.losttales.client.window.Stage;
import com.ninuna.losttales.client.window.WindowScreen;
import com.ninuna.losttales.config.client.ClientServerConfigCache;
import com.ninuna.losttales.client.accessory.ClientAccessoryEffectCache;
import com.ninuna.losttales.client.accessory.ConcealedShade;
import com.ninuna.losttales.client.accessory.ConcealmentView;
import com.ninuna.losttales.client.accessory.WraithWorldVisualEffect;
import com.ninuna.losttales.character.identity.PlayableIdentity;
import com.ninuna.losttales.character.sync.CharacterAppearance;
import com.ninuna.losttales.client.camera.ThirdPersonCameraRuntime;
import com.ninuna.losttales.client.camera.ThirdPersonCrosshairRenderer;
import com.ninuna.losttales.client.camera.ThirdPersonExplosionMotionHandler;
import com.ninuna.losttales.client.camera.ThirdPersonHeadRenderHook;
import com.ninuna.losttales.client.camera.ThirdPersonProjectileTrajectoryRenderer;
import com.ninuna.losttales.client.cache.LostTalesClientMobAggroCache;
import com.ninuna.losttales.client.cache.LostTalesClientQuickLootCache;
import com.ninuna.losttales.client.character.CharacterClientTaskQueue;
import com.ninuna.losttales.gui.hud.LostTalesNotificationHud;
import com.ninuna.losttales.client.render.player.LostTalesCharacterFigureRenderer;
import com.ninuna.losttales.client.character.ClientCharacterAppearanceCache;
import com.ninuna.losttales.client.character.ClientCharacterCreationCatalogCache;
import com.ninuna.losttales.client.character.ClientCharacterProfileCache;
import com.ninuna.losttales.client.character.ClientLoreCharacterCache;
import com.ninuna.losttales.client.character.ClientCharacterRosterCache;
import com.ninuna.losttales.gui.screen.character.FirstVisit;
import com.ninuna.losttales.client.character.ClientCharacterRacePhysics;
import com.ninuna.losttales.client.window.WindowSession;
import com.ninuna.losttales.client.chat.ChatSpeechBubbles;
import com.ninuna.losttales.client.chat.LostTalesSpeechBubbleRenderer;
import com.ninuna.losttales.client.chat.ClientChatChannelState;
import com.ninuna.losttales.client.chat.ClientChatIgnores;
import com.ninuna.losttales.client.chat.ClientChatDrafts;
import com.ninuna.losttales.client.chat.ClientChatReadMarks;
import com.ninuna.losttales.client.chat.ClientChatSession;
import com.ninuna.losttales.client.chat.ClientChatChannelViews;
import com.ninuna.losttales.client.chat.ClientChatDeliveryMarks;
import com.ninuna.losttales.client.chat.ClientChatTypingState;
import com.ninuna.losttales.client.chat.ClientChatShowcaseStore;
import com.ninuna.losttales.client.chat.LostTalesChatPresentation;
import com.ninuna.losttales.client.input.LostTalesInputIconRenderer;
import com.ninuna.losttales.client.camera.StageLight;
import com.ninuna.losttales.client.gui.LostTalesGuiInventory;
import com.ninuna.losttales.client.gui.LostTalesGuiPointerTargets;
import com.ninuna.losttales.client.gui.animation.LostTalesGuiAnimations;
import com.ninuna.losttales.client.gui.LostTalesHudFade;
import com.ninuna.losttales.client.gui.LostTalesPlayerListOverlay;
import com.ninuna.losttales.client.gui.tooltip.LostTalesTooltipSlots;
import com.ninuna.losttales.client.mapmarker.LostTalesClientMapMarkerNotificationStore;
import com.ninuna.losttales.client.mapmarker.LostTalesClientMapMarkerStore;
import com.ninuna.losttales.client.mapmarker.LostTalesClientWaystoneTravelContext;
import com.ninuna.losttales.client.mapmarker.LostTalesLotrMapGui;
import com.ninuna.losttales.client.mapmarker.LostTalesPointer;
import com.ninuna.losttales.client.mapmarker.LostTalesMapDecorationRenderer;
import com.ninuna.losttales.client.mapmarker.LostTalesMapTerrainCache;
import com.ninuna.losttales.client.mapmarker.LostTalesMapTerrainRenderer;
import com.ninuna.losttales.client.mapmarker.LostTalesLotrMapStatics;
import com.ninuna.losttales.client.mapmarker.LostTalesMapViewMemory;
import com.ninuna.losttales.client.mapmarker.LostTalesLotrMapMarkerIconOverlay;
import com.ninuna.losttales.client.fellowship.ClientFellowshipIcons;
import com.ninuna.losttales.client.fellowship.ClientFellowshipMemberStatusCache;
import com.ninuna.losttales.client.fellowship.ClientFellowshipStateCache;
import com.ninuna.losttales.client.fellowship.ClientFellowshipTrackingCache;
import com.ninuna.losttales.client.fellowship.ClientFellowshipMarks;
import com.ninuna.losttales.client.quest.ClientQuestCatalog;
import com.ninuna.losttales.client.quest.ClientWorldQuests;
import com.ninuna.losttales.client.quest.LostTalesQuestConversationHooks;
import com.ninuna.losttales.client.quest.LostTalesClientQuestDefinitionStore;
import com.ninuna.losttales.client.quest.LostTalesClientQuestBannerStore;
import com.ninuna.losttales.client.quest.LostTalesClientQuestProgressStore;
import com.ninuna.losttales.client.render.player.LostTalesPlayerCapeRenderHook;
import com.ninuna.losttales.client.render.player.LostTalesCharacterHeadIconRenderer;
import com.ninuna.losttales.client.render.player.ChestPhysicsStates;
import com.ninuna.losttales.client.render.player.PlayerAppearanceResolver;
import com.ninuna.losttales.client.skin.LostTalesAccountSkins;
import com.ninuna.losttales.client.render.renderer.item.LostTalesItemRendererHammer;
import com.ninuna.losttales.client.render.renderer.item.LostTalesRendererLargeItems;
import com.ninuna.losttales.gui.hud.compass.LostTalesCompassHudRenderer;
import com.ninuna.losttales.gui.hud.loot.LostTalesQuickLootHudRenderer;
import com.ninuna.losttales.gui.hud.mapmarker.LostTalesMapMarkerHudRenderer;
import com.ninuna.losttales.gui.hud.fellowship.LostTalesFellowshipHudRenderer;
import com.ninuna.losttales.gui.hud.quest.LostTalesQuestTrackerRenderer;
import com.ninuna.losttales.gui.hud.quest.LostTalesWorldLabelRenderer;
import com.ninuna.losttales.gui.screen.quest.QuestJournalPage;
import com.ninuna.losttales.gui.style.LostTalesUiThemedSheet;
import com.ninuna.losttales.item.ELostTalesItem;
import com.ninuna.losttales.item.weapon.LostTalesItemBattleaxe;
import com.ninuna.losttales.item.weapon.LostTalesItemDagger;
import com.ninuna.losttales.item.weapon.LostTalesItemSpear;
import com.ninuna.losttales.item.weapon.LostTalesItemSword;
import com.ninuna.losttales.proxy.LostTalesClientProxy;
import com.ninuna.losttales.world.map.LostTalesMapOverlay;
import com.ninuna.losttales.compat.lotr.LotrRaceProfileAdapter;
import com.ninuna.losttales.chat.profanity.ChatProfanityCatalog;
import com.ninuna.losttales.client.chat.ClientChatMembers;
import com.ninuna.losttales.client.chat.ClientChatPresence;
import cpw.mods.fml.common.FMLLog;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.network.FMLNetworkEvent.ClientConnectedToServerEvent;
import cpw.mods.fml.common.network.FMLNetworkEvent.ClientDisconnectionFromServerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainerCreative;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraftforge.client.MinecraftForgeClient;
import com.ninuna.losttales.gui.screen.fellowship.FellowshipPage;
import lotr.client.gui.LOTRGuiFellowships;
import lotr.client.gui.LOTRGuiMap;
import lotr.client.gui.LOTRGuiMiniquestOffer;
import lotr.client.gui.LOTRGuiRedBook;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.event.entity.player.EntityInteractEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent17;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.world.WorldEvent;
import com.ninuna.losttales.client.chat.ChatFellowshipInvitationAnswers;
import com.ninuna.losttales.client.progression.ClientProgression;
import com.ninuna.losttales.progression.perk.PerkRuntime;

public class LostTalesClientEventHandler implements IResourceManagerReloadListener {

    public LostTalesClientEventHandler() {
        MinecraftForge.EVENT_BUS.register(this);
    }

    @Override
    public void onResourceManagerReload(IResourceManager resManager) {
        LostTalesMapTerrainRenderer.clear();
        WraithWorldVisualEffect.onResourceManagerReload();
        LostTalesInputIconRenderer.onResourceManagerReload(resManager);
        LostTalesMapOverlay.applyClientMap();
        LostTalesClientMapMarkerStore.reloadFromResources(resManager);
        LostTalesClientQuestDefinitionStore.reloadFromResources(resManager);
        LostTalesUiThemedSheet.forget(Minecraft.getMinecraft());
    }

    // FML fires this on the network thread and the clears below delete textures, so it hops to the
    // client thread. Connect hops the same way so they stay in order.
    @SubscribeEvent
    public void onClientDisconnect(ClientDisconnectionFromServerEvent event) {
        LostTalesClientThread.run(new Runnable() {
            @Override
            public void run() {
                clearSessionState();
            }
        });
    }

    private static void clearSessionState() {
        WindowSession.clear();
        LostTalesClientQuestProgressStore.clear();
        com.ninuna.losttales.client.quest.ClientQuestFellows.clear();
        LostTalesClientQuestBannerStore.clear();
        ClientQuestNews.clear();
        LostTalesClientQuestDefinitionStore.clearServerSentDefinitions();
        ClientWorldQuests.clear();
        ClientQuestCatalog.forget();
        ClientProgression.clear();
        PerkRuntime.clearClient();
        LostTalesClientMapMarkerNotificationStore.clear();
        LostTalesClientMapMarkerStore.clearGiverMarkers();
        LostTalesClientMapMarkerStore.forgetServerParts();
        LostTalesLotrMapMarkerIconOverlay.clearClientState();
        com.ninuna.losttales.client.mapmarker.LostTalesClientMapMarkerVisibility.clear();
        LostTalesMapDecorationRenderer.clearCache();
        LostTalesMapTerrainCache.clear();
        LostTalesMapTerrainRenderer.clear();
        LostTalesMapViewMemory.clear();
        LostTalesLotrMapStatics.clear();
        LostTalesClientWaystoneTravelContext.clear();
        LostTalesClientMobAggroCache.clear();
        LostTalesClientQuickLootCache.clear();
        LostTalesTooltipSlots.clear();
        com.ninuna.losttales.client.gui.inventory.LostTalesSmoothInventoryHooks.clear();
        ClientCharacterRosterCache.clear();
        FirstVisit.clear();
        // A queued roster sync from this world must not be applied in the next.
        CharacterClientTaskQueue.clear();
        LostTalesCharacterFigureRenderer.clear();
        ClientCharacterAppearanceCache.clear();
        ClientCharacterProfileCache.clear();
        com.ninuna.losttales.client.character.ClientCharacterGearCache.clear();
        com.ninuna.losttales.client.character.CharacterGearPreview.clear();
        PlayerAppearanceResolver.clear();
        LostTalesAccountSkins.clear();
        LostTalesCharacterHeadIconRenderer.clearAccountSkinCache();
        ChestPhysicsStates.clear();
        ClientCharacterCreationCatalogCache.clear();
        ClientLoreCharacterCache.clear();
        ClientFellowshipStateCache.clear();
        ClientFellowshipIcons.clear();
        ChatFellowshipInvitationAnswers.clear();
        ClientFellowshipMemberStatusCache.clear();
        ClientFellowshipTrackingCache.clear();
        ClientFellowshipMarks.clear();
        ChatSpeechBubbles.clear();
        ClientServerConfigCache.clear();
        com.ninuna.losttales.gui.style.LostTalesUiCutName.forgetAll();
        // Chat outlives a disconnect, since the game keeps its message history. It's cleared on
        // joining somewhere else, see onClientConnect.
        ClientChatTypingState.clear();
        ClientChatPresence.clear();
        com.ninuna.losttales.client.chat.ClientServerStatus.clear();
        ClientChatMembers.clear();
        ClientChatDeliveryMarks.clear();
        ClientChatReadMarks.save();
        ClientChatDrafts.save();
        ClientChatIgnores.clearSessionNames();
        ClientAccessoryEffectCache.clear();
        ConcealedShade.reset();
        LostTalesHudFade.reset();
        ChatFeedPlacement.reset();
        WraithWorldVisualEffect.reset();
        LostTalesQuickLootHudRenderer.resetHud();
        LotrRaceProfileAdapter.getInstance().clear();
        com.ninuna.losttales.character.registry.CharacterRaceRegistry.resetToBundled();
        com.ninuna.losttales.character.cape.CharacterCapeCatalog.resetToBundled();
        com.ninuna.losttales.accessory.Accessories.resetClient();
        com.ninuna.losttales.armour.Armour.resetClient();
        ThirdPersonCameraRuntime.resetSession();
    }

    // Rejoining the same address keeps the history and tabs. Joining anywhere else starts clean,
    // including vanilla's list.
    @SubscribeEvent
    public void onClientConnect(ClientConnectedToServerEvent event) {
        LostTalesClientThread.run(new Runnable() {
            @Override
            public void run() {
                beginSession();
            }
        });
    }

    private static void beginSession() {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (!ClientChatSession.resume(minecraft)) {
            if (minecraft != null && minecraft.ingameGUI != null) {
                minecraft.ingameGUI.getChatGUI().clearChatMessages();
            }
            ClientChatChannelState.clear();
            ClientChatChannelViews.clear();
            ChatRoleCatalog.resetToBuiltIn();
            ChatChannel.resetToBuiltIn();
            ChatProfanityCatalog.resetToBundled();
            ClientChatShowcaseStore.clear();
            LostTalesChatPresentation.clear();
        }
        ChatLayout.restoreConversations(ClientChatSession.currentKey());
        ClientChatPresence.beginSession(ClientChatSession.currentKey());
    }

    @SubscribeEvent
    public void onClientWorldUnload(WorldEvent.Unload event) {
        if (event != null && event.world != null && event.world.isRemote) {
            LostTalesMapTerrainCache.clear();
            LostTalesMapTerrainRenderer.clear();
            com.ninuna.losttales.client.mapmarker.LostTalesClientMapMarkerVisibility.clear();
            LostTalesClientMobAggroCache.clear();
            ClientFellowshipTrackingCache.clear();
            ThirdPersonCameraRuntime.resetSession();
            WraithWorldVisualEffect.reset();
        }
    }

    @SubscribeEvent
    public void expirePendingChatEchoes(TickEvent.ClientTickEvent event) {
        if (event != null && event.phase == TickEvent.Phase.END) {
            LostTalesChatPresentation.expirePendingEchoes();
        }
    }

    @SubscribeEvent
    public void tickPinnedWindows(TickEvent.ClientTickEvent event) {
        if (event != null && event.phase == TickEvent.Phase.END) {
            PinnedWindows.tick(Minecraft.getMinecraft());
        }
    }

    @SubscribeEvent
    public void updateChatPresence(TickEvent.ClientTickEvent event) {
        if (event != null && event.phase == TickEvent.Phase.END) {
            ClientChatPresence.onClientTick(Minecraft.getMinecraft());
        }
    }

    @SubscribeEvent
    public void updateWraithWorldEffect(TickEvent.ClientTickEvent event) {
        WraithWorldVisualEffect.onClientTick(event);
    }

    @SubscribeEvent
    public void releaseGuiCursorWhenUnowned(TickEvent.ClientTickEvent event) {
        if (event != null && event.phase == TickEvent.Phase.END) {
            LostTalesPointer.releaseIfUnowned(Minecraft.getMinecraft());
        }
    }

    @SubscribeEvent
    public void colorWraithWorldFog(EntityViewRenderEvent.FogColors event) {
        WraithWorldVisualEffect.applyFogColors(event);
    }

    @SubscribeEvent
    public void applyExplosionCameraMotion(PlaySoundEvent17 event) {
        ThirdPersonExplosionMotionHandler.onSound(
                Minecraft.getMinecraft(), event);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void renderPlayerList(RenderGameOverlayEvent.Pre event) {
        if (event == null || event.isCanceled()
                || event.type != RenderGameOverlayEvent.ElementType.PLAYER_LIST
                || event.resolution == null) {
            return;
        }
        if (LostTalesPlayerListOverlay.draw(Minecraft.getMinecraft(),
                event.resolution.getScaledWidth())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void useCharacterName(PlayerEvent.NameFormat event) {
        if (event == null || event.entityPlayer == null
                || event.entityPlayer.getUniqueID() == null) {
            return;
        }
        CharacterAppearance appearance =
                ClientCharacterAppearanceCache.getAuthoritative(
                        event.entityPlayer.getUniqueID());
        if (appearance != null && appearance.hasCharacter()) {
            event.displayname = PlayableIdentity.formatDisplayName(
                    event.displayname, event.username,
                    appearance.getCharacterName());
        }
    }

    @SubscribeEvent
    public void onClientPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event == null || event.phase != TickEvent.Phase.END
                || event.player == null || event.player.worldObj == null
                || !event.player.worldObj.isRemote) {
            return;
        }
        if (event.player == Minecraft.getMinecraft().thePlayer) {
            LostTalesClientProxy.verifyThirdPersonActionTransformers();
            LostTalesClientMobAggroCache.validateContext(event.player);
            ThirdPersonCameraRuntime.onClientTick(
                    Minecraft.getMinecraft());
        }
        ClientCharacterRacePhysics.apply(event.player);
    }

    @SubscribeEvent
    public void registerIcons(TextureStitchEvent.Pre event) {
        TextureMap map = event.map;

        if (map.getTextureType() == 1) {
            Arrays.stream(ELostTalesItem.values())
                    .forEach(item -> {
                        //Register Large Icons and Item Renderers.
                        if (item.getItem() instanceof LostTalesItemSword || item.getItem() instanceof LostTalesItemDagger || item.getItem() instanceof LostTalesItemSpear || item.getItem() instanceof LostTalesItemBattleaxe) {
                            if (item.getItem().getUnlocalizedName().equals("item.dains_hammer")) {
                                MinecraftForgeClient.registerItemRenderer(item.getItem(), new LostTalesItemRendererHammer());
                            } else {
                                item.setLargeIcon(map.registerIcon(getTexturePath(item.getItem().getUnlocalizedName().substring(5))));
                                MinecraftForgeClient.registerItemRenderer(item.getItem(), new LostTalesRendererLargeItems());
                            }
                        }
                    });
        }
    }


    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void renderSpeechBubbles(RenderLivingEvent.Specials.Post event) {
        try {
            LostTalesSpeechBubbleRenderer.render(event.entity, event.x,
                    event.y, event.z);
        } catch (Throwable ignored) {
            // Speech over a head is just decoration, so it must never cost a frame.
        }
    }

    @SubscribeEvent
    public void renderWorldMarkers(RenderWorldLastEvent event) {
        try {
            LostTalesWorldLabelRenderer.render(Minecraft.getMinecraft(), event.partialTicks);
        } catch (Throwable ignored) {
            // World marker rendering must never crash the render tick.
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void renderProjectilePrediction(RenderWorldLastEvent event) {
        ThirdPersonProjectileTrajectoryRenderer.render(
                Minecraft.getMinecraft(), event.partialTicks);
    }


    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void renderRaceAdjustedCape(RenderPlayerEvent.Specials.Pre event) {
        LostTalesPlayerCapeRenderHook.onSpecialsPre(event);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void applyThirdPersonHeadPitch(RenderPlayerEvent.Pre event) {
        ThirdPersonHeadRenderHook.onPre(event);
        StageLight.onRenderPlayerPre(event);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void hideConcealedPlayer(RenderPlayerEvent.Pre event) {
        if (event != null && event.entityPlayer != null
                && ConcealedShade.viewOf(event.entityPlayer) == ConcealmentView.HIDDEN) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void beginConcealedShade(RenderLivingEvent.Pre event) {
        if (event != null && event.entity instanceof net.minecraft.entity.player.EntityPlayer
                && ConcealedShade.viewOf((net.minecraft.entity.player.EntityPlayer) event.entity)
                == ConcealmentView.SHADE) {
            ConcealedShade.begin(event.entity);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void shadeConcealedArmour(RenderPlayerEvent.SetArmorModel event) {
        if (event != null && ConcealedShade.isDrawing(event.entityPlayer)) {
            ConcealedShade.layOn();
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void shadeConcealedItems(RenderPlayerEvent.Specials.Pre event) {
        if (event != null && ConcealedShade.isDrawing(event.entityPlayer)) {
            ConcealedShade.layOn();
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void endConcealedShadeBeforeSpecials(RenderLivingEvent.Specials.Pre event) {
        if (event != null && ConcealedShade.isDrawing(event.entity)) {
            ConcealedShade.end();
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void endConcealedShade(RenderLivingEvent.Post event) {
        if (event != null && ConcealedShade.isDrawing(event.entity)) {
            ConcealedShade.end();
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void restoreThirdPersonHeadPitch(RenderPlayerEvent.Post event) {
        StageLight.onRenderPlayerPost(event);
        ThirdPersonHeadRenderHook.onPost(event);
    }

    // Each overlay element is cancelled on its own, not the whole. Forge skips the ortho setup for
    // a cancelled whole, which leaves the screen invisible.
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void hideHudBehindScreen(RenderGameOverlayEvent.Pre event) {
        if (event != null && event.type != RenderGameOverlayEvent.ElementType.ALL
                && isHudHidden()) {
            event.setCanceled(true);
        }
    }

    private static boolean isHudHidden() {
        return Stage.isShown();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public void fadeHudBehindChat(RenderGameOverlayEvent.Pre event) {
        if (!isHudHidden()) {
            LostTalesHudFade.onPre(event);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void endHudFade(RenderGameOverlayEvent.Post event) {
        if (event != null
                && event.type == RenderGameOverlayEvent.ElementType.ALL) {
            LostTalesHudFade.onOverlayEnd();
        }
    }

    // LOTR screens we replace: quest offer, quest book, map, fellowships, inventory.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void replaceLotrScreens(GuiOpenEvent event) {
        if (event.gui != null
                && event.gui.getClass() == LOTRGuiMiniquestOffer.class) {
            GuiScreen conversation = LostTalesQuestConversationHooks
                    .replaceLotrOffer((LOTRGuiMiniquestOffer)event.gui);
            if (conversation != null) {
                event.gui = conversation;
            }
        } else if (event.gui != null
                && event.gui.getClass() == LOTRGuiRedBook.class) {
            GuiScreen journal = WindowScreen.screenForPage(
                    QuestJournalPage.PAGE_ID);
            if (journal != null) {
                event.gui = journal;
            }
        } else if (event.gui != null
                && event.gui.getClass() == LOTRGuiFellowships.class) {
            GuiScreen fellowships = WindowScreen.screenForPage(FellowshipPage.PAGE_ID);
            if (fellowships != null) {
                event.gui = fellowships;
            }
        } else if (event.gui != null
                && event.gui.getClass() == LOTRGuiMap.class) {
            // LOTR's special maps keep their own screen.
            event.gui = LostTalesLotrMapGui.replace(
                    (LOTRGuiMap)event.gui);
        } else if (event.gui != null
                && event.gui.getClass() == GuiInventory.class
                && Minecraft.getMinecraft().thePlayer != null
                && Minecraft.getMinecraft().thePlayer.inventoryContainer
                instanceof LostTalesContainerPlayer) {
            event.gui = new LostTalesGuiInventory(
                    Minecraft.getMinecraft().thePlayer);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void openQuestConversation(EntityInteractEvent event) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (event == null || event.target == null || minecraft == null
                || minecraft.thePlayer == null
                || event.entityPlayer != minecraft.thePlayer
                || minecraft.currentScreen != null
                || event.entityPlayer.worldObj == null
                || !event.entityPlayer.worldObj.isRemote) {
            return;
        }
        try {
            GuiScreen conversation = LostTalesQuestConversationHooks.forEntity(
                    event.target);
            if (conversation != null) {
                minecraft.displayGuiScreen(conversation);
            } else {
                LostTalesQuestConversationHooks.answerWithoutScreen(event.target);
            }
        } catch (RuntimeException failed) {
            FMLLog.warning("[%s] Could not build a quest conversation: %s",
                    LostTalesMetaData.MOD_ID, failed.toString());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void positionCreativeAccessorySlot(
            GuiScreenEvent.DrawScreenEvent.Pre event) {
        if (!(event.gui instanceof GuiContainerCreative)) {
            return;
        }
        GuiContainerCreative gui = (GuiContainerCreative)event.gui;
        for (Object value : gui.inventorySlots.inventorySlots) {
            Slot slot = (Slot)value;
            if (slot.inventory instanceof AccessoryInventory) {
                slot.xDisplayPosition = 126;
                slot.yDisplayPosition = 20;
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void renderGuiCursor(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (event == null || event.gui == null
                || event.gui instanceof LostTalesLotrMapGui) {
            return;
        }
        LostTalesPointer.acquire();
        LostTalesPointer.render(
                Minecraft.getMinecraft(), event.mouseX, event.mouseY,
                LostTalesGuiPointerTargets.poseFor(event.gui,
                        LostTalesGuiAnimations.inverseMouseX(event.gui,
                                event.mouseX),
                        LostTalesGuiAnimations.inverseMouseY(event.gui,
                                event.mouseY)));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void renderThirdPersonCrosshair(
            RenderGameOverlayEvent.Pre event) {
        ThirdPersonCrosshairRenderer.render(event);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void renderWraithWorldEffect(RenderGameOverlayEvent.Pre event) {
        WraithWorldVisualEffect.render(event);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void renderHud(RenderGameOverlayEvent.Post event) {
        if (event.type == RenderGameOverlayEvent.ElementType.ALL
                && !isHudHidden()) {
            Minecraft minecraft = Minecraft.getMinecraft();
            PinnedWindows.render(minecraft, event.partialTicks);
            if (!LostTalesHudFade.beginPanels(minecraft)) {
                return;
            }
            try {
                PinnedWindows.renderWithHud(minecraft, event.partialTicks);
                LostTalesNotificationHud.beginFrame();
                LostTalesQuickLootHudRenderer.render(minecraft);
                LostTalesCompassHudRenderer.render(minecraft, event.partialTicks);
                LostTalesMapMarkerHudRenderer.render(minecraft, event.partialTicks);
                LostTalesFellowshipHudRenderer.render(minecraft, event.partialTicks);
                LostTalesQuestTrackerRenderer.render(minecraft, event.partialTicks);
            } finally {
                LostTalesHudFade.endPanels(minecraft);
            }
        }
    }

    private String getTexturePath(String fileName) {
        if (fileName.startsWith("community")) {
            return LostTalesMetaData.MOD_ID + ":community/large/" + fileName;
        } else {
            return LostTalesMetaData.MOD_ID + ":large/" + fileName;
        }
    }
}
