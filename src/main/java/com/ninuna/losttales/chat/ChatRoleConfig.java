package com.ninuna.losttales.chat;

import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.permission.LostTalesCapability;
import com.ninuna.losttales.permission.LostTalesPermissionCatalog;
import com.ninuna.losttales.chat.emoji.ChatEmoji;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

// server/roles.cfg, roles.definitions, one role per entry:
// operator=colour:A94B54;mention:true;rank:10;op:2;icon:channel:operator
// moderator=name:Moderator;colour:A94B54;rank:15;op:1;faction:GONDOR@gondor.knight;grant:chat.moderate;icon:item:minecraft:iron_sword;desc:Keeps the peace.
// rank goes from 1 (highest) to 1000, 20 if left out. op, faction and grant may repeat.
// roles.members: moderator=<uuid>,character:<uuid>
// server/channels.cfg, channels.gates: operator=read:operator,moderator;send:operator. A side left
// out or set to any is open.
// # starts a comment. A bad entry is skipped with a warning, never the whole list.
public final class ChatRoleConfig {

    public interface Warnings {
        void warn(String message);
    }

    public static final Warnings SILENT = new Warnings() {
        @Override
        public void warn(String message) {
        }
    };

    private static final Pattern GRANT_ID = Pattern.compile("[a-z0-9_.]{1,64}");
    private static final Pattern COLOR = Pattern.compile("#?[0-9a-fA-F]{6}");
    private static final int DEFAULT_CUSTOM_RANK = 20;
    private static final List<String> ROLE_OPTIONS = Collections.unmodifiableList(
            Arrays.asList("name", "colour", "mention", "rank", "op",
                    "faction", "grant", "icon", "desc"));
    private static final List<String> PERMISSION_OPTIONS =
            Collections.singletonList("capability");
    private static final List<String> CHANNEL_OPTIONS = Collections.unmodifiableList(
            Arrays.asList("name", "rule", "colour", "ooc", "bridge"));
    private static final List<String> GATE_OPTIONS = Collections.unmodifiableList(
            Arrays.asList("read", "send"));
    public static final String CHARACTER_MEMBER_PREFIX = "character:";
    public static final int MEMBERS_PER_LINE = 64;
    static final String SEEDED_OPERATOR_ID = "operator";
    static final Set<String> SHIPPED_NAMES = Collections.singleton(SEEDED_OPERATOR_ID);
    public static final String DEFAULT_OPERATOR_ENTRY =
            SEEDED_OPERATOR_ID + "=colour:A94B54;mention:true;rank:10;op:2"
            + ";icon:channel:" + ChatChannel.OPERATOR.getId();
    public static final String DEFAULT_OPERATOR_GATE = ChatChannel.OPERATOR.getId()
            + "=read:operator;send:operator";

    private ChatRoleConfig() {}

    public static ChatRoleCatalog parse(String[] roleEntries, String[] memberEntries,
                                        Warnings warnings) {
        return parse(roleEntries, memberEntries, LostTalesPermissionCatalog.empty(),
                warnings);
    }

