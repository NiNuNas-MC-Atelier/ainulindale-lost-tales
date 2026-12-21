package com.ninuna.losttales.client.window;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.data.DataFiles;
import com.ninuna.losttales.util.LostTalesLog;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraft.util.ResourceLocation;

// The mod's own views are in assets/losttales/views/ (listed in index.json, so resource packs can
// change them) and a player's own are in config/losttales/client/views/. They're read again when
// resources reload, F3+T included.
public final class ViewFiles {
    public static final String INDEX = "views/index.json";
    public static final String LIST_KEY = "views";
    public static final String FOLDER = "views";

    private static File folder;

    public static final IResourceManagerReloadListener RELOADER =
            new IResourceManagerReloadListener() {
                @Override
                public void onResourceManagerReload(IResourceManager manager) {
                    reload(manager);
                }
            };

    static final ViewFile.Known GAME = new ViewFile.Known() {
        @Override
        public boolean isPage(String id) {
            return WindowPages.byId(id) != null;
        }

        @Override
        public boolean opensByGame(String id) {
            WindowPages.Page page = WindowPages.byId(id);
            return page != null && page.opensByGame();
        }

        @Override
        public boolean isSet(String name) {
            return ViewDefaults.isSet(name);
        }
    };

    static final ViewFile.Known ANYTHING = new ViewFile.Known() {
        @Override
        public boolean isPage(String id) {
            return true;
        }

        @Override
        public boolean opensByGame(String id) {
            return false;
        }

        @Override
        public boolean isSet(String name) {
            return true;
        }
    };

    static final DataFiles.Source CLASSPATH = new DataFiles.Source() {
        @Override
        public Reader open(String path) {
            InputStream stream = ViewFiles.class.getClassLoader()
                    .getResourceAsStream("assets/" + LostTalesMetaData.MOD_ID
                            + "/" + path);
            return stream == null ? null
                    : new InputStreamReader(stream, StandardCharsets.UTF_8);
        }
    };

    private ViewFiles() {}

    public static synchronized void initialize(File clientFolder) {
        folder = clientFolder == null ? null : new File(clientFolder, FOLDER);
    }

    static DataFiles.Kind<ViewFile> kind(final ViewFile.Known known) {
        return new DataFiles.Kind<ViewFile>() {
            @Override
            public ViewFile parse(Reader reader, String file, List<String> said) {
                return ViewFile.parse(reader, file, said);
            }

            @Override
            public String idOf(ViewFile value) {
                return value.view;
            }

            @Override
            public List<String> warnings(ViewFile value) {
                return ViewFile.warningsOf(value, known);
            }
        };
    }

    static DataFiles.Source packs(final IResourceManager manager) {
        return new DataFiles.Source() {
            @Override
            public Reader open(String path) throws IOException {
                try {
                    return new InputStreamReader(manager.getResource(
                            new ResourceLocation(LostTalesMetaData.MOD_ID, path))
                            .getInputStream(), StandardCharsets.UTF_8);
                } catch (FileNotFoundException missing) {
                    return null;
                }
            }
        };
    }

    public static void reload(IResourceManager manager) {
        DataFiles.Kind<ViewFile> kind = kind(GAME);
        DataFiles.Result<ViewFile> bundled = DataFiles.readBundled(
                manager == null ? CLASSPATH : packs(manager), INDEX, LIST_KEY,
                kind);
        File own;
        synchronized (ViewFiles.class) {
            own = folder;
        }
        DataFiles.Result<ViewFile> mine = DataFiles.readFolder(own, kind);
        note("The mod's view file", bundled.problems);
        note("Your view file", mine.problems);
        ViewDefaults.use(DataFiles.merge(bundled.values, mine.values, kind));
    }

    static List<ViewFile> classpathFiles() {
        DataFiles.Result<ViewFile> read = DataFiles.readBundled(CLASSPATH,
                INDEX, LIST_KEY, kind(ANYTHING));
        note("The mod's view file", read.problems);
        return read.values;
    }

    private static void note(String what, List<String> problems) {
        for (String problem : problems) {
            LostTalesLog.warning("%s skipped: %s", what, problem);
        }
    }
}
