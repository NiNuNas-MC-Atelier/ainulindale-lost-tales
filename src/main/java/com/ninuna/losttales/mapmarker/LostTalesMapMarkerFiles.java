package com.ninuna.losttales.mapmarker;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.character.validation.CharacterValidator;
import com.ninuna.losttales.data.DataFiles;
import com.ninuna.losttales.data.JsonReading;
import com.ninuna.losttales.world.waystone.LostTalesWaystoneHousePlacer;
import com.ninuna.losttales.world.waystone.LostTalesWaystoneStructureRegistry;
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
import lotr.common.LOTRDimension;

// A file with any problem is left out whole, and so is one repeating an id. A bundled Lost Tales
// marker's words come from the lang file, so its file has none. A server's marker writes its own
// words, shown as written.
public final class LostTalesMapMarkerFiles {
    public static final String INDEX = "map_markers/index.json";
    public static final String LIST_KEY = "files";
    public static final String FOLDER = LostTalesMetaData.MOD_ID + "/map_markers";
    public static final String HOUSES_FOLDER = LostTalesMetaData.MOD_ID + "/structures";
    static final String MARKERS = "map_markers";
    public static final int MAX_MARKERS = 1024;
    public static final int MAX_ID_LENGTH = 128;
    public static final int MAX_NAME_LENGTH = 64;
    public static final int MAX_DESCRIPTION_LENGTH = 512;
    public static final int MAX_CATEGORY_LENGTH = 64;
    public static final double MAX_COORDINATE = 30000000.0D;
    public static final double MAX_RADIUS = 1000000.0D;
    private static final String LOTR_WAYPOINT = "lotr:waypoint:";
    private static final String MIDDLE_EARTH = "lotr:middle_earth";
    private static final String PLAYER_WAYSTONES = LostTalesMetaData.MOD_ID + ":player/";
    static final Set<String> FILE_KEYS = JsonReading.keys(MARKERS);
    static final Set<String> KEYS = JsonReading.keys("id", "name", "description", "category",
            "icon", "color", "dimension", "x", "y", "z", "compassFadeInRadius",
            "discoveryRadius", "isDiscoverable", "hiddenUntilDiscovered",
            "requiresRegionUnlock", "hasFastTravel", "hasWaystone", "waystoneStructureType",
            "relevance");
    static final String[] REQUIRED = {"id", "relevance", "icon", "color", "dimension", "x", "z",
            "compassFadeInRadius", "discoveryRadius", "isDiscoverable",
            "hiddenUntilDiscovered", "requiresRegionUnlock", "hasFastTravel", "hasWaystone"};
    private static final String WORLDS = "lotr:middle_earth, lotr:utumno, minecraft:overworld,"
            + " minecraft:the_nether or minecraft:the_end";
    static final Set<String> COLORS = JsonReading.keys("white", "red", "green", "blue",
            "yellow", "gold", "orange", "purple", "violet", "gray", "dark_gray", "black");

    private static File configDirectory;

    private LostTalesMapMarkerFiles() {}

    public static synchronized void configure(File modConfigurationDirectory) {
        configDirectory = modConfigurationDirectory;
    }

    public static synchronized File folder(String name) {
        return configDirectory == null ? null : new File(configDirectory, name);
    }

    public static List<String> loadServer() {
        List<String> problems = new ArrayList<String>(
                LostTalesWaystoneStructureRegistry.loadServerHouses(folder(HOUSES_FOLDER)));
        problems.addAll(LostTalesMapMarkerCatalog.loadServerFiles(folder(FOLDER),
                LostTalesWaystoneStructureRegistry.houseIds()));
        return problems;
    }

    public static List<String> reload() {
        List<String> problems = new ArrayList<String>();
        Map<String, LostTalesWaystoneHousePlacer> houses =
                LostTalesWaystoneStructureRegistry.readServerHouses(folder(HOUSES_FOLDER), problems);
        LostTalesMapMarkerCatalog.Read markers = LostTalesMapMarkerCatalog.read(folder(FOLDER),
                LostTalesWaystoneStructureRegistry.houseIdsWith(houses));
        problems.addAll(markers.getProblems());
        LostTalesWaystoneStructureRegistry.putServerHouses(houses);
        LostTalesMapMarkerCatalog.put(markers);
        return problems;
    }

    public static void clearServer() {
        LostTalesMapMarkerCatalog.clearServerFiles();
        LostTalesWaystoneStructureRegistry.clearServerHouses();
    }

