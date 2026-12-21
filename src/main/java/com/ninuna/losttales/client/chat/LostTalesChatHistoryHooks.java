package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.core.LostTalesClassTransformer;
import cpw.mods.fml.common.FMLLog;
import net.minecraft.client.gui.GuiNewChat;

// Coremod hook: replaces the 100-line limit in GuiNewChat.func_146237_a with #capacity(). Without
// the patch, vanilla's limit of 100 applies.
public final class LostTalesChatHistoryHooks {
    public static final String ACTIVE_PROPERTY =
            "losttales.chatHistory.active";
    // Vanilla's own limit.
    public static final int MIN_CAPACITY = 100;
    public static final int MAX_CAPACITY = 5000;

    private LostTalesChatHistoryHooks() {}

    public static int capacity() {
        return Math.max(MIN_CAPACITY,
                Math.min(MAX_CAPACITY, LostTalesConfig.chatHistoryLines));
    }

    public static boolean isActive() {
        return Boolean.getBoolean(ACTIVE_PROPERTY);
    }

    public static boolean isDeleteGuardActive() {
        return Boolean.getBoolean(
                LostTalesClassTransformer.CHAT_DELETE_ACTIVE_PROPERTY);
    }

    // Without the patch a refresh would empty the history, so the drawn lines are left alone.
    public static void refresh(GuiNewChat chat) {
        if (chat == null) {
            return;
        }
        if (isDeleteGuardActive()) {
            chat.refreshChat();
            return;
        }
        if (!refreshSkipLogged) {
            refreshSkipLogged = true;
            FMLLog.warning("[%s] The chat line replacement patch is not active. Chat lines are"
                    + " not refreshed so the history is not lost. Check the coremod warnings"
                    + " above.",
                    LostTalesMetaData.MOD_ID);
        }
    }

    private static boolean refreshSkipLogged;

    // GuiNewChat.func_146237_a deletes lines with the same id, which also removes them from the
    // list refreshChat is walking. Vanilla never hits this since it prints with id 0, but our lines
    // have their own ids, so a resize would empty the history.
    public static void deleteUnlessRefreshing(GuiNewChat chat, int chatLineId,
                                              boolean refreshing) {
        if (!refreshing && chat != null) {
            chat.deleteChatLine(chatLineId);
        }
    }
}
