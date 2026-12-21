package com.ninuna.losttales.client.window;

import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.config.LostTalesConfigWords;
import com.ninuna.losttales.config.client.LostTalesThirdPersonConfig;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

public final class Settings {
    private static final String SETTING_PREFIX = "setting:";
    private static final String ACTION_PREFIX = "action:";
    private static final String RESTORE = "restore";
    private static final String RESTORE_CONFIRM = "restore_confirm";
    private static final String PALETTE_PREFIX = "palette:";
    private static final String WORD_PREFIX = "word:";
    private static final String VALUE_KEEP = "value:keep";
    private static final String VALUE_DEFAULT = "value:default";
    private static final String VALUE_CLEAR = "value:clear";
    private static final String VALUE_OFFER_PREFIX = "value:offer:";
    private static final int PERCENT_STEP = 10;
    private static final float GAME_CHAT_OPACITY = 1.0F;
    private static final int LINE_SHOWN_LENGTH = 24;

    public enum Store {
        CLIENT_FILE,
        CAMERA_FILE,
        GAME,
        NONE
    }

    public interface Sections {
        void addTo(Settings settings);
    }

    public enum Place {
        WINDOWS("gui.losttales.window.settings.title.windows"),
        CHAT("gui.losttales.window.settings.title.chat"),
        FEED("gui.losttales.window.settings.title.feed"),
        QUESTS("gui.losttales.window.settings.title.quests"),
        HUD("gui.losttales.window.settings.title.hud"),
        MAP("gui.losttales.window.settings.title.map"),
        MOTION("gui.losttales.window.settings.title.motion"),
        CLIENT("gui.losttales.page.client_settings");

        public final String titleKey;

        Place(String titleKey) {
            this.titleKey = titleKey;
        }
    }

    private static final List<Sections> SYSTEMS =
            new CopyOnWriteArrayList<Sections>();

    public static String optionName(String key) {
        return LostTalesConfigWords.nameKey(LostTalesConfig.CATEGORY_CLIENT, key);
    }

    public abstract static class Setting {
        public final String key;
        private final String labelKey;

        protected Setting(String key, String labelKey) {
            this.key = key;
            this.labelKey = labelKey;
        }

        public String label() {
            return StatCollector.translateToLocal(this.labelKey);
        }

        String labelKey() {
            return this.labelKey;
        }

        public abstract String value();

        public void step(boolean back) {}

        public List<String> words() {
            return Collections.emptyList();
        }

        public int wordIndex() {
            return -1;
        }

        public int shippedWordIndex() {
            return -1;
        }

        public void pickWord(int index) {}

        public abstract void restore();

        public Store store() {
            return Store.CLIENT_FILE;
        }

        public void changed() {}

        public boolean stands() {
            return true;
        }

        public String unavailable() {
            return "";
        }

        public MenuWindow.Entry row() {
            return new MenuWindow.Entry(SETTING_PREFIX + this.key, label())
                    .withValue(value()).unavailable(unavailable());
        }
    }

    public abstract static class ModSetting extends Setting {
        protected ModSetting(String key, String labelKey) {
            super(key, labelKey);
        }

        protected String shipped() {
            String value = LostTalesConfig.shippedClientValue(this.key);
            return value == null ? "" : value;
        }
    }

    public abstract static class ModSwitch extends ModSetting {
        protected ModSwitch(String key, String labelKey) {
            super(key, labelKey);
        }

        protected abstract boolean get();

        protected abstract void set(boolean on);

        @Override
        public String value() {
            return onOff(get());
        }

        @Override
        public void step(boolean back) {
            if (unavailable().length() == 0) {
                set(!get());
            }
        }

        @Override
        public void restore() {
            set(Boolean.parseBoolean(shipped()));
        }
    }

    public abstract static class ModChoice extends ModSetting {
        private final String[] words;
        private final String wordKeyPrefix;

        protected ModChoice(String key, String labelKey, String[] words,
                            String wordKeyPrefix) {
            super(key, labelKey);
            this.words = words;
            this.wordKeyPrefix = wordKeyPrefix;
        }

        protected abstract String get();

        protected abstract void set(String word);

        @Override
        public String value() {
            return word(get());
        }

        private String word(String id) {
            return StatCollector.translateToLocal(this.wordKeyPrefix
                    + id.toLowerCase(Locale.ROOT));
        }

        @Override
        public List<String> words() {
            List<String> read = new ArrayList<String>(this.words.length);
            for (String id : this.words) {
                read.add(word(id));
            }
            return read;
        }

        @Override
        public int wordIndex() {
            return indexOf(this.words, get());
        }

        @Override
        public int shippedWordIndex() {
            return indexOf(this.words, shipped());
        }

        @Override
        public void pickWord(int index) {
            if (index >= 0 && index < this.words.length) {
                set(this.words[index]);
            }
        }