    public static final DataFiles.Source CLASSPATH = new DataFiles.Source() {
        @Override
        public Reader open(String path) {
            InputStream stream = LostTalesMapMarkerFiles.class.getClassLoader()
                    .getResourceAsStream("assets/" + LostTalesMetaData.MOD_ID + "/" + path);
            return stream == null ? null
                    : new InputStreamReader(stream, StandardCharsets.UTF_8);
        }
    };

    public static final class MarkerFile {
        private final String name;
        private final List<LostTalesMapMarkerDefinition> markers;

        MarkerFile(String name, List<LostTalesMapMarkerDefinition> markers) {
            this.name = name;
            this.markers = Collections.unmodifiableList(
                    new ArrayList<LostTalesMapMarkerDefinition>(markers));
        }

        public String getName() { return this.name; }
        public List<LostTalesMapMarkerDefinition> getMarkers() { return this.markers; }
    }

    public static DataFiles.Kind<MarkerFile> bundled(Set<String> houses) {
        return kind(true, houses, Collections.<String>emptySet());
    }

    // A LOTR waypoint's marker only in place of the bundled one.
    public static DataFiles.Kind<MarkerFile> server(Set<String> houses,
                                                    Set<String> bundledIds) {
        return kind(false, houses, bundledIds);
    }

    private static DataFiles.Kind<MarkerFile> kind(final boolean bundled,
                                                   final Set<String> houses,
                                                   final Set<String> bundledIds) {
        return new DataFiles.Kind<MarkerFile>() {
            @Override
            public MarkerFile parse(Reader reader, String file, List<String> said) {
                return LostTalesMapMarkerFiles.parse(reader, file, said, bundled);
            }

            @Override
            public String idOf(MarkerFile markers) {
                return markers.getName();
            }

            @Override
            public List<String> warnings(MarkerFile markers) {
                return warningsOf(markers, bundled, houses, bundledIds);
            }
        };
    }

    public static Map<String, LostTalesMapMarkerDefinition> join(List<MarkerFile> files,
                                                                 List<String> problems) {
        Map<String, LostTalesMapMarkerDefinition> byId =
                new LinkedHashMap<String, LostTalesMapMarkerDefinition>();
        for (MarkerFile file : files) {
            String repeated = null;
            for (LostTalesMapMarkerDefinition marker : file.getMarkers()) {
                if (byId.containsKey(marker.getId())) {
                    repeated = marker.getId();
                    break;
                }
            }
            if (repeated != null) {
                problems.add(file.getName() + ": the marker " + repeated
                        + " is already in another file");
                continue;
            }
            for (LostTalesMapMarkerDefinition marker : file.getMarkers()) {
                byId.put(marker.getId(), marker);
            }
        }
        return byId;
    }

    static MarkerFile parse(Reader reader, String file, List<String> said, boolean bundled) {
        if (reader == null) {
            return null;
        }
        JsonElement root = new JsonParser().parse(reader);
        if (root == null || !root.isJsonObject()) {
            return null;
        }
        JsonObject object = root.getAsJsonObject();
        JsonReading where = new JsonReading(said, "the file");
        where.unknownKeys(object, FILE_KEYS);
        if (!object.has(MARKERS)) {
            where.say("has no '" + MARKERS + "' list");
        }
        List<JsonObject> entries = where.objects(object, MARKERS);
        if (entries.size() > MAX_MARKERS) {
            where.say("has " + entries.size() + " markers, but a file can have at most "
                    + MAX_MARKERS);
            entries = Collections.emptyList();
        }
        List<LostTalesMapMarkerDefinition> markers =
                new ArrayList<LostTalesMapMarkerDefinition>();
        for (int index = 0; index < entries.size(); index++) {
            LostTalesMapMarkerDefinition marker = marker(entries.get(index), index, said,
                    bundled);
            if (marker != null) {
                markers.add(marker);
            }
        }
        return new MarkerFile(baseName(file), markers);
    }

