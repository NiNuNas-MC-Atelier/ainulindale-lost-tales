package com.ninuna.losttales.client.window;

import com.ninuna.losttales.client.character.LostTalesClientAccount;
import com.ninuna.losttales.config.LostTalesConfigFiles;
import com.ninuna.losttales.util.LostTalesTextFiles;
import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

// One file per account under config/. A line that doesn't parse is skipped. For example:
// window w1 view=consoles locked=false x=0.00 y=0.00 active=console tabs=console,operator
// sub help from=br dx=0.00 dy=0.00 w=120 h=160
public final class WindowLayoutStore {
    public interface Part {
        void clear();

        boolean read(String line);

        void describe(List<String> lines);
    }

    static final String FOLDER = LostTalesConfigFiles.WINDOW_LAYOUTS;
    static final int MAX_LINES = 4096;
    static final int MAX_PAGES = 256;
    private static final List<Part> PARTS = new CopyOnWriteArrayList<Part>();

    private static File storeFile;

    private static List<String> loadedLines;

    private static boolean layoutTouched;

    private WindowLayoutStore() {}

    public static void addPart(Part part) {
        if (part != null && !PARTS.contains(part)) {
            PARTS.add(part);
        }
    }

    public static synchronized void initialize(File configDirectory) {
        initialize(configDirectory, configDirectory == null ? null
                : LostTalesClientAccount.signedInId());
    }

    static synchronized void initialize(File configDirectory, UUID accountId) {
        WindowLayout.setChangeListener(null);
        storeFile = fileFor(configDirectory, accountId);
        List<String> lines = readLines(storeFile);
        if (lines != null) {
            load(lines);
        } else {
            loadedLines = null;
            layoutTouched = false;
            for (Part part : PARTS) {
                part.clear();
            }
            Views.reset();
            WindowLayout.reset();
            SubWindowPlaces.load(null);
            FirstTips.load(0);
        }
        WindowLayout.setChangeListener(new Runnable() {
            @Override
            public void run() {
                layoutTouched = true;
                save();
            }
        });
    }

    static File fileFor(File configDirectory, UUID accountId) {
        if (configDirectory == null || accountId == null) {
            return null;
        }
        return new File(new File(configDirectory, FOLDER),
                accountId.toString() + ".txt");
    }

    public static synchronized void reload() {
        if (loadedLines != null && !layoutTouched) {
            load(loadedLines);
        }
    }

    public static void load(List<String> lines) {
        loadedLines = lines;
        layoutTouched = false;
        for (Part part : PARTS) {
            part.clear();
        }
        List<WindowLayout.WindowSpec> specs =
                new ArrayList<WindowLayout.WindowSpec>();
        Map<SubWindowKind, SubWindowPlaces.Placement> placed =
                new LinkedHashMap<SubWindowKind, SubWindowPlaces.Placement>();
        List<View> views = new ArrayList<View>();
        List<String[]> windows = new ArrayList<String[]>();
        int tipsSeen = 0;
        for (String raw : lines) {
            String line = raw == null ? "" : raw.trim();
            if (line.length() == 0 || line.startsWith("#")) {
                continue;
            }
            String[] parts = line.split("\\s+");
            if (parts.length >= 2 && "window".equals(parts[0])) {
                windows.add(parts);
            } else if (parts.length >= 2 && Views.LINE.equals(parts[0])) {
                View view = Views.parse(parts);
                if (view != null) {
                    views.add(view);
                }
            } else if (FirstTips.read(parts) >= 0) {
                tipsSeen = FirstTips.read(parts);

            } else if (parts.length >= 2 && "sub".equals(parts[0])) {
                SubWindowKind kind = SubWindowKind.fromId(parts[1]);
                SubWindowPlaces.Placement placement = parseSubWindow(parts);
                if (kind != null && placement != null) {
                    placed.put(kind, placement);
                }
            } else {
                for (Part part : PARTS) {
                    if (part.read(line)) {
                        break;
                    }
                }
            }
        }
        Views.load(views);
        for (String[] window : windows) {
            WindowLayout.WindowSpec spec = parseWindow(window);
            if (spec != null) {
                specs.add(spec);
            }
        }
        WindowLayout.load(specs);
        SubWindowPlaces.load(placed);
        FirstTips.load(tipsSeen);
    }

