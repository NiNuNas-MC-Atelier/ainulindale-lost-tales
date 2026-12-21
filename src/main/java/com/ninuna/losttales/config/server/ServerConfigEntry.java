package com.ninuna.losttales.config.server;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class ServerConfigEntry {

    public enum Type {
        STRING(0), INTEGER(1), BOOLEAN(2), DOUBLE(3);

        private final int code;

        Type(int code) {
            this.code = code;
        }

        public int getCode() {
            return this.code;
        }

        public static Type fromCode(int code) {
            for (Type type : values()) {
                if (type.code == code) {
                    return type;
                }
            }
            return null;
        }
    }

    private final String category;
    private final String key;
    private final Type type;
    private final boolean list;
    private final List<String> values;
    private final List<String> defaults;
    private final String minValue;
    private final String maxValue;
    private final boolean secret;
    private final List<String> validValues;
    private final boolean tooLong;

    public ServerConfigEntry(String category, String key, Type type, boolean list,
                             List<String> values, List<String> defaults,
                             String minValue, String maxValue, boolean secret,
                             List<String> validValues) {
        this(category, key, type, list, values, defaults, minValue, maxValue, secret,
                validValues, false);
    }

    private ServerConfigEntry(String category, String key, Type type, boolean list,
                              List<String> values, List<String> defaults,
                              String minValue, String maxValue, boolean secret,
                              List<String> validValues, boolean carriedWithoutValues) {
        if (category == null || category.length() == 0 || key == null
                || key.length() == 0 || type == null) {
            throw new IllegalArgumentException("category, key and type are required");
        }
        this.category = category;
        this.key = key;
        this.type = type;
        this.list = list;
        this.values = copy(values);
        this.defaults = copy(defaults);
        this.minValue = minValue == null ? "" : minValue;
        this.maxValue = maxValue == null ? "" : maxValue;
        this.secret = secret;
        this.validValues = copy(validValues);
        this.tooLong = carriedWithoutValues || !fitsAChange(this.values)
                || !fitsAChange(this.defaults);
    }

    public static ServerConfigEntry tooLongForThePage(String category, String key,
                                                      Type type, boolean list,
                                                      String minValue, String maxValue,
                                                      boolean secret,
                                                      List<String> validValues) {
        return new ServerConfigEntry(category, key, type, list, null, null, minValue,
                maxValue, secret, validValues, true);
    }

    private static boolean fitsAChange(List<String> values) {
        if (values.size() > ServerConfigChangeValidator.MAX_LIST_ITEMS) {
            return false;
        }
        for (String value : values) {
            if (value != null && value.length() > ServerConfigChangeValidator.MAX_VALUE_LENGTH) {
                return false;
            }
        }
        return true;
    }

    private static List<String> copy(List<String> source) {
        return source == null ? Collections.<String>emptyList()
                : Collections.unmodifiableList(Arrays.asList(
                        source.toArray(new String[source.size()])));
    }

    public String getCategory() {
        return this.category;
    }

    public String getKey() {
        return this.key;
    }

    public String qualifiedName() {
        return this.category + "." + this.key;
    }

    public Type getType() {
        return this.type;
    }

    public boolean isList() {
        return this.list;
    }

    public String getValue() {
        return this.values.isEmpty() ? "" : this.values.get(0);
    }

    public List<String> getValues() {
        return this.values;
    }

    public String getDefault() {
        return this.defaults.isEmpty() ? "" : this.defaults.get(0);
    }

    public List<String> getDefaults() {
        return this.defaults;
    }

    public String getMinValue() {
        return this.minValue;
    }

    public String getMaxValue() {
        return this.maxValue;
    }

    public boolean isSecret() {
        return this.secret;
    }

    public boolean isSecretSet() {
        return this.secret && !this.values.isEmpty();
    }

    public List<String> getValidValues() {
        return this.validValues;
    }

    public boolean isTooLong() {
        return this.tooLong;
    }
}
