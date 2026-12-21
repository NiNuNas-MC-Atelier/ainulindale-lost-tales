package com.ninuna.losttales.chat.server;

import com.ninuna.losttales.chat.ChatCommandText;
import com.ninuna.losttales.chat.ChatMessageValidator;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.command.ICommand;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.event.CommandEvent;
import net.minecraftforge.event.ServerChatEvent;

public final class ChatSpeechGate {
    static final String EMOTE = "me";

    static final Set<String> SPEAKING_COMMANDS = speakingCommands();

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onCommand(CommandEvent event) {
        if (event == null || event.isCanceled() || event.command == null
                || !(event.sender instanceof EntityPlayerMP)) {
            return;
        }
        if (!speaks(event.command)) {
            if (isMutedCommand(event.command)
                    && LostTalesChatService.refuseIfMuted(
                            (EntityPlayerMP)event.sender)) {
                event.setCanceled(true);
            }
            return;
        }
        String words = joined(event.parameters);
        if (words.length() > 0 && !ChatMessageValidator.isValid(words)) {
            event.setCanceled(true);
            return;
        }
        if (isEmote(event.command)) {
            event.setCanceled(true);
            if (words.length() > 0) {
                LostTalesChatService.actOutOfCharacter((EntityPlayerMP)event.sender,
                        words);
            }
            return;
        }
        if (LostTalesChatService.refuseIfMuted((EntityPlayerMP)event.sender)) {
            event.setCanceled(true);
        }
    }

    static boolean isEmote(ICommand command) {
        if (EMOTE.equals(command.getCommandName())) {
            return true;
        }
        List<?> aliases = command.getCommandAliases();
        return aliases != null && aliases.contains(EMOTE);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onServerChat(ServerChatEvent event) {
        if (event == null || event.isCanceled() || event.player == null) {
            return;
        }
        if (!ChatMessageValidator.isValid(event.message)
                || LostTalesChatService.refuseIfMuted(event.player)) {
            event.setCanceled(true);
        }
    }

    static boolean speaks(ICommand command) {
        if (isSpeaking(command.getCommandName())) {
            return true;
        }
        List<?> aliases = command.getCommandAliases();
        if (aliases != null) {
            for (Object alias : aliases) {
                if (alias instanceof String && isSpeaking((String)alias)) {
                    return true;
                }
            }
        }
        return false;
    }

    static boolean isMutedCommand(ICommand command) {
        List<String> aliases = new ArrayList<String>();
        List<?> raw = command.getCommandAliases();
        if (raw != null) {
            for (Object alias : raw) {
                if (alias instanceof String) {
                    aliases.add((String)alias);
                }
            }
        }
        return ChatCommandText.isMutedCommand(command.getCommandName(), aliases,
                ChatCommandText.mutedNames());
    }

    private static Set<String> speakingCommands() {
        Set<String> names = new HashSet<String>(ChatCommandText.PRIVATE_MESSAGE_NAMES);
        names.add(EMOTE);
        names.add("say");
        return Collections.unmodifiableSet(names);
    }

    static boolean isSpeaking(String name) {
        return name != null && SPEAKING_COMMANDS.contains(
                name.trim().toLowerCase(Locale.ROOT));
    }

    static String joined(String[] parameters) {
        if (parameters == null) {
            return "";
        }
        StringBuilder line = new StringBuilder();
        for (String parameter : parameters) {
            if (parameter == null || parameter.length() == 0) {
                continue;
            }
            if (line.length() > 0) {
                line.append(' ');
            }
            line.append(parameter);
        }
        return line.toString();
    }
}
