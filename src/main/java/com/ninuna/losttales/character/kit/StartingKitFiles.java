package com.ninuna.losttales.character.kit;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ninuna.losttales.armour.ArmourFiles;
import com.ninuna.losttales.data.DataFiles;
import com.ninuna.losttales.data.JsonReading;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

public final class StartingKitFiles {
    public static final String INDEX = "kits/index.json";
    public static final String LIST_KEY = "kits";
    public static final String FOLDER = "losttales/kits";
    public static final int MAX_ITEMS = 36;
    public static final int MAX_COUNT = 64;
    public static final int MAX_DAMAGE = Short.MAX_VALUE;
    public static final int MAX_ITEM_ID_LENGTH = 128;
    private static final Pattern KIT_ID = Pattern.compile("[a-z0-9_]+:[a-z0-9_.]+");
    private static final Pattern RACE_OR_FACTION = Pattern.compile("[a-z0-9_]+:[a-z0-9_]+");
    private static final Pattern ITEM_ID = Pattern.compile("[A-Za-z0-9_]+:[A-Za-z0-9_.\\-]+");
    static final Set<String> KEYS = JsonReading.keys("id", "race", "faction", "items");
    static final Set<String> ITEM_KEYS = JsonReading.keys("item", "count", "damage", "relic");

    public interface Game {
        boolean hasRace(String raceId);

        boolean hasFaction(String factionId);

        int stackLimit(String itemId, int damage);

        boolean wornThrough(String itemId, int damage);

        boolean relicTakes(String relicId, String itemId);
    }

    private StartingKitFiles() {}

    public static DataFiles.Kind<StartingKit> kind(final Game game) {
        return new DataFiles.Kind<StartingKit>() {
            @Override
            public StartingKit parse(Reader reader, String file, List<String> said) {
                return StartingKitFiles.parse(reader, file, said);
            }

            @Override
            public String idOf(StartingKit kit) {
                return kit.getId();
            }

            @Override
            public List<String> warnings(StartingKit kit) {
                return StartingKitFiles.warningsOf(kit, game);
            }
        };
    }

    public static StartingKit parse(Reader reader, String file, List<String> said) {
        if (reader == null) {
            return null;
        }
        JsonElement root = new JsonParser().parse(reader);
        if (root == null || !root.isJsonObject()) {
            return null;
        }
        JsonObject object = root.getAsJsonObject();
        String id = new JsonReading(said, file).string(object, "id", "");
        JsonReading where = new JsonReading(said, "kit=" + (id.length() == 0 ? file : id));
        where.unknownKeys(object, KEYS);
        String race = where.string(object, "race", "");
        String faction = where.string(object, "faction", "");
        List<KitItem> items = new ArrayList<KitItem>();
        int index = 0;
        for (JsonObject entry : where.objects(object, "items")) {
            JsonReading at = where.in("item " + (++index));
            at.unknownKeys(entry, ITEM_KEYS);
            items.add(new KitItem(at.string(entry, "item", ""), at.whole(entry, "count", 0),
                    at.whole(entry, "damage", 0), at.string(entry, "relic", "")));
        }
        return new StartingKit(id, race, faction, items);
    }

    public static List<String> warningsOf(StartingKit kit, Game game) {
        List<String> warnings = shapeWarnings(kit);
        if (game == null) {
            return warnings;
        }
        if (kit.getRaceId().length() > 0 && !game.hasRace(kit.getRaceId())) {
            warnings.add("is for the race " + kit.getRaceId() + ", which the game does not have");
        }
        if (kit.getFactionId().length() > 0 && !game.hasFaction(kit.getFactionId())) {
            warnings.add("is for the faction " + kit.getFactionId() + ", which LOTR does not have");
        }
        for (KitItem item : kit.getItems()) {
            if (!ITEM_ID.matcher(item.getItemId()).matches()) {
                continue;
            }
            int limit = game.stackLimit(item.getItemId(), item.getDamage());
            if (limit <= 0) {
                warnings.add("gives the item '" + item.getItemId() + "', which the game does not have");
                continue;
            }
            if (item.getCount() > limit && item.getCount() <= MAX_COUNT) {
                warnings.add("gives " + item.getCount() + " of " + item.getItemId()
                        + ", but one stack of it holds " + limit);
            }
            if (game.wornThrough(item.getItemId(), item.getDamage())) {
                warnings.add("gives " + item.getItemId() + " at damage " + item.getDamage()
                        + ", which breaks it");
            }
            if (item.getRelic().length() > 0 && ArmourFiles.isId(item.getRelic())
                    && !game.relicTakes(item.getRelic(), item.getItemId())) {
                warnings.add("marks " + item.getItemId() + " as the relic " + item.getRelic()
                        + ", but no relic set with that id takes it");
            }
        }
        return warnings;
    }

    public static List<String> shapeWarnings(StartingKit kit) {
        List<String> warnings = new ArrayList<String>();
        if (kit.getId().length() > 64 || !KIT_ID.matcher(kit.getId()).matches()) {
            warnings.add("the id '" + kit.getId() + "' must be namespace:path in lower-case"
                    + " letters, digits, _ and ., at most 64 characters");
        }
        if (kit.getRaceId().length() == 0 && kit.getFactionId().length() == 0) {
            warnings.add("has no race and no faction, so it fits nobody");
        }
        if (kit.getRaceId().length() > 0 && !RACE_OR_FACTION.matcher(kit.getRaceId()).matches()) {
            warnings.add("the race '" + kit.getRaceId() + "' is not a race id, like"
                    + " losttales:hobbit");
        }
        if (kit.getFactionId().length() > 0
                && !RACE_OR_FACTION.matcher(kit.getFactionId()).matches()) {
            warnings.add("the faction '" + kit.getFactionId() + "' is not a faction id, like"
                    + " lotr:hobbit");
        }
        if (kit.getItems().isEmpty()) {
            warnings.add("has no items");
        }
        if (kit.getItems().size() > MAX_ITEMS) {
            warnings.add("lists " + kit.getItems().size() + " items, but a kit can have at most "
                    + MAX_ITEMS);
        }
        for (KitItem item : kit.getItems()) {
            if (item.getItemId().length() > MAX_ITEM_ID_LENGTH
                    || !ITEM_ID.matcher(item.getItemId()).matches()) {
                warnings.add("the item '" + item.getItemId() + "' is not an item id with its"
                        + " mod prefix, like minecraft:bread");
            }
            if (item.getCount() < 1 || item.getCount() > MAX_COUNT) {
                warnings.add("gives " + item.getCount() + " of " + item.getItemId()
                        + ", but a count must be 1 to " + MAX_COUNT);
            }
            if (item.getDamage() < 0 || item.getDamage() > MAX_DAMAGE) {
                warnings.add("gives " + item.getItemId() + " at damage " + item.getDamage()
                        + ", but damage must be 0 to " + MAX_DAMAGE);
            }
            if (item.getRelic().length() > 0 && !ArmourFiles.isId(item.getRelic())) {
                warnings.add("marks " + item.getItemId() + " as the relic '" + item.getRelic()
                        + "', which is not a relic set id");
            }
        }
        return warnings;
    }
}