        @Override
        public void restore() {
            String shipped = shipped();
            set(indexOf(this.words, shipped) >= 0 ? shipped : this.words[0]);
        }
    }

    public abstract static class Numeric extends ModSetting {
        private final double step;
        private final int decimals;

        protected Numeric(String key, String labelKey, double step,
                          int decimals) {
            super(key, labelKey);
            this.step = step;
            this.decimals = decimals;
        }

        protected abstract double get();

        protected abstract void set(double value);

        protected double[] bounds() {
            return LostTalesConfig.shippedClientBounds(this.key);
        }

        protected double shippedNumber() {
            return parseNumber(shipped());
        }

        public NumberStepper stepper() {
            double[] bounds = bounds();
            return bounds == null
                    ? new NumberStepper(-Double.MAX_VALUE, Double.MAX_VALUE,
                            this.step, this.decimals)
                    : new NumberStepper(bounds[0], bounds[1], this.step,
                            this.decimals);
        }

        @Override
        public String value() {
            return stepper().format(get());
        }

        @Override
        public void step(boolean back) {
            move(!back, false);
        }

        public boolean move(boolean up, boolean fast) {
            NumberStepper stepper = stepper();
            double now = get();
            if (!stepper.canStep(now, up)) {
                return false;
            }
            set(stepper.stepped(now, up, fast));
            return true;
        }

        public boolean take(String typed) {
            Double value = stepper().parse(typed);
            if (value == null) {
                return false;
            }
            set(value.doubleValue());
            return true;
        }

        @Override
        public void restore() {
            double shipped = shippedNumber();
            if (!Double.isNaN(shipped)) {
                set(stepper().clamp(shipped));
            }
        }

        @Override
        public MenuWindow.Entry row() {
            NumberStepper stepper = stepper();
            double now = get();
            boolean bounded = bounds() != null;
            return super.row().withStepper(stepper.canStep(now, false),
                    stepper.canStep(now, true),
                    bounded ? typeTip(stepper) : "",
                    bounded ? new String[] {stepper.format(stepper.min),
                            stepper.format(stepper.max)} : new String[0]);
        }
    }

    public abstract static class Line extends ModSetting {
        protected Line(String key, String labelKey) {
            super(key, labelKey);
        }

        protected abstract String get();

        protected abstract void set(String text);

        protected int maxLength() {
            return 256;
        }

        protected boolean mayBeEmpty() {
            return true;
        }

        protected List<String> offers(String typed) {
            return Collections.emptyList();
        }

        protected String prompt() {
            return label();
        }

        protected String emptyValue() {
            return StatCollector.translateToLocal(
                    "gui.losttales.window.settings.value.none");
        }

        @Override
        public String value() {
            String text = get() == null ? "" : get().trim();
            return text.length() == 0 ? emptyValue() : shown(text);
        }

        protected static String shown(String text) {
            return text.length() <= LINE_SHOWN_LENGTH ? text
                    : "..." + text.substring(text.length()
                            - (LINE_SHOWN_LENGTH - 3));
        }

        @Override
        public void step(boolean back) {}

        @Override
        public void restore() {
            set(shipped());
        }
    }

    public abstract static class GameSetting extends Setting {
        protected GameSetting(String key, String labelKey) {
            super(key, labelKey);
        }

        @Override
        public Store store() {
            return Store.GAME;
        }
    }

    public abstract static class GameSwitch extends GameSetting {
        private final boolean shipped;

        protected GameSwitch(String key, String labelKey, boolean shipped) {
            super(key, labelKey);
            this.shipped = shipped;
        }

        protected abstract boolean get(GameSettings options);

        protected abstract void set(GameSettings options, boolean on);

        @Override
        public String value() {
            return onOff(get(game()));
        }

        @Override
        public void step(boolean back) {
            set(game(), !get(game()));
        }

        @Override
        public void restore() {
            set(game(), this.shipped);
        }
    }

    public abstract static class GamePercent extends GameSetting {
        private final float shipped;

        protected GamePercent(String key, String labelKey, float shipped) {
            super(key, labelKey);
            this.shipped = shipped;
        }

        protected abstract float get(GameSettings options);

        protected abstract void set(GameSettings options, float share);

        @Override
        public String value() {
            return StatCollector.translateToLocalFormatted(
                    "gui.losttales.window.settings.percent",
                    Integer.valueOf(percentOf(get(game()))));
        }

        @Override
        public void step(boolean back) {
            int percent = percentOf(get(game()));
            int next = back ? percent - PERCENT_STEP : percent + PERCENT_STEP;
            if (next > 100) {
                next = PERCENT_STEP;
            } else if (next < PERCENT_STEP) {
                next = 100;
            }
            set(game(), next / 100.0F);
        }

        @Override
        public void restore() {
            set(game(), this.shipped);
        }
    }

