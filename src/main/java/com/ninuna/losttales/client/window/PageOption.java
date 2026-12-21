package com.ninuna.losttales.client.window;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.util.StatCollector;

public final class PageOption {
    public enum Kind { ACTION, SWITCH, CHOICE, PICK, OPENS }

    public final String id;
    public final String label;
    public final Kind kind;
    public final boolean on;
    public final String value;
    public final OptionGlyph glyph;
    private List<PageOption> choices = Collections.emptyList();
    private String tip = "";
    private String unavailable = "";
    private String group = "";
    private String headingKey = "";
    private Settings.Place settings;
    private SubWindowKind opens;
    private String everyPageLabel = "";

    private PageOption(String id, String label, Kind kind, boolean on,
                       String value, OptionGlyph glyph) {
        this.id = id;
        this.label = label == null ? "" : label;
        this.kind = kind;
        this.on = on;
        this.value = value == null ? "" : value;
        this.glyph = glyph;
    }

    public static PageOption action(String id, String label, OptionGlyph glyph) {
        return new PageOption(id, label, Kind.ACTION, false, "", glyph);
    }

    public static PageOption toggle(String id, String label, boolean on,
                                    OptionGlyph glyph) {
        return new PageOption(id, label, Kind.SWITCH, on, "",
                on ? glyph : glyph.struck());
    }

    public static PageOption choice(String id, String label, boolean chosen,
                                    OptionGlyph glyph) {
        return new PageOption(id, label, Kind.CHOICE, chosen, "", glyph);
    }

    public static PageOption pick(String id, String label, String value,
                                  OptionGlyph glyph, List<PageOption> choices) {
        PageOption option = new PageOption(id, label, Kind.PICK, false, value,
                glyph);
        option.choices = Collections.unmodifiableList(
                new ArrayList<PageOption>(choices));
        return option;
    }

    public static PageOption opens(String id, String label, String value,
                                   OptionGlyph glyph, SubWindowKind kind) {
        PageOption option = new PageOption(id, label, Kind.OPENS, false,
                value, glyph);
        option.opens = kind;
        return option;
    }

    SubWindowKind opens() {
        return this.opens;
    }

    public PageOption explained(String words) {
        this.tip = words == null ? "" : words;
        return this;
    }

    public List<PageOption> choices() {
        return this.choices;
    }

    public PageOption withSettings(Settings.Place place) {
        this.settings = place;
        return this;
    }

    Settings.Place settings() {
        return this.settings;
    }

    public PageOption reachesEveryPage(String label) {
        this.everyPageLabel = label == null ? "" : label;
        return this;
    }

    boolean forEveryPage() {
        return this.everyPageLabel.length() > 0;
    }

    String everyPageLabel() {
        return this.everyPageLabel;
    }

    public PageOption unavailable(String reason) {
        this.unavailable = reason == null ? "" : reason;
        return this;
    }

    public PageOption inGroup(String group, String headingKey) {
        this.group = group == null ? "" : group;
        this.headingKey = headingKey == null ? "" : headingKey;
        return this;
    }

    public String unavailable() {
        return this.unavailable;
    }

    public boolean isAvailable() {
        return this.unavailable.length() == 0;
    }

    public String group() {
        return this.group;
    }

    String headingKey() {
        return this.headingKey;
    }

    public String tip() {
        if (!isAvailable()) {
            return "";
        }
        if (this.kind == Kind.SWITCH) {
            return StatCollector.translateToLocalFormatted(
                    "gui.losttales.window.option.state", this.label,
                    StatCollector.translateToLocal(this.on
                            ? "gui.losttales.window.settings.on"
                            : "gui.losttales.window.settings.off"));
        }
        return this.label;
    }

    MenuWindow.Entry row() {
        return row((this.kind == Kind.SWITCH || this.kind == Kind.CHOICE)
                && this.on);
    }

    MenuWindow.Entry row(boolean marked) {
        MenuWindow.Entry entry = new MenuWindow.Entry(this.id, this.label,
                false, -1, null).withPicture(this.glyph.asPicture())
                .chosen(marked);
        if (this.kind == Kind.PICK || this.kind == Kind.OPENS) {
            entry.withValue(this.value);
        }
        return entry.withTip(this.tip).unavailable(this.unavailable);
    }
}
