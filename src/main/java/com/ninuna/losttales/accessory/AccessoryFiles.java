package com.ninuna.losttales.accessory;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ninuna.losttales.data.DataFiles;
import com.ninuna.losttales.data.JsonReading;
import java.io.Reader;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

// Bundled files are in assets/losttales/accessories/ and a server's own go in
// config/losttales/accessories/. Each file has an id, a slot, the item's registry name and its
// effects (see AccessoryEffect).
public final class AccessoryFiles {
    public static final String INDEX = "accessories/index.json";
    public static final String LIST_KEY = "accessories";
    public static final String FOLDER = "losttales/accessories";
    public static final int MAX_ID_LENGTH = 64;
    public static final int MAX_ITEM_ID_LENGTH = 128;
    private static final Pattern ID = Pattern.compile("[a-z0-9_]+:[a-z0-9_.]+");
    private static final Pattern ITEM_ID = Pattern.compile("[A-Za-z0-9_]+:[A-Za-z0-9_.\\-]+");
    static final Set<String> KEYS = JsonReading.keys("id", "slot", "item", "effects");

    public interface Game {
        boolean hasItem(String itemId);
    }

    private AccessoryFiles() {}

    public static DataFiles.Kind<AccessoryDefinition> kind(final Game game) {
        return new DataFiles.Kind<AccessoryDefinition>() {
            @Override
            public AccessoryDefinition parse(Reader reader, String file, List<String> said) {
                return AccessoryFiles.parse(reader, file, said);
            }

            @Override
            public String idOf(AccessoryDefinition definition) {
                return definition.getId();
            }

            @Override
            public List<String> warnings(AccessoryDefinition definition) {
                return AccessoryFiles.warningsOf(definition, game);
            }
        };
    }

    public static AccessoryDefinition parse(Reader reader, String file, List<String> said) {
        if (reader == null) {
            return null;
        }
        JsonElement root = new JsonParser().parse(reader);
        if (root == null || !root.isJsonObject()) {
            return null;
        }
        JsonObject object = root.getAsJsonObject();
        String id = new JsonReading(said, file).string(object, "id", "");
        JsonReading where = new JsonReading(said, "accessory=" + (id.length() == 0 ? file : id));
        where.unknownKeys(object, KEYS);
        String slotName = where.string(object, "slot", "");
        AccessorySlotType slot = AccessorySlotType.byName(slotName);
        if (slot == null) {
            List<String> slots = new ArrayList<String>();
            for (AccessorySlotType each : AccessorySlotType.values()) {
                slots.add(each.getName());
            }
            where.say("has the slot '" + slotName + "', but the slots are " + slots);
        }
        String item = where.string(object, "item", "");
        Set<AccessoryEffect> effects = EnumSet.noneOf(AccessoryEffect.class);
        Set<String> named = new LinkedHashSet<String>();
        for (String effectId : where.strings(object, "effects")) {
            AccessoryEffect effect = AccessoryEffect.byId(effectId);
            if (effect == null) {
                where.say("has the unknown effect '" + effectId + "'. The effects are "
                        + AccessoryEffect.ids());
            } else if (!named.add(effectId)) {
                where.say("has the effect '" + effectId + "' twice");
            } else {
                effects.add(effect);
            }
        }
        return new AccessoryDefinition(id, slot, item, effects);
    }

    public static List<String> warningsOf(AccessoryDefinition definition, Game game) {
        List<String> warnings = new ArrayList<String>();
        if (definition.getId().length() > MAX_ID_LENGTH
                || !ID.matcher(definition.getId()).matches()) {
            warnings.add("the id '" + definition.getId() + "' must be namespace:path in"
                    + " lower-case letters, digits, _ and ., at most " + MAX_ID_LENGTH
                    + " characters");
        }
        String item = definition.getItemId();
        if (item.length() > MAX_ITEM_ID_LENGTH || !ITEM_ID.matcher(item).matches()) {
            warnings.add("the item '" + item + "' is not an item id with its mod prefix, like"
                    + " lotr:item.goldRing");
        } else if (game != null && !game.hasItem(item)) {
            warnings.add("has the item '" + item + "', which the game does not have");
        }
        return warnings;
    }
}