    public abstract static class Colour extends ModSetting {
        protected Colour(String key, String labelKey) {
            super(key, labelKey);
        }

        protected abstract String current();

        protected abstract void set(String name);

        protected int chipRgb() {
            return LostTalesColors.rgb(LostTalesColors.paletteColor(current(),
                    LostTalesColors.PLUM_BLACK));
        }

        protected int automaticRgb() {
            return -1;
        }

        boolean isAutomatic() {
            return automaticRgb() >= 0
                    && !LostTalesColors.isPaletteName(current());
        }

        @Override
        public String value() {
            return isAutomatic() ? StatCollector.translateToLocal(
                    "gui.losttales.window.settings.color.automatic")
                    : paletteLabel(current());
        }

        @Override
        public void step(boolean back) {}

        @Override
        public void restore() {
            set(shipped());
        }

        @Override
        public MenuWindow.Entry row() {
            return super.row().withValueChip(chipRgb());
        }
    }

    public abstract static class Section {
        public abstract String titleKey();

        public List<Setting> settings() {
            return new ArrayList<Setting>();
        }

        public List<MenuWindow.Entry> rows() {
            List<MenuWindow.Entry> rows = new ArrayList<MenuWindow.Entry>();
            for (Setting setting : settings()) {
                rows.add(setting.row());
            }
            return rows;
        }

        public boolean take(MenuWindow.Entry entry, boolean back) {
            return false;
        }

        public void changed() {}
    }

    public abstract static class Action {
        private final String id;
        private final String labelKey;

        protected Action(String id, String labelKey) {
            this.id = id;
            this.labelKey = labelKey;
        }

        protected String unavailable() {
            return "";
        }

        protected abstract void run();

        MenuWindow.Entry row() {
            return new MenuWindow.Entry(ACTION_PREFIX + this.id,
                    StatCollector.translateToLocal(this.labelKey))
                    .unavailable(unavailable());
        }
    }

    public abstract static class GroupedSection extends Section {
        private final List<Object> items = new ArrayList<Object>();
        private final List<Setting> held = new ArrayList<Setting>();

        protected final void group(String labelKey) {
            this.items.add(new Heading(labelKey));
        }

        protected final void add(Setting setting) {
            if (setting != null) {
                this.items.add(setting);
                this.held.add(setting);
            }
        }

        protected final void add(Action action) {
            if (action != null) {
                this.items.add(action);
            }
        }

        @Override
        public List<Setting> settings() {
            return Collections.unmodifiableList(this.held);
        }

        @Override
        public List<MenuWindow.Entry> rows() {
            List<MenuWindow.Entry> rows = new ArrayList<MenuWindow.Entry>(
                    this.items.size());
            for (Object item : this.items) {
                if (item instanceof Heading) {
                    rows.add(MenuWindow.Entry.group(StatCollector
                            .translateToLocal(((Heading)item).labelKey),
                            null, -1));
                } else if (item instanceof Setting) {
                    rows.add(((Setting)item).row());
                } else if (item instanceof Action) {
                    rows.add(((Action)item).row());
                }
            }
            return rows;
        }

        @Override
        public boolean take(MenuWindow.Entry entry, boolean back) {
            for (Object item : this.items) {
                if (item instanceof Action && entry.id.equals(
                        ACTION_PREFIX + ((Action)item).id)) {
                    if (!back && ((Action)item).unavailable().length() == 0) {
                        ((Action)item).run();
                    }
                    return true;
                }
            }
            return false;
        }
    }

    private static final class Heading {
        final String labelKey;

        Heading(String labelKey) {
            this.labelKey = labelKey;
        }
    }

    private final WindowMenus menus;
    private final List<Section> sections = new ArrayList<Section>();
    private final Map<Section, Place> places =
            new IdentityHashMap<Section, Place>();
    private final Set<Place> confirmingRestore = EnumSet.noneOf(Place.class);

    Settings(WindowMenus menus) {
        this.menus = menus;
        addSection(Place.WINDOWS, new WindowsSection());
        addSection(Place.CLIENT, new ShortcutsSection());
        for (Sections system : SYSTEMS) {
            system.addTo(this);
        }
        menus.register(SubWindowKind.SETTINGS, new SettingsSource());
        menus.register(SubWindowKind.PALETTE, new PaletteSource());
        menus.register(SubWindowKind.SETTING_VALUE, new ValueSource());
        menus.register(SubWindowKind.SETTING_WORDS, new WordsSource());
    }

    public static void addSections(Sections sections) {
        if (sections != null && !SYSTEMS.contains(sections)) {
            SYSTEMS.add(sections);
        }
    }

    public void addSection(Place place, Section section) {
        if (place == null || section == null
                || this.sections.contains(section)) {
            return;
        }
        for (Section held : this.sections) {
            if (held.titleKey().equals(section.titleKey())) {
                return;
            }
        }
        this.sections.add(section);
        this.places.put(section, place);
    }

