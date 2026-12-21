package com.ninuna.losttales.compat.lotr;

import com.ninuna.losttales.chat.ChatColorMarkers;
import cpw.mods.fml.common.FMLLog;
import lotr.common.entity.npc.LOTREntityNPC;
import net.minecraft.event.ClickEvent;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;

// Coremod hook in LOTRTravellingTraderInfo, just before each trader notice is sent. Colours the
// trader's name in its faction colour, the same as its speech. A client without the mod still sees
// LOTR's yellow. Assumes LOTR v36.15's notice shape and leaves anything else alone.
public final class LostTalesLotrTraderNoticeHook {
    private static volatile boolean failureLogged;

    private LostTalesLotrTraderNoticeHook() {}

    public static IChatComponent decorate(IChatComponent notice, LOTREntityNPC trader) {
        try {
            if (!(notice instanceof ChatComponentTranslation) || trader == null) {
                return notice;
            }
            Object[] arguments = ((ChatComponentTranslation)notice).getFormatArgs();
            if (arguments == null || arguments.length == 0
                    || !(arguments[0] instanceof IChatComponent)) {
                return notice;
            }
            int color = LotrFactionColors.forFaction(trader.getFaction(), -1);
            if (color < 0) {
                return notice;
            }
            IChatComponent name = (IChatComponent)arguments[0];
            name.getChatStyle().setChatClickEvent(new ClickEvent(
                    ClickEvent.Action.SUGGEST_COMMAND, ChatColorMarkers.value(color)));
        } catch (Throwable throwable) {
            if (!failureLogged) {
                failureLogged = true;
                FMLLog.warning("[losttales] Could not colour a travelling trader "
                        + "notice by its faction: %s", throwable);
            }
        }
        return notice;
    }
}