    public static ChatRoleCatalog parse(String[] roleEntries, String[] memberEntries,
                                        LostTalesPermissionCatalog permissions,
                                        Warnings warnings) {
        Warnings out = warnings == null ? SILENT : warnings;
        LostTalesPermissionCatalog defined = permissions == null
                ? LostTalesPermissionCatalog.empty() : permissions;
        List<ChatAccountRole> custom = new ArrayList<ChatAccountRole>();
        Set<String> seen = new HashSet<String>();
        for (String entry : roleEntries == null ? new String[0] : roleEntries) {
            if (isBlankOrComment(entry)) {
                continue;
            }
            String id = keyOf(entry);
            if (!ChatAccountRole.isWellFormedId(id)) {
                out.warn("Chat role entry '" + entry + "' has no usable id (letters, digits and"
                        + " underscores, up to 32), skipped");
                continue;
            }
            if (ChatAccountRole.TEAM_ID.equals(id)) {
                out.warn("Chat role entry '" + entry + "' names the Lost Tales Team mark, which"
                        + " the config cannot change, skipped");
                continue;
            }
            if (!seen.add(id)) {
                out.warn("Chat role '" + id + "' is listed twice, the later entry is skipped");
                continue;
            }
            custom.add(roleOf(id, optionsOf(entry), defined, out));
        }
        if (custom.size() > ChatRoleCatalog.MAX_ROLES - 1) {
            out.warn("More than " + (ChatRoleCatalog.MAX_ROLES - 1)
                    + " chat roles are configured, the rest are dropped");
        }
        ChatRoleCatalog withoutMembers = ChatRoleCatalog.of(custom, null, null);
        Map<String, Set<UUID>> accounts = new LinkedHashMap<String, Set<UUID>>();
        Map<String, Set<UUID>> characters = new LinkedHashMap<String, Set<UUID>>();
        parseMembers(memberEntries, withoutMembers, out, accounts, characters);
        return ChatRoleCatalog.of(custom, accounts, characters);
    }

    private static ChatAccountRole roleOf(String id, Map<String, List<String>> options,
                                          LostTalesPermissionCatalog permissions,
                                          Warnings out) {
        warnUnreadOptions("Chat role", id, options, ROLE_OPTIONS, out);
        String name = first(options, "name");
        String description = first(options, "desc");
        int color = LostTalesColorsDefault.ROLE;
        String colorOption = first(options, "colour");
        if (colorOption.length() > 0) {
            if (!COLOR.matcher(colorOption).matches()) {
                out.warn("Chat role '" + id + "' has colour '" + colorOption
                        + "', not six hex digits, using the default");
            } else {
                color = Integer.parseInt(colorOption.replace("#", ""), 16);
            }
        }
        boolean mentionable = !"false".equalsIgnoreCase(first(options, "mention"));
        int rank = DEFAULT_CUSTOM_RANK;
        String rankOption = first(options, "rank");
        if (rankOption.length() > 0) {
            try {
                rank = Math.max(1, Math.min(1000, Integer.parseInt(rankOption.trim())));
            } catch (NumberFormatException malformed) {
                out.warn("Chat role '" + id + "' has rank '" + rankOption
                        + "', not a number, using the default");
            }
        }
        List<ChatRoleSource> sources = new ArrayList<ChatRoleSource>();
        for (String level : all(options, "op")) {
            try {
                sources.add(ChatRoleSource.opLevel(Integer.parseInt(level.trim())));
            } catch (NumberFormatException malformed) {
                out.warn("Chat role '" + id + "' has op level '" + level
                        + "', not a number, that source is skipped");
            }
        }
        for (String faction : all(options, "faction")) {
            int at = faction.indexOf('@');
            if (at <= 0 || at == faction.length() - 1) {
                out.warn("Chat role '" + id + "' has faction source '" + faction
                        + "', expected <FACTION>@<rank>, that source is skipped");
                continue;
            }
            sources.add(ChatRoleSource.factionRank(faction.substring(0, at),
                    faction.substring(at + 1)));
        }
        Set<String> grants = new LinkedHashSet<String>();
        for (String grant : all(options, "grant")) {
            String granted = grant == null ? "" : grant.trim().toLowerCase(Locale.ROOT);
            if (granted.length() == 0) {
                continue;
            }
            if (!GRANT_ID.matcher(granted).matches()) {
                out.warn("Chat role '" + id + "' grants '" + grant + "', which is not a usable"
                        + " id (letters, digits, dots and underscores, up to 64), that grant is"
                        + " skipped");
                continue;
            }
            if (!permissions.isKnown(granted)) {
                out.warn("Chat role '" + id + "' grants '" + granted + "', which is not a"
                        + " permission or a capability. It is kept but does nothing until a"
                        + " permission with that id is defined");
            }
            grants.add(granted);
        }
        warnIfGrantsFollowAFaction(id, sources, grants, out);
        ChatChannelIconSpec icon = null;
        String iconOption = first(options, "icon");
        if (iconOption.length() > 0) {
            icon = ChatChannelIconSpec.parse(iconOption);
            if (icon == null) {
                out.warn("Chat role '" + id + "' has icon '" + iconOption
                        + "', which is not emoji:<name>, item:<id> or channel:<id>, so it has"
                        + " no icon");
            }
        }
        if (name.length() == 0 && SHIPPED_NAMES.contains(id)) {
            return ChatAccountRole.shipped(id, description, color, mentionable, rank,
                    sources, grants, icon);
        }
        return ChatAccountRole.custom(id, name.length() == 0 ? id : name, description,
                color, mentionable, rank, sources, grants, icon);
    }