    private List<Section> sectionsOf(Place place) {
        List<Section> of = new ArrayList<Section>();
        for (Section section : this.sections) {
            if (this.places.get(section) == place) {
                of.add(section);
            }
        }
        return of;
    }

    void toggle(Place place, WindowMenus.FirstPlace first) {
        this.menus.show(SubWindowKind.SETTINGS, place, first, true);
    }

    void openPalette(Setting setting, WindowMenus.FirstPlace first) {
        if (setting instanceof Colour) {
            this.menus.show(SubWindowKind.PALETTE, setting.key, first, true);
        }
    }

    public void openValue(Setting setting, WindowMenus.FirstPlace place) {
        if (setting instanceof Numeric || setting instanceof Line) {
            this.menus.show(SubWindowKind.SETTING_VALUE, setting, place,
                    true);
        } else if (setting != null && !setting.words().isEmpty()) {
            this.menus.show(SubWindowKind.SETTING_WORDS, setting, place,
                    true);
        }
    }

    List<MenuWindow.Entry> placeRows(Place place) {
        return rows(place, "");
    }

    static boolean isPlaceRow(MenuWindow.Entry entry) {
        return entry.id.startsWith(SETTING_PREFIX)
                || entry.id.startsWith(ACTION_PREFIX)
                || RESTORE.equals(entry.id) || RESTORE_CONFIRM.equals(entry.id);
    }

    void takeInPlace(Place place, MenuWindow.Entry entry, String part,
                     SubWindow window, boolean back) {
        Setting opened = take(place, entry, part, back);
        if (opened instanceof Colour) {
            this.menus.show(SubWindowKind.PALETTE, opened.key,
                    WindowMenus.besideWindow(window), true);
        } else if (opened != null && !opened.words().isEmpty()) {
            this.menus.show(SubWindowKind.SETTING_WORDS, opened,
                    WindowMenus.besideWindow(window), true);
        } else if (opened != null) {
            this.menus.show(SubWindowKind.SETTING_VALUE, opened.key,
                    WindowMenus.besideWindow(window), true);
        }
    }

    List<String> sectionTitleKeys(Place place) {
        List<String> keys = new ArrayList<String>();
        for (Section section : sectionsOf(place)) {
            keys.add(section.titleKey());
        }
        return keys;
    }

    List<Setting> allSettings() {
        List<Setting> all = new ArrayList<Setting>();
        for (Section section : this.sections) {
            all.addAll(section.settings());
        }
        return all;
    }

    private static final class ShortcutsSection extends Section {
        @Override
        public String titleKey() {
            return "gui.losttales.window.settings.section.shortcuts";
        }

        @Override
        public List<MenuWindow.Entry> rows() {
            return PageKeys.rows(PageKeys.everyArea(), "");
        }
    }

    private static final class WindowsSection extends Section {
        @Override
        public String titleKey() {
            return "gui.losttales.window.settings.section.windows";
        }

        @Override
        public List<Setting> settings() {
            List<Setting> windows = new ArrayList<Setting>();
            windows.add(new Colour("windowPrimaryColor",
                    optionName("windowPrimaryColor")) {
                @Override
                protected String current() {
                    return LostTalesConfig.windowPrimaryColor;
                }

                @Override
                protected void set(String name) {
                    LostTalesConfig.windowPrimaryColor = name;
                }
            });
            windows.add(new Colour("windowSecondaryColor",
                    optionName("windowSecondaryColor")) {
                @Override
                protected String current() {
                    return LostTalesConfig.windowSecondaryColor;
                }

                @Override
                protected void set(String name) {
                    LostTalesConfig.windowSecondaryColor = name;
                }
            });
            windows.add(new Colour("windowAccentColor",
                    optionName("windowAccentColor")) {
                @Override
                protected String current() {
                    return LostTalesConfig.windowAccentColor;
                }

                @Override
                protected void set(String name) {
                    LostTalesConfig.windowAccentColor = name;
                }
            });
            windows.add(new GamePercent("chatOpacity",
                    "gui.losttales.window.settings.opacity",
                    GAME_CHAT_OPACITY) {
                @Override
                protected float get(GameSettings options) {
                    return options.chatOpacity;
                }

                @Override
                protected void set(GameSettings options, float share) {
                    options.chatOpacity = share;
                }
            });
            windows.add(new WindowBlur());
            windows.add(new ModSwitch("hideHudWithWindows",
                    optionName("hideHudWithWindows")) {
                @Override
                protected boolean get() {
                    return LostTalesConfig.hideHudWithWindows;
                }

                @Override
                protected void set(boolean on) {
                    LostTalesConfig.hideHudWithWindows = on;
                }
            });
            windows.add(new Numeric("pinnedWindowOpacity",
                    optionName("pinnedWindowOpacity"), 5.0D, 0) {
                @Override
                protected double get() {
                    return LostTalesConfig.pinnedWindowOpacity;
                }

                @Override
                protected void set(double value) {
                    LostTalesConfig.pinnedWindowOpacity =
                            (int)Math.round(value);
                }
            });
            return windows;
        }
    }

