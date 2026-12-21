package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatSystemLineClassifier;
import com.ninuna.losttales.client.window.WindowPages;
import com.ninuna.losttales.client.window.WindowScreen;
import com.ninuna.losttales.config.LostTalesConfig;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.FMLLog;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;

public final class LostTalesChatClientHandler {
    private static final Field DEFAULT_INPUT = resolveDefaultInputField();
    private static final int UNTRACKED_SCAN_LIMIT = 16;
    private static boolean unavailableLogged;

    private ChatLine watchedHead;

    public LostTalesChatClientHandler() {
        MinecraftForge.EVENT_BUS.register(this);
        FMLCommonHandler.instance().bus().register(this);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void replaceVanillaChat(GuiOpenEvent event) {
        if (event == null || event.gui == null) {
            return;
        }
        if (event.gui instanceof GuiMainMenu) {
            LostTalesChatPresentation.onVanillaHistoryCleared();
            return;
        }
        if (event.gui.getClass() != GuiChat.class) {
            return;
        }
        if (DEFAULT_INPUT == null) {
            logUnavailableOnce(null);
            return;
        }
        try {
            event.gui = new WindowScreen(
                    (String)DEFAULT_INPUT.get(event.gui));
        } catch (IllegalAccessException refused) {
            logUnavailableOnce(refused);
        }
    }

    // Runs last so every other mod has had its say on the line.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void routeSystemLine(ClientChatReceivedEvent event) {
        if (event == null || event.isCanceled() || event.message == null) {
            return;
        }
        if (event.message instanceof ChatComponentTranslation) {
            WindowPages.answerOnPage(
                    ((ChatComponentTranslation)event.message).getKey(),
                    event.message.getUnformattedText());
        }
        if (!LostTalesConfig.showQuestChatFeedback
                && isQuestNote(event.message)) {
            event.setCanceled(true);
            return;
        }
        ChatChannel channel = ChatSystemLineClassifier.classify(event.message);
        if (channel != null && LostTalesChatPresentation.receiveSystemLine(
                event.message, channel,
                !ChatSystemLineClassifier.isMentionCueSilent(event.message))) {
            event.setCanceled(true);
        }
    }

    static boolean isQuestNote(IChatComponent message) {
        return message instanceof ChatComponentTranslation
                && ((ChatComponentTranslation)message).getKey()
                        .startsWith(QUEST_NOTE_PREFIX);
    }

    private static final String QUEST_NOTE_PREFIX = "chat.losttales.quest.note.";

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void renderChat(RenderGameOverlayEvent.Pre event) {
        if (event != null
                && event.type == RenderGameOverlayEvent.ElementType.CHAT
                && event instanceof RenderGameOverlayEvent.Chat) {
            if (!LostTalesChatOverlayRenderer.draw(Minecraft.getMinecraft(),
                    event.partialTicks)) {
                return;
            }
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event == null || event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null || minecraft.theWorld == null
                || minecraft.ingameGUI == null) {
            this.watchedHead = null;
            return;
        }
        ClientChatIdentitySelection.update();
        try {
            List<ChatLine> messages = ChatWindowLines.messageHistory(
                    minecraft.ingameGUI.getChatGUI());
            if (messages == null) {
                return;
            }
            ChatLine head = messages.isEmpty() ? null : messages.get(0);
            ChatLine previous = this.watchedHead;
            this.watchedHead = head;
            if (head == null || head == previous) {
                return;
            }
            boolean adopted = false;
            for (int index = 0; index < messages.size()
                    && index < UNTRACKED_SCAN_LIMIT; index++) {
                ChatLine line = messages.get(index);
                if (line == previous) {
                    break;
                }
                if (line != null && ClientChatChannelViews.pageOf(
                        line.getChatLineID()) == null) {
                    adopted |= LostTalesChatPresentation.adoptStrayLine(
                            messages, index);
                }
            }
            if (adopted) {
                LostTalesChatHistoryHooks.refresh(
                        minecraft.ingameGUI.getChatGUI());
                this.watchedHead = messages.isEmpty()
                        ? null : messages.get(0);
            }
        } catch (RuntimeException ignored) {
            // Watching is best effort and never touches the chat itself.
        }
    }

    // Named defaultInputFieldText in dev and field_146409_v in a release jar. Without it the game's
    // own chat screen stays.
    static Field resolveDefaultInputField() {
        String[] names = { "defaultInputFieldText", "field_146409_v" };
        for (String name : names) {
            try {
                Field field = GuiChat.class.getDeclaredField(name);
                if (Modifier.isStatic(field.getModifiers())
                        || field.getType() != String.class) {
                    continue;
                }
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException missing) {
                continue;
            } catch (RuntimeException inaccessible) {
                return null;
            }
        }
        return null;
    }

    private static void logUnavailableOnce(Throwable cause) {
        if (unavailableLogged) {
            return;
        }
        unavailableLogged = true;
        FMLLog.warning("[%s] Could not read GuiChat's opening text (defaultInputFieldText or"
                + " field_146409_v), so the chat key opens the game's own chat screen instead"
                + " of the Lost Tales chat. Another mod may have changed GuiChat (%s)",
                LostTalesMetaData.MOD_ID,
                cause == null ? "no such String field" : cause.toString());
    }
}
