package com.ninuna.losttales.compat.discord;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.character.identity.PlayableIdentityResolver;
import com.ninuna.losttales.character.model.RoleplayCharacter;
import com.ninuna.losttales.character.registry.CharacterRaceDefinition;
import com.ninuna.losttales.character.registry.CharacterRaceRegistry;
import com.ninuna.losttales.chat.server.ChatPresenceService;
import com.ninuna.losttales.chat.server.ChatServerStatus;
import com.ninuna.losttales.compat.lotr.LotrCharacterAdapter;
import com.ninuna.losttales.util.LostTalesWords;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// Replies are ephemeral. Commands are only answered in a linked channel, so a server that just has
// the bot learns nothing about who plays. /link and /unlink check the webhook permission again
// here.
public final class DiscordSlashCommands {

    public static final String ONLINE = "online";
    public static final String WHO = "who";
    public static final String SERVER = "server";
    public static final String LINK = "link";
    public static final String UNLINK = "unlink";
    public static final String CODE = "code";
    public static final String LANGUAGE = "language";
    static final int MAX_CHOICES = 25;
    private static final int MAX_LANGUAGE_LENGTH = 16;
    private static final int MAX_SHOWN_LANGUAGE = 32;
    private static final String MANAGE_WEBHOOKS_PERMISSION =
            String.valueOf(1L << DiscordJson.Interaction.MANAGE_WEBHOOKS);
    private static final int MAX_CONTENT_LENGTH = 2000;
    private static final int MAX_DESCRIPTION_LENGTH = 100;

    private DiscordSlashCommands() {}

    public static final class Player {
        public final String account;
        public final String character;
        public final String race;
        public final String faction;

        public Player(String account, String character, String race, String faction) {
            this.account = account == null ? "" : account;
            this.character = character == null ? "" : character;
            this.race = race == null ? "" : race;
            this.faction = faction == null ? "" : faction;
        }
    }

    public static String definitionsBody(LostTalesWords words, List<String> languages) {
        JsonArray commands = new JsonArray();
        commands.add(command(ONLINE, description(words,
                "chat.losttales.discord.command.online")));
        JsonObject who = command(WHO, description(words,
                "chat.losttales.discord.command.who"));
        JsonObject name = new JsonObject();
        name.addProperty("type", Integer.valueOf(3));
        name.addProperty("name", "name");
        name.addProperty("description", description(words,
                "chat.losttales.discord.command.who.name"));
        name.addProperty("required", Boolean.TRUE);
        JsonArray options = new JsonArray();
        options.add(name);
        who.add("options", options);
        commands.add(who);
        commands.add(command(SERVER, description(words,
                "chat.losttales.discord.command.server")));
        JsonObject link = command(LINK, description(words,
                "chat.losttales.discord.command.link"));
        JsonObject code = new JsonObject();
        code.addProperty("type", Integer.valueOf(3));
        code.addProperty("name", CODE);
        code.addProperty("description", description(words,
                "chat.losttales.discord.command.link.code"));
        code.addProperty("required", Boolean.FALSE);
        JsonObject language = new JsonObject();
        language.addProperty("type", Integer.valueOf(3));
        language.addProperty("name", LANGUAGE);
        language.addProperty("description", description(words,
                "chat.losttales.discord.command.link.language"));
        language.addProperty("required", Boolean.FALSE);
        if (languages != null && !languages.isEmpty()
                && languages.size() <= MAX_CHOICES) {
            JsonArray choices = new JsonArray();
            for (String shipped : languages) {
                JsonObject choice = new JsonObject();
                choice.addProperty("name", shipped);
                choice.addProperty("value", shipped);
                choices.add(choice);
            }
            language.add("choices", choices);
        } else {
            language.addProperty("max_length", Integer.valueOf(MAX_LANGUAGE_LENGTH));
        }
        JsonArray linkOptions = new JsonArray();
        linkOptions.add(code);
        linkOptions.add(language);
        link.add("options", linkOptions);
        link.addProperty("default_member_permissions", MANAGE_WEBHOOKS_PERMISSION);
        commands.add(link);
        JsonObject unlink = command(UNLINK, description(words,
                "chat.losttales.discord.command.unlink"));
        unlink.addProperty("default_member_permissions", MANAGE_WEBHOOKS_PERMISSION);
        commands.add(unlink);
        return commands.toString();
    }

    private static String description(LostTalesWords words, String key) {
        return cut(words.format(key), MAX_DESCRIPTION_LENGTH);
    }

    public static String notLinked(LostTalesWords words) {
        return words.format("chat.losttales.discord.not_linked");
    }

    public static String linkNeedsServer(LostTalesWords words) {
        return words.format("chat.losttales.discord.link.needs_server");
    }