    static final class WindowBlur extends ModSwitch {
        WindowBlur() {
            super("windowBackgroundBlur", optionName("windowBackgroundBlur"));
        }

        @Override
        protected boolean get() {
            return LostTalesConfig.windowBackgroundBlur;
        }

        @Override
        protected void set(boolean on) {
            LostTalesConfig.windowBackgroundBlur = on;
        }

        @Override
        public String unavailable() {
            return LostTalesConfig.enableGuiBackgroundBlur ? ""
                    : StatCollector.translateToLocal(
                            "gui.losttales.window.settings.blur_screens_off");
        }
    }

    List<MenuWindow.Entry> rows(Place place, String filter) {
        String wanted = filter == null ? ""
                : filter.trim().toLowerCase(Locale.ROOT);
        List<MenuWindow.Entry> rows = new ArrayList<MenuWindow.Entry>();
        for (Section section : sectionsOf(place)) {
            section(rows, StatCollector.translateToLocal(section.titleKey()),
                    section.rows(), wanted);
        }
        section(rows, StatCollector.translateToLocal(
                "gui.losttales.window.settings.section.defaults"),
                restoreRows(place), wanted);
        if (rows.isEmpty()) {
            rows.add(MenuWindow.Entry.passive(StatCollector.translateToLocal(
                    "gui.losttales.window.settings.none")));
        }
        return rows;
    }

    static void section(List<MenuWindow.Entry> rows, String title,
                        List<MenuWindow.Entry> members, String wanted) {
        List<MenuWindow.Entry> kept = new ArrayList<MenuWindow.Entry>();
        boolean whole = wanted.length() == 0 || holds(title, wanted);
        MenuWindow.Entry group = null;
        boolean groupWhole = false;
        boolean groupShown = false;
        for (MenuWindow.Entry member : members) {
            if (member.group) {
                group = member;
                groupWhole = holds(member.label, wanted);
                groupShown = false;
                if (whole || groupWhole) {
                    kept.add(member);
                    groupShown = true;
                }
                continue;
            }
            if (whole || groupWhole || holds(member.label + " "
                    + member.value + " " + keyWords(member.keys), wanted)) {
                if (group != null && !groupShown) {
                    kept.add(group);
                    groupShown = true;
                }
                kept.add(member);
            }
        }
        if (kept.isEmpty()) {
            return;
        }
        rows.add(MenuWindow.Entry.header(title));
        rows.addAll(kept);
    }

    private static boolean holds(String text, String wanted) {
        return wanted.length() == 0
                || text.toLowerCase(Locale.ROOT).contains(wanted);
    }

    static String keyWords(Object[] keys) {
        StringBuilder words = new StringBuilder();
        for (Object part : keys) {
            words.append(' ').append(part instanceof Integer
                    ? WindowKeys.keyName(((Integer)part).intValue())
                    : EnumChatFormatting.getTextWithoutFormattingCodes(
                            String.valueOf(part)));
        }
        return words.toString();
    }

    private List<MenuWindow.Entry> restoreRows(Place place) {
        List<MenuWindow.Entry> rows = new ArrayList<MenuWindow.Entry>(1);
        rows.add((this.confirmingRestore.contains(place)
                ? new MenuWindow.Entry(RESTORE_CONFIRM,
                        StatCollector.translateToLocal(
                                "gui.losttales.window.settings.restore.confirm"))
                : new MenuWindow.Entry(RESTORE, StatCollector.translateToLocal(
                        "gui.losttales.window.settings.restore")))
                .withSprite(LostTalesUiSheet.RESET,
                        LostTalesUiSheet.RESET_DISCARD, false));
        return rows;
    }

    Setting take(Place place, MenuWindow.Entry entry, String part,
                 boolean back) {
        String id = entry.id;
        if (!RESTORE.equals(id)) {
            this.confirmingRestore.remove(place);
        }
        if (id.startsWith(SETTING_PREFIX)) {
            Setting setting = find(id.substring(SETTING_PREFIX.length()));
            if (setting instanceof Colour || setting instanceof Line
                    || (setting != null && !setting.words().isEmpty())) {
                return back ? null : setting;
            }
            if (setting instanceof Numeric) {
                return takeNumber((Numeric)setting, part, back);
            }
            if (setting != null) {
                setting.step(back);
                applied(setting);
            }
            return null;
        }
        if (RESTORE.equals(id)) {
            if (back) {
                this.confirmingRestore.remove(place);
            } else {
                this.confirmingRestore.add(place);
            }
            return null;
        }
        if (RESTORE_CONFIRM.equals(id)) {
            this.confirmingRestore.remove(place);
            if (!back) {
                restoreAll(place);
            }
            return null;
        }
        for (Section section : sectionsOf(place)) {
            if (section.take(entry, back)) {
                changed();
                return null;
            }
        }
        return null;
    }