    private static void warnIfGrantsFollowAFaction(String id, List<ChatRoleSource> sources,
                                                   Set<String> grants,
                                                   Warnings out) {
        if (grants.isEmpty()) {
            return;
        }
        for (ChatRoleSource source : sources) {
            if (source.getKind() == ChatRoleSource.Kind.FACTION_RANK) {
                out.warn("Chat role '" + id + "' is earned by a faction rank and has grants."
                        + " Roles earned by rank grant nothing, so the grants only apply to"
                        + " accounts that have the role by assignment or operator level");
                return;
            }
        }
    }

    private static void warnGrantsIgnoredForCharacters(String entry, ChatAccountRole role,
                                                    Warnings out) {
        out.warn("Role members entry '" + entry + "' assigns characters the role '"
                + role.getId() + "', which has grants. Roles held by characters grant nothing,"
                + " so the grants only apply to the accounts in the entry");
    }

    private static void parseMembers(String[] entries, ChatRoleCatalog catalog,
                                     Warnings out, Map<String, Set<UUID>> accounts,
                                     Map<String, Set<UUID>> characters) {
        for (String entry : entries == null ? new String[0] : entries) {
            if (isBlankOrComment(entry)) {
                continue;
            }
            String id = keyOf(entry);
            ChatAccountRole role = catalog.byId(id);
            if (role == null) {
                out.warn("Role members entry '" + entry + "' is not a configured role, skipped");
                continue;
            }
            if (role.isLocked()) {
                out.warn("Role members entry '" + entry + "' names the Lost Tales Team mark,"
                        + " which cannot be assigned, skipped");
                continue;
            }
            boolean characterWarned = false;
            for (String value : valueOf(entry).split(",")) {
                String trimmed = value.trim();
                if (trimmed.length() == 0) {
                    continue;
                }
                boolean character = trimmed.toLowerCase(Locale.ROOT)
                        .startsWith(CHARACTER_MEMBER_PREFIX);
                String raw = character
                        ? trimmed.substring(CHARACTER_MEMBER_PREFIX.length()).trim() : trimmed;
                try {
                    UUID member = UUID.fromString(raw);
                    if (character && !characterWarned && !role.getGrants().isEmpty()) {
                        warnGrantsIgnoredForCharacters(entry, role, out);
                        characterWarned = true;
                    }
                    Map<String, Set<UUID>> into = character ? characters : accounts;
                    Set<UUID> assigned = into.get(id);
                    if (assigned == null) {
                        assigned = new HashSet<UUID>();
                        into.put(id, assigned);
                    }
                    assigned.add(member);
                } catch (IllegalArgumentException malformed) {
                    out.warn("Role '" + id + "' member '" + trimmed + "' is not "
                            + (character ? "a character UUID" : "an account UUID")
                            + "; skipped");
                }
            }
        }
    }