    private static LostTalesMapMarkerDefinition marker(JsonObject entry, int index,
                                                       List<String> said, boolean bundled) {
        String id = entry.has("id") && entry.get("id").isJsonPrimitive()
                ? entry.get("id").getAsString() : "#" + (index + 1);
        JsonReading where = new JsonReading(said, "marker " + id);
        where.unknownKeys(entry, KEYS);
        for (String key : REQUIRED) {
            if (!entry.has(key)) {
                where.say("has no '" + key + "'");
            }
        }
        id = where.string(entry, "id", "");
        boolean lotrWaypoint = id.startsWith(LOTR_WAYPOINT);
        String name;
        String description;
        if (bundled && !lotrWaypoint) {
            if (entry.has("name") || entry.has("description")) {
                where.say("has its own text, but a bundled marker takes its text from the lang"
                        + " file");
            }
            name = LostTalesMapMarkerNames.englishName(id);
            description = LostTalesMapMarkerNames.englishDescription(id);
            if (name.length() == 0) {
                where.say("has no English name in the lang file, "
                        + LostTalesMapMarkerNames.nameKey(id));
            }
        } else {
            if (!entry.has("name")) {
                where.say("has no 'name'");
            }
            if (bundled && entry.has("description")) {
                where.say("has a description, but LOTR waypoints use their own");
            }
            name = where.string(entry, "name", "").trim();
            description = where.string(entry, "description", "").trim();
        }
        String icon = where.string(entry, "icon", "");
        String color = where.string(entry, "color", "");
        String category = where.string(entry, "category", "").trim();
        String dimensionName = where.string(entry, "dimension", "");
        Integer dimension = dimension(dimensionName);
        if (entry.has("dimension") && dimension == null) {
            where.say("is in the world '" + dimensionName + "', but it must be " + WORLDS);
        }
        double x = where.number(entry, "x", 0.0D);
        double y = entry.has("y") ? where.number(entry, "y", 64.0D)
                : LostTalesMapMarkerDefinition.AUTOMATIC_Y;
        if (entry.has("y") && (y < 1.0D || y > 255.0D)) {
            where.say("is at a height of " + y + ", but it must be 1 to 255, or leave out"
                    + " 'y' for the ground");
        }
        double z = where.number(entry, "z", 0.0D);
        double compass = where.number(entry, "compassFadeInRadius", 0.0D);
        double discovery = where.number(entry, "discoveryRadius", 1.0D);
        boolean discoverable = where.bool(entry, "isDiscoverable", false);
        boolean hidden = where.bool(entry, "hiddenUntilDiscovered", false);
        boolean region = where.bool(entry, "requiresRegionUnlock", false);
        boolean fastTravel = where.bool(entry, "hasFastTravel", false);
        boolean waystone = where.bool(entry, "hasWaystone", false);
        String structure = where.string(entry, "waystoneStructureType", "").trim();
        String relevanceName = where.string(entry, "relevance", "");
        LostTalesMapMarkerRelevance relevance = relevance(relevanceName);
        if (entry.has("relevance") && relevance == null) {
            where.say("has the relevance '" + relevanceName
                    + "' (use very-low, low, medium, high or very-high)");
        }
        if (hidden && !discoverable) {
            where.say("is hidden until discovered but cannot be discovered");
        }
        if (fastTravel && dimension != null && !MIDDLE_EARTH.equals(dimensionName)) {
            where.say("has fast travel outside Middle-earth");
        }
        if (waystone && !entry.has("waystoneStructureType")) {
            where.say("has a waystone but no house in 'waystoneStructureType'");
        }
        if (!waystone && entry.has("waystoneStructureType")) {
            where.say("has a house but no waystone");
        }
        try {
            return new LostTalesMapMarkerDefinition(id, name, icon, color, category,
                    description, fastTravel, dimension == null ? 0 : dimension.intValue(),
                    x, y, z, compass, discovery, hidden, discoverable, region,
                    lotrWaypoint ? LostTalesMapMarkerSource.LOTR_ADAPTER
                            : LostTalesMapMarkerSource.CUSTOM_PRESET,
                    waystone, waystone ? structure : "",
                    relevance == null ? 0 : relevance.getRank());
        } catch (RuntimeException unmade) {
            where.say("cannot be created: " + unmade.getMessage());
            return null;
        }
    }

