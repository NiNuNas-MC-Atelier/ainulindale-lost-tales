package com.ninuna.losttales.command;

import com.ninuna.losttales.LostTalesMetaData;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;

public enum ELostTalesSubCommand {
    QUEST(new LostTalesCommandQuest("quest", LostTalesMetaData.MOD_ID + " quest"),
            "quest <defs|list|scan|starter|start|complete|reset|abandon|track|untrack|revealmarkers|world> ...",
            "quest", "quests", "q"),
    MAP_MARKER(new LostTalesCommandMapMarker("mapmarker",
            LostTalesMetaData.MOD_ID + " mapmarker"),
            "mapmarker <known|list|givers|discover|forget|track|untrack|retry|reseed>",
            "mapmarker", "mapmarkers", "marker", "markers"),
    FELLOWSHIP(new LostTalesCommandFellowshipAdmin(),
            "fellowship <status|validate|repair|clearcombat>",
            "fellowship", "fellowships"),
    CHARACTER(new LostTalesCommandCharacterAdmin(),
            "character <status|recover|cooldown|freeze|unfreeze|deleted|restore|rename|rollback|purge|discard-journal|lore> ...",
            "character", "characters", "char"),
    CHAT(new LostTalesCommandChatModeration(),
            "chat <mute|unmute|mutes>",
            "chat"),
    CONFIG(new LostTalesCommandConfig(),
            "config <list|get|set|reload> ...",
            "config", "cfg"),
    RELOAD(new LostTalesCommandReload(),
            "reload <quests|skills|markers|races|capes|kits|missives|lore|all>",
            "reload"),
    DISCORD(new LostTalesCommandDiscord(),
            "discord <list|link|unlink> ...",
            "discord"),
    ROLE(new LostTalesCommandRole(),
            "role <list|assign|unassign|create|edit|delete> ...",
            "role", "roles"),
    STRUCTURES(new LostTalesCommandStructures(),
            "structures <ban|allow|list> [player|character]",
            "structures", "structure"),
    SKILLS(new LostTalesCommandSkills(),
            "skills <show|give> ...",
            "skills", "skill", "progression"),
    RELIC(new LostTalesCommandRelic(),
            "relic <player> <relic> [helmet|chestplate|leggings|boots]",
            "relic", "relics"),
    CLOCK(new LostTalesCommandClock(),
            "clock [accept]",
            "clock");

    private final CommandBase command;
    private final String usage;
    private final String[] names;

    ELostTalesSubCommand(CommandBase command, String usage, String... names) {
        this.command = command;
        this.usage = usage;
        this.names = names;
    }

    public CommandBase getCommand() {
        return this.command;
    }

    public String getUsage() {
        return this.usage;
    }

    public String getPrimaryName() {
        return this.names[0];
    }

    public List<String> getNames() {
        return java.util.Collections.unmodifiableList(java.util.Arrays.asList(this.names));
    }

    public static ELostTalesSubCommand byName(String name) {
        if (name == null) {
            return null;
        }
        String wanted = name.toLowerCase(Locale.ROOT);
        for (ELostTalesSubCommand candidate : values()) {
            for (String alias : candidate.names) {
                if (alias.equals(wanted)) {
                    return candidate;
                }
            }
        }
        return null;
    }

    public static String[] primaryNames() {
        List<String> names = new ArrayList<String>(values().length);
        for (ELostTalesSubCommand candidate : values()) {
            names.add(candidate.getPrimaryName());
        }
        return names.toArray(new String[names.size()]);
    }

    public static String[] primaryNamesFor(ICommandSender sender) {
        List<String> names = new ArrayList<String>(values().length);
        for (ELostTalesSubCommand candidate : values()) {
            if (candidate.command.canCommandSenderUseCommand(sender)) {
                names.add(candidate.getPrimaryName());
            }
        }
        return names.toArray(new String[names.size()]);
    }
}
