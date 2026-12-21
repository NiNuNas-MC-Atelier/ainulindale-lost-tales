package com.ninuna.losttales.config.client;

import com.ninuna.losttales.client.window.MenuWindow;
import com.ninuna.losttales.client.window.NumberStepper;
import com.ninuna.losttales.client.window.PageRows;
import com.ninuna.losttales.client.window.Settings;
import com.ninuna.losttales.config.LostTalesConfigWords;
import com.ninuna.losttales.config.NextStartOptions;
import com.ninuna.losttales.config.server.ServerConfigChangeValidator;
import com.ninuna.losttales.config.server.ServerConfigEntry;
import com.ninuna.losttales.gui.style.LostTalesUiTheme;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.util.StatCollector;

final class ServerSettingsRows {
    private static final String LANG = "gui.losttales.server_settings.";
    private static final String CATEGORY_LANG = "losttales.config.category.";
    private static final String OWN_ROW = "server:";
    private static final String ITEM_ROW = "item:";
    private static final String ADD_ROW = "add:";
    private static final String LONG_ROW = "long:";

    interface Host {
        ServerSettingsDraft draft();

        int generation();

        boolean stands(int generation);
    }

    private final Host host;
    private final Map<String, Settings.Setting> typed =
            new HashMap<String, Settings.Setting>();
    private final Map<String, Settings.Setting> values =
            new HashMap<String, Settings.Setting>();
    private int madeFor = -1;

    ServerSettingsRows(Host host) {
        this.host = host;
    }

    private ServerSettingsDraft draft() {
        return this.host.draft();
    }

    Settings.Setting typedFor(String rowId) {
        return this.typed.get(rowId);
    }

    ServerConfigEntry entryFor(String rowId) {
        return rowId != null && rowId.startsWith(OWN_ROW)
                ? draft().find(rowId.substring(OWN_ROW.length())) : null;
    }

    List<MenuWindow.Entry> build(String words) {
        if (this.madeFor != this.host.generation()) {
            this.typed.clear();
            this.values.clear();
            this.madeFor = this.host.generation();
        }
        List<MenuWindow.Entry> rows = new ArrayList<MenuWindow.Entry>();
        String category = null;
        List<MenuWindow.Entry> singles = new ArrayList<MenuWindow.Entry>();
        List<MenuWindow.Entry> lists = new ArrayList<MenuWindow.Entry>();
        for (ServerConfigEntry entry : draft().entries()) {
            if (!entry.getCategory().equals(category)) {
                addSection(rows, category, singles, lists, words);
                category = entry.getCategory();
                singles = new ArrayList<MenuWindow.Entry>();
                lists = new ArrayList<MenuWindow.Entry>();
            }
            if (entry.isTooLong()) {
                (entry.isList() ? lists : singles).add(tooLongRow(entry));
            } else if (entry.isList()) {
                addList(lists, entry);
            } else {
                singles.add(row(entry));
            }
        }
        addSection(rows, category, singles, lists, words);
        return rows;
    }

    private static void addSection(List<MenuWindow.Entry> rows, String category,
                                   List<MenuWindow.Entry> singles,
                                   List<MenuWindow.Entry> lists, String words) {
        if (category == null) {
            return;
        }
        List<MenuWindow.Entry> members = new ArrayList<MenuWindow.Entry>(singles);
        members.addAll(lists);
        PageRows.addSection(rows, categoryName(category), members, words);
    }

    static String categoryName(String category) {
        String[] keys = {CATEGORY_LANG + category,
                CATEGORY_LANG + ServerSettingNames.camelCase(category)};
        for (String key : keys) {
            if (StatCollector.canTranslate(key)) {
                return StatCollector.translateToLocal(key);
            }
        }
        return ServerSettingNames.name(category);
    }

    static String settingName(String category, String key) {
        String langKey = LostTalesConfigWords.nameKey(category, key);
        return StatCollector.canTranslate(langKey)
                ? StatCollector.translateToLocal(langKey)
                : ServerSettingNames.name(key);
    }

    private static String settingName(ServerConfigEntry entry) {
        String name = settingName(entry.getCategory(), entry.getKey());
        return waitsForNextStart(entry)
                ? StatCollector.translateToLocalFormatted(LANG + "next_start", name) : name;
    }

    static String settingTip(ServerConfigEntry entry) {
        String langKey = LostTalesConfigWords.tipKey(entry.getCategory(),
                entry.getKey());
        String tip = StatCollector.canTranslate(langKey)
                ? StatCollector.translateToLocal(langKey) : "";
        if (!waitsForNextStart(entry)) {
            return tip;
        }
        String waits = word("next_start.tip");
        return tip.length() == 0 ? waits : tip + " " + waits;
    }

    private static boolean waitsForNextStart(ServerConfigEntry entry) {
        return NextStartOptions.waitsForNextStart(entry.getCategory(), entry.getKey());
    }

    static String settingWord(ServerConfigEntry entry, String word) {
        String langKey = LostTalesConfigWords.wordKey(entry.getCategory(),
                entry.getKey(), word);
        return StatCollector.canTranslate(langKey)
                ? StatCollector.translateToLocal(langKey) : word;
    }

