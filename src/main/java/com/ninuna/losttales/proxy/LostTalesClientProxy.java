package com.ninuna.losttales.proxy;

import com.ninuna.losttales.gui.hud.placement.HudPlacementPage;
import com.ninuna.losttales.client.chat.ChatLayout;
import com.ninuna.losttales.client.chat.ChatScreenPart;
import com.ninuna.losttales.client.settings.ClientSettingsSections;
import com.ninuna.losttales.client.chat.ClientChatIdentitySelection;
import com.ninuna.losttales.client.mapmarker.LostTalesMapPage;
import com.ninuna.losttales.network.packet.LostTalesChatIdentitySyncPacket;
import com.ninuna.losttales.config.LostTalesConfigFiles;
import com.ninuna.losttales.quest.progress.LostTalesQuestProgress;
import java.io.File;
import java.util.Collection;
import com.ninuna.losttales.block.tileentity.LostTalesTileEntityLamp;
import com.ninuna.losttales.block.tileentity.LostTalesTileEntityPlushie;
import com.ninuna.losttales.block.tileentity.LostTalesTileEntityStatue;
import com.ninuna.losttales.block.tileentity.LostTalesTileEntityWaystone;
import com.ninuna.losttales.block.tileentity.LostTalesTileEntityUrn;
import com.ninuna.losttales.client.cache.LostTalesClientMobAggroCache;
import com.ninuna.losttales.client.cache.LostTalesClientQuickLootCache;
import com.ninuna.losttales.client.character.CharacterClientTaskQueue;
import com.ninuna.losttales.character.sync.CharacterOperationFeedback;
import com.ninuna.losttales.client.character.ClientCharacterAppearanceCache;
import com.ninuna.losttales.client.character.ClientCharacterCreationCatalogCache;
import com.ninuna.losttales.client.character.ClientCharacterProfileCache;
import com.ninuna.losttales.client.character.ClientCharacterRosterCache;
import com.ninuna.losttales.client.character.ClientLoreCharacterCache;
import com.ninuna.losttales.client.character.ClientCharacterRacePhysics;
import com.ninuna.losttales.client.chat.ChatEmojiUsageStore;
import com.ninuna.losttales.client.chat.ChatSpeechBubbles;
import com.ninuna.losttales.client.window.ClientSettingsPage;
import com.ninuna.losttales.client.window.NewPage;
import com.ninuna.losttales.client.window.PageContent;
import com.ninuna.losttales.client.window.PageCategory;
import com.ninuna.losttales.client.window.Stage;
import com.ninuna.losttales.client.window.ViewFiles;
import com.ninuna.losttales.client.window.WindowPages;
import com.ninuna.losttales.client.window.WorldPageWatch;
import com.ninuna.losttales.client.window.WindowLayoutStore;
import com.ninuna.losttales.gui.screen.character.CharacterSubWindows;
import com.ninuna.losttales.gui.screen.character.CharactersPage;
import com.ninuna.losttales.gui.screen.character.CharacterEditorPage;
import com.ninuna.losttales.gui.screen.character.FirstVisit;
import com.ninuna.losttales.gui.screen.fellowship.FellowshipPage;
import com.ninuna.losttales.gui.screen.quest.QuestJournalPage;
import com.ninuna.losttales.gui.screen.missive.MissiveBoardPage;
import com.ninuna.losttales.gui.screen.missive.MissiveLetterPage;
import com.ninuna.losttales.gui.screen.waystone.WaystonePage;
import net.minecraft.init.Items;
import com.ninuna.losttales.client.chat.LostTalesChatClientHandler;
import com.ninuna.losttales.client.chat.ClientChatChannelViews;
import com.ninuna.losttales.client.chat.LostTalesChatPresentation;
import com.ninuna.losttales.client.camera.ThirdPersonCameraHooks;
import com.ninuna.losttales.client.camera.ThirdPersonBlockActionHooks;
import com.ninuna.losttales.client.camera.ThirdPersonEntityActionHooks;
import com.ninuna.losttales.client.camera.ThirdPersonTargetingHooks;
import com.ninuna.losttales.client.camera.ThirdPersonCameraRuntime;
import com.ninuna.losttales.client.camera.ChargeFeedbackController;
import com.ninuna.losttales.client.camera.CameraPresetFileStore;
import com.ninuna.losttales.client.event.LostTalesClientEventHandler;
import com.ninuna.losttales.client.gui.LostTalesMainMenuHandler;
import com.ninuna.losttales.client.gui.animation.LostTalesGuiAnimationHandler;
import com.ninuna.losttales.client.keybinding.LostTalesKeyBindings;
import com.ninuna.losttales.client.mapmarker.LostTalesClientMapMarkerNotificationStore;
import com.ninuna.losttales.client.mapmarker.LostTalesClientMapMarkerStore;
import com.ninuna.losttales.client.mapmarker.LostTalesClientMapMarkerUsageStore;
import com.ninuna.losttales.client.fellowship.ClientFellowshipMemberStatusCache;
import com.ninuna.losttales.client.fellowship.ClientFellowshipStateCache;
import com.ninuna.losttales.client.fellowship.ClientFellowshipTrackingCache;
import com.ninuna.losttales.client.quest.LostTalesClientQuestDefinitionStore;
import com.ninuna.losttales.client.quest.LostTalesClientQuestBannerStore;
import com.ninuna.losttales.client.quest.LostTalesClientQuestProgressStore;
import com.ninuna.losttales.client.quest.LostTalesQuestConversationHooks;
import com.ninuna.losttales.client.render.player.LostTalesRaceAwarePlayerRenderer;
import com.ninuna.losttales.client.render.renderer.item.LostTalesItemRendererArmor3D;
import com.ninuna.losttales.client.render.renderer.tileentity.LostTalesTileEntityRendererLamp;
import com.ninuna.losttales.client.render.renderer.tileentity.LostTalesTileEntityRendererPlushie;
import com.ninuna.losttales.client.render.renderer.tileentity.LostTalesTileEntityRendererStatue;
import com.ninuna.losttales.client.render.renderer.tileentity.LostTalesTileEntityRendererWaystone;
import com.ninuna.losttales.client.render.renderer.tileentity.LostTalesTileEntityRendererUrn;
import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.chat.ChatRoleCatalog;
import com.ninuna.losttales.compat.minecraft.ModDisableabilityAccess;
import com.ninuna.losttales.config.client.ClientServerConfigCache;
import com.ninuna.losttales.config.client.LostTalesThirdPersonConfig;
import com.ninuna.losttales.config.client.ServerSettingsPage;
import com.ninuna.losttales.entity.npc.LostTalesEntityOdaneGuard;
import com.ninuna.losttales.entity.npc.LostTalesEntityOdaneMan;
import com.ninuna.losttales.gui.ELostTalesMapLabels;
import com.ninuna.losttales.item.armor.LostTalesItemArmor3D;
import com.ninuna.losttales.network.packet.LostTalesMapMarkerDiscoveryPacket;
import com.ninuna.losttales.network.packet.LostTalesMapMarkerSnapshotPacket;
import com.ninuna.losttales.network.packet.LostTalesMissiveBoardStatePacket;
import com.ninuna.losttales.network.packet.LostTalesWaystoneStatePacket;
import com.ninuna.losttales.network.packet.LostTalesChargeTierSyncPacket;
import com.ninuna.losttales.network.packet.LostTalesMobAggroSyncPacket;
import com.ninuna.losttales.network.packet.LostTalesQuestFellowsPacket;
import com.ninuna.losttales.network.packet.LostTalesQuestProgressPacket;
import com.ninuna.losttales.network.packet.LostTalesQuestSyncPacket;
import com.ninuna.losttales.network.packet.LostTalesServerQuestSyncPacket;
import com.ninuna.losttales.network.packet.LostTalesQuestOfferPacket;
import com.ninuna.losttales.network.packet.LostTalesWorldQuestSyncPacket;
import com.ninuna.losttales.network.packet.LostTalesChatAccessPacket;
import com.ninuna.losttales.network.packet.LostTalesChatTypingSyncPacket;
import com.ninuna.losttales.chat.ChatConsoleEvent;
import com.ninuna.losttales.network.packet.LostTalesChatConsoleSyncPacket;
import com.ninuna.losttales.network.packet.LostTalesChatHistorySyncPacket;
import com.ninuna.losttales.network.packet.LostTalesChatUpdatePacket;
import com.ninuna.losttales.network.packet.LostTalesChatReactionSyncPacket;
import com.ninuna.losttales.network.packet.LostTalesChatDeliveryMarkPacket;
import com.ninuna.losttales.network.packet.LostTalesServerConfigResultPacket;
import com.ninuna.losttales.network.packet.LostTalesServerConfigSyncPacket;
import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import com.ninuna.losttales.network.packet.LostTalesFastTravelArrivalPacket;
import com.ninuna.losttales.client.chat.ClientChatAccountRoles;
import com.ninuna.losttales.client.chat.ClientChatChannelState;
import com.ninuna.losttales.client.chat.ClientChatDeliveryMarks;
import com.ninuna.losttales.client.chat.ClientChatIgnores;
import com.ninuna.losttales.client.chat.ClientChatPresenceChoices;
import com.ninuna.losttales.client.chat.ClientChatDrafts;
import com.ninuna.losttales.client.chat.ClientChatReadMarks;
import com.ninuna.losttales.client.chat.ClientChatTypingState;
import com.ninuna.losttales.network.packet.LostTalesQuickLootContainerSyncPacket;
import com.ninuna.losttales.network.packet.AccessoryInventorySyncPacket;
import com.ninuna.losttales.accessory.player.AccessoryPlayerData;
import com.ninuna.losttales.client.accessory.ClientAccessoryEffectCache;
import com.ninuna.losttales.network.packet.AccessoryEffectSyncPacket;
import com.ninuna.losttales.network.packet.character.CharacterAppearanceSyncPacket;
import com.ninuna.losttales.network.packet.character.CharacterCreationCatalogSyncPacket;
import com.ninuna.losttales.network.packet.character.CharacterOperationResultPacket;
import com.ninuna.losttales.network.packet.character.CharacterRosterSyncPacket;
import com.ninuna.losttales.network.packet.character.LoreCharacterSyncPacket;
import com.ninuna.losttales.network.packet.character.CharacterProfilePacket;
import com.ninuna.losttales.network.packet.character.CharacterGearPacket;
import com.ninuna.losttales.network.packet.fellowship.FellowshipMemberStatusSyncPacket;
import com.ninuna.losttales.network.packet.fellowship.FellowshipOperationResultPacket;
import com.ninuna.losttales.network.packet.fellowship.FellowshipStateSyncPacket;
import com.ninuna.losttales.network.packet.fellowship.FellowshipTrackingSyncPacket;
import com.ninuna.losttales.client.chat.ClientChatProfanity;
import com.ninuna.losttales.chat.profanity.ChatProfanityCatalog;
import com.ninuna.losttales.network.packet.LostTalesChatMembersPacket;
import com.ninuna.losttales.network.packet.LostTalesChatPresenceSyncPacket;
import com.ninuna.losttales.client.chat.ClientChatMembers;
import com.ninuna.losttales.client.chat.ClientChatPresence;
import com.ninuna.losttales.client.motion.MotionLabPage;
import com.ninuna.losttales.client.motion.Motions;
import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.client.registry.RenderingRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.FMLLog;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.client.resources.IReloadableResourceManager;
import lotr.client.render.entity.LOTRRenderBreeMan;
import net.minecraftforge.common.MinecraftForge;
import software.bernie.geckolib3.renderers.geo.GeoArmorRenderer;
import com.ninuna.losttales.client.chat.ChatFellowshipInvitationAnswers;
import com.ninuna.losttales.client.progression.ClientProgression;
import com.ninuna.losttales.network.packet.ProgressionCatalogPacket;
import com.ninuna.losttales.network.packet.ProgressionStatePacket;
import com.ninuna.losttales.network.packet.ProgressionStatuePacket;
import com.ninuna.losttales.progression.perk.PerkIndex;
import com.ninuna.losttales.client.armour.ArmourTooltipEvents;
import com.ninuna.losttales.client.armour.SetBonusColumnEvents;
import com.ninuna.losttales.client.progression.PerkClientEvents;
import com.ninuna.losttales.client.progression.ResetStatuePage;
import com.ninuna.losttales.client.progression.SkillsPage;

