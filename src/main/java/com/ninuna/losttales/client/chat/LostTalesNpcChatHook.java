package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.render.EntityRenderTextureAccess;
import com.ninuna.losttales.compat.lotr.LotrFactionColors;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.gui.style.LostTalesColors;
import cpw.mods.fml.common.FMLLog;
import lotr.client.render.entity.LOTRNPCRendering;
import lotr.common.entity.npc.LOTREntityNPC;
import lotr.common.fac.LOTRFaction;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

// Coremod hook in LOTR's client NPC speech handler. LOTR sends speech to one player, so it shows as
// a whisper from the NPC. A failure falls back to LOTR's yellow chat line.
public final class LostTalesNpcChatHook {
    private static final long DUPLICATE_WINDOW_NANOS = 50L * 1000000L;

    private static volatile boolean failureLogged;
    private static int lastFiledEntityId = -1;
    private static String lastFiledSpeech = "";
    private static long lastFiledNanos;

    private LostTalesNpcChatHook() {}

    public static void renderNpcSpeeches(Minecraft minecraft, World world,
                                         float partialTicks) {
        try {
            if (LostTalesConfig.enableNpcChatStyling
                    && LostTalesConfig.showChatSpeechBubbles) {
                return;
            }
        } catch (Throwable throwable) {
            logFailureOnce(throwable);
        }
        LOTRNPCRendering.renderAllNPCSpeeches(minecraft, world, partialTicks);
    }

    public static void addNpcChatMessage(EntityPlayer player,
                                         IChatComponent original,
                                         LOTREntityNPC npc) {
        try {
            if (LostTalesConfig.enableNpcChatStyling && player != null
                    && npc != null && original != null) {
                String name = npc.getCommandSenderName();
                String speech = extractSpeech(
                        original.getUnformattedText(), name);
                if (isJustFiled(npc, speech)) {
                    return;
                }
                if (name != null && name.length() > 0
                        && speech.length() > 0
                        && fileSpeech(npc, name, speech)) {
                    return;
                }
            }
        } catch (Throwable throwable) {
            logFailureOnce(throwable);
        }
        if (player != null && original != null) {
            player.addChatMessage(original);
        }
    }

    // Coremod hook after LOTR shows floating speech. It's the only chat copy the player gets while
    // LOTR's chat log is off.
    public static void addImmersiveSpeech(EntityPlayer player,
                                          LOTREntityNPC npc,
                                          String speech) {
        try {
            if (!LostTalesConfig.enableNpcChatStyling || player == null
                    || npc == null || speech == null) {
                return;
            }
            String plain = EnumChatFormatting.getTextWithoutFormattingCodes(
                    speech);
            plain = plain == null ? "" : plain.trim();
            String name = npc.getCommandSenderName();
            if (name == null || name.length() == 0 || plain.length() == 0) {
                return;
            }
            ChatSpeechBubbles.receiveNpc(npc.getUniqueID(), name,
                    nameColor(npc), plain);
            if (fileSpeech(npc, name, plain)) {
                lastFiledEntityId = npc.getEntityId();
                lastFiledSpeech = plain;
                lastFiledNanos = System.nanoTime();
            }
        } catch (Throwable throwable) {
            logFailureOnce(throwable);
        }
    }

    public static void sayToPlayer(EntityLivingBase speaker, String speech,
                                   int nameColor, String faction) {
        sayToPlayer(speaker, speech, nameColor, faction, null);
    }

    public static void sayToPlayer(EntityLivingBase speaker, String speech,
                                   int nameColor, String faction,
                                   IChatComponent answers) {
        try {
            if (speaker == null || speech == null) {
                return;
            }
            String plain = EnumChatFormatting.getTextWithoutFormattingCodes(
                    speech);
            plain = plain == null ? "" : plain.trim();
            String name = speaker.getCommandSenderName();
            if (name == null || name.length() == 0 || plain.length() == 0) {
                return;
            }
            if (!LostTalesConfig.enableNpcChatStyling) {
                EntityPlayer player = Minecraft.getMinecraft().thePlayer;
                if (player != null) {
                    IChatComponent line = new ChatComponentText(
                            "<" + name + "> " + plain);
                    if (answers != null) {
                        line.appendSibling(answers);
                    }
                    player.addChatMessage(line);
                }
                return;
            }
            ChatSpeechBubbles.receiveNpc(speaker.getUniqueID(), name,
                    nameColor, plain);
            ResourceLocation texture =
                    EntityRenderTextureAccess.resolveEntityTexture(speaker);
            ConversationPage page = ConversationPage.npc(name);
            LostTalesChatPresentation.receiveNpcSpeech(page,
                    page.npcSpeakerId(), name,
                    texture == null ? "" : texture.toString(), plain,
                    nameColor, faction == null ? "" : faction, answers);
        } catch (Throwable throwable) {
            logFailureOnce(throwable);
        }
    }

    public static int speakerColor(LOTREntityNPC npc) {
        return nameColor(npc);
    }

    public static String speakerFaction(LOTREntityNPC npc) {
        return factionName(npc);
    }

    private static boolean isJustFiled(LOTREntityNPC npc, String speech) {
        return npc.getEntityId() == lastFiledEntityId
                && lastFiledSpeech.equals(speech)
                && System.nanoTime() - lastFiledNanos
                        < DUPLICATE_WINDOW_NANOS;
    }

    private static boolean fileSpeech(LOTREntityNPC npc, String name,
                                      String speech) {
        ResourceLocation texture =
                EntityRenderTextureAccess.resolveEntityTexture(npc);
        ConversationPage page = ConversationPage.npc(name);
        return LostTalesChatPresentation.receiveNpcSpeech(page,
                page.npcSpeakerId(), name,
                texture == null ? "" : texture.toString(), speech,
                nameColor(npc), factionName(npc));
    }

    private static void logFailureOnce(Throwable throwable) {
        if (!failureLogged) {
            failureLogged = true;
            FMLLog.warning("[losttales] Styled NPC chat failed, using LOTR's own style: %s",
                    throwable);
        }
    }

    private static String factionName(LOTREntityNPC npc) {
        try {
            LOTRFaction faction = npc.getFaction();
            String name = faction == null ? null : faction.factionName();
            return name == null ? "" : name.trim();
        } catch (LinkageError ignored) {
        } catch (RuntimeException ignored) {
        }
        return "";
    }

    private static int nameColor(LOTREntityNPC npc) {
        LOTRFaction faction;
        try {
            faction = npc.getFaction();
        } catch (LinkageError ignored) {
            faction = null;
        } catch (RuntimeException ignored) {
            faction = null;
        }
        return LotrFactionColors.forFaction(faction,
                LostTalesColors.rgb(LostTalesColors.HONEY));
    }

    // Strips the name by matching the NPC's own name, so formatting or brackets in it can't throw
    // the result off.
    static String extractSpeech(String unformattedLine, String npcName) {
        if (unformattedLine == null) {
            return "";
        }
        String plain = EnumChatFormatting.getTextWithoutFormattingCodes(
                unformattedLine);
        if (plain == null) {
            return "";
        }
        String prefix = "<" + (npcName == null ? "" : npcName) + ">";
        return (plain.startsWith(prefix)
                ? plain.substring(prefix.length()) : plain).trim();
    }
}