    private MenuWindow.Entry row(ServerConfigEntry entry) {
        String name = entry.qualifiedName();
        MenuWindow.Entry row;
        if (entry.getType() == ServerConfigEntry.Type.BOOLEAN) {
            row = new MenuWindow.Entry(OWN_ROW + name,
                    settingName(entry)).withValue(
                            Settings.onOff(isOn(draft().value(entry))));
        } else if (!entry.getValidValues().isEmpty() && !entry.isSecret()) {
            if (!this.typed.containsKey(OWN_ROW + name)) {
                this.typed.put(OWN_ROW + name, new WordsValue(name));
            }
            row = new MenuWindow.Entry(OWN_ROW + name, settingName(entry))
                    .withValue(settingWord(entry, draft().value(entry)));
        } else {
            row = typedRow(entry);
        }
        MenuWindow.Entry tipped = row.withTip(settingTip(entry));
        return draft().isChanged(entry) ? tipped.withValueColor(honey())
                : tipped;
    }

    private static MenuWindow.Entry tooLongRow(ServerConfigEntry entry) {
        return new MenuWindow.Entry(LONG_ROW + entry.qualifiedName(), settingName(entry))
                .unavailable(word("too_long"));
    }

    private void addList(List<MenuWindow.Entry> rows, ServerConfigEntry entry) {
        String name = entry.qualifiedName();
        String tip = settingTip(entry);
        rows.add(MenuWindow.Entry.group(settingName(entry),
                null, draft().isChanged(entry) ? honey() : -1));
        List<String> items = draft().values(entry);
        for (int index = 0; index < items.size(); index++) {
            String id = ITEM_ROW + name + "#" + index;
            if (!this.typed.containsKey(id)) {
                this.typed.put(id, new Item(name, index));
            }
            MenuWindow.Entry item = new MenuWindow.Entry(id,
                    items.get(index)).withTip(tip);
            rows.add(entry.getValues().contains(items.get(index)) ? item
                    : item.withLabelColor(honey()));
        }
        String id = ADD_ROW + name;
        if (!this.typed.containsKey(id)) {
            this.typed.put(id, new Addition(name));
        }
        rows.add(new MenuWindow.Entry(id, word("add_line")).withTip(tip)
                .unavailable(draft().canAdd(entry) ? ""
                        : StatCollector.translateToLocalFormatted(
                                LANG + "add_line.full", Integer.valueOf(
                                        ServerConfigChangeValidator.MAX_LIST_ITEMS))));
    }

    private MenuWindow.Entry typedRow(ServerConfigEntry entry) {
        String name = entry.qualifiedName();
        Settings.Setting setting = this.values.get(name);
        if (setting == null) {
            setting = !entry.isSecret()
                    && (entry.getType() == ServerConfigEntry.Type.INTEGER
                            || entry.getType() == ServerConfigEntry.Type.DOUBLE)
                    ? new NumberValue(name, ServerSettingsDraft.stepper(entry))
                    : new LineValue(name);
            this.values.put(name, setting);
        }
        MenuWindow.Entry row = setting.row();
        this.typed.put(row.id, setting);
        return row;
    }

    private static int honey() {
        return LostTalesUiTheme.accentRgb();
    }

    static boolean isOn(String value) {
        return value != null && "true".equalsIgnoreCase(value.trim());
    }

    static String word(String key) {
        return StatCollector.translateToLocal(LANG + key);
    }

    private ServerConfigEntry entry(String name) {
        return draft().find(name);
    }

    private final class LineValue extends Settings.Line {
        private final String name;
        private final int made = ServerSettingsRows.this.host.generation();

        LineValue(String name) {
            super(name, "");
            this.name = name;
        }

        @Override
        public String label() {
            ServerConfigEntry entry = entry(this.name);
            return entry == null ? "" : settingName(entry);
        }

        @Override
        public String value() {
            ServerConfigEntry entry = entry(this.name);
            if (entry != null && entry.isSecret()) {
                return word(draft().isChanged(entry) || entry.isSecretSet()
                        ? "set" : "not_set");
            }
            return super.value();
        }

        @Override
        protected String get() {
            ServerConfigEntry entry = entry(this.name);
            return entry == null || entry.isSecret() ? "" : draft().value(entry);
        }

        @Override
        protected void set(String text) {
            draft().set(entry(this.name), text);
        }

        @Override
        protected int maxLength() {
            return ServerConfigChangeValidator.MAX_VALUE_LENGTH;
        }

        @Override
        protected boolean mayBeEmpty() {
            ServerConfigEntry entry = entry(this.name);
            return entry == null || !entry.isSecret();
        }

        @Override
        public Settings.Store store() {
            return Settings.Store.NONE;
        }

        @Override
        public boolean stands() {
            return ServerSettingsRows.this.host.stands(this.made)
                    && entry(this.name) != null;
        }
    }

    private final class Item extends Settings.Line {
        private final String name;
        private final int index;
        private final int made = ServerSettingsRows.this.host.generation();

        Item(String name, int index) {
            super(name + "#" + index, "");
            this.name = name;
            this.index = index;
        }