public class LostTalesClientProxy extends LostTalesCommonProxy {

    private LostTalesClientEventHandler clientEventHandler;
    private LostTalesKeyBindings keyBindings;
    private CharacterClientTaskQueue characterClientTaskQueue;
    private LostTalesGuiAnimationHandler guiAnimationHandler;

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        File clientFolder = LostTalesConfigFiles.clientDirectory(
                event.getModConfigurationDirectory());
        CameraPresetFileStore.initialize(clientFolder);
        com.ninuna.losttales.gui.hud.layout.HudLayouts.initialize(clientFolder);
        ChatEmojiUsageStore.initialize(clientFolder);
        ClientChatIgnores.initialize(clientFolder);
        ClientChatProfanity.initialize(clientFolder);
        registerPages();
        ChatLayout.install();
        ChatScreenPart.install();
        ClientSettingsSections.install();
        WindowLayoutStore.initialize(clientFolder);
        ClientChatReadMarks.initialize(clientFolder);
        ClientChatDrafts.initialize(clientFolder);
        ClientChatPresenceChoices.initialize(clientFolder);
        LostTalesClientMapMarkerUsageStore.initialize(clientFolder);
        Motions.initialize(clientFolder);
        ViewFiles.initialize(clientFolder);
        LostTalesThirdPersonConfig.load(
                event.getModConfigurationDirectory());
        ThirdPersonCameraRuntime.resetSession();
        clientEventHandler = new LostTalesClientEventHandler();
        // Registered first on purpose. Both watch GuiOpenEvent at the lowest priority, and the
        // animation handler must see the chat screen the chat handler puts in place.
        new LostTalesChatClientHandler();
        guiAnimationHandler = new LostTalesGuiAnimationHandler();
        keyBindings = new LostTalesKeyBindings();
        characterClientTaskQueue = new CharacterClientTaskQueue();
        keyBindings.register();
        MinecraftForge.EVENT_BUS.register(keyBindings);
        FMLCommonHandler.instance().bus().register(keyBindings);
        FMLCommonHandler.instance().bus().register(clientEventHandler);
        FMLCommonHandler.instance().bus().register(characterClientTaskQueue);
        FirstVisit.install();
        FMLCommonHandler.instance().bus().register(guiAnimationHandler);
        MinecraftForge.EVENT_BUS.register(new LostTalesMainMenuHandler());
        MinecraftForge.EVENT_BUS.register(new PerkClientEvents());
        MinecraftForge.EVENT_BUS.register(new ArmourTooltipEvents());
        MinecraftForge.EVENT_BUS.register(new SetBonusColumnEvents());
        ELostTalesMapLabels.initAndRegisterMapLabels();

