package com.ninuna.losttales.character.lore;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ninuna.losttales.character.model.CharacterProfile;
import com.ninuna.losttales.character.registry.CharacterFactionDefinition;
import com.ninuna.losttales.character.registry.CharacterRaceDefinition;
import com.ninuna.losttales.character.registry.CharacterRaceRegistry;
import com.ninuna.losttales.character.registry.CharacterSkinRegistry;
import com.ninuna.losttales.character.validation.CharacterNames;
import com.ninuna.losttales.character.validation.CharacterValidator;
import com.ninuna.losttales.compat.lotr.LotrCharacterAdapter;
import com.ninuna.losttales.data.DataFiles;
import com.ninuna.losttales.data.JsonReading;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public final class LoreCharacterFiles {
    public static final String INDEX = "lore_characters/index.json";
    public static final String LIST_KEY = "characters";
    public static final String FOLDER = "losttales/lore_characters";
    public static final int MAX_EMOJI_NAME_LENGTH = 64;

    private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final Pattern RACE_BODY_OR_FACTION = Pattern.compile("[a-z0-9_]+:[a-z0-9_]+");
    static final Set<String> KEYS = JsonReading.keys("id", "name", "description", "age",
            "race", "body_type", "skin", "faction", "profile");
    static final Set<String> PROFILE_KEYS = JsonReading.keys("appearance", "personality",
            "history", "facts", "glances");
    static final Set<String> GLANCE_KEYS = JsonReading.keys("emoji", "title", "line");

    public interface Game {
        CharacterRaceDefinition race(String raceId);

        boolean skinFits(String skinId, String raceId, String bodyTypeId);

        boolean knowsFactions();

        CharacterFactionDefinition faction(String factionId);
    }

    public static final Game GAME = new Game() {
        @Override
        public CharacterRaceDefinition race(String raceId) {
            CharacterRaceDefinition race = CharacterRaceRegistry.get(raceId);
            return race == null || race.isStandIn() ? null : race;
        }

        @Override
        public boolean skinFits(String skinId, String raceId, String bodyTypeId) {
            return CharacterSkinRegistry.isCompatible(skinId, raceId, bodyTypeId);
        }

        @Override
        public boolean knowsFactions() {
            return LotrCharacterAdapter.getInstance().isAvailable();
        }

        @Override
        public CharacterFactionDefinition faction(String factionId) {
            return LotrCharacterAdapter.getInstance().resolve(factionId);
        }
    };

    private LoreCharacterFiles() {}

    public static DataFiles.Kind<LoreCharacterDefinition> kind(final Game game) {
        return new DataFiles.Kind<LoreCharacterDefinition>() {
            @Override
            public LoreCharacterDefinition parse(Reader reader, String file, List<String> said) {
                return LoreCharacterFiles.parse(reader, file, said);
            }

            @Override
            public String idOf(LoreCharacterDefinition definition) {
                return definition.getId();
            }

            @Override
            public List<String> warnings(LoreCharacterDefinition definition) {
                return warningsOf(definition, game);
            }
        };
    }

    public static LoreCharacterDefinition parse(Reader reader, String file, List<String> said) {
        if (reader == null) {
            return null;
        }
        JsonElement root = new JsonParser().parse(reader);
        if (root == null || !root.isJsonObject()) {
            return null;
        }
        JsonObject object = root.getAsJsonObject();
        String id = new JsonReading(said, file).string(object, "id", "");
        JsonReading where = new JsonReading(said, "lore=" + (id.length() == 0 ? file : id));
        where.unknownKeys(object, KEYS);
        String description = where.string(object, "description", "").trim();
        String race = where.string(object, "race", "");
        String bodyType = where.string(object, "body_type", "");
        String skin = where.string(object, "skin", "");
        LoreCharacterDefinition.Appearance look = race.length() == 0
                && bodyType.length() == 0 && skin.length() == 0 ? null
                : new LoreCharacterDefinition.Appearance(race, bodyType, skin);
        return new LoreCharacterDefinition(id, where.string(object, "name", "").trim(),
                description, where.whole(object, "age", LoreCharacterDefinition.DEFAULT_AGE),
                look, where.string(object, "faction", ""),
                profile(where, object, description));
    }

    public static List<String> warningsOf(LoreCharacterDefinition definition, Game game) {
        List<String> warnings = new ArrayList<String>();
        String id = definition.getId();
        if (id.length() == 0) {
            warnings.add("has no id");
        } else if (id.length() > LoreCharacterDefinition.MAX_ID_LENGTH
                || !ID.matcher(id).matches()) {
            warnings.add("the id '" + id + "' must be namespace:path in lower-case letters,"
                    + " digits, _, -, . and /, at most "
                    + LoreCharacterDefinition.MAX_ID_LENGTH + " characters");
        }
        nameWarnings(definition.getName(), warnings);
        String description = definition.getDescription();
        if (description.length() > LoreCharacterDefinition.MAX_DESCRIPTION_LENGTH) {
            warnings.add("its description is longer than "
                    + LoreCharacterDefinition.MAX_DESCRIPTION_LENGTH + " characters");
        } else if (!printable(description)) {
            warnings.add("its description has a formatting code or a control character");
        }
        if (definition.getAge() < CharacterValidator.MIN_AGE
                || definition.getAge() > CharacterValidator.MAX_AGE) {
            warnings.add("is " + definition.getAge() + " years old, but the age must be "
                    + CharacterValidator.MIN_AGE + " to " + CharacterValidator.MAX_AGE);
        }
        CharacterRaceDefinition race = lookWarnings(definition.getAppearance(), game, warnings);
        factionWarnings(definition.getFactionId(), definition.getAppearance(), race, game,
                warnings);
        return warnings;
    }

    static boolean raceTakes(CharacterRaceDefinition race, CharacterFactionDefinition faction) {
        return race != null && faction != null && race.isCompatibleWith(
                new CharacterFactionDefinition(faction.getId(), true, faction.getCategories()));
    }

    private static void nameWarnings(String name, List<String> warnings) {
        if (name.length() == 0) {
            warnings.add("has no name");
            return;
        }
        if (name.length() > LoreCharacterDefinition.MAX_NAME_LENGTH) {
            warnings.add("its name is longer than " + LoreCharacterDefinition.MAX_NAME_LENGTH
                    + " characters");
        } else if (name.getBytes(StandardCharsets.UTF_8).length
                > LoreCharacterDefinition.MAX_NAME_BYTES) {
            warnings.add("its name is more than " + LoreCharacterDefinition.MAX_NAME_BYTES
                    + " bytes of UTF-8");
        }
        if (!printable(name) || name.indexOf('\n') >= 0 || name.indexOf('\r') >= 0) {
            warnings.add("its name has a formatting code or a control character");
        }
        if (CharacterNames.key(name).length() == 0) {
            warnings.add("its name has no letter or digit");
        }
    }

    private static CharacterRaceDefinition lookWarnings(LoreCharacterDefinition.Appearance look,
                                                        Game game, List<String> warnings) {
        if (look == null) {
            return null;
        }
        String said = " but a lore character that can be claimed needs a race, body type and skin";
        if (look.getRaceId().length() == 0) {
            warnings.add("has no race," + said);
        }
        if (look.getBodyTypeId().length() == 0) {
            warnings.add("has no body type," + said);
        }
        if (look.getSkinId().length() == 0) {
            warnings.add("has no skin," + said);
        }
        String[][] pieces = {{"race", look.getRaceId(), "losttales:human"},
                {"body type", look.getBodyTypeId(), "losttales:masculine"},
                {"skin", look.getSkinId(), "losttales:human_bree_masculine_0"}};
        boolean written = true;
        for (String[] piece : pieces) {
            if (piece[1].length() > 0 && !RACE_BODY_OR_FACTION.matcher(piece[1]).matches()) {
                warnings.add("the " + piece[0] + " '" + piece[1] + "' is not an id, like "
                        + piece[2]);
                written = false;
            }
        }
        if (look.getRaceId().length() == 0 || !written) {
            return null;
        }
        CharacterRaceDefinition race = game.race(look.getRaceId());
        if (race == null) {
            warnings.add("has the race " + look.getRaceId()
                    + ", which the server does not have");
            return null;
        }
        if (look.getBodyTypeId().length() > 0 && !race.isBodyTypeAllowed(look.getBodyTypeId())) {
            warnings.add("has the body type " + look.getBodyTypeId() + ", which the race "
                    + race.getId() + " does not have");
        } else if (look.getBodyTypeId().length() > 0 && look.getSkinId().length() > 0
                && !game.skinFits(look.getSkinId(), race.getId(), look.getBodyTypeId())) {
            warnings.add("has the skin " + look.getSkinId() + ", which the race "
                    + race.getId() + " does not offer for the body type "
                    + look.getBodyTypeId());
        }
        return race;
    }

    private static void factionWarnings(String factionId, LoreCharacterDefinition.Appearance look,
                                        CharacterRaceDefinition race, Game game,
                                        List<String> warnings) {
        if (factionId.length() == 0) {
            warnings.add("has no faction. A lore character needs the faction it starts in, like"
                    + " lotr:gondor");
            return;
        }
        if (!RACE_BODY_OR_FACTION.matcher(factionId).matches()) {
            warnings.add("the faction '" + factionId + "' is not a faction id, like lotr:gondor");
            return;
        }
        if (!game.knowsFactions()) {
            return;
        }
        CharacterFactionDefinition faction = game.faction(factionId);
        if (faction == null) {
            warnings.add("starts in the faction " + factionId + ", which LOTR does not have");
        } else if (look != null && race != null && !raceTakes(race, faction)) {
            warnings.add("starts in the faction " + factionId + ", which the race "
                    + race.getId() + " cannot start in");
        }
    }

    private static CharacterProfile profile(JsonReading where, JsonObject object,
                                            String description) {
        CharacterProfile profile = CharacterProfile.EMPTY;
        JsonReading in = where.in("profile");
        JsonObject block = block(where, object, "profile");
        if (block != null) {
            in.unknownKeys(block, PROFILE_KEYS);
            for (CharacterProfile.Section section : CharacterProfile.Section.values()) {
                profile = profile.withSection(section, in.string(block, section.getId(), ""));
            }
            JsonObject facts = block(in, block, "facts");
            if (facts != null) {
                for (Map.Entry<String, JsonElement> fact : facts.entrySet()) {
                    CharacterProfile.Fact known = fact(fact.getKey());
                    if (known == null) {
                        in.say("has the fact '" + fact.getKey() + "', which is not used");
                        continue;
                    }
                    profile = profile.withFact(known, in.in("fact").string(facts,
                            fact.getKey(), ""));
                }
            }
            List<CharacterProfile.Glance> glances = new ArrayList<CharacterProfile.Glance>();
            int index = 0;
            for (JsonObject entry : in.objects(block, "glances")) {
                JsonReading glance = in.in("glance " + (++index));
                glance.unknownKeys(entry, GLANCE_KEYS);
                glances.add(new CharacterProfile.Glance(glance.string(entry, "emoji", ""),
                        glance.string(entry, "title", ""), glance.string(entry, "line", "")));
            }
            if (glances.size() > CharacterProfile.MAX_GLANCES) {
                in.say("has " + glances.size() + " glances, but a profile can have at most "
                        + CharacterProfile.MAX_GLANCES);
            }
            profile = profile.withGlances(glances);
        }
        if (profile.section(CharacterProfile.Section.HISTORY).trim().length() == 0) {
            profile = profile.withSection(CharacterProfile.Section.HISTORY, description);
        }
        CharacterProfile stored = CharacterValidator.normalizeProfile(profile);
        for (CharacterProfile.Section section : CharacterProfile.Section.values()) {
            if (!CharacterValidator.isValidSection(section, stored.section(section))) {
                in.say("has a " + section.getId() + " longer than " + section.getMaxLength()
                        + " characters, or with a character a profile cannot have");
            }
        }
        for (CharacterProfile.Fact fact : CharacterProfile.Fact.values()) {
            if (!CharacterValidator.isValidLine(stored.fact(fact),
                    CharacterProfile.MAX_FACT_LENGTH)) {
                in.say("has the fact " + fact.getId() + " longer than "
                        + CharacterProfile.MAX_FACT_LENGTH
                        + " characters, or on more than one line");
            }
        }
        for (int glance = 0; glance < stored.glances().size(); glance++) {
            CharacterProfile.Glance read = stored.glances().get(glance);
            if (read.getEmoji().length() > MAX_EMOJI_NAME_LENGTH
                    || !CharacterValidator.isValidGlance(read)) {
                in.say("has glance " + (glance + 1) + " without a chat emoji name or a title,"
                        + " or with a title longer than "
                        + CharacterProfile.MAX_GLANCE_TITLE_LENGTH + " characters or a line"
                        + " longer than " + CharacterProfile.MAX_GLANCE_LINE_LENGTH);
            }
        }
        return stored;
    }

    private static JsonObject block(JsonReading where, JsonObject object, String key) {
        JsonElement element = object.get(key);
        if (element == null || element.isJsonNull()) {
            return null;
        }
        if (!element.isJsonObject()) {
            where.say("'" + key + "' is not an object of names");
            return null;
        }
        return element.getAsJsonObject();
    }

    private static CharacterProfile.Fact fact(String id) {
        for (CharacterProfile.Fact fact : CharacterProfile.Fact.values()) {
            if (fact.getId().equals(id)) {
                return fact;
            }
        }
        return null;
    }

    private static boolean printable(String value) {
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            if (character == '§' || character < 32 && character != '\n'
                    && character != '\r' && character != '\t') {
                return false;
            }
        }
        return true;
    }
}