        @Override
        public String label() {
            ServerConfigEntry entry = entry(this.name);
            return entry == null ? "" : settingName(entry);
        }

        @Override
        protected String get() {
            ServerConfigEntry entry = entry(this.name);
            List<String> items = entry == null ? null : draft().values(entry);
            return items == null || this.index >= items.size() ? ""
                    : items.get(this.index);
        }

        @Override
        protected void set(String text) {
            draft().setItem(entry(this.name), this.index, text);
        }

        @Override
        protected int maxLength() {
            return ServerConfigChangeValidator.MAX_VALUE_LENGTH;
        }

        @Override
        public Settings.Store store() {
            return Settings.Store.NONE;
        }

        @Override
        public boolean stands() {
            ServerConfigEntry entry = entry(this.name);
            return ServerSettingsRows.this.host.stands(this.made) && entry != null
                    && this.index < draft().values(entry).size();
        }
    }

    private final class Addition extends Settings.Line {
        private final String name;
        private final int made = ServerSettingsRows.this.host.generation();

        Addition(String name) {
            super(name + "#add", "");
            this.name = name;
        }

        @Override
        public String label() {
            ServerConfigEntry entry = entry(this.name);
            return entry == null ? "" : settingName(entry);
        }

        @Override
        protected String get() {
            return "";
        }

        @Override
        protected void set(String text) {
            draft().addItem(entry(this.name), text);
        }

        @Override
        protected int maxLength() {
            return ServerConfigChangeValidator.MAX_VALUE_LENGTH;
        }

        @Override
        protected boolean mayBeEmpty() {
            return false;
        }

        @Override
        public Settings.Store store() {
            return Settings.Store.NONE;
        }

        @Override
        public boolean stands() {
            return ServerSettingsRows.this.host.stands(this.made)
                    && draft().canAdd(entry(this.name));
        }
    }

    private final class WordsValue extends Settings.Setting {
        private final String name;
        private final int made = ServerSettingsRows.this.host.generation();

        WordsValue(String name) {
            super(name, "");
            this.name = name;
        }

        @Override
        public String label() {
            ServerConfigEntry entry = entry(this.name);
            return entry == null ? "" : settingName(entry);
        }

        @Override
        public String value() {
            ServerConfigEntry entry = entry(this.name);
            return entry == null ? "" : settingWord(entry, draft().value(entry));
        }

        @Override
        public List<String> words() {
            ServerConfigEntry entry = entry(this.name);
            List<String> read = new ArrayList<String>();
            if (entry != null) {
                for (String word : entry.getValidValues()) {
                    read.add(settingWord(entry, word));
                }
            }
            return read;
        }

        @Override
        public int wordIndex() {
            ServerConfigEntry entry = entry(this.name);
            return entry == null ? -1
                    : entry.getValidValues().indexOf(draft().value(entry));
        }

        @Override
        public int shippedWordIndex() {
            ServerConfigEntry entry = entry(this.name);
            return entry == null ? -1
                    : entry.getValidValues().indexOf(entry.getDefault());
        }

        @Override
        public void pickWord(int index) {
            ServerConfigEntry entry = entry(this.name);
            List<String> words = entry == null
                    ? java.util.Collections.<String>emptyList()
                    : entry.getValidValues();
            if (entry != null && index >= 0 && index < words.size()) {
                draft().set(entry, words.get(index));
            }
        }

        @Override
        public void restore() {
            ServerConfigEntry entry = entry(this.name);
            if (entry != null) {
                draft().set(entry, entry.getDefault());
            }
        }

        @Override
        public Settings.Store store() {
            return Settings.Store.NONE;
        }

        @Override
        public boolean stands() {
            return ServerSettingsRows.this.host.stands(this.made)
                    && entry(this.name) != null;
        }
    }

    private final class NumberValue extends Settings.Numeric {
        private final String name;
        private final int made = ServerSettingsRows.this.host.generation();

        NumberValue(String name, NumberStepper shape) {
            super(name, "", shape.step, shape.decimals);
            this.name = name;
        }

        @Override
        public String label() {
            ServerConfigEntry entry = entry(this.name);
            return entry == null ? "" : settingName(entry);
        }

        @Override
        protected double get() {
            ServerConfigEntry entry = entry(this.name);
            return entry == null ? Double.NaN
                    : Settings.parseNumber(draft().value(entry));
        }

        @Override
        protected void set(double value) {
            ServerConfigEntry entry = entry(this.name);
            if (entry != null) {
                draft().set(entry, stepper().format(value));
            }
        }

        @Override
        protected double[] bounds() {
            ServerConfigEntry entry = entry(this.name);
            return entry == null ? null : ServerSettingsDraft.bounds(entry);
        }

        @Override
        protected double shippedNumber() {
            ServerConfigEntry entry = entry(this.name);
            return entry == null ? Double.NaN
                    : Settings.parseNumber(entry.getDefault());
        }

        @Override
        public Settings.Store store() {
            return Settings.Store.NONE;
        }

        @Override
        public boolean stands() {
            return ServerSettingsRows.this.host.stands(this.made)
                    && entry(this.name) != null;
        }
    }
}
