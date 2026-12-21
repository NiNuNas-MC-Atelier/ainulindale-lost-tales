package com.ninuna.losttales.gui.screen.missive;

import com.ninuna.losttales.quest.world.WorldQuestView;
import com.ninuna.losttales.quest.world.WorldQuestRules;
import com.ninuna.losttales.quest.LostTalesQuestWords;
import com.ninuna.losttales.quest.LostTalesQuestRules;
import com.ninuna.losttales.quest.LostTalesQuestRewardText;
import com.ninuna.losttales.quest.LostTalesQuestObjectiveTextHelper;
import com.ninuna.losttales.quest.LostTalesQuestObjectiveDefinition;
import com.ninuna.losttales.quest.LostTalesQuestDefinition;
import com.ninuna.losttales.client.motion.MotionIds;
import com.ninuna.losttales.client.motion.Motions;
import com.ninuna.losttales.client.window.MenuWindow;
import com.ninuna.losttales.client.window.WindowLists;
import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.gui.style.LostTalesUiClip;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.item.LostTalesItemMissiveLetter;
import com.ninuna.losttales.quest.LostTalesQuestTimeText;
import com.ninuna.losttales.quest.missive.LostTalesMissiveData;
import com.ninuna.losttales.quest.missive.MissiveWords;
import com.ninuna.losttales.quest.missive.LostTalesMissiveObjectiveData;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.util.StatCollector;
import org.lwjgl.opengl.GL11;

final class MissiveLetterView {
    static final int LINE_HEIGHT = 10;
    static final int GAP = 5;
    private static final String DASH = "- ";

    enum Kind { TITLE, ASIDE, TEXT, HEADING, REWARD, TIME, RULE, GAP }

    private static final class Line {
        final Kind kind;
        final String text;
        final int indent;

        Line(Kind kind, String text, int indent) {
            this.kind = kind;
            this.text = text;
            this.indent = indent;
        }

        int height() {
            return lineHeight(this.kind, MenuWindow.rowHeight());
        }
    }

    static int lineHeight(Kind kind, int rowHeight) {
        switch (kind) {
            case HEADING:
                return rowHeight;
            case RULE:
                return WindowLists.SEPARATOR_HEIGHT;
            case GAP:
                return GAP;
            default:
                return LINE_HEIGHT;
        }
    }

    private List<Line> lines = Collections.emptyList();
    private LostTalesMissiveData builtFor;
    private String builtEmpty;
    private int builtWidth = -1;
    private int builtRowHeight = -1;
    private int contentHeight;
    private int scroll;
    private double shownScroll;
    private long glideNanos;

    void toTop() {
        this.scroll = 0;
        this.shownScroll = 0.0D;
    }

    void draw(Minecraft minecraft, LostTalesUiHitBox box,
              LostTalesMissiveData missive, String empty, int alpha) {
        if (!fits(box)) {
            return;
        }
        FontRenderer font = minecraft.fontRenderer;
        LostTalesUiHitBox inner = inner(box);
        build(font, missive, empty, (int)inner.width);
        long now = System.nanoTime();
        double seconds = this.glideNanos == 0L ? 0.0D
                : Math.max(0.0D, (now - this.glideNanos) / 1.0E9D);
        this.glideNanos = now;
        this.scroll = Math.max(0, Math.min(this.scroll, maxScroll(inner)));
        this.shownScroll = Motions.followTravel(MotionIds.WINDOW_SCROLL,
                this.shownScroll, this.scroll, seconds);
        boolean clipped = LostTalesUiClip.beginLocal(minecraft,
                (float)inner.left, (float)inner.top, (float)inner.right(),
                (float)inner.bottom());
        GL11.glPushMatrix();
        try {
            int whole = (int)Math.floor(this.shownScroll);
            GL11.glTranslatef(0.0F, (float)(whole - this.shownScroll), 0.0F);
            int y = (int)inner.top - whole;
            for (Line line : this.lines) {
                int height = line.height();
                if (y + height >= inner.top - 1 && y <= inner.bottom() + 1) {
                    drawLine(font, line, (int)inner.left, (int)inner.right(),
                            y, alpha);
                }
                y += height;
            }
        } finally {
            GL11.glPopMatrix();
            LostTalesUiClip.end(clipped);
        }
        drawScrollbar(box, inner, alpha);
    }

