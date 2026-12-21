package com.ninuna.losttales.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

// A value in the wrong shape, or a key nothing reads, is reported where it stands, and the file is
// left out.
public final class JsonReading {
    private final List<String> said;
    private final String place;

    public JsonReading(List<String> said, String place) {
        this.said = said;
        this.place = place;
    }

    public JsonReading in(String part) {
        return new JsonReading(this.said, this.place + " " + part);
    }

    public void say(String problem) {
        this.said.add(this.place + " " + problem);
    }

    public static Set<String> keys(String... names) {
        return Collections.unmodifiableSet(new HashSet<String>(Arrays.asList(names)));
    }

    public void unknownKeys(JsonObject object, Set<String> known) {
        for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
            if (!known.contains(entry.getKey())) {
                say("has '" + entry.getKey() + "', which is not used");
            }
        }
    }

    public String string(JsonObject object, String key, String fallback) {
        JsonElement element = object.get(key);
        if (element == null || element.isJsonNull()) {
            return fallback;
        }
        if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
            say("'" + key + "' is not text");
            return fallback;
        }
        return element.getAsString();
    }

    public boolean bool(JsonObject object, String key, boolean fallback) {
        JsonElement element = object.get(key);
        if (element == null || element.isJsonNull()) {
            return fallback;
        }
        if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isBoolean()) {
            say("'" + key + "' is not true or false");
            return fallback;
        }
        return element.getAsBoolean();
    }

    public double number(JsonObject object, String key, double fallback) {
        JsonElement element = object.get(key);
        if (element == null || element.isJsonNull()) {
            return fallback;
        }
        Double value = number(element);
        if (value == null) {
            say("'" + key + "' is not a number");
            return fallback;
        }
        return value.doubleValue();
    }

    public int whole(JsonObject object, String key, int fallback) {
        JsonElement element = object.get(key);
        if (element == null || element.isJsonNull()) {
            return fallback;
        }
        Integer value = whole(element);
        if (value == null) {
            say("'" + key + "' is not a whole number");
            return fallback;
        }
        return value.intValue();
    }

    public List<String> strings(JsonObject object, String key) {
        List<String> values = new ArrayList<String>();
        JsonElement element = object.get(key);
        if (element == null || element.isJsonNull()) {
            return values;
        }
        if (!element.isJsonArray()) {
            say("'" + key + "' is not a list");
            return values;
        }
        for (JsonElement entry : element.getAsJsonArray()) {
            if (entry == null || !entry.isJsonPrimitive()
                    || !entry.getAsJsonPrimitive().isString()) {
                say("has something other than text in '" + key + "'");
                continue;
            }
            values.add(entry.getAsString());
        }
        return values;
    }

    public int[] wholes(JsonObject object, String key) {
        JsonElement element = object.get(key);
        if (element == null || element.isJsonNull()) {
            return new int[0];
        }
        if (!element.isJsonArray()) {
            Integer single = whole(element);
            if (single == null) {
                say("'" + key + "' is not a whole number or a list of them");
                return new int[0];
            }
            return new int[] { single.intValue() };
        }
        JsonArray array = element.getAsJsonArray();
        int[] values = new int[array.size()];
        int index = 0;
        for (JsonElement entry : array) {
            Integer value = whole(entry);
            if (value == null) {
                say("has something other than a whole number in '" + key + "'");
                return new int[0];
            }
            values[index++] = value.intValue();
        }
        return values;
    }

    public Map<String, Double> numbers(JsonObject object, String key) {
        Map<String, Double> values = new LinkedHashMap<String, Double>();
        JsonElement element = object.get(key);
        if (element == null || element.isJsonNull()) {
            return values;
        }
        if (!element.isJsonObject()) {
            say("'" + key + "' is not an object of names");
            return values;
        }
        for (Map.Entry<String, JsonElement> entry
                : element.getAsJsonObject().entrySet()) {
            Double value = number(entry.getValue());
            if (value == null) {
                say("'" + key + "." + entry.getKey()
                        + "' is not a number");
                continue;
            }
            values.put(entry.getKey(), value);
        }
        return values;
    }

    public Map<String, String> texts(JsonObject object, String key) {
        Map<String, String> values = new LinkedHashMap<String, String>();
        JsonElement element = object.get(key);
        if (element == null || element.isJsonNull()) {
            return values;
        }
        if (!element.isJsonObject()) {
            say("'" + key + "' is not an object of names");
            return values;
        }
        for (Map.Entry<String, JsonElement> entry
                : element.getAsJsonObject().entrySet()) {
            JsonElement value = entry.getValue();
            if (value == null || !value.isJsonPrimitive()
                    || !value.getAsJsonPrimitive().isString()) {
                say("'" + key + "." + entry.getKey()
                        + "' is not text");
                continue;
            }
            values.put(entry.getKey(), value.getAsString());
        }
        return values;
    }

    public List<JsonObject> objects(JsonObject object, String key) {
        List<JsonObject> values = new ArrayList<JsonObject>();
        JsonElement element = object.get(key);
        if (element == null || element.isJsonNull()) {
            return values;
        }
        if (!element.isJsonArray()) {
            say("'" + key + "' is not a list");
            return values;
        }
        for (JsonElement entry : element.getAsJsonArray()) {
            if (entry == null || !entry.isJsonObject()) {
                say("has something other than an object in '" + key + "'");
                continue;
            }
            values.add(entry.getAsJsonObject());
        }
        return values;
    }

    private static Double number(JsonElement element) {
        if (element == null || !element.isJsonPrimitive()) {
            return null;
        }
        JsonPrimitive primitive = element.getAsJsonPrimitive();
        if (!primitive.isNumber()) {
            return null;
        }
        double value = primitive.getAsDouble();
        return Double.isNaN(value) || Double.isInfinite(value) ? null
                : Double.valueOf(value);
    }

    private static Integer whole(JsonElement element) {
        Double value = number(element);
        if (value == null || value.doubleValue() != Math.rint(value.doubleValue())
                || Math.abs(value.doubleValue()) > Integer.MAX_VALUE) {
            return null;
        }
        return Integer.valueOf((int) value.doubleValue());
    }
}