    private Setting takeNumber(Numeric number, String part, boolean back) {
        if (MenuWindow.PART_VALUE.equals(part) && !back) {
            return number;
        }
        boolean up = MenuWindow.PART_MORE.equals(part)
                || !MenuWindow.PART_LESS.equals(part) && !back;
        if (number.move(up, GuiScreen.isShiftKeyDown())) {
            applied(number);
        }
        return null;
    }

    private Setting find(String key) {
        for (Section section : this.sections) {
            for (Setting setting : section.settings()) {
                if (setting.key.equals(key)) {
                    return setting;
                }
            }
        }
        return null;
    }

    private void restoreAll(Place place) {
        Set<Store> stores = EnumSet.noneOf(Store.class);
        for (Section section : sectionsOf(place)) {
            for (Setting setting : section.settings()) {
                setting.restore();
                setting.changed();
                stores.add(setting.store());
            }
        }
        for (Store store : stores) {
            save(store);
        }
        changed();
    }

    private void applied(Setting setting) {
        save(setting.store());
        setting.changed();
        if (setting.store() != Store.NONE) {
            changed();
        }
    }

    private void changed() {
        for (Section section : this.sections) {
            section.changed();
        }
    }

    private static void save(Store store) {
        switch (store) {
            case CAMERA_FILE:
                LostTalesThirdPersonConfig.save();
                break;
            case GAME:
                saveGame();
                break;
            case NONE:
                break;
            default:
                LostTalesConfig.save();
                break;
        }
    }