    void drawWorld(Minecraft minecraft, LostTalesUiHitBox box,
                   LostTalesQuestDefinition quest, WorldQuestView view,
                   long ticksLeft, int alpha) {
        if (!fits(box) || quest == null || view == null) {
            draw(minecraft, box, null, StatCollector.translateToLocal(
                    "gui.losttales.missive_letter.invalid"), alpha);
            return;
        }
        FontRenderer font = minecraft.fontRenderer;
        LostTalesUiHitBox inner = inner(box);
        List<Line> built = new ArrayList<Line>();
        addWorldNotice(font, built, quest, view, ticksLeft, (int)inner.width);
        if (this.builtFor != null || !quest.getId().equals(this.builtEmpty)) {
            toTop();
        }
        this.builtFor = null;
        this.builtEmpty = quest.getId();
        this.builtWidth = -1;
        this.lines = built;
        int height = 0;
        for (Line line : built) {
            height += line.height();
        }
        this.contentHeight = height;
        long now = System.nanoTime();
        double seconds = this.glideNanos == 0L ? 0.0D
                : Math.max(0.0D, (now - this.glideNanos) / 1.0E9D);
        this.glideNanos = now;
        this.scroll = Math.max(0, Math.min(this.scroll, maxScroll(inner)));
        this.shownScroll = Motions.followTravel(MotionIds.WINDOW_SCROLL,
                this.shownScroll, this.scroll, seconds);
        boolean clipped = LostTalesUiClip.beginLocal(minecraft,
                (float)inner.left, (float)inner.top, (float)inner.right(),
                (float)inner.bottom());
        GL11.glPushMatrix();
        try {
            int whole = (int)Math.floor(this.shownScroll);
            GL11.glTranslatef(0.0F, (float)(whole - this.shownScroll), 0.0F);
            int y = (int)inner.top - whole;
            for (Line line : this.lines) {
                int lineHeight = line.height();
                if (y + lineHeight >= inner.top - 1 && y <= inner.bottom() + 1) {
                    drawLine(font, line, (int)inner.left, (int)inner.right(),
                            y, alpha);
                }
                y += lineHeight;
            }
        } finally {
            GL11.glPopMatrix();
            LostTalesUiClip.end(clipped);
        }
        drawScrollbar(box, inner, alpha);
    }

    private static void addWorldNotice(FontRenderer font, List<Line> lines,
                                       LostTalesQuestDefinition quest,
                                       WorldQuestView view, long ticksLeft,
                                       int width) {
        wrap(font, lines, Kind.TITLE, LostTalesQuestWords.title(quest), width, 0);
        wrap(font, lines, Kind.ASIDE, StatCollector.translateToLocal(
                "gui.losttales.missive_board.world.issuer"), width, 0);
        lines.add(new Line(Kind.RULE, "", 0));
        String body = LostTalesQuestWords.description(quest);
        if (body.length() > 0) {
            wrap(font, lines, Kind.TEXT, body, width, 0);
            lines.add(new Line(Kind.GAP, "", 0));
        }
        lines.add(new Line(Kind.HEADING, StatCollector.translateToLocal(
                "gui.losttales.missive_letter.work"), 0));
        int indent = font.getStringWidth(DASH);
        for (LostTalesQuestObjectiveDefinition objective : WorldQuestRules.objectives(quest)) {
            int goal = WorldQuestRules.goal(objective);
            String line = StatCollector.translateToLocalFormatted(
                    "gui.losttales.quest.world.objective",
                    LostTalesQuestObjectiveTextHelper.describe(objective),
                    Integer.valueOf(Math.min(goal, view.getCount(objective.getId()))),
                    Integer.valueOf(goal));
            List<String> wrapped = split(font, line, Math.max(1, width - indent));
            for (int index = 0; index < wrapped.size(); index++) {
                lines.add(new Line(Kind.TEXT, index == 0
                        ? DASH + wrapped.get(index) : wrapped.get(index),
                        index == 0 ? 0 : indent));
            }
        }
        lines.add(new Line(Kind.GAP, "", 0));
        String reward = LostTalesQuestRewardText.summary(quest.getRewards());
        if (reward.length() > 0) {
            wrap(font, lines, Kind.REWARD, StatCollector.translateToLocalFormatted(
                    "gui.losttales.missive_letter.reward", reward), width, 0);
        }
        String podium = LostTalesQuestRewardText.summary(
                LostTalesQuestRules.podiumRewards(quest));
        if (podium.length() > 0) {
            wrap(font, lines, Kind.REWARD, StatCollector.translateToLocalFormatted(
                    "gui.losttales.quest.world.podium_reward", podium), width, 0);
        }
        wrap(font, lines, Kind.TIME, StatCollector.translateToLocalFormatted(
                "gui.losttales.quest.remaining",
                LostTalesQuestTimeText.shortForm(Math.max(0L, ticksLeft))), width, 0);
    }

