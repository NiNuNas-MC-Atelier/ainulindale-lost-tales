package com.ninuna.losttales.config.server;

import com.ninuna.losttales.config.LostTalesConfig;
import net.minecraftforge.common.config.ConfigCategory;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

// Every category but the client's, with secrets blanked.
public final class ServerConfigSnapshot {

    public static final Set<String> SECRET_KEYS = Collections.unmodifiableSet(
            new HashSet<String>(Arrays.asList(
                    LostTalesConfig.CATEGORY_DISCORD + ".bottoken")));
    public static final Set<String> CLIENT_CATEGORIES = LostTalesConfig.CLIENT_CATEGORIES;
    public static final Set<String> AUTHORIZATION_CATEGORIES =
            Collections.unmodifiableSet(new HashSet<String>(Arrays.asList(
                    LostTalesConfig.CATEGORY_ROLES,
                    LostTalesConfig.CATEGORY_CHANNELS)));
    public static final Set<String> EXCLUDED_CATEGORIES = excluded();
    public static final Set<String> COMMAND_KEYS = Collections.unmodifiableSet(
            new HashSet<String>(Arrays.asList(
                    LostTalesConfig.CATEGORY_DISCORD + ".channellinks")));
    public static final int MAX_ENTRIES = 512;

    private static Set<String> excluded() {
        Set<String> names = new HashSet<String>();
        for (String name : CLIENT_CATEGORIES) {
            names.add(name.toLowerCase(Locale.ROOT));
        }
        for (String name : AUTHORIZATION_CATEGORIES) {
            names.add(name.toLowerCase(Locale.ROOT));
        }
        return Collections.unmodifiableSet(names);
    }

    private ServerConfigSnapshot() {}

    public static String rootCategory(String category) {
        String root = category == null ? "" : category;
        int split = root.indexOf(Configuration.CATEGORY_SPLITTER);
        if (split >= 0) {
            root = root.substring(0, split);
        }
        return root.toLowerCase(Locale.ROOT);
    }

    public static List<ServerConfigEntry> fromConfiguration(Configuration config,
                                                            Set<String> excludedCategories,
                                                            Set<String> excludedKeys,
                                                            Set<String> secretKeys) {
        List<ServerConfigEntry> entries = new ArrayList<ServerConfigEntry>();
        if (config == null) {
            return entries;
        }
        for (String categoryName : new TreeSet<String>(config.getCategoryNames())) {
            if (excludedCategories != null && excludedCategories.contains(
                    rootCategory(categoryName))) {
                continue;
            }
            ConfigCategory category = config.getCategory(categoryName);
            for (String key : new TreeSet<String>(category.getValues().keySet())) {
                Property property = category.get(key);
                String qualified = (categoryName + "." + key).toLowerCase(Locale.ROOT);
                if (property == null || entries.size() >= MAX_ENTRIES
                        || (excludedKeys != null && excludedKeys.contains(qualified))) {
                    continue;
                }
                boolean secret = secretKeys != null && secretKeys.contains(qualified);
                entries.add(entryOf(categoryName, key, property, secret));
            }
        }
        return entries;
    }

    static ServerConfigEntry entryOf(String category, String key, Property property,
                                     boolean secret) {
        List<String> values = secret ? (property.getString().length() == 0
                        ? Collections.<String>emptyList() : Collections.singletonList(""))
                : property.isList() ? Arrays.asList(property.getStringList())
                : Collections.singletonList(property.getString());
        List<String> defaults = secret ? Collections.singletonList("")
                : property.isList() ? Arrays.asList(property.getDefaults())
                : Collections.singletonList(property.getDefault());
        String[] valid = property.getValidValues();
        return new ServerConfigEntry(category, key, typeOf(property.getType()),
                property.isList(), values, defaults, property.getMinValue(),
                property.getMaxValue(), secret,
                valid == null ? null : Arrays.asList(valid));
    }

    static ServerConfigEntry.Type typeOf(Property.Type type) {
        if (type == Property.Type.INTEGER) {
            return ServerConfigEntry.Type.INTEGER;
        }
        if (type == Property.Type.BOOLEAN) {
            return ServerConfigEntry.Type.BOOLEAN;
        }
        if (type == Property.Type.DOUBLE) {
            return ServerConfigEntry.Type.DOUBLE;
        }
        return ServerConfigEntry.Type.STRING;
    }

    public static ServerConfigEntry find(List<ServerConfigEntry> entries,
                                         String category, String key) {
        if (entries == null || category == null || key == null) {
            return null;
        }
        for (ServerConfigEntry entry : entries) {
            if (entry.getCategory().equalsIgnoreCase(category)
                    && entry.getKey().equalsIgnoreCase(key)) {
                return entry;
            }
        }
        return null;
    }
}
