package com.ninuna.losttales.world.waystone;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.data.DataFiles;
import com.ninuna.losttales.util.LostTalesLog;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class LostTalesWaystoneStructureRegistry {
    public static final DataFiles.Source CLASSPATH = new DataFiles.Source() {
        @Override
        public Reader open(String path) {
            InputStream stream = LostTalesWaystoneStructureRegistry.class.getClassLoader()
                    .getResourceAsStream("assets/" + LostTalesMetaData.MOD_ID + "/" + path);
            return stream == null ? null
                    : new InputStreamReader(stream, StandardCharsets.UTF_8);
        }
    };
    static final LostTalesWaystoneHouseFiles.BlockNames GAME_BLOCKS =
            new LostTalesWaystoneHouseFiles.BlockNames() {
                @Override
                public boolean has(String name) {
                    return LostTalesWaystoneHousePlacer.hasBlock(name);
                }
            };

    private static final Map<String, LostTalesWaystoneHousePlacer> BUNDLED =
            new LinkedHashMap<String, LostTalesWaystoneHousePlacer>();
    private static final Map<String, LostTalesWaystoneHousePlacer> PLACERS =
            new LinkedHashMap<String, LostTalesWaystoneHousePlacer>();
    private static boolean initialized;

    private LostTalesWaystoneStructureRegistry() {}

    public static synchronized void initialize() {
        if (initialized) {
            return;
        }
        initialized = true;
        DataFiles.Result<LostTalesWaystoneHouse> bundled = DataFiles.readBundled(
                CLASSPATH, LostTalesWaystoneHouseFiles.INDEX,
                LostTalesWaystoneHouseFiles.LIST_KEY,
                LostTalesWaystoneHouseFiles.kind(
                        LostTalesWaystoneHouseFiles.bundledScans(CLASSPATH), GAME_BLOCKS));
        log("Bundled waystone house", bundled.problems);
        BUNDLED.clear();
        BUNDLED.putAll(placers(bundled.values, new ArrayList<String>()));
        PLACERS.clear();
        PLACERS.putAll(BUNDLED);
    }

    public static synchronized List<String> loadServerHouses(File folder) {
        initialize();
        List<String> problems = new ArrayList<String>();
        if (folder == null) {
            return problems;
        }
        putServerHouses(readServerHouses(folder, problems));
        return problems;
    }

    public static synchronized Map<String, LostTalesWaystoneHousePlacer> readServerHouses(
            File folder, List<String> problems) {
        initialize();
        Map<String, LostTalesWaystoneHousePlacer> own =
                new LinkedHashMap<String, LostTalesWaystoneHousePlacer>();
        if (folder == null) {
            return own;
        }
        DataFiles.Result<LostTalesWaystoneHouse> server = DataFiles.readFolder(folder,
                LostTalesWaystoneHouseFiles.kind(
                        LostTalesWaystoneHouseFiles.folderScans(folder), GAME_BLOCKS));
        List<String> said = new ArrayList<String>(server.problems);
        own.putAll(placers(server.values, said));
        log("Server waystone house", said);
        for (String problem : said) {
            problems.add("Server waystone house: " + problem);
        }
        return own;
    }

    public static synchronized void putServerHouses(
            Map<String, LostTalesWaystoneHousePlacer> own) {
        initialize();
        PLACERS.clear();
        PLACERS.putAll(BUNDLED);
        PLACERS.putAll(own);
    }

    public static synchronized Set<String> houseIdsWith(
            Map<String, LostTalesWaystoneHousePlacer> own) {
        initialize();
        Set<String> ids = new LinkedHashSet<String>(BUNDLED.keySet());
        ids.addAll(own.keySet());
        return Collections.unmodifiableSet(ids);
    }

    public static synchronized void clearServerHouses() {
        PLACERS.clear();
        PLACERS.putAll(BUNDLED);
    }

    public static synchronized LostTalesWaystoneStructurePlacer get(String id) {
        initialize();
        return id == null ? null : PLACERS.get(id.trim());
    }

    public static synchronized Set<String> houseIds() {
        initialize();
        return Collections.unmodifiableSet(new LinkedHashSet<String>(PLACERS.keySet()));
    }

    public static synchronized int[] arrival(String id) {
        initialize();
        LostTalesWaystoneHousePlacer placer = id == null ? null : PLACERS.get(id.trim());
        return placer == null ? null : placer.getArrival();
    }

    private static Map<String, LostTalesWaystoneHousePlacer> placers(
            List<LostTalesWaystoneHouse> houses, List<String> problems) {
        Map<String, LostTalesWaystoneHousePlacer> placers =
                new LinkedHashMap<String, LostTalesWaystoneHousePlacer>();
        for (LostTalesWaystoneHouse house : houses) {
            try {
                placers.put(house.getId(), new LostTalesWaystoneHousePlacer(house));
            } catch (RuntimeException unbuildable) {
                problems.add(house.getId() + ": " + unbuildable.getMessage());
            }
        }
        return placers;
    }

    private static void log(String kind, List<String> problems) {
        for (String problem : problems) {
            LostTalesLog.warning("%s skipped: %s", kind, problem);
        }
    }
}