    private static void saveGame() {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft != null && minecraft.gameSettings != null) {
            minecraft.gameSettings.saveOptions();
        }
    }

    static String paletteLabel(String name) {
        String key = "losttales.palette." + name.toLowerCase(Locale.ROOT);
        String label = StatCollector.translateToLocal(key);
        return key.equals(label) ? name : label;
    }

    static List<MenuWindow.Entry> paletteRows(Colour colour) {
        String current = colour.current();
        String shipped = colour.shipped();
        String[] names = LostTalesColors.paletteNames();
        List<MenuWindow.Entry> entries =
                new ArrayList<MenuWindow.Entry>(names.length + 1);
        if (colour.automaticRgb() >= 0) {
            MenuWindow.Entry automatic = new MenuWindow.Entry(
                    PALETTE_PREFIX + LostTalesConfig.CHAT_COLOR_AUTOMATIC,
                    defaultLabel(StatCollector.translateToLocal(
                            "gui.losttales.window.settings.color.automatic")),
                    false, colour.automaticRgb(), null).asChip();
            automatic.chosen(colour.isAutomatic());
            entries.add(automatic);
        }
        for (String name : names) {
            String label = paletteLabel(name);
            MenuWindow.Entry entry = new MenuWindow.Entry(
                    PALETTE_PREFIX + name,
                    name.equalsIgnoreCase(shipped) ? defaultLabel(label) : label,
                    false, LostTalesColors.rgb(LostTalesColors.paletteColor(
                            name, LostTalesColors.PLUM_BLACK)),
                    null).asChip();
            entry.chosen(name.equalsIgnoreCase(current));
            entries.add(entry);
        }
        return entries;
    }

    private static String defaultLabel(String label) {
        return StatCollector.translateToLocalFormatted(
                "gui.losttales.window.settings.color.default", label);
    }

    private void choose(Colour colour, MenuWindow.Entry entry) {
        if (!entry.id.startsWith(PALETTE_PREFIX)) {
            return;
        }
        String name = entry.id.substring(PALETTE_PREFIX.length());
        boolean automatic = LostTalesConfig.CHAT_COLOR_AUTOMATIC.equals(name)
                && colour.automaticRgb() >= 0;
        if (!automatic && !LostTalesColors.isPaletteName(name)) {
            return;
        }
        colour.set(name);
        applied(colour);
    }

    private final class SettingsSource extends WindowMenus.Source {
        @Override
        public boolean stillStands(MenuWindow menu) {
            return menu.about() instanceof Place;
        }

        @Override
        public void prepare(MenuWindow menu) {
            menu.openField(StatCollector.translateToLocal(
                            "gui.losttales.window.settings.search"),
                    null, LostTalesUiSheet.SEARCH,
                    MenuWindow.MAX_FILTER_LENGTH, false);
            Settings.this.confirmingRestore.remove(menu.about());
        }

        @Override
        public void rebuild(MenuWindow menu) {
            Place place = (Place)menu.about();
            menu.setTitle(StatCollector.translateToLocal(place.titleKey),
                    LostTalesUiSheet.COG);
            menu.setRows(rows(place, menu.filter()));
        }

        @Override
        public boolean readsAsTyped() {
            return true;
        }

        @Override
        public MenuWindow.Entry firstFound(MenuWindow menu) {
            return WindowMenus.firstTyped(menu);
        }

        @Override
        public boolean takesBack() {
            return true;
        }

        @Override
        public boolean act(MenuWindow menu, MenuWindow.Entry entry,
                           SubWindow window, boolean back) {
            return act(menu, entry, null, window, back);
        }

        @Override
        public boolean act(MenuWindow menu, MenuWindow.Entry entry,
                           String part, SubWindow window, boolean back) {
            takeInPlace((Place)menu.about(), entry, part, window, back);
            return true;
        }
    }

    private final class PaletteSource extends WindowMenus.Source {
        @Override
        public boolean stillStands(MenuWindow menu) {
            return colourOf(menu) != null;
        }

        @Override
        public void rebuild(MenuWindow menu) {
            Colour colour = colourOf(menu);
            menu.setTitle(colour.label(), null);
            menu.setRows(paletteRows(colour));
        }

        @Override
        public boolean act(MenuWindow menu, MenuWindow.Entry entry,
                           SubWindow window, boolean back) {
            choose(colourOf(menu), entry);
            Settings.this.menus.rebuildIfOpen(SubWindowKind.SETTINGS);
            return true;
        }

        private Colour colourOf(MenuWindow menu) {
            Setting setting = menu.about() instanceof String
                    ? find((String)menu.about()) : null;
            return setting instanceof Colour ? (Colour)setting : null;
        }
    }

    private final class WordsSource extends WindowMenus.Source {
        @Override
        public boolean stillStands(MenuWindow menu) {
            return menu.about() instanceof Setting
                    && ((Setting)menu.about()).stands();
        }

        @Override
        public void rebuild(MenuWindow menu) {
            Setting setting = (Setting)menu.about();
            menu.setTitle(setting.label(), null);
            List<String> words = setting.words();
            List<MenuWindow.Entry> rows =
                    new ArrayList<MenuWindow.Entry>(words.size());
            for (int index = 0; index < words.size(); index++) {
                String label = index == setting.shippedWordIndex()
                        ? defaultLabel(words.get(index)) : words.get(index);
                MenuWindow.Entry row = new MenuWindow.Entry(
                        WORD_PREFIX + index, label);
                rows.add(row.chosen(index == setting.wordIndex()));
            }
            menu.setRows(rows);
        }

        @Override
        public boolean act(MenuWindow menu, MenuWindow.Entry entry,
                           SubWindow window, boolean back) {
            Setting setting = (Setting)menu.about();
            if (!back && entry.id.startsWith(WORD_PREFIX)) {
                setting.pickWord(Integer.parseInt(
                        entry.id.substring(WORD_PREFIX.length())));
                applied(setting);
                Settings.this.menus.rebuildIfOpen(SubWindowKind.SETTINGS);
            }
            return true;
        }
    }

    private final class ValueSource extends WindowMenus.Source {
        @Override
        public boolean stillStands(MenuWindow menu) {
            Setting setting = settingOf(menu);
            return setting != null && setting.stands();
        }

        @Override
        public void prepare(MenuWindow menu) {
            Setting setting = settingOf(menu);
            if (setting instanceof Numeric) {
                Numeric number = (Numeric)setting;
                final NumberStepper stepper = number.stepper();
                menu.openField(number.bounds() == null ? number.label()
                                : StatCollector.translateToLocalFormatted(
                                        "gui.losttales.window.settings.value.range",
                                        stepper.format(stepper.min),
                                        stepper.format(stepper.max)),
                        null, LostTalesUiSheet.DRAFT,
                        NumberStepper.MAX_TYPED_LENGTH, false);
                menu.setFieldFilter(new MenuWindow.FieldFilter() {
                    @Override
                    public boolean accepts(String text) {
                        return stepper.mayBecome(text);
                    }
                });
                menu.setFilter(stepper.format(((Numeric)setting).get()));
            } else if (setting instanceof Line) {
                Line line = (Line)setting;
                menu.openField(line.prompt(), null, LostTalesUiSheet.DRAFT,
                        line.maxLength(), false);
                menu.setFilter(line.get());
            }
            menu.selectField();
        }

        @Override
        public void rebuild(MenuWindow menu) {
            Setting setting = settingOf(menu);
            menu.setTitle(setting.label(), null);
            List<MenuWindow.Entry> rows = new ArrayList<MenuWindow.Entry>(2);
            MenuWindow.Entry keep = new MenuWindow.Entry(VALUE_KEEP,
                    StatCollector.translateToLocal(
                            "gui.losttales.window.settings.value.keep"));
            rows.add(keep);
            if (setting instanceof Numeric) {
                Numeric number = (Numeric)setting;
                NumberStepper stepper = number.stepper();
                if (stepper.parse(menu.filter()) == null) {
                    keep.unavailable(number.bounds() == null
                            ? StatCollector.translateToLocal(
                                    "gui.losttales.window.settings.value.type_number")
                            : typeTip(stepper));
                }
                double shipped = number.shippedNumber();
                if (!Double.isNaN(shipped)) {
                    rows.add(new MenuWindow.Entry(VALUE_DEFAULT,
                            StatCollector.translateToLocal(
                                    "gui.losttales.window.settings.value.default"))
                            .withValue(stepper.format(stepper.clamp(shipped))));
                }
            } else {
                Line line = (Line)setting;
                if (!line.mayBeEmpty()
                        && menu.filter().trim().length() == 0) {
                    keep.unavailable(StatCollector.translateToLocal(
                            "gui.losttales.window.settings.value.required"));
                }
                if (line.mayBeEmpty() && line.get() != null
                        && line.get().length() > 0) {
                    rows.add(new MenuWindow.Entry(VALUE_CLEAR,
                            StatCollector.translateToLocal(
                                    "gui.losttales.window.settings.value.clear")));
                }
                for (String offer : line.offers(menu.filter())) {
                    rows.add(new MenuWindow.Entry(VALUE_OFFER_PREFIX + offer,
                            offer));
                }
            }
            menu.setRows(rows);
        }

        @Override
        public boolean readsAsTyped() {
            return true;
        }

        @Override
        public MenuWindow.Entry firstFound(MenuWindow menu) {
            for (MenuWindow.Entry entry : menu.entries()) {
                if (VALUE_KEEP.equals(entry.id)) {
                    return entry.isTakeable() ? entry : null;
                }
            }
            return null;
        }

        @Override
        public boolean act(MenuWindow menu, MenuWindow.Entry entry,
                           SubWindow window, boolean back) {
            Setting setting = settingOf(menu);
            if (back) {
                return true;
            }
            if (VALUE_KEEP.equals(entry.id)) {
                if (setting instanceof Numeric) {
                    if (!((Numeric)setting).take(menu.filter())) {
                        return true;
                    }
                } else {
                    String typed = menu.filter().trim();
                    if (typed.length() == 0
                            && !((Line)setting).mayBeEmpty()) {
                        return true;
                    }
                    ((Line)setting).set(typed);
                }
            } else if (VALUE_DEFAULT.equals(entry.id)) {
                setting.restore();
            } else if (VALUE_CLEAR.equals(entry.id)
                    && setting instanceof Line) {
                ((Line)setting).set("");
            } else if (entry.id.startsWith(VALUE_OFFER_PREFIX)
                    && setting instanceof Line) {
                ((Line)setting).set(entry.id.substring(
                        VALUE_OFFER_PREFIX.length()));
            } else {
                return true;
            }
            applied(setting);
            Settings.this.menus.rebuildIfOpen(SubWindowKind.SETTINGS);
            return false;
        }

        private Setting settingOf(MenuWindow menu) {
            Object about = menu.about();
            Setting setting = about instanceof Setting ? (Setting)about
                    : about instanceof String ? find((String)about) : null;
            return setting instanceof Numeric || setting instanceof Line
                    ? setting : null;
        }
    }

    private static GameSettings game() {
        return Minecraft.getMinecraft().gameSettings;
    }

    public static String onOff(boolean on) {
        return StatCollector.translateToLocal(on
                ? "gui.losttales.window.settings.on"
                : "gui.losttales.window.settings.off");
    }

    static String typeTip(NumberStepper stepper) {
        return StatCollector.translateToLocalFormatted(
                "gui.losttales.window.settings.value.type",
                stepper.format(stepper.min), stepper.format(stepper.max));
    }

    public static double parseNumber(String text) {
        if (text == null || text.trim().length() == 0) {
            return Double.NaN;
        }
        try {
            return Double.parseDouble(text.trim());
        } catch (NumberFormatException unreadable) {
            return Double.NaN;
        }
    }

    static int percentOf(float share) {
        int percent = Math.round(share * 100.0F / PERCENT_STEP) * PERCENT_STEP;
        return Math.max(PERCENT_STEP, Math.min(100, percent));
    }

    public static int nextIndex(int index, int count, boolean back) {
        if (count <= 0) {
            return 0;
        }
        int start = index < 0 ? (back ? 0 : count - 1) : index;
        return ((back ? start - 1 : start + 1) % count + count) % count;
    }

    private static int indexOf(String[] words, String word) {
        for (int index = 0; index < words.length; index++) {
            if (words[index].equalsIgnoreCase(word)) {
                return index;
            }
        }
        return -1;
    }
}
