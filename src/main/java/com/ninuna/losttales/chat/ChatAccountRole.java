package com.ninuna.losttales.chat;

import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.util.LostTalesLangFile;
import com.ninuna.losttales.util.LostTalesWords;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

// The wire form is a bit set, one bit per role in catalogue order, so a role can be added without
// changing the layout.
public final class ChatAccountRole {

    public static final String TEAM_ID = "team";
    public static final int MAX_ID_LENGTH = 32;
    public static final int MAX_MENTIONS_PER_LINE = 4;
    private static final Pattern ID = Pattern.compile("[a-z0-9_]{1," + MAX_ID_LENGTH + "}");
    public static final int MAX_TEXT_LENGTH = 64;
    public static final int MAX_DESCRIPTION_LENGTH = 256;
    public static final String NAME_KEY_PREFIX = "chat.losttales.role.";

    public static final ChatAccountRole NONE = new ChatAccountRole("", -1, "", "", "", 0,
            false, true, Integer.MAX_VALUE, Collections.<ChatRoleSource>emptyList(), null,
            null);
    public static final ChatAccountRole TEAM = new ChatAccountRole(TEAM_ID, 0,
            nameKeyOf(TEAM_ID), "", "",
            LostTalesColors.rgb(LostTalesColors.MULBERRY), false, true, 0,
            Collections.<ChatRoleSource>emptyList(), null,
            ChatChannelIconSpec.parse("emoji:purple_heart"));
    private final String id;
    private final int bitIndex;
    private final String nameKey;
    private final String name;
    private final String description;
    private final int color;
    private final boolean mentionable;
    private final boolean locked;
    private final int rank;
    private final List<ChatRoleSource> sources;
    private final Set<String> grants;
    private final ChatChannelIconSpec icon;

    ChatAccountRole(String id, int bitIndex, String nameKey, String name,
                    String description, int color, boolean mentionable,
                    boolean locked, int rank, List<ChatRoleSource> sources,
                    Set<String> grants, ChatChannelIconSpec icon) {
        this.id = id == null ? "" : id.trim().toLowerCase(Locale.ROOT);
        this.bitIndex = bitIndex;
        this.nameKey = nameKey == null ? "" : nameKey;
        this.name = clip(name, MAX_TEXT_LENGTH);
        this.description = clip(description, MAX_DESCRIPTION_LENGTH);
        this.color = color & 0xFFFFFF;
        this.mentionable = mentionable;
        this.locked = locked;
        this.rank = rank;
        this.sources = sources == null ? Collections.<ChatRoleSource>emptyList()
                : Collections.unmodifiableList(new ArrayList<ChatRoleSource>(sources));
        this.grants = Collections.unmodifiableSet(normalized(grants));
        this.icon = icon;
    }

    ChatAccountRole withBit(int bitIndex) {
        return new ChatAccountRole(this.id, bitIndex, this.nameKey, this.name,
                this.description, this.color, this.mentionable, this.locked, this.rank,
                this.sources, this.grants, this.icon);
    }

    public static ChatAccountRole custom(String id, String name, String description,
                                         int color, boolean mentionable, int rank,
                                         List<ChatRoleSource> sources,
                                         Set<String> grants,
                                         ChatChannelIconSpec icon) {
        return new ChatAccountRole(id, -1, "", name, description, color, mentionable,
                false, rank, sources, grants, icon);
    }

    static ChatAccountRole shipped(String id, String description, int color,
                                   boolean mentionable, int rank,
                                   List<ChatRoleSource> sources, Set<String> grants,
                                   ChatChannelIconSpec icon) {
        return new ChatAccountRole(id, -1, nameKeyOf(id), "", description, color,
                mentionable, false, rank, sources, grants, icon);
    }

    public static String nameKeyOf(String id) {
        return NAME_KEY_PREFIX + (id == null ? "" : id.trim().toLowerCase(Locale.ROOT));
    }

    public static ChatAccountRole fromWire(String id, int bitIndex, String nameKey,
                                           String name, String description, int color,
                                           boolean mentionable, boolean locked, int rank,
                                           ChatChannelIconSpec icon) {
        return new ChatAccountRole(id, bitIndex, nameKey, name, description, color,
                mentionable, locked, rank, null, null, icon);
    }

    public String getId() {
        return this.id;
    }

    public static boolean isWellFormedId(String id) {
        return id != null && ID.matcher(id).matches();
    }

    public boolean isNone() {
        return this.bitIndex < 0;
    }

    public int bit() {
        return this.bitIndex < 0 || this.bitIndex >= ChatRoleCatalog.MAX_ROLES
                ? 0 : 1 << this.bitIndex;
    }

    int getBitIndex() {
        return this.bitIndex;
    }

    public boolean isMentionable() {
        return this.mentionable;
    }

    public boolean isLocked() {
        return this.locked;
    }

    public int getRank() {
        return this.rank;
    }

    public String getNameKey() {
        return this.nameKey;
    }

    public String getName() {
        return this.name;
    }

    public String getDescription() {
        return this.description;
    }

    public List<ChatRoleSource> getSources() {
        return this.sources;
    }