    boolean scroll(LostTalesUiHitBox box, int lines) {
        LostTalesUiHitBox inner = inner(box);
        if (lines == 0 || maxScroll(inner) <= 0) {
            return false;
        }
        this.scroll = Math.max(0, Math.min(maxScroll(inner),
                this.scroll + lines * LINE_HEIGHT));
        return true;
    }

    void page(LostTalesUiHitBox box, int direction) {
        LostTalesUiHitBox inner = inner(box);
        int page = Math.max(LINE_HEIGHT, (int)inner.height - LINE_HEIGHT);
        this.scroll = Math.max(0, Math.min(maxScroll(inner),
                this.scroll + (direction < 0 ? -page : page)));
    }

    static boolean fits(LostTalesUiHitBox box) {
        return box.width > WindowLists.SCROLLBAR_ROOM + 2
                && box.height > LINE_HEIGHT;
    }

    static LostTalesUiHitBox inner(LostTalesUiHitBox box) {
        return new LostTalesUiHitBox(Math.floor(box.left),
                Math.floor(box.top),
                Math.max(0.0D, Math.floor(box.width)
                        - WindowLists.SCROLLBAR_ROOM),
                Math.max(0.0D, Math.floor(box.height)));
    }

    private int maxScroll(LostTalesUiHitBox inner) {
        return Math.max(0, this.contentHeight - (int)inner.height);
    }

    private void build(FontRenderer font, LostTalesMissiveData missive,
                       String empty, int width) {
        int rowHeight = MenuWindow.rowHeight();
        if (missive == this.builtFor && width == this.builtWidth
                && rowHeight == this.builtRowHeight
                && (missive != null || String.valueOf(empty).equals(this.builtEmpty))) {
            return;
        }
        this.builtRowHeight = rowHeight;
        boolean sameLetter = missive != null && this.builtFor != null
                && missive.getQuestId().equals(this.builtFor.getQuestId());
        if (!sameLetter && missive != this.builtFor) {
            toTop();
        }
        this.builtFor = missive;
        this.builtEmpty = String.valueOf(empty);
        this.builtWidth = width;
        List<Line> built = new ArrayList<Line>();
        if (missive == null) {
            wrap(font, built, Kind.ASIDE, empty, width, 0);
        } else {
            addLetter(font, built, missive, width);
        }
        this.lines = built;
        int height = 0;
        for (Line line : built) {
            height += line.height();
        }
        this.contentHeight = height;
    }