    private static SubWindowPlaces.Placement parseSubWindow(
            String[] parts) {
        String corner = null;
        double x = Double.NaN;
        double y = Double.NaN;
        int width = 0;
        int height = 0;
        for (int index = 2; index < parts.length; index++) {
            String part = parts[index];
            try {
                if (part.startsWith("from=")) {
                    corner = part.substring(5);
                } else if (part.startsWith("dx=")) {
                    x = Double.parseDouble(part.substring(3));
                } else if (part.startsWith("dy=")) {
                    y = Double.parseDouble(part.substring(3));
                } else if (part.startsWith("w=")) {
                    width = Integer.parseInt(part.substring(2));
                } else if (part.startsWith("h=")) {
                    height = Integer.parseInt(part.substring(2));
                }
            } catch (NumberFormatException unreadable) {
                return null;
            }
        }
        if (corner == null || corner.length() != 2
                || "tb".indexOf(corner.charAt(0)) < 0
                || "lr".indexOf(corner.charAt(1)) < 0
                || Double.isNaN(x) || Double.isNaN(y) || width < 0
                || height < 0 || (width > 0) != (height > 0)) {
            return null;
        }
        return new SubWindowPlaces.Placement(corner.charAt(1) == 'r',
                corner.charAt(0) == 'b', x, y, width, height);
    }

    private static WindowLayout.WindowSpec parseWindow(String[] parts) {
        String id = parts[1].toLowerCase(Locale.ROOT);
        if (!WindowLayout.isWindowId(id)) {
            return null;
        }
        List<WindowPage> tabs = new ArrayList<WindowPage>();
        WindowPage active = null;
        boolean locked = false;
        boolean hud = false;
        boolean gui = false;
        View view = null;
        double offsetX = 0.0D;
        double offsetY = 0.0D;
        double height = 0.0D;
        int width = 0;
        Window.ScreenFill fill = Window.ScreenFill.NONE;
        List<WindowSplit> splits = new ArrayList<WindowSplit>();
        for (int index = 2; index < parts.length; index++) {
            String part = parts[index];
            int equals = part.indexOf('=');
            if (equals <= 0) {
                continue;
            }
            String key = part.substring(0, equals);
            String value = part.substring(equals + 1);
            if ("tabs".equals(key)) {
                tabs = pagesOf(value);
            } else if ("active".equals(key)) {
                active = WindowPage.fromId(value);
            } else if ("locked".equals(key)) {
                locked = "true".equalsIgnoreCase(value);
            } else if ("hud".equals(key)) {
                hud = "true".equalsIgnoreCase(value);
            } else if ("gui".equals(key)) {
                gui = "true".equalsIgnoreCase(value);
            } else if ("view".equals(key)) {
                view = Views.byId(value);
            } else if ("x".equals(key)) {
                offsetX = parsePercent(value);
            } else if ("y".equals(key)) {
                offsetY = parsePercent(value);
            } else if ("height".equals(key)) {
                height = WindowLayout.clampWindowHeight(parseDouble(value));
            } else if ("width".equals(key)) {
                width = parseWidth(value);
            } else if ("fill".equals(key)) {
                fill = Window.ScreenFill.fromId(value);
            } else if ("split".equals(key)) {
                WindowSplit split = parseSplit(value);
                if (split != null) {
                    splits.add(split);
                }
            }
        }
        return new WindowLayout.WindowSpec(id, tabs, active, locked,
                hud, gui, view, offsetX, offsetY, height, width, fill, splits);
    }

    static List<WindowPage> pagesOf(String value) {
        List<WindowPage> pages = new ArrayList<WindowPage>();
        for (String tab : value.split(",")) {
            if (pages.size() >= MAX_PAGES) {
                break;
            }
            WindowPage parsed = WindowPage.fromId(tab);
            if (parsed != null) {
                pages.add(parsed);
            }
        }
        return pages;
    }