    // A permission naming no capability grants nothing.
    public static LostTalesPermissionCatalog parsePermissions(String[] entries,
                                                              Warnings warnings) {
        Warnings out = warnings == null ? SILENT : warnings;
        Map<String, Set<String>> capabilities = new LinkedHashMap<String, Set<String>>();
        for (String entry : entries == null ? new String[0] : entries) {
            if (isBlankOrComment(entry)) {
                continue;
            }
            String id = keyOf(entry);
            if (!GRANT_ID.matcher(id).matches()) {
                out.warn("Permission entry '" + entry + "' has no usable id (letters, digits,"
                        + " dots and underscores, up to 64), skipped");
                continue;
            }
            if (capabilities.containsKey(id)) {
                out.warn("Permission '" + id + "' is listed twice, the later entry is skipped");
                continue;
            }
            if (capabilities.size() >= LostTalesPermissionCatalog.MAX_PERMISSIONS) {
                out.warn("More than " + LostTalesPermissionCatalog.MAX_PERMISSIONS
                        + " permissions are configured, the rest are dropped");
                break;
            }
            Map<String, List<String>> options = optionsOf(entry);
            warnUnreadOptions("Permission", id, options, PERMISSION_OPTIONS, out);
            Set<String> named = new LinkedHashSet<String>();
            for (String capability : all(options, "capability")) {
                LostTalesCapability known = LostTalesCapability.byId(capability);
                if (known == null) {
                    out.warn("Permission '" + id + "' names capability '" + capability
                            + "', which does not exist, that one is skipped");
                    continue;
                }
                named.add(known.getId());
            }
            if (named.isEmpty()) {
                out.warn("Permission '" + id + "' is not an existing capability. It is kept but"
                        + " does nothing");
            }
            capabilities.put(id, named);
        }
        return LostTalesPermissionCatalog.of(capabilities);
    }

    public static List<ChatChannelDescriptor> parseChannelDefinitions(
            String[] entries, Warnings out) {
        Warnings warnings = out == null ? SILENT : out;
        List<ChatChannelDescriptor> defined =
                new ArrayList<ChatChannelDescriptor>();
        Set<String> seen = new LinkedHashSet<String>();
        for (String entry : entries == null ? new String[0] : entries) {
            if (isBlankOrComment(entry)) {
                continue;
            }
            String id = keyOf(entry).toLowerCase(Locale.ROOT);
            if (id.length() == 0 || !isChannelId(id)) {
                warnings.warn("Channel entry '" + entry + "' has no usable channel id, skipped");
                continue;
            }
            if (ChatChannel.fromId(id) != null) {
                warnings.warn("Channel '" + id + "' is a built-in channel and cannot be defined"
                        + " in the config, skipped");
                continue;
            }
            if (ChatCodeNames.isFaction(id)) {
                warnings.warn("Channel '" + id + "' is a faction name, which is already used"
                        + " for that faction's chat, skipped");
                continue;
            }
            if (!seen.add(id)) {
                warnings.warn("Channel '" + id + "' is defined twice, the second one was skipped");
                continue;
            }
            Map<String, List<String>> options = optionsOf(entry);
            warnUnreadOptions("Channel", id, options, CHANNEL_OPTIONS, warnings);
            ChatRecipientRule rule = definedRule(first(options, "rule"));
            if (rule == null) {
                warnings.warn("Channel '" + id + "' has no routing the config supports"
                        + " (everyone, proximity or operators), skipped");
                continue;
            }
            if (defined.size() >= ChatChannel.MAX_DEFINED_CHANNELS) {
                warnings.warn("Channel '" + id + "' is past the limit of "
                        + ChatChannel.MAX_DEFINED_CHANNELS + " channels a server can define, so"
                        + " it and the rest were skipped");
                break;
            }
            String name = first(options, "name");
            if (name == null || name.trim().length() == 0) {
                name = id;
            }
            String shown = ChatChannelDescriptor.clipDisplayName(name);
            if (!shown.equals(name.trim())) {
                warnings.warn("Channel '" + id + "' has a name longer than "
                        + ChatChannelDescriptor.MAX_DISPLAY_NAME_LENGTH
                        + " characters, so it is shown as '"
                        + shown + "'");
            }
            boolean outOfCharacter = Boolean.parseBoolean(first(options, "ooc"));
            defined.add(new ChatChannelDescriptor(id, shown,
                    outOfCharacter ? ChatPresentationMode.OUT_OF_CHARACTER
                            : ChatPresentationMode.IN_CHARACTER,
                    rule, ChatChannelAccess.NONE,
                    definedColour(first(options, "colour"), id, warnings),
                    Boolean.parseBoolean(first(options, "bridge")),
                    ChatChannelScope.NONE));
        }
        return defined;
    }