    public static String linkNeedsPermission(LostTalesWords words) {
        return words.format("chat.losttales.discord.link.needs_permission");
    }

    public static String linkUnknownCode(LostTalesWords words) {
        return sentences(words.format("chat.losttales.discord.link.unknown_code"),
                words.format("chat.losttales.discord.link.ask_in_game"));
    }

    public static String linkNeedsCode(LostTalesWords words) {
        return sentences(words.format("chat.losttales.discord.link.needs_code"),
                words.format("chat.losttales.discord.link.ask_in_game"));
    }

    public static String linkUnknownLanguage(LostTalesWords words, String typed,
                                             List<String> languages) {
        String shown = typed == null ? "" : typed.trim();
        if (shown.length() > MAX_SHOWN_LANGUAGE) {
            shown = shown.substring(0, MAX_SHOWN_LANGUAGE) + "...";
        }
        StringBuilder list = new StringBuilder();
        for (String language : languages) {
            if (list.length() > 0) {
                list.append(", ");
            }
            list.append('`').append(language).append('`');
        }
        return bound(words.format("chat.losttales.discord.link.unknown_language",
                escape(shown), list.toString()));
    }

    public static String languageSet(LostTalesWords words, String language) {
        return bound(words.format("chat.losttales.discord.link.language",
                escape(language)));
    }

    public static String linkBotNeedsPermission(LostTalesWords words) {
        return words.format("chat.losttales.discord.link.bot_needs_permission");
    }

    public static String linkNotSaved(LostTalesWords words) {
        return sentences(words.format("chat.losttales.discord.link.not_saved"),
                words.format("chat.losttales.discord.link.ask_again"));
    }

    public static String linkTaken(LostTalesWords words, String gameChannel) {
        return bound(sentences(linkAlready(words, gameChannel),
                words.format("chat.losttales.discord.link.one_channel")));
    }

    public static String linkAlready(LostTalesWords words, String gameChannel) {
        return bound(words.format("chat.losttales.discord.link.already",
                escape(gameChannel)));
    }

    public static String linkClosed(LostTalesWords words, String gameChannel) {
        return bound(words.format("chat.losttales.discord.link.closed",
                escape(gameChannel)));
    }

    public static String linkFailed(LostTalesWords words, int status) {
        return sentences(status > 0
                        ? words.format("chat.losttales.discord.link.failed",
                                Integer.valueOf(status))
                        : words.format("chat.losttales.discord.link.unreachable"),
                words.format("chat.losttales.discord.link.ask_again"));
    }

    public static String linked(LostTalesWords words, String gameChannel,
                                DiscordBridgeDirection direction,
                                boolean limitedInGame) {
        String name = escape(gameChannel);
        String crossing = direction == DiscordBridgeDirection.GAME_TO_DISCORD
                ? "chat.losttales.discord.link.to_discord"
                : direction == DiscordBridgeDirection.DISCORD_TO_GAME
                        ? "chat.losttales.discord.link.to_game"
                        : "chat.losttales.discord.link.both_ways";
        return bound(sentences(
                words.format("chat.losttales.discord.link.linked", name),
                words.format(crossing),
                limitedInGame
                        ? words.format("chat.losttales.discord.link.limited", name)
                        : ""));
    }

    public static String unlinked(LostTalesWords words, String gameChannel) {
        return bound(words.format("chat.losttales.discord.link.unlinked",
                escape(gameChannel)));
    }

    private static JsonObject command(String name, String description) {
        JsonObject command = new JsonObject();
        command.addProperty("name", name);
        command.addProperty("description", description);
        command.addProperty("type", Integer.valueOf(1));
        return command;
    }

    public static String answer(LostTalesWords words, String command,
                                Map<String, String> options) {
        MinecraftServer server = MinecraftServer.getServer();
        List<Player> players = server == null ? Collections.<Player>emptyList()
                : onlinePlayers(words, server);
        String name = command == null ? "" : command.toLowerCase(Locale.ROOT);
        if (ONLINE.equals(name)) {
            return online(words, players);
        }
        if (WHO.equals(name)) {
            String wanted = options == null ? null : options.get("name");
            return who(words, players, wanted);
        }
        if (SERVER.equals(name)) {
            return serverStatus(ChatServerStatus.parts(words));
        }
        return "";
    }