        GeoArmorRenderer.registerArmorRenderer(LostTalesItemArmor3D.class, new LostTalesItemRendererArmor3D());

        super.preInit(event);
    }

    private static void registerPages() {
        WindowPages.register(NewPage.PAGE_ID, "gui.losttales.page.new_page",
                NewPage.ICON, null,
                PageCategory.NEW_PAGE, new WindowPages.Factory() {
                    @Override
                    public PageContent create() {
                        return new NewPage();
                    }
                });
        WindowPages.register(QuestJournalPage.PAGE_ID, "gui.losttales.page.journal",
                new ItemStack(Items.writable_book),
                LostTalesKeyBindings.getQuestJournalKeyBinding(),
                PageCategory.QUEST_JOURNAL, new WindowPages.Factory() {
                    @Override
                    public PageContent create() {
                        return new QuestJournalPage();
                    }
                });
        WindowPages.register(FellowshipPage.PAGE_ID, "gui.losttales.page.fellowship",
                new ItemStack(Items.iron_helmet),
                LostTalesKeyBindings.getFellowshipKeyBinding(),
                PageCategory.FELLOWSHIPS, new WindowPages.Factory() {
                    @Override
                    public PageContent create() {
                        return new FellowshipPage();
                    }
                });
        WindowPages.register(LostTalesMapPage.PAGE_ID, "gui.losttales.page.map",
                new ItemStack(Items.map),
                LostTalesKeyBindings.getMapKeyBinding(),
                PageCategory.MAP, new WindowPages.Factory() {
                    @Override
                    public PageContent create() {
                        return new LostTalesMapPage();
                    }
                });
        WindowPages.register(CharactersPage.PAGE_ID,
                "gui.losttales.page.characters", CharactersPage.ICON,
                LostTalesKeyBindings.getCharactersKeyBinding(),
                PageCategory.PROFILE, new WindowPages.Factory() {
                    @Override
                    public PageContent create() {
                        return new CharactersPage();
                    }
                });
        CharacterSubWindows.install();
        WindowPages.registerGamePage(CharacterEditorPage.PAGE_ID,
                "gui.losttales.page.character_editor", CharacterEditorPage.ICON,
                PageCategory.PROFILE, new WindowPages.Factory() {
                    @Override
                    public PageContent create() {
                        return new CharacterEditorPage();
                    }
                });
        Stage.install();
        WindowPages.register(SkillsPage.PAGE_ID, "gui.losttales.page.skills",
                SkillsPage.ICON, LostTalesKeyBindings.getSkillsKeyBinding(),
                PageCategory.SKILLS, new WindowPages.Factory() {
                    @Override
                    public PageContent create() {
                        return new SkillsPage();
                    }
                });
        WindowPages.register(ClientSettingsPage.PAGE_ID,
                "gui.losttales.page.client_settings", ClientSettingsPage.ICON,
                null, PageCategory.SETTINGS, new WindowPages.Factory() {
                    @Override
                    public PageContent create() {
                        return new ClientSettingsPage();
                    }
                });
        WindowPages.register(MotionLabPage.PAGE_ID,
                "gui.losttales.page.motion_lab", MotionLabPage.ICON, null,
                PageCategory.SETTINGS, new WindowPages.Factory() {
                    @Override
                    public PageContent create() {
                        return new MotionLabPage();
                    }
                });
        MotionLabPage.install();
        WindowPages.register(HudPlacementPage.PAGE_ID,
                "gui.losttales.page.hud_placement", HudPlacementPage.ICON,
                null, PageCategory.SETTINGS, new WindowPages.Factory() {
                    @Override
                    public PageContent create() {
                        return new HudPlacementPage();
                    }
                });
        WindowPages.registerOnce(ServerSettingsPage.PAGE_ID,
                "gui.losttales.page.server_settings", ServerSettingsPage.ICON,
                null, PageCategory.SETTINGS, new WindowPages.Factory() {
                    @Override
                    public PageContent create() {
                        return new ServerSettingsPage();
                    }
                });
        WindowPages.registerGamePage(WaystonePage.PAGE_ID,
                "gui.losttales.page.waystone", WaystonePage.ICON,
                PageCategory.MAP, new WindowPages.Factory() {
                    @Override
                    public PageContent create() {
                        return new WaystonePage();
                    }
                });
        WindowPages.registerGamePage(MissiveBoardPage.PAGE_ID,
                "gui.losttales.page.missive_board", MissiveBoardPage.ICON,
                PageCategory.QUEST_JOURNAL, new WindowPages.Factory() {
                    @Override
                    public PageContent create() {
                        return new MissiveBoardPage();
                    }
                });
        WindowPages.registerGamePage(MissiveLetterPage.PAGE_ID,
                "gui.losttales.page.missive_letter", MissiveLetterPage.ICON,
                PageCategory.QUEST_JOURNAL, new WindowPages.Factory() {
                    @Override
                    public PageContent create() {
                        return new MissiveLetterPage();
                    }
                });
        WindowPages.registerGamePage(ResetStatuePage.PAGE_ID,
                "gui.losttales.page.reset_statue", ResetStatuePage.ICON,
                PageCategory.SKILLS, new WindowPages.Factory() {
                    @Override
                    public PageContent create() {
                        return new ResetStatuePage();
                    }
                });
        MissiveBoardPage.install();
        WorldPageWatch.install();
    }

    @Override
    public void init(FMLInitializationEvent event) {
        verifyRaceTransformers();
        ((IReloadableResourceManager) Minecraft.getMinecraft().getResourceManager()).registerReloadListener(clientEventHandler);
        ((IReloadableResourceManager) Minecraft.getMinecraft().getResourceManager()).registerReloadListener(guiAnimationHandler);
        ((IReloadableResourceManager) Minecraft.getMinecraft().getResourceManager()).registerReloadListener(Motions.RELOADER);
        ((IReloadableResourceManager) Minecraft.getMinecraft().getResourceManager()).registerReloadListener(
                com.ninuna.losttales.gui.hud.layout.HudLayouts.RELOADER);
        ((IReloadableResourceManager) Minecraft.getMinecraft().getResourceManager()).registerReloadListener(ViewFiles.RELOADER);

        ClientRegistry.bindTileEntitySpecialRenderer(LostTalesTileEntityUrn.class, new LostTalesTileEntityRendererUrn());
        ClientRegistry.bindTileEntitySpecialRenderer(LostTalesTileEntityStatue.class, new LostTalesTileEntityRendererStatue());
        ClientRegistry.bindTileEntitySpecialRenderer(
                LostTalesTileEntityWaystone.class,
                new LostTalesTileEntityRendererWaystone());
        ClientRegistry.bindTileEntitySpecialRenderer(LostTalesTileEntityLamp.class, new LostTalesTileEntityRendererLamp());
        ClientRegistry.bindTileEntitySpecialRenderer(LostTalesTileEntityPlushie.class, new LostTalesTileEntityRendererPlushie());

        RenderingRegistry.registerEntityRenderingHandler(EntityPlayer.class, new LostTalesRaceAwarePlayerRenderer());
        RenderingRegistry.registerEntityRenderingHandler(LostTalesEntityOdaneMan.class, new LOTRRenderBreeMan());
        RenderingRegistry.registerEntityRenderingHandler(LostTalesEntityOdaneGuard.class, new LOTRRenderBreeMan());

        super.init(event);
        ModDisableabilityAccess.markNeverDisableable();
    }


    private static void verifyRaceTransformers() {
        if (!Boolean.getBoolean("losttales.cameraTransformer.active")) {
            FMLLog.warning("[losttales] Camera transformer is not active, so the camera height"
                    + " for short races stays vanilla");
        }
        if (!Boolean.getBoolean("losttales.debugHitboxTransformer.active")) {
            FMLLog.warning("[losttales] Debug hitbox transformer is not active, so F3+B may"
                    + " draw above roleplay player models");
        }
        if (LostTalesThirdPersonConfig.enabled
                && !Boolean.getBoolean(
                ThirdPersonCameraHooks.ACTIVE_PROPERTY)) {
            FMLLog.warning("[losttales] Third-person camera transformer is not active. The"
                    + " camera stays vanilla, with the normal three-step F5 cycle");
        }
        if (LostTalesThirdPersonConfig.enabled
                && LostTalesThirdPersonConfig.enableCameraIntentTargeting
                && !Boolean.getBoolean(
                ThirdPersonTargetingHooks.ACTIVE_PROPERTY)) {
            FMLLog.warning("[losttales] Third-person targeting transformer is not active,"
                    + " vanilla targeting stays on");
        }
    }

    private static boolean thirdPersonActionsVerified;

    public static void verifyThirdPersonActionTransformers() {
        if (thirdPersonActionsVerified) {
            return;
        }
        thirdPersonActionsVerified = true;
        if (LostTalesThirdPersonConfig.enabled
                && LostTalesThirdPersonConfig.enableCameraIntentTargeting
                && !Boolean.getBoolean(
                ThirdPersonEntityActionHooks.ACTIVE_PROPERTY)) {
            FMLLog.warning("[losttales] Third-person entity action transformer is not active,"
                    + " vanilla entity packets stay on");
        }
        if (LostTalesThirdPersonConfig.enabled
                && LostTalesThirdPersonConfig.enableCameraIntentTargeting
                && !Boolean.getBoolean(
                ThirdPersonBlockActionHooks.ACTIVE_PROPERTY)) {
            FMLLog.warning("[losttales] Third-person block action transformer is not active,"
                    + " vanilla block packets stay on");
        }
    }

    @Override
    public void openMissiveLetterPage(int inventorySlot) {
        MissiveLetterPage.open(inventorySlot);
    }

    @Override
    public void handleQuickLootContainerSync(LostTalesQuickLootContainerSyncPacket packet) {
        if (packet != null) {
            LostTalesClientQuickLootCache.update(packet.getX(), packet.getY(), packet.getZ(), packet.getTitle(), packet.isSealed(), packet.getItems());
        }
    }

    @Override
    public void handleWorldQuestSync(LostTalesWorldQuestSyncPacket packet) {
        if (packet != null) {
            com.ninuna.losttales.client.quest.ClientWorldQuests.update(
                    packet.getViews());
        }
    }

    @Override
    public void handleQuestOffer(LostTalesQuestOfferPacket packet) {
        if (packet != null) {
            if (packet.isRumour()) {
                LostTalesQuestConversationHooks.rumourFrom(packet.getEntityId(),
                        packet.getQuestId());
                return;
            }
            LostTalesQuestConversationHooks.offerFrom(packet.getEntityId(),
                    packet.getQuestId());
        }
    }

    @Override
    public void handleServerQuestSync(LostTalesServerQuestSyncPacket packet) {
        if (packet != null) {
            LostTalesClientQuestDefinitionStore.addServerQuestDefinitions(
                    packet.replaces(), packet.getQuests());
        }
    }

    @Override
    public void handleQuestSync(LostTalesQuestSyncPacket packet) {
        if (packet != null) {
            LostTalesClientMapMarkerStore.setGiverMarkers(packet.getGiverMarkers());
            LostTalesClientQuestDefinitionStore.setMissiveDefinitions(packet.getMissiveDefinitions());
            if (!packet.isReplacement()) {
                LostTalesClientQuestBannerStore.notifyForIncomingSync(packet.getActiveQuests(), packet.getQuestHistory());
            }
            LostTalesClientQuestProgressStore.update(packet.getActiveQuests(), packet.getQuestHistory(), packet.getTrackedQuestIds(), packet.getDiscoveredMarkerIds(), packet.getTrackedMapMarkerId());
            LostTalesClientQuestProgressStore.setHeardRumours(packet.getHeardRumours());
            LostTalesClientQuestProgressStore.setWaitingRewards(packet.getWaitingRewards());
            LostTalesClientQuestProgressStore.setRumourPlaces(packet.getRumourPlaces());
        }
    }

    @Override
    public void handleQuestProgress(LostTalesQuestProgressPacket packet) {
        if (packet == null || !LostTalesClientQuestProgressStore.hasReceivedSync()) {
            return;
        }
        Collection<LostTalesQuestProgress> active =
                LostTalesClientQuestProgressStore.withCounts(packet.getQuests());
        LostTalesClientQuestBannerStore.notifyForIncomingSync(active,
                LostTalesClientQuestProgressStore.getQuestHistory());
        LostTalesClientQuestProgressStore.replaceActiveQuests(active);
    }

    @Override
    public void handleProgressionCatalog(ProgressionCatalogPacket packet) {
        if (packet != null) {
            ClientProgression.setSkills(packet.getSkills());
            ClientProgression.setDeeds(packet.getDeeds());
        }
    }

    @Override
    public void handleRaceCatalog(
            com.ninuna.losttales.network.packet.character.CharacterRaceCatalogPacket packet) {
        if (packet != null) {
            com.ninuna.losttales.character.registry.CharacterRaceRegistry.set(packet.getRaces());
            com.ninuna.losttales.character.cape.CharacterCapeCatalog.set(packet.getCapes());
            com.ninuna.losttales.client.render.player.PlayerAppearanceResolver.clear();
        }
    }

    @Override
    public PerkIndex clientPerkIndex(EntityPlayer player) {
        return player != null && player == Minecraft.getMinecraft().thePlayer
                ? ClientProgression.perkIndex() : PerkIndex.EMPTY;
    }

    @Override
    public void handleProgressionState(ProgressionStatePacket packet) {
        if (packet != null && packet.getSnapshot() != null) {
            ClientProgression.setSnapshot(packet.getSnapshot());
        }
    }

    @Override
    public void handleProgressionStatue(ProgressionStatuePacket packet) {
        ResetStatuePage.accept(packet);
    }

    @Override
    public void handleQuestFellows(LostTalesQuestFellowsPacket packet) {
        if (packet != null) {
            com.ninuna.losttales.client.quest.ClientQuestFellows.set(packet.getCounts(),
                    packet.isShared());
        }
    }


    @Override
    public void handleMapMarkerDiscovery(LostTalesMapMarkerDiscoveryPacket packet) {
        if (packet != null) {
            LostTalesClientMapMarkerNotificationStore.showDiscovery(packet.getMarkerId(), packet.getMarkerName());
        }
    }

    @Override
    public void handleMapMarkerSnapshot(
            LostTalesMapMarkerSnapshotPacket packet) {
        if (packet != null && !packet.isMalformed()) {
            LostTalesClientMapMarkerStore.acceptServerPart(
                    packet.getSequence(), packet.getIndex(),
                    packet.getTotal(), packet.getMarkers());
        }
    }

    @Override
    public void handleWaystoneState(
            LostTalesWaystoneStatePacket packet) {
        WaystonePage.accept(packet);
    }

    @Override
    public void handleMissiveBoardState(
            LostTalesMissiveBoardStatePacket packet) {
        MissiveBoardPage.accept(packet);
    }

    @Override
    public void handleMobAggroSync(LostTalesMobAggroSyncPacket packet) {
        if (packet != null && !packet.isMalformed()) {
            LostTalesClientMobAggroCache.accept(packet);
        }
    }

    @Override
    public void handleChargeTierSync(LostTalesChargeTierSyncPacket packet) {
        ChargeFeedbackController.handle(packet);
    }

    @Override
    public void handleAccessoryInventorySync(AccessoryInventorySyncPacket packet) {
        EntityPlayer player = Minecraft.getMinecraft().thePlayer;
        if (packet == null || packet.isMalformed() || player == null) {
            return;
        }
        AccessoryPlayerData data = AccessoryPlayerData.getOrCreate(player);
        if (data != null) {
            data.applyServerSync(packet.getRevision(), packet.getEquipped(),
                    packet.hasRejectedEntry());
        }
    }

    @Override
    public void handleAccessoryEffectSync(AccessoryEffectSyncPacket packet) {
        ClientAccessoryEffectCache.accept(packet);
    }

    @Override
    public boolean isAccessoryConcealed(EntityPlayer player) {
        return ClientAccessoryEffectCache.isConcealed(player);
    }

    @Override
    public void handleAccessoryCatalog(
            com.ninuna.losttales.network.packet.AccessoryCatalogPacket packet) {
        if (packet != null && !packet.isMalformed()) {
            com.ninuna.losttales.accessory.Accessories.useOnClient(packet.getDefinitions());
        }
    }

    @Override
    public void handleArmourCatalog(
            com.ninuna.losttales.network.packet.ArmourCatalogPacket packet) {
        if (packet != null && !packet.isMalformed()) {
            com.ninuna.losttales.armour.Armour.useOnClient(packet.getCatalogue(),
                    packet.getSettings());
        }
    }

    @Override
    public void scheduleClientTask(Runnable task) {
        CharacterClientTaskQueue.enqueue(task);
    }

    @Override
    public void handleCharacterRosterSync(CharacterRosterSyncPacket packet) {
        if (packet == null || packet.isMalformed() || packet.getSnapshot() == null) {
            ClientCharacterRosterCache.markProtocolError(packet == null ? 0 : packet.getRequestId());
            return;
        }
        EntityPlayer player = Minecraft.getMinecraft().thePlayer;
        if (player == null || !player.getUniqueID().equals(packet.getSnapshot().getOwnerId())) {
            ClientCharacterRosterCache.markProtocolError(packet.getRequestId());
            return;
        }
        ClientCharacterRosterCache.acceptRoster(packet.getRequestId(), packet.getSnapshot());
    }

    @Override
    public void handleCharacterProfile(CharacterProfilePacket packet) {
        ClientCharacterProfileCache.accept(packet);
    }

    @Override
    public void handleCharacterGear(CharacterGearPacket packet) {
        if (packet != null && !packet.isMalformed()) {
            com.ninuna.losttales.client.character.ClientCharacterGearCache
                    .accept(packet.getCharacterId(), packet.getGear());
        }
    }

    @Override
    public void handleCharacterAppearanceSync(CharacterAppearanceSyncPacket packet) {
        if (packet == null || packet.isMalformed()) {
            return;
        }
        if (packet.isReplaceAll()) {
            ClientCharacterAppearanceCache.replaceAll(packet.getAppearances());
        } else {
            ClientCharacterAppearanceCache.apply(packet.getAppearances());
        }
        refreshSynchronizedPlayerNames();
        ClientCharacterRacePhysics.applyAll(Minecraft.getMinecraft());
    }

    private static void refreshSynchronizedPlayerNames() {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null || minecraft.theWorld == null
                || minecraft.theWorld.playerEntities == null) {
            return;
        }
        for (Object value : minecraft.theWorld.playerEntities) {
            if (value instanceof EntityPlayer) {
                // EntityPlayer caches Forge's NameFormat result, and appearance packets can arrive
                // after that.
                ((EntityPlayer)value).refreshDisplayName();
            }
        }
    }

    @Override
    public void handleCharacterCreationCatalogSync(CharacterCreationCatalogSyncPacket packet) {
        if (packet == null || packet.isMalformed() || packet.getCatalog() == null) {
            return;
        }
        ClientCharacterCreationCatalogCache.accept(packet.getCatalog());
    }

    @Override
    public void handleLoreCharacterSync(LoreCharacterSyncPacket packet) {
        if (packet == null || packet.isMalformed() || packet.getSnapshot() == null) {
            return;
        }
        ClientLoreCharacterCache.accept(packet.getSnapshot());
    }

    @Override
    public void handleCharacterOperationResult(CharacterOperationResultPacket packet) {
        if (packet == null || packet.isMalformed()) {
            ClientCharacterRosterCache.markProtocolError(packet == null ? 0 : packet.getRequestId());
            return;
        }
        CharacterOperationFeedback feedback = packet.toFeedback();
        ClientCharacterRosterCache.acceptOperation(feedback);
    }

    @Override
    public void handleFellowshipStateSync(FellowshipStateSyncPacket packet) {
        if (packet == null || packet.isMalformed() || packet.getSnapshot() == null) {
            ClientFellowshipStateCache.markProtocolError(
                    packet == null ? 0 : packet.getRequestId());
            return;
        }
        EntityPlayer player = Minecraft.getMinecraft().thePlayer;
        if (player == null || !player.getUniqueID().equals(
                packet.getSnapshot().getOwnerId())) {
            ClientFellowshipStateCache.markProtocolError(packet.getRequestId());
            return;
        }
        ClientFellowshipStateCache.acceptState(
                packet.getRequestId(), packet.getSnapshot());
    }

    @Override
    public void handleFellowshipMemberStatusSync(FellowshipMemberStatusSyncPacket packet) {
        if (packet == null || packet.isMalformed() || packet.getSnapshot() == null) {
            ClientFellowshipMemberStatusCache.clear();
            return;
        }
        EntityPlayer player = Minecraft.getMinecraft().thePlayer;
        if (player == null || !player.getUniqueID().equals(
                packet.getSnapshot().getOwnerId())) {
            ClientFellowshipMemberStatusCache.clear();
            return;
        }
        ClientFellowshipMemberStatusCache.accept(packet.getSnapshot());
    }

    @Override
    public void handleFellowshipTrackingSync(FellowshipTrackingSyncPacket packet) {
        if (packet == null || packet.isMalformed() || packet.getSnapshot() == null) {
            ClientFellowshipTrackingCache.clear();
            return;
        }
        EntityPlayer player = Minecraft.getMinecraft().thePlayer;
        if (player == null || !player.getUniqueID().equals(
                packet.getSnapshot().getOwnerId())) {
            ClientFellowshipTrackingCache.clear();
            return;
        }
        ClientFellowshipTrackingCache.accept(packet.getSnapshot());
    }

    @Override
    public void handleChatIdentity(LostTalesChatIdentitySyncPacket packet) {
        ClientChatIdentitySelection.accept(packet);
    }

    @Override
    public void handleChatPresence(LostTalesChatPresenceSyncPacket packet) {
        ClientChatPresence.accept(packet);
    }

    @Override
    public void handleServerStatus(
            com.ninuna.losttales.network.packet.LostTalesServerStatusPacket packet) {
        com.ninuna.losttales.client.chat.ClientServerStatus.accept(packet);
    }

    @Override
    public void handleChatMembers(LostTalesChatMembersPacket packet) {
        ClientChatMembers.accept(packet);
    }

    @Override
    public void handleChatMessage(LostTalesChatMessagePacket packet) {
        if (isIgnoredLine(packet)) {
            return;
        }
        LostTalesChatPresentation.receive(packet);
        ChatSpeechBubbles.receive(packet);
    }

    private static boolean isIgnoredLine(LostTalesChatMessagePacket packet) {
        if (!ClientChatIgnores.isIgnoredLine(packet,
                Minecraft.getMinecraft().thePlayer == null ? null
                        : Minecraft.getMinecraft().thePlayer.getUniqueID())) {
            return false;
        }
        ClientChatIgnores.rememberName(packet.getSenderId(),
                packet.getIdentityName());
        ClientChatIgnores.rememberName(packet.getSenderId(),
                packet.getAccountName());
        return true;
    }

    @Override
    public void handleChatAccess(LostTalesChatAccessPacket packet) {
        if (packet != null && !packet.isMalformed()) {
            // The catalogue first, since every mask below is read against it. Remembered name
            // colours are dropped when the role bits changed.
            ChatRoleCatalog catalog = ChatRoleCatalog.fromWire(packet.getCatalog());
            if (!catalog.signature().equals(ChatRoleCatalog.current().signature())) {
                ClientChatAccountRoles.clear();
            }
            ChatRoleCatalog.install(catalog);
            // Applied in one step, since a client hosting a world shares this registry with its own
            // server. Starting from the built-ins means a channel the server dropped goes away.
            ChatChannel.installDefined(packet.getDefinedChannels(),
                    new ChatChannel.Warnings() {
                        @Override
                        public void warn(String message) {
                            FMLLog.warning("[%s] The server named a channel this client cannot"
                                    + " use: %s",
                                    LostTalesMetaData.MOD_ID, message);
                        }
                    });
            WindowLayoutStore.reload();
            ClientChatChannelState.setChannelGates(
                    packet.getReadableChannels(), packet.getSendableChannels());
            ClientChatChannelState.setCapabilities(packet.getCapabilities());
            ClientChatChannelState.setCanModerate(packet.canModerate());
            ClientChatChannelState.setCanEditServerConfig(
                    packet.canEditServerConfig());
            ClientChatChannelState.setRoleMask(packet.getRoleMask());
            ClientChatChannelState.setRoleSplit(packet.getAccountRoleMask(),
                    packet.getCharacterRoleMasks());
            ClientChatChannelState.setSpeechRanges(packet.getWhisperRange(),
                    packet.getProximityRadius(), packet.getShoutRange());
            ClientChatChannelState.setChannelIcons(packet.getChannelIcons());
            ClientChatChannelState.setDiscordLinks(packet.getDiscordLinks());
            com.ninuna.losttales.client.chat.ClientChatPresence.setDiscordStatuses(
                    packet.showsDiscordStatuses());
            ClientChatChannelState.setWhispersLogged(packet.logsWhispers());
            ChatProfanityCatalog.installServerWords(packet.getProfanityWords());
            ClientChatChannelState.setPrivateCommands(packet.getPrivateCommands());
            java.util.LinkedHashMap<String, Integer> holders =
                    new java.util.LinkedHashMap<String, Integer>();
            java.util.HashMap<String, Integer> accountRoles =
                    new java.util.HashMap<String, Integer>();
            java.util.HashMap<String, java.util.UUID> characters =
                    new java.util.HashMap<String, java.util.UUID>();
            for (LostTalesChatAccessPacket.RoleHolder holder
                    : packet.getRoleHolders()) {
                holders.put(holder.getName(),
                        Integer.valueOf(holder.getMask()));
                accountRoles.put(holder.getName(),
                        Integer.valueOf(holder.getAccountMask()));
                if (holder.getCharacterId() != null) {
                    characters.put(holder.getName(), holder.getCharacterId());
                }
            }
            ClientChatChannelState.setRoleHolders(holders, accountRoles,
                    characters);
            ClientChatChannelState.setMutedSenders(packet.getMutedSenders());
            if (Minecraft.getMinecraft().thePlayer != null) {
                ClientChatAccountRoles.remember(
                        Minecraft.getMinecraft().thePlayer
                                .getCommandSenderName(),
                        packet.getAccountRoleMask());
            }
        }
    }

    @Override
    public void handleChatTyping(LostTalesChatTypingSyncPacket packet) {
        if (ClientChatIgnores.isIgnoredTyping(packet)) {
            return;
        }
        ClientChatTypingState.accept(packet);
    }

    @Override
    public void handleChatUpdate(LostTalesChatUpdatePacket packet) {
        LostTalesChatPresentation.applyUpdate(packet);
    }

    @Override
    public void handleChatReactions(LostTalesChatReactionSyncPacket packet) {
        LostTalesChatPresentation.applyReactions(packet);
    }

    @Override
    public void handleChatDeliveryMark(LostTalesChatDeliveryMarkPacket packet) {
        if (packet != null && !packet.isMalformed()) {
            ClientChatDeliveryMarks.apply(packet.getMessageId(),
                    packet.getState(), packet.getReason());
        }
    }

    @Override
    public void handleChatConsole(LostTalesChatConsoleSyncPacket packet) {
        if (packet == null || packet.isMalformed()) {
            return;
        }
        if (packet.isReplay()) {
            ClientChatChannelViews.noteArrival(packet.getArrivalId());
        }
        for (ChatConsoleEvent event : packet.getEvents()) {
            LostTalesChatPresentation.receiveConsoleEvent(event,
                    packet.isReplay(), packet.saidBeforeArrival(event));
        }
    }

    @Override
    public void handleChatHistory(LostTalesChatHistorySyncPacket packet) {
        if (packet == null || packet.isMalformed()) {
            return;
        }
        if (packet.getArrivalId() != Long.MAX_VALUE) {
            ClientChatChannelViews.noteArrival(packet.getArrivalId());
        }
        for (LostTalesChatMessagePacket line : packet.getMessages()) {
            if (!isIgnoredLine(line)) {
                LostTalesChatPresentation.receive(line, true,
                        packet.saidBeforeArrival(line));
            }
        }
    }

    @Override
    public void handleServerConfigSync(LostTalesServerConfigSyncPacket packet) {
        if (packet != null && !packet.isMalformed()) {
            ClientServerConfigCache.acceptSnapshot(packet.getEntries());
        }
    }

    @Override
    public void handleServerConfigResult(LostTalesServerConfigResultPacket packet) {
        if (packet != null && !packet.isMalformed()) {
            ClientServerConfigCache.acceptResult(packet.getResult());
        }
    }

    @Override
    public void handleFastTravelArrival(
            LostTalesFastTravelArrivalPacket packet) {
        if (packet != null && !packet.isMalformed()) {
            LostTalesClientMapMarkerUsageStore.recordTravel(
                    packet.getMarkerId());
        }
    }

    @Override
    public void handleFellowshipOperationResult(FellowshipOperationResultPacket packet) {
        if (packet == null || packet.isMalformed()) {
            ClientFellowshipStateCache.markProtocolError(
                    packet == null ? 0 : packet.getRequestId());
            return;
        }
        ClientFellowshipStateCache.acceptOperation(packet.toFeedback());
        ChatFellowshipInvitationAnswers.onResult(packet.toFeedback());
    }

}