    private static ChatRecipientRule definedRule(String rule) {
        String named = rule == null ? "" : rule.trim().toLowerCase(Locale.ROOT);
        if ("everyone".equals(named) || named.length() == 0) {
            return ChatRecipientRule.EVERYONE;
        }
        if ("proximity".equals(named)) {
            return ChatRecipientRule.PROXIMITY;
        }
        if ("operators".equals(named)) {
            return ChatRecipientRule.OPERATORS;
        }
        return null;
    }

    private static boolean isChannelId(String id) {
        if (id.length() == 0 || id.length() > 16) {
            return false;
        }
        for (int index = 0; index < id.length(); index++) {
            char character = id.charAt(index);
            if ((character < 'a' || character > 'z')
                    && (character < '0' || character > '9')
                    && character != '_') {
                return false;
            }
        }
        return true;
    }

    private static int definedColour(String colour, String id, Warnings out) {
        String named = colour == null ? "" : colour.trim();
        if (named.length() == 0) {
            return LostTalesColors.rgb(LostTalesColors.HUD_LABEL);
        }
        try {
            return Integer.parseInt(named, 16) & 0xFFFFFF;
        } catch (NumberFormatException notAColour) {
            out.warn("Channel '" + id + "' names '" + named + "', which is not a colour, using"
                    + " the default");
            return LostTalesColors.rgb(LostTalesColors.HUD_LABEL);
        }
    }

    public static Map<String, ChatChannelIconSpec> parseChannelIcons(
            String[] entries, Warnings warnings) {
        Map<String, ChatChannelIconSpec> icons =
                new LinkedHashMap<String, ChatChannelIconSpec>();
        for (String entry : entries == null ? new String[0] : entries) {
            if (isBlankOrComment(entry)) {
                continue;
            }
            String id = keyOf(entry);
            ChatChannel channel = ChatChannel.fromId(id);
            if (channel == null) {
                warnings.warn("Channel icon entry '" + entry + "' is not an active channel,"
                        + " skipped");
                continue;
            }
            if (icons.containsKey(channel.getId())) {
                warnings.warn("Channel '" + channel.getId() + "' has two icons, the second one"
                        + " was skipped");
                continue;
            }
            if (icons.size() >= ChatChannelIconCatalog.MAX_ICONS) {
                warnings.warn("Channel '" + channel.getId() + "' is past the limit of "
                        + ChatChannelIconCatalog.MAX_ICONS + " icons a server can send, so it"
                        + " and the rest were skipped");
                break;
            }
            String text = valueOf(entry).trim();
            ChatChannelIconSpec icon = ChatChannelIconSpec.parse(text);
            if (icon == null
                    || icon.getKind() == ChatChannelIconSpec.Kind.CHANNEL) {
                warnings.warn("Channel '" + channel.getId() + "' names '" + text
                        + "', which is not a channel icon (emoji:<name> or"
                        + " item:<id>[@<damage>]), skipped");
                continue;
            }
            if (icon.getKind() == ChatChannelIconSpec.Kind.EMOJI
                    && ChatEmoji.fromName(icon.getName()) == null) {
                warnings.warn("Channel '" + channel.getId() + "' names the "
                        + "emoji '" + icon.getName() + "', which does not exist, skipped");
                continue;
            }
            icons.put(channel.getId(), icon);
        }
        return icons;
    }