    private static WindowSplit parseSplit(String value) {
        String[] fields = value.split(",");
        if (fields.length != 4) {
            return null;
        }
        WindowPage first = WindowPage.fromId(fields[0]);
        WindowPage second = WindowPage.fromId(fields[1]);
        if (first == null || second == null || first.equals(second)) {
            return null;
        }
        return new WindowSplit(first, second, WindowSplit.isStackedWay(fields[2]),
                parseDouble(fields[3]));
    }

    public static double parseDouble(String value) {
        try {
            double parsed = Double.parseDouble(value.trim());
            return Double.isNaN(parsed) || Double.isInfinite(parsed)
                    ? 0.0D : parsed;
        } catch (NumberFormatException ignored) {
            return 0.0D;
        }
    }

    private static int parseWidth(String value) {
        try {
            return WindowLayout.clampWindowWidth(
                    Integer.parseInt(value.trim()));
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private static double parsePercent(String value) {
        return WindowLayout.clampWindowPercent(parseDouble(value));
    }

    public static List<String> describe() {
        List<String> lines = new ArrayList<String>();
        lines.add("# Lost Tales window layout");
        Views.describe(lines);
        for (WindowLayout.WindowSpec spec : WindowLayout.describe()) {
            StringBuilder line = new StringBuilder("window ").append(spec.id);
            line.append(" view=").append(spec.view.id());
            line.append(" locked=").append(spec.locked);
            if (spec.pinnedToHud) {
                line.append(" hud=true");
            }
            if (spec.pinnedToGui) {
                line.append(" gui=true");
            }
            line.append(" x=").append(format(spec.offsetX));
            line.append(" y=").append(format(spec.offsetY));
            if (spec.height > 0.0D) {
                line.append(" height=").append(format(spec.height));
            }
            if (spec.width > 0) {
                line.append(" width=").append(spec.width);
            }
            if (spec.fill != Window.ScreenFill.NONE) {
                line.append(" fill=").append(spec.fill.id());
            }
            for (WindowSplit split : spec.splits) {
                line.append(" split=").append(split.first().id()).append(',')
                        .append(split.second().id()).append(',').append(split.wayId())
                        .append(',').append(String.format(Locale.ROOT, "%.4f", split.share()));
            }
            if (spec.activeTab != null) {
                line.append(" active=").append(spec.activeTab.id());
            }
            line.append(" tabs=");
            for (int index = 0; index < spec.tabs.size(); index++) {
                if (index > 0) {
                    line.append(',');
                }
                line.append(spec.tabs.get(index).id());
            }
            lines.add(line.toString());
        }
        for (Map.Entry<SubWindowKind, SubWindowPlaces.Placement>
                sub : SubWindowPlaces.all().entrySet()) {
            SubWindowPlaces.Placement placement = sub.getValue();
            lines.add("sub " + sub.getKey().id
                    + " from=" + placement.corner()
                    + " dx=" + format(placement.dx)
                    + " dy=" + format(placement.dy)
                    + (placement.isSized() ? " w=" + placement.width
                            + " h=" + placement.height : ""));
        }
        if (FirstTips.seen() > 0) {
            lines.add(FirstTips.describe());
        }
        for (Part part : PARTS) {
            part.describe(lines);
        }
        return lines;
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    static synchronized void save() {
        LostTalesTextFiles.writeLines(storeFile, describe());
    }

    // While nothing has changed, the file is written as read with only that line replaced, so a
    // window on a server channel that isn't loaded yet stays in the file.
    public static synchronized void saveLine(String keyword, String line) {
        if (loadedLines == null || layoutTouched) {
            WindowLayout.persist();
            return;
        }
        List<String> lines = new ArrayList<String>(loadedLines.size() + 1);
        for (String raw : loadedLines) {
            String read = raw == null ? "" : raw.trim();
            // Every such line is removed, since reading keeps only the last one.
            if (!keyword.equals(read.split("\\s+")[0])) {
                lines.add(raw);
            }
        }
        lines.add(line);
        loadedLines = lines;
        LostTalesTextFiles.writeLines(storeFile, lines);
    }

    private static List<String> readLines(File file) {
        return LostTalesTextFiles.readLines(file, MAX_LINES);
    }
}
