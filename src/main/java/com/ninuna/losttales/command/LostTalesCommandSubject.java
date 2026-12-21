package com.ninuna.losttales.command;

import com.ninuna.losttales.character.model.CharacterRoster;
import com.ninuna.losttales.character.model.RoleplayCharacter;
import com.ninuna.losttales.character.server.KnownAccounts;
import com.ninuna.losttales.character.storage.CharacterStorage;
import com.ninuna.losttales.character.validation.CharacterNames;
import com.ninuna.losttales.util.LostTalesServerPlayers;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.PlayerSelector;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;

// Names come from the server's own records, never from Mojang. A name both an account and a
// character answer to is refused until it's given as account:<name> or character:<name>.
final class LostTalesCommandSubject {
    static final String SAY = "chat.losttales.command.subject.";
    static final String ACCOUNT_PREFIX = "account:";
    static final String CHARACTER_PREFIX = "character:";
    static final String SELECTOR_PREFIX = "@";
    static final String UNKNOWN = SAY + "unknown";
    static final String OFFLINE = SAY + "offline";

    final UUID account;
    final UUID character;
    final UUID owner;
    final IChatComponent label;
    final String problem;
    final Object[] problemArguments;

    private LostTalesCommandSubject(UUID account, UUID character, UUID owner,
                                    IChatComponent label, String problem,
                                    Object... problemArguments) {
        this.account = account;
        this.character = character;
        this.owner = owner;
        this.label = label;
        this.problem = problem;
        this.problemArguments = problemArguments;
    }

    private static LostTalesCommandSubject found(UUID account, UUID character,
                                                 UUID owner, IChatComponent label) {
        return new LostTalesCommandSubject(account, character, owner, label, null);
    }

    private static LostTalesCommandSubject problem(String key, Object... arguments) {
        return new LostTalesCommandSubject(null, null, null, null, key, arguments);
    }

    EntityPlayerMP online() {
        return this.owner == null ? null : LostTalesServerPlayers.findOnline(this.owner);
    }

    static LostTalesCommandSubject account(ICommandSender sender, String typed) {
        if (typed == null || typed.trim().length() == 0) {
            if (sender instanceof EntityPlayerMP) {
                EntityPlayerMP self = (EntityPlayerMP)sender;
                return found(self.getUniqueID(), null, self.getUniqueID(),
                        LostTalesCommandBase.words(SAY + "account",
                                self.getCommandSenderName()));
            }
            LostTalesCommandBase.say(sender, EnumChatFormatting.RED,
                    LostTalesCommandBase.PLAYER_REQUIRED);
            return null;
        }
        LostTalesCommandSubject subject = resolve(sender, typed);
        if (subject.problem != null) {
            LostTalesCommandBase.say(sender, EnumChatFormatting.RED, subject.problem,
                    subject.problemArguments);
            return null;
        }
        return subject;
    }

    static LostTalesCommandSubject account(ICommandSender sender, String[] args, int index) {
        return account(sender, args != null && args.length > index ? args[index] : null);
    }

    static EntityPlayerMP inPerson(ICommandSender sender, String typed) {
        LostTalesCommandSubject subject = account(sender, typed);
        if (subject == null) {
            return null;
        }
        EntityPlayerMP player = subject.online();
        if (player == null) {
            LostTalesCommandBase.say(sender, EnumChatFormatting.RED, OFFLINE,
                    subject.label);
            return null;
        }
        if (subject.character != null && !subject.character.equals(playedBy(player))) {
            LostTalesCommandBase.say(sender, EnumChatFormatting.RED, SAY + "not_played",
                    subject.label, player.getCommandSenderName());
            return null;
        }
        return player;
    }

    static EntityPlayerMP inPerson(ICommandSender sender, String[] args, int index) {
        return inPerson(sender, args != null && args.length > index ? args[index] : null);
    }

    private static UUID playedBy(EntityPlayerMP player) {
        try {
            CharacterRoster roster = CharacterStorage.get(player.worldObj)
                    .getRoster(player.getUniqueID());
            return roster == null ? null : roster.getActiveCharacterId();
        } catch (RuntimeException unreadable) {
            return null;
        }
    }