    public static String[] withRequiredGates(String[] entries, Warnings warnings) {
        String[] kept = entries == null ? new String[0] : entries;
        for (String entry : kept) {
            if (!isBlankOrComment(entry)
                    && ChatChannel.fromId(keyOf(entry)) == ChatChannel.OPERATOR) {
                return kept;
            }
        }
        (warnings == null ? SILENT : warnings).warn("The Operator channel had no gate entry in"
                + " channels.cfg, so the default one was added back to keep the channel for"
                + " operators only. To open it on purpose, keep the line and set its sides to"
                + " any.");
        String[] reseeded = new String[kept.length + 1];
        System.arraycopy(kept, 0, reseeded, 0, kept.length);
        reseeded[kept.length] = DEFAULT_OPERATOR_GATE;
        return reseeded;
    }

    public static ChatChannelGates parseGates(String[] entries, ChatRoleCatalog catalog,
                                              Warnings warnings) {
        Warnings out = warnings == null ? SILENT : warnings;
        Map<ChatChannel, ChatChannelGates.Gate> gates =
                new LinkedHashMap<ChatChannel, ChatChannelGates.Gate>();
        for (String entry : entries == null ? new String[0] : entries) {
            if (isBlankOrComment(entry)) {
                continue;
            }
            ChatChannel channel = ChatChannel.fromId(keyOf(entry));
            if (channel == null) {
                out.warn("Channel gate entry '" + entry + "' has no channel, skipped");
                continue;
            }
            Map<String, List<String>> options = optionsOf(entry);
            warnUnreadOptions("Channel gate", channel.getId(), options,
                    GATE_OPTIONS, out);
            Set<String> read = roleIds(first(options, "read"), catalog, entry, out);
            Set<String> send = roleIds(first(options, "send"), catalog, entry, out);
            gates.put(channel, new ChatChannelGates.Gate(read, send,
                    read == null, send == null));
        }
        return ChatChannelGates.of(gates);
    }

    // An unknown role closes the side, so a typo can't open a staff channel.
    private static Set<String> roleIds(String option, ChatRoleCatalog catalog, String entry,
                                       Warnings out) {
        Set<String> ids = new HashSet<String>();
        String trimmed = option.trim();
        if (trimmed.length() == 0 || "any".equalsIgnoreCase(trimmed)) {
            return ids;
        }
        if ("none".equalsIgnoreCase(trimmed)) {
            return null;
        }
        for (String value : trimmed.split(",")) {
            String id = value.trim().toLowerCase(Locale.ROOT);
            if (id.length() == 0) {
                continue;
            }
            if (catalog.byId(id) == null) {
                out.warn("Channel gate entry '" + entry + "' names role '" + id
                        + "', which is not configured, so that side of the gate is closed to"
                        + " everyone until the entry is fixed");
                return null;
            }
            ids.add(id);
        }
        return ids;
    }

    public static String formatRole(ChatAccountRole role) {
        StringBuilder entry = new StringBuilder(role.getId()).append('=');
        if (role.getName().length() > 0) {
            entry.append("name:").append(role.getName()).append(';');
        }
        entry.append("colour:").append(String.format("%06X", role.getColor()));
        entry.append(";mention:").append(role.isMentionable());
        entry.append(";rank:").append(role.getRank());
        for (ChatRoleSource source : role.getSources()) {
            entry.append(';').append(source.toConfigOption());
        }
        for (String granted : role.getGrants()) {
            entry.append(";grant:").append(granted);
        }
        if (role.getIcon() != null) {
            entry.append(";icon:").append(role.getIcon().toText());
        }
        if (role.getDescription().length() > 0) {
            entry.append(";desc:").append(role.getDescription());
        }
        return entry.toString();
    }

