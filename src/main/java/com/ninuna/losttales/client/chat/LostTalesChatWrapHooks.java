package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.window.WindowPlacement;
import cpw.mods.fml.common.FMLLog;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.util.IChatComponent;

// Coremod hook inside GuiNewChat.func_146237_a, after vanilla wraps a message. Hooking inside
// vanilla's method leaves history, scrolling and trimming to vanilla. Any failure returns vanilla's
// lines.
public final class LostTalesChatWrapHooks {
    private static volatile boolean failureLogged;

    private LostTalesChatWrapHooks() {}

    public static ArrayList<IChatComponent> wrap(
            GuiNewChat chat, IChatComponent root,
            ArrayList<IChatComponent> vanillaLines) {
        try {
            Minecraft minecraft = Minecraft.getMinecraft();
            if (chat == null || root == null || minecraft == null
                    || minecraft.fontRenderer == null) {
                return vanillaLines;
            }
            final FontRenderer font = minecraft.fontRenderer;
            // With chat colours off the renderer strips every code first, so the layout measures
            // the same.
            final boolean colours = LostTalesChatVisualStyle.chatColoursEnabled();
            int width = WindowPlacement.wrapWidth(
                    chat.func_146228_f(), chat.func_146244_h());
            List<IChatComponent> lines = ChatLineWrapper.wrap(
                    new ChatLineWrapper.TextMetrics() {
                        @Override
                        public int width(String text) {
                            return font.getStringWidth(colours ? text
                                    : LostTalesChatVisualStyle.stripCodes(text));
                        }
                    }, root, width, false,
                    LostTalesChatVisualStyle.speakerRowScale(false),
                    LostTalesChatVisualStyle.messageRowScale(false,
                            ChatLayoutMarker.bodyStepOf(root)),
                    LostTalesChatVisualStyle.quoteRowScale(false), null);
            if (lines == null || lines.isEmpty()) {
                return vanillaLines;
            }
            return new ArrayList<IChatComponent>(lines);
        } catch (RuntimeException exception) {
            if (!failureLogged) {
                failureLogged = true;
                FMLLog.warning("[losttales] Chat line layout failed, using vanilla wrapping: %s",
                        exception);
            }
            return vanillaLines;
        }
    }
}