    static LostTalesCommandSubject resolve(final ICommandSender sender, String typed) {
        String name = typed == null ? "" : typed.trim();
        if (name.startsWith(SELECTOR_PREFIX)) {
            return selected(sender, name);
        }
        return decide(name, new Lookup() {
            @Override
            public UUID account(String named) {
                return accountNamed(sender, named);
            }

            @Override
            public RoleplayCharacter character(String named) {
                return LostTalesCommandSubject.character(sender, named);
            }
        });
    }

    interface Lookup {
        UUID account(String name);

        RoleplayCharacter character(String name);
    }

    static LostTalesCommandSubject decide(String typed, Lookup lookup) {
        String name = typed == null ? "" : typed.trim();
        boolean accountOnly = false;
        boolean characterOnly = false;
        if (name.toLowerCase(Locale.ROOT).startsWith(ACCOUNT_PREFIX)) {
            accountOnly = true;
            name = name.substring(ACCOUNT_PREFIX.length()).trim();
        } else if (name.toLowerCase(Locale.ROOT).startsWith(CHARACTER_PREFIX)) {
            characterOnly = true;
            name = name.substring(CHARACTER_PREFIX.length()).trim();
        }
        if (name.length() == 0) {
            return problem(SAY + "empty");
        }
        UUID account = characterOnly ? null : lookup.account(name);
        RoleplayCharacter character = accountOnly ? null : lookup.character(name);
        if (account != null && character != null) {
            return problem(SAY + "both", name, ACCOUNT_PREFIX + name,
                    CHARACTER_PREFIX + name);
        }
        if (character != null) {
            return found(null, character.getCharacterId(), character.getOwnerId(),
                    LostTalesCommandBase.words(SAY + "character", character.getName()));
        }
        if (account != null) {
            return found(account, null, account,
                    LostTalesCommandBase.words(SAY + "account", name));
        }
        return problem(UNKNOWN, name);
    }

    // If two characters share the name, it matches neither.
    private static RoleplayCharacter character(ICommandSender sender, String name) {
        if (sender == null || sender.getEntityWorld() == null) {
            return null;
        }
        try {
            return CharacterNames.named(
                    CharacterStorage.get(sender.getEntityWorld()).getRosters(), name);
        } catch (RuntimeException unreadable) {
            return null;
        }
    }

    private static LostTalesCommandSubject selected(ICommandSender sender, String selector) {
        EntityPlayerMP player;
        try {
            player = PlayerSelector.matchOnePlayer(sender, selector);
        } catch (RuntimeException unmatched) {
            player = null;
        }
        if (player == null) {
            return problem(UNKNOWN, selector);
        }
        return found(player.getUniqueID(), null, player.getUniqueID(),
                LostTalesCommandBase.words(SAY + "account", player.getCommandSenderName()));
    }

    private static UUID accountNamed(ICommandSender sender, String name) {
        try {
            return UUID.fromString(name);
        } catch (IllegalArgumentException notAnId) {
            return KnownAccounts.find(
                    sender == null ? null : sender.getEntityWorld(), name);
        }
    }

    static String[] names(ICommandSender sender) {
        List<String> names = new ArrayList<String>();
        if (sender != null && sender.getEntityWorld() != null) {
            try {
                for (CharacterRoster roster
                        : CharacterStorage.get(sender.getEntityWorld()).getRosters()) {
                    if (roster == null) {
                        continue;
                    }
                    for (RoleplayCharacter character : roster.getCharacters()) {
                        if (character != null && character.getName().trim().length() > 0) {
                            names.add(character.getName());
                        }
                    }
                }
            } catch (RuntimeException unreadable) {
                // Nothing to complete from an unreadable store.
            }
        }
        MinecraftServer server = MinecraftServer.getServer();
        if (server != null) {
            names.addAll(Arrays.asList(server.getAllUsernames()));
        }
        return names.toArray(new String[names.size()]);
    }

    static String joinFrom(String[] args, int start) {
        StringBuilder joined = new StringBuilder();
        for (int index = start; index < args.length; index++) {
            if (joined.length() > 0) {
                joined.append(' ');
            }
            joined.append(args[index]);
        }
        return joined.toString();
    }
}
