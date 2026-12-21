package com.ninuna.losttales.client.window;

import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.item.ItemStack;

public final class BarItem {
    public enum Kind {
        BUTTON,
        GLYPH,
        FIELD,
        WORDS,
        TAB,
        IDENTITY
    }

    public static final String TAB_ID = "window.tab";
    public static final String IDENTITY_ID = "window.identity";

    public final Kind kind;
    public final String id;
    public final String label;
    WindowPage tab;
    ItemStack icon;
    LostTalesUiSheet glyph;
    LostTalesUiSheet glyphLit;
    GuiTextField field;
    String tip = "";
    String unavailable = "";
    boolean right;
    boolean ending;
    boolean lit;
    List<String> offers = Collections.emptyList();
    int offered = -1;

    private BarItem(Kind kind, String id, String label) {
        this.kind = kind;
        this.id = id == null ? "" : id;
        this.label = label == null ? "" : label;
    }

    static BarItem tabButton(WindowPage tab, String tip) {
        BarItem item = new BarItem(Kind.TAB, TAB_ID,
                tab == null ? "" : tab.title());
        item.tab = tab;
        item.tip = tip == null ? "" : tip;
        return item;
    }

    static BarItem identityButton() {
        return new BarItem(Kind.IDENTITY, IDENTITY_ID, "");
    }

    public static BarItem button(String id, String label, ItemStack icon) {
        BarItem item = new BarItem(Kind.BUTTON, id, label);
        item.icon = icon;
        return item;
    }

    public static BarItem button(String id, String label,
                                 LostTalesUiSheet glyph,
                                 LostTalesUiSheet glyphLit) {
        BarItem item = new BarItem(Kind.BUTTON, id, label);
        item.glyph = glyph;
        item.glyphLit = glyphLit;
        return item;
    }

    public static BarItem glyph(String id, LostTalesUiSheet glyph,
                                LostTalesUiSheet glyphLit, String tip) {
        BarItem item = new BarItem(Kind.GLYPH, id, "");
        item.glyph = glyph;
        item.glyphLit = glyphLit;
        item.tip = tip == null ? "" : tip;
        item.right = true;
        return item;
    }

    public static BarItem words(String text) {
        BarItem item = new BarItem(Kind.WORDS, "", text);
        item.right = true;
        return item;
    }

    public static BarItem field(String id, GuiTextField field, String hint) {
        BarItem item = new BarItem(Kind.FIELD, id, hint);
        item.field = field;
        return item;
    }

    public BarItem tip(String words) {
        this.tip = words == null ? "" : words;
        return this;
    }

    public BarItem unavailable(String why) {
        this.unavailable = why == null || why.length() == 0 ? " " : why;
        return this;
    }

    public BarItem ending() {
        this.ending = true;
        this.right = true;
        return this;
    }

    public BarItem lit(boolean on) {
        this.lit = on;
        return this;
    }

    public BarItem offers(List<String> names, int chosen) {
        this.offers = names == null ? Collections.<String>emptyList() : names;
        this.offered = chosen;
        return this;
    }

    public boolean isAvailable() {
        return this.unavailable.length() == 0;
    }

    public String tipText() {
        return isAvailable() ? this.tip : "";
    }

    public String greyedWhy() {
        return isAvailable() ? "" : this.unavailable.trim();
    }
}