    static List<String> warningsOf(MarkerFile file, boolean bundled, Set<String> houses,
                                   Set<String> bundledIds) {
        List<String> warnings = new ArrayList<String>();
        Set<String> ids = new LinkedHashSet<String>();
        for (LostTalesMapMarkerDefinition marker : file.getMarkers()) {
            String id = marker.getId();
            String at = "marker " + id + " ";
            if (!ids.add(id)) {
                warnings.add(at + "is in the file twice");
            }
            if (id.length() > MAX_ID_LENGTH || !id.matches("[a-z0-9_]+:[a-z0-9_./:-]+")) {
                warnings.add(at + "has an id that is not namespace:path in lower-case letters,"
                        + " digits and _ . / : -, at most " + MAX_ID_LENGTH
                        + " characters");
            }
            if (id.startsWith(PLAYER_WAYSTONES)) {
                warnings.add(at + "uses an id reserved for waystones placed by players");
            }
            if (!bundled && id.startsWith(LOTR_WAYPOINT) && !bundledIds.contains(id)) {
                warnings.add(at + "names a LOTR waypoint that no bundled marker covers");
            }
            if (marker.getName().length() > MAX_NAME_LENGTH) {
                warnings.add(at + "has a name longer than " + MAX_NAME_LENGTH);
            }
            if (!bundled && marker.getName().length() == 0) {
                warnings.add(at + "has an empty name");
            }
            if (marker.getDescription().length() > MAX_DESCRIPTION_LENGTH
                    || marker.getCategoryName().length() > MAX_CATEGORY_LENGTH) {
                warnings.add(at + "has a description longer than " + MAX_DESCRIPTION_LENGTH
                        + " or a category longer than " + MAX_CATEGORY_LENGTH + " characters");
            }
            if (!CharacterValidator.isValidLine(marker.getName(), Integer.MAX_VALUE)
                    || !CharacterValidator.isValidLine(marker.getDescription(), Integer.MAX_VALUE)
                    || !CharacterValidator.isValidLine(marker.getCategoryName(),
                            Integer.MAX_VALUE)) {
                warnings.add(at + "has a formatting code, a control character or an invisible"
                        + " mark in its text");
            }
            if (!marker.getIconName().matches("[A-Za-z0-9_-]{1,64}")) {
                warnings.add(at + "has the icon '" + marker.getIconName()
                        + "', which is not an icon name");
            }
            if (!COLORS.contains(marker.getColorName())
                    && !marker.getColorName().matches("#[0-9a-f]{6}")) {
                warnings.add(at + "has the colour '" + marker.getColorName()
                        + "', but it must be " + COLORS + " or #rrggbb");
            }
            if (Math.abs(marker.getX()) > MAX_COORDINATE
                    || Math.abs(marker.getZ()) > MAX_COORDINATE) {
                warnings.add(at + "is past the world's edge");
            }
            if (marker.getCompassFadeInRadius() < 0.0D
                    || marker.getCompassFadeInRadius() > MAX_RADIUS) {
                warnings.add(at + "fades in on the compass from " + marker.getCompassFadeInRadius()
                        + " blocks, but it must be 0 to " + MAX_RADIUS);
            }
            if (marker.getDiscoveryRadius() < 1.0D || marker.getDiscoveryRadius() > MAX_RADIUS) {
                warnings.add(at + "is found from " + marker.getDiscoveryRadius()
                        + " blocks, but it must be 1 to " + MAX_RADIUS);
            }
            if (marker.hasWaystone() && !houses.contains(marker.getWaystoneStructureType())) {
                warnings.add(at + "names the house '" + marker.getWaystoneStructureType()
                        + "', which is not a loaded house");
            }
        }
        return warnings;
    }

    private static LostTalesMapMarkerRelevance relevance(String name) {
        for (LostTalesMapMarkerRelevance relevance : LostTalesMapMarkerRelevance.values()) {
            if (relevance.getSerializedName().equals(name)) {
                return relevance;
            }
        }
        return null;
    }

    private static Integer dimension(String name) {
        if (MIDDLE_EARTH.equals(name)) {
            return Integer.valueOf(LOTRDimension.MIDDLE_EARTH.dimensionID);
        }
        if ("lotr:utumno".equals(name)) {
            return Integer.valueOf(LOTRDimension.UTUMNO.dimensionID);
        }
        if ("minecraft:overworld".equals(name)) {
            return Integer.valueOf(0);
        }
        if ("minecraft:the_nether".equals(name)) {
            return Integer.valueOf(-1);
        }
        if ("minecraft:the_end".equals(name)) {
            return Integer.valueOf(1);
        }
        return null;
    }

    private static String baseName(String file) {
        String path = file == null ? "" : file.trim().replace('\\', '/');
        int slash = path.lastIndexOf('/');
        if (slash >= 0) {
            path = path.substring(slash + 1);
        }
        if (path.toLowerCase(java.util.Locale.ROOT).endsWith(".json")) {
            path = path.substring(0, path.length() - ".json".length());
        }
        return path;
    }
}