    public static String online(LostTalesWords words, List<Player> players) {
        if (players.isEmpty()) {
            return words.format("chat.losttales.discord.online.nobody");
        }
        List<Player> sorted = new ArrayList<Player>(players);
        Collections.sort(sorted, new Comparator<Player>() {
            @Override
            public int compare(Player left, Player right) {
                return left.account.compareToIgnoreCase(right.account);
            }
        });
        StringBuilder list = new StringBuilder();
        for (int index = 0; index < sorted.size(); index++) {
            if (index > 0) {
                list.append(", ");
            }
            Player player = sorted.get(index);
            list.append(player.character.length() > 0
                    ? words.format("chat.losttales.discord.online.playing_as",
                            escape(player.account), escape(player.character))
                    : escape(player.account));
        }
        return bound(words.format("chat.losttales.discord.online.list",
                Integer.valueOf(sorted.size()), list.toString()));
    }

    public static String who(LostTalesWords words, List<Player> players,
                             String wanted) {
        String query = wanted == null ? "" : wanted.trim();
        if (query.length() == 0) {
            return words.format("chat.losttales.discord.who.ask");
        }
        for (Player player : players) {
            if (query.equalsIgnoreCase(player.account)
                    || (player.character.length() > 0
                            && query.equalsIgnoreCase(player.character))) {
                return describe(words, player);
            }
        }
        return bound(words.format("chat.losttales.discord.who.nobody",
                escape(query)));
    }

    private static String describe(LostTalesWords words, Player player) {
        if (player.character.length() == 0) {
            return bound(words.format("chat.losttales.discord.who.account",
                    escape(player.account)));
        }
        StringBuilder details = new StringBuilder();
        if (player.race.length() > 0) {
            details.append(escape(player.race));
        }
        if (player.faction.length() > 0) {
            if (details.length() > 0) {
                details.append(", ");
            }
            details.append(words.format("chat.losttales.discord.who.faction",
                    escape(player.faction)));
        }
        return bound(details.length() == 0
                ? words.format("chat.losttales.discord.who.character",
                        escape(player.character), escape(player.account))
                : words.format("chat.losttales.discord.who.character_of",
                        escape(player.character), escape(player.account),
                        details.toString()));
    }

    public static String serverStatus(List<String> status) {
        StringBuilder text = new StringBuilder(LostTalesMetaData.MOD_NAME)
                .append(" ").append(LostTalesMetaData.MOD_VERSION);
        for (String part : status) {
            text.append(DiscordServerNotices.SEPARATOR).append(escape(part));
        }
        return bound(text.toString());
    }

    private static List<Player> onlinePlayers(LostTalesWords words,
                                              MinecraftServer server) {
        List<Player> players = new ArrayList<Player>();
        if (server.getConfigurationManager() == null
                || server.getConfigurationManager().playerEntityList == null) {
            return players;
        }
        @SuppressWarnings("unchecked")
        List<EntityPlayerMP> online = server.getConfigurationManager().playerEntityList;
        for (EntityPlayerMP player : online) {
            if (player == null || !ChatPresenceService.showsOnline(player)) {
                continue;
            }
            PlayableIdentityResolver.Resolution resolution =
                    PlayableIdentityResolver.resolve(player);
            RoleplayCharacter character = resolution.isAvailable()
                    ? resolution.getCharacter() : null;
            if (character == null) {
                players.add(new Player(player.getCommandSenderName(), "", "", ""));
                continue;
            }
            String faction = LotrCharacterAdapter.getInstance()
                    .getFactionDisplayName(character.getFactionId());
            players.add(new Player(player.getCommandSenderName(), character.getName(),
                    raceName(words, character.getRaceId()),
                    faction == null ? "" : faction));
        }
        return players;
    }

    static String raceName(LostTalesWords words, String raceId) {
        CharacterRaceDefinition race = CharacterRaceRegistry.get(raceId);
        if (race != null && race.getName().length() > 0) {
            return race.getName();
        }
        String path = raceId == null ? ""
                : raceId.substring(raceId.indexOf(':') + 1);
        if (path.length() == 0) {
            return "";
        }
        String key = "gui.losttales.character.race." + path;
        String named = words.format(key);
        if (!key.equals(named)) {
            return named;
        }
        String name = path.replace('_', ' ');
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    static String escape(String text) {
        return DiscordMessageSanitizer.escapeMarkdown(text == null ? "" : text);
    }

    private static String sentences(String... said) {
        StringBuilder text = new StringBuilder();
        for (String sentence : said) {
            if (sentence != null && sentence.length() > 0) {
                if (text.length() > 0) {
                    text.append(' ');
                }
                text.append(sentence);
            }
        }
        return text.toString();
    }

    static String bound(String text) {
        return cut(text, MAX_CONTENT_LENGTH);
    }

    private static String cut(String text, int max) {
        if (text == null) {
            return "";
        }
        if (text.length() <= max) {
            return text;
        }
        int end = max - 3;
        if (Character.isHighSurrogate(text.charAt(end - 1))) {
            end--;
        }
        return text.substring(0, end) + "...";
    }
}
