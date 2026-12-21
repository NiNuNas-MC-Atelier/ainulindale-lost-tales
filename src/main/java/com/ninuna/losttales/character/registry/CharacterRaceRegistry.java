package com.ninuna.losttales.character.registry;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.data.DataFiles;
import com.ninuna.losttales.util.LostTalesIdentifiers;
import com.ninuna.losttales.util.LostTalesLog;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CharacterRaceRegistry {

    public static final String HUMAN = "losttales:human";
    public static final String ELF = "losttales:elf";
    public static final String DWARF = "losttales:dwarf";
    public static final String HOBBIT = "losttales:hobbit";
    public static final String ORC = "losttales:orc";
    public static final String URUK = "losttales:uruk";

    public static final int MAX_RACES = 32;
    public static final int MAX_STAND_INS = 32;

    public static final DataFiles.Source CLASSPATH = new DataFiles.Source() {
        @Override
        public Reader open(String path) {
            InputStream stream = CharacterRaceRegistry.class.getClassLoader()
                    .getResourceAsStream("assets/" + LostTalesMetaData.MOD_ID + "/" + path);
            return stream == null ? null
                    : new InputStreamReader(stream, StandardCharsets.UTF_8);
        }
    };

    private static final List<CharacterRaceDefinition> BUNDLED = readBundled();
    private static volatile Map<String, CharacterRaceDefinition> races = index(BUNDLED);
    private static volatile int revision;

    private CharacterRaceRegistry() {}

    public static CharacterRaceDefinition get(String id) {
        return races.get(LostTalesIdentifiers.normalize(id));
    }

    public static Collection<CharacterRaceDefinition> getAll() {
        return races.values();
    }

    public static List<CharacterRaceDefinition> getOffered() {
        List<CharacterRaceDefinition> offered = new ArrayList<CharacterRaceDefinition>();
        for (CharacterRaceDefinition race : races.values()) {
            if (!race.isStandIn()) {
                offered.add(race);
            }
        }
        return offered;
    }

    public static List<CharacterRaceDefinition> getBundled() {
        return BUNDLED;
    }

    public static synchronized void set(List<CharacterRaceDefinition> list) {
        races = index(list == null || list.isEmpty() ? BUNDLED : list);
        revision++;
    }

    public static synchronized void resetToBundled() {
        set(BUNDLED);
    }

    public static int revision() {
        return revision;
    }

    private static List<CharacterRaceDefinition> readBundled() {
        DataFiles.Result<CharacterRaceDefinition> result = DataFiles.readBundled(CLASSPATH,
                CharacterRaceFiles.INDEX, CharacterRaceFiles.LIST_KEY,
                CharacterRaceFiles.kind(null));
        for (String problem : result.problems) {
            LostTalesLog.warning("Bundled race skipped: %s", problem);
        }
        return Collections.unmodifiableList(
                new ArrayList<CharacterRaceDefinition>(result.values));
    }

    private static Map<String, CharacterRaceDefinition> index(
            List<CharacterRaceDefinition> list) {
        LinkedHashMap<String, CharacterRaceDefinition> byId =
                new LinkedHashMap<String, CharacterRaceDefinition>();
        for (CharacterRaceDefinition race : list) {
            if (race != null && !byId.containsKey(race.getId())) {
                byId.put(race.getId(), race);
            }
        }
        return Collections.unmodifiableMap(byId);
    }
}