    public Set<String> getGrants() {
        return this.grants;
    }

    public String displayName(LostTalesWords words) {
        if (this.name.length() > 0) {
            return this.name;
        }
        if (this.nameKey.length() == 0) {
            return this.id;
        }
        String said = words.format(this.nameKey);
        return said == null || said.trim().length() == 0 || said.equals(this.nameKey)
                ? this.id : said.trim();
    }

    public String getDisplayName() {
        return displayName(LostTalesWords.LANG);
    }

    public List<String> mentionNames(LostTalesWords words) {
        List<String> names = new ArrayList<String>(2);
        String shown = displayName(words);
        if (shown.length() > 0) {
            names.add(shown);
        }
        if (this.id.length() > 0 && !this.id.equalsIgnoreCase(shown)) {
            names.add(this.id);
        }
        return names;
    }

    public List<String> mentionNames() {
        return mentionNames(LostTalesWords.LANG);
    }

    public List<String> serverMentionNames() {
        List<String> names = new ArrayList<String>(3);
        addName(names, this.id);
        addName(names, displayName(LostTalesLangFile.ENGLISH_WORDS));
        addName(names, displayName(LostTalesWords.LANG));
        return names;
    }

    private static void addName(List<String> names, String name) {
        String wanted = name == null ? "" : name.trim();
        if (wanted.length() == 0) {
            return;
        }
        for (String held : names) {
            if (held.equalsIgnoreCase(wanted)) {
                return;
            }
        }
        names.add(wanted);
    }

    public boolean answersTo(String name) {
        String wanted = name == null ? "" : name.trim();
        if (wanted.length() == 0) {
            return false;
        }
        for (String own : mentionNames()) {
            if (own.equalsIgnoreCase(wanted)) {
                return true;
            }
        }
        return false;
    }

    public IChatComponent nameComponent() {
        if (this.name.length() == 0 && this.nameKey.length() > 0) {
            return new ChatComponentTranslation(this.nameKey);
        }
        return new ChatComponentText(this.name.length() > 0 ? this.name : this.id);
    }

    public String displayDescription(LostTalesWords words) {
        if (this.description.length() > 0) {
            return this.description;
        }
        if (this.nameKey.length() == 0) {
            return "";
        }
        String key = this.nameKey + ".description";
        String said = words.format(key);
        return said == null || said.equals(key) ? "" : said;
    }

    public String getDisplayDescription() {
        return displayDescription(LostTalesWords.LANG);
    }

    public int getColor() {
        return this.color;
    }

    public ChatChannelIconSpec getIcon() {
        return this.icon;
    }

    public static List<ChatAccountRole> all() {
        return ChatRoleCatalog.current().roles();
    }

    public static ChatAccountRole byId(String id) {
        ChatAccountRole role = ChatRoleCatalog.current().byId(id);
        return role == null ? NONE : role;
    }

    public static List<ChatAccountRole> mentionable() {
        List<ChatAccountRole> roles = new ArrayList<ChatAccountRole>();
        for (ChatAccountRole role : all()) {
            if (role.mentionable) {
                roles.add(role);
            }
        }
        return roles;
    }

    // Checks both catalogues, since an integrated server shares the JVM with its client and the
    // client's can be reset during login.
    public static boolean isValidMask(int mask) {
        int known = ChatRoleCatalog.current().knownMask()
                | ChatRoleCatalog.server().knownMask();
        return (mask & ~known) == 0;
    }

    public static List<ChatAccountRole> fromMask(int mask) {
        List<ChatAccountRole> held = new ArrayList<ChatAccountRole>(2);
        for (ChatAccountRole role : all()) {
            if ((mask & role.bit()) != 0) {
                held.add(role);
            }
        }
        return held;
    }

    public static int nameColor(int mask) {
        ChatAccountRole primary = primary(mask);
        return primary.isNone()
                ? LostTalesColors.rgb(LostTalesColors.HUD_LABEL)
                : primary.getColor();
    }

    public static ChatAccountRole primary(int mask) {
        for (ChatAccountRole role : all()) {
            if ((mask & role.bit()) != 0) {
                return role;
            }
        }
        return NONE;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof ChatAccountRole
                && ((ChatAccountRole)other).id.equals(this.id)
                && ((ChatAccountRole)other).bitIndex == this.bitIndex;
    }

    @Override
    public int hashCode() {
        return this.id.hashCode() * 31 + this.bitIndex;
    }

    @Override
    public String toString() {
        return this.id.length() == 0 ? "NONE" : this.id;
    }

    private static Set<String> normalized(Set<String> grants) {
        Set<String> ids = new LinkedHashSet<String>();
        if (grants != null) {
            for (String grant : grants) {
                String id = grant == null ? "" : grant.trim().toLowerCase(Locale.ROOT);
                if (id.length() > 0) {
                    ids.add(id);
                }
            }
        }
        return ids;
    }

    private static String clip(String value, int maximum) {
        String text = value == null ? "" : value.trim();
        return text.length() > maximum ? text.substring(0, maximum) : text;
    }
}