    public static List<String> upsertRole(String[] entries, ChatAccountRole role) {
        List<String> result = new ArrayList<String>();
        boolean replaced = false;
        for (String entry : entries == null ? new String[0] : entries) {
            if (!replaced && !isBlankOrComment(entry) && role.getId().equals(keyOf(entry))) {
                result.add(formatRole(role));
                replaced = true;
            } else {
                result.add(entry);
            }
        }
        if (!replaced) {
            result.add(formatRole(role));
        }
        return result;
    }

    public static List<String> removeKey(String[] entries, String key) {
        List<String> result = new ArrayList<String>();
        for (String entry : entries == null ? new String[0] : entries) {
            if (isBlankOrComment(entry) || !key.equalsIgnoreCase(keyOf(entry))) {
                result.add(entry);
            }
        }
        return result;
    }

    public static List<String> withMembers(String[] entries, String roleId, Set<UUID> members,
                                           Set<UUID> characterMembers) {
        List<String> result = removeKey(entries, roleId);
        List<String> ids = new ArrayList<String>();
        List<String> accounts = new ArrayList<String>();
        for (UUID member : members == null ? Collections.<UUID>emptySet() : members) {
            accounts.add(member.toString());
        }
        Collections.sort(accounts);
        ids.addAll(accounts);
        List<String> characters = new ArrayList<String>();
        for (UUID member : characterMembers == null
                ? Collections.<UUID>emptySet() : characterMembers) {
            characters.add(CHARACTER_MEMBER_PREFIX + member);
        }
        Collections.sort(characters);
        ids.addAll(characters);
        for (int start = 0; start < ids.size(); start += MEMBERS_PER_LINE) {
            StringBuilder entry = new StringBuilder(roleId).append('=');
            int end = Math.min(ids.size(), start + MEMBERS_PER_LINE);
            for (int index = start; index < end; index++) {
                if (index > start) {
                    entry.append(',');
                }
                entry.append(ids.get(index));
            }
            result.add(entry.toString());
        }
        return result;
    }

    static boolean isBlankOrComment(String entry) {
        return entry == null || entry.trim().length() == 0 || entry.trim().startsWith("#");
    }

    static String keyOf(String entry) {
        int equals = entry.indexOf('=');
        return (equals < 0 ? entry : entry.substring(0, equals)).trim().toLowerCase(Locale.ROOT);
    }

    static String valueOf(String entry) {
        int equals = entry.indexOf('=');
        return equals < 0 ? "" : entry.substring(equals + 1);
    }

    static Map<String, List<String>> optionsOf(String entry) {
        Map<String, List<String>> options = new LinkedHashMap<String, List<String>>();
        for (String part : valueOf(entry).split(";")) {
            int colon = part.indexOf(':');
            if (colon <= 0) {
                continue;
            }
            String name = part.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            List<String> values = options.get(name);
            if (values == null) {
                values = new ArrayList<String>();
                options.put(name, values);
            }
            values.add(part.substring(colon + 1).trim());
        }
        return options;
    }

    // Warns about unknown options, so a typo like color: doesn't silently keep the default.
    private static void warnUnreadOptions(String kind, String id,
                                          Map<String, List<String>> options,
                                          List<String> read, Warnings out) {
        for (String name : options.keySet()) {
            if (!read.contains(name)) {
                out.warn(kind + " '" + id + "' has the option '" + name
                        + "', which is not one of " + read + ", ignored");
            }
        }
    }

    private static String first(Map<String, List<String>> options, String name) {
        List<String> values = options.get(name);
        return values == null || values.isEmpty() ? "" : values.get(0);
    }

    private static List<String> all(Map<String, List<String>> options, String name) {
        List<String> values = options.get(name);
        return values == null ? new ArrayList<String>() : values;
    }

    private static final class LostTalesColorsDefault {
        static final int ROLE = com.ninuna.losttales.gui.style.LostTalesColors.rgb(
                com.ninuna.losttales.gui.style.LostTalesColors.HONEY);
    }
}