    private static void addLetter(FontRenderer font, List<Line> lines,
                                  LostTalesMissiveData missive, int width) {
        wrap(font, lines, Kind.TITLE, MissiveWords.title(missive), width, 0);
        String issuer = MissiveWords.issuer(missive);
        if (issuer.length() > 0) {
            wrap(font, lines, Kind.ASIDE, StatCollector.translateToLocalFormatted(
                    "gui.losttales.missive_letter.issuer", issuer),
                    width, 0);
        }
        lines.add(new Line(Kind.RULE, "", 0));
        String body = MissiveWords.journalLine(missive);
        if (body.length() > 0) {
            wrap(font, lines, Kind.TEXT, body, width, 0);
            lines.add(new Line(Kind.GAP, "", 0));
        }
        if (!missive.getObjectives().isEmpty()) {
            lines.add(new Line(Kind.HEADING, StatCollector.translateToLocal(
                    "gui.losttales.missive_letter.work"), 0));
            int indent = font.getStringWidth(DASH);
            for (LostTalesMissiveObjectiveData objective : missive.getObjectives()) {
                List<String> wrapped = split(font,
                        MissiveWords.objective(objective),
                        Math.max(1, width - indent));
                for (int index = 0; index < wrapped.size(); index++) {
                    lines.add(new Line(Kind.TEXT, index == 0
                            ? DASH + wrapped.get(index) : wrapped.get(index),
                            index == 0 ? 0 : indent));
                }
            }
            lines.add(new Line(Kind.GAP, "", 0));
        }
        String reward = LostTalesItemMissiveLetter.buildRewardSummary(missive);
        if (reward.length() > 0) {
            wrap(font, lines, Kind.REWARD, StatCollector.translateToLocalFormatted(
                    "gui.losttales.missive_letter.reward", reward), width, 0);
        }
        if (missive.hasTimeLimit()) {
            wrap(font, lines, Kind.TIME, StatCollector.translateToLocalFormatted(
                    "gui.losttales.missive_letter.time_limit",
                    LostTalesQuestTimeText.shortForm(missive.getTimeLimitTicks())),
                    width, 0);
        }
    }

    private static void wrap(FontRenderer font, List<Line> lines, Kind kind,
                             String text, int width, int indent) {
        for (String line : split(font, text, Math.max(1, width - indent))) {
            lines.add(new Line(kind, line, indent));
        }
    }

    private static List<String> split(FontRenderer font, String text,
                                      int width) {
        List<String> lines = new ArrayList<String>();
        if (text == null || text.length() == 0) {
            return lines;
        }
        for (Object line : font.listFormattedStringToWidth(text, width)) {
            lines.add(String.valueOf(line));
        }
        return lines;
    }

    private static void drawLine(FontRenderer font, Line line, int left,
                                 int right, int y, int alpha) {
        int textTop = y + LostTalesUiInk.centredStart(line.height(),
                LostTalesUiInk.CAP_HEIGHT);
        switch (line.kind) {
            case RULE:
                WindowLists.drawSeparator(left, right, y, alpha);
                return;
            case GAP:
                return;
            case HEADING:
                WindowLists.drawHeading(font, line.text, left, left, right, y,
                        line.height(), false, alpha);
                return;
            default:
                LostTalesUiInk.drawText(font, line.text, left + line.indent,
                        textTop, rgbOf(line.kind), alpha);
        }
    }

    private static int rgbOf(Kind kind) {
        switch (kind) {
            case TITLE:
                return LostTalesColors.rgb(LostTalesColors.PARCHMENT);
            case ASIDE:
                return WindowStyle.asideRgb();
            case REWARD:
                return LostTalesColors.rgb(LostTalesColors.MEADOW_GREEN);
            case TIME:
                return LostTalesColors.rgb(LostTalesColors.SALMON);
            default:
                return LostTalesColors.rgb(LostTalesColors.TEXT);
        }
    }

    static double fadeEdgeTop(LostTalesUiHitBox box) {
        return Math.floor(box.top) - MenuWindow.PADDING_Y;
    }

    static double fadeEdgeBottom(LostTalesUiHitBox box) {
        return Math.floor(box.top) + Math.floor(box.height)
                + MenuWindow.PADDING_Y;
    }

    private void drawScrollbar(LostTalesUiHitBox box, LostTalesUiHitBox inner,
                               int alpha) {
        WindowLists.drawScroll(Math.floor(box.left), fadeEdgeTop(box),
                Math.floor(box.left) + Math.floor(box.width),
                fadeEdgeBottom(box), inner.top, inner.bottom(),
                this.shownScroll, maxScroll(inner), alpha);
    }
}
