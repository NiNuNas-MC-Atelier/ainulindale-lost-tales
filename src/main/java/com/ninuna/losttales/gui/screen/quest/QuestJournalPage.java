package com.ninuna.losttales.gui.screen.quest;

import com.ninuna.losttales.client.chat.ChatInbox;
import com.ninuna.losttales.client.window.PageKeys;
import com.ninuna.losttales.client.window.OptionGlyph;
import com.ninuna.losttales.client.window.PageOption;
import com.ninuna.losttales.client.quest.ClientQuestCatalog;
import com.ninuna.losttales.client.quest.ClientQuestEntry;
import com.ninuna.losttales.client.quest.ClientQuestFellows;
import com.ninuna.losttales.client.quest.LostTalesClientQuestDefinitionStore;
import com.ninuna.losttales.client.quest.LostTalesClientQuestProgressStore;
import com.ninuna.losttales.client.quest.QuestMarks;
import com.ninuna.losttales.quest.player.WaitingReward;
import com.ninuna.losttales.chat.share.ChatShareKind;
import com.ninuna.losttales.chat.share.ChatShareTokenParser;
import com.ninuna.losttales.client.window.BarItem;
import com.ninuna.losttales.client.window.MenuWindow;
import com.ninuna.losttales.client.window.PageContent;
import com.ninuna.losttales.client.window.PageSearch;
import com.ninuna.losttales.client.window.Settings;
import com.ninuna.losttales.client.window.TabIcons;
import com.ninuna.losttales.client.window.ToolStrip;
import com.ninuna.losttales.client.window.WheelStep;
import com.ninuna.losttales.client.window.WindowBar;
import com.ninuna.losttales.client.window.WindowLists;
import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.client.window.WindowScreen;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.gui.style.LostTalesUiClip;
import com.ninuna.losttales.gui.style.LostTalesUiRules;
import com.ninuna.losttales.gui.style.LostTalesUiCutName;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import java.util.HashMap;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.LostTalesQuestActionPacket;
import com.ninuna.losttales.quest.LostTalesQuestDefinition;
import com.ninuna.losttales.quest.LostTalesQuestWords;
import com.ninuna.losttales.quest.LostTalesQuestObjectiveDefinition;
import com.ninuna.losttales.quest.LostTalesQuestObjectiveSelection;
import com.ninuna.losttales.quest.LostTalesQuestObjectiveTextHelper;
import com.ninuna.losttales.quest.LostTalesQuestRules;
import com.ninuna.losttales.quest.LostTalesQuestStageDefinition;
import com.ninuna.losttales.quest.progress.LostTalesQuestHistoryEntry;
import com.ninuna.losttales.quest.progress.LostTalesQuestProgress;
import com.ninuna.losttales.client.motion.Motions;
import com.ninuna.losttales.client.motion.MotionIds;
import com.ninuna.losttales.client.motion.MotionTransition;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;
import com.ninuna.losttales.quest.LostTalesQuestTimeText;
import com.ninuna.losttales.quest.LostTalesQuestRewardText;
import com.ninuna.losttales.quest.LostTalesQuestRewards;
public final class QuestJournalPage extends PageContent {
    public static final String PAGE_ID = "journal";

    private static final int DETAIL_LINE_HEIGHT = 10;
    private static final long DOUBLE_CLICK_TRACK_MS = 350L;
    private static final String FOLDED_SIGN = "+ ";
    private static final String OPEN_SIGN = "- ";
    private static final String TRACKED_MARK = "◆";
    private static final String FELLOW_GAP = " · ";
    private static final ToolStrip.Panel LIST_PANEL = new ToolStrip.Panel(LostTalesUiSheet.QUEST,
            LostTalesUiSheet.QUEST, "gui.losttales.quest.list.show",
            "gui.losttales.quest.list.hide");

    private enum Hovered { NOTHING, CATEGORY, QUEST }

    private static final QuestFilter[] FILTERS = QuestFilter.values();

    private static final String TRACK = "track";
    private static final String SHARE = "share";
    private static final String ABANDON = "abandon";
    private static final String CLEAR = "clear";
    private static final String COLLECT = "collect";
    private static final List<String> COLLECT_LINES = Arrays.asList(
            "chat.losttales.quest.collect.done",
            "chat.losttales.quest.collect.some",
            "chat.losttales.quest.collect.full",
            "chat.losttales.quest.collect.nothing",
            "chat.losttales.quest.collect.not_now");
    private static final int TRACK_KEY = Keyboard.KEY_SPACE;
    private static final List<String> TRACKING_LINES = Arrays.asList(
            "chat.losttales.quest.note.tracking",
            "chat.losttales.quest.note.untracked",
            "chat.losttales.quest.note.untracked_all");

    private final Minecraft mc = Minecraft.getMinecraft();
    private FontRenderer fontRendererObj;
    private int width;
    private int height;
    private double clipX;
    private double clipY;
    private final Set<String> collapsedCategories = new HashSet<String>();
    private Hovered hovered = Hovered.NOTHING;
    private int hoveredIndex = -1;
    private String hoveredCategory = "";
    private List<ClientQuestEntry> visibleQuests;
    private long visibleFrame = -1L;
    private QuestFilter visibleFilter;
    private String visibleQuery = "";
    private long frameCounter;
    private String query = "";
    private boolean listOut = true;
    private Boolean wasWide;
    private final Map<String, MotionTransition> categoryOpen =
            new HashMap<String, MotionTransition>();
    private double listShown;
    private double detailShown;
    private long lastFrameNanos;
    private int selectedQuestIndex;
    private String pendingShow;
    private int listScroll;
    private int detailScroll;
    private QuestFilter filter = QuestFilter.ALL;
    private int lastClickedQuestIndex = -1;
    private long lastQuestClickMs;

    private void takeBox(LostTalesUiHitBox box, double clipX, double clipY) {
        this.width = (int)Math.floor(box.width);
        this.height = (int)Math.floor(box.height);
        this.clipX = clipX;
        this.clipY = clipY;
        if (this.fontRendererObj == null) {
            this.fontRendererObj = this.mc.fontRenderer;
            LostTalesClientQuestDefinitionStore.ensureLoaded(
                    this.mc.getResourceManager());
            clampSelectionAndScroll();
            ensureSelectedQuestVisible();
        }
    }

    @Override
    public void draw(Minecraft minecraft, LostTalesUiHitBox box, double clipX,
                     double clipY, double pointerX, double pointerY,
                     float partialTicks, int alpha) {
        takeBox(box, clipX, clipY);
        int mouseX = pageX(box, pointerX);
        int mouseY = pageY(box, pointerY);
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef((float)box.left, (float)box.top, 0.0F);
            drawPage(minecraft, mouseX, mouseY, alpha);
        } finally {
            GL11.glPopMatrix();
        }
    }

    private static int pageX(LostTalesUiHitBox box, double x) {
        return Double.isNaN(x) ? Integer.MIN_VALUE / 2
                : (int)Math.floor(x - box.left);
    }

    private static int pageY(LostTalesUiHitBox box, double y) {
        return Double.isNaN(y) ? Integer.MIN_VALUE / 2
                : (int)Math.floor(y - box.top);
    }

    private void drawPage(Minecraft minecraft, int mouseX, int mouseY,
                          int alpha) {
        boolean wide = this.width >= QuestJournalLayout.MIN_SPLIT_WIDTH;
        if (this.wasWide == null || wide != this.wasWide.booleanValue()) {
            this.listOut = wide;
        }
        this.wasWide = Boolean.valueOf(wide);
        advanceMotion();
        clampSelectionAndScroll();
        showPending();
        QuestJournalLayout layout = layout();
        this.hovered = hoverAt(layout, mouseX, mouseY);

        List<ClientQuestEntry> quests = getVisibleQuests();
        drawDivider(layout, alpha);
        drawQuestList(minecraft, quests, layout, alpha);
        drawQuestDetails(quests, layout, alpha);
    }

    private void advanceMotion() {
        this.frameCounter++;
        long now = System.nanoTime();
        double elapsed = this.lastFrameNanos == 0L ? 0.0D
                : (now - this.lastFrameNanos) / 1000000000.0D;
        this.lastFrameNanos = now;
        String glide = MotionIds.SCREEN_JOURNAL_SCROLL;
        this.listShown = Motions.followTravel(glide, this.listShown,
                this.listScroll, elapsed);
        this.detailShown = Motions.followTravel(glide, this.detailShown,
                this.detailScroll, elapsed);
    }

    private static int rowHeight() {
        return MenuWindow.rowHeight();
    }

    private float categoryOpenShare(String category) {
        MotionTransition transition = this.categoryOpen.get(category);
        if (transition == null) {
            transition = new MotionTransition(MotionIds.SCREEN_JOURNAL_FOLD,
                    true);
            transition.settle(!this.collapsedCategories.contains(category));
            this.categoryOpen.put(category, transition);
        }
        return transition.advance(System.nanoTime(),
                !this.collapsedCategories.contains(category));
    }

    private QuestJournalLayout layout() {
        return new QuestJournalLayout(this.width, this.height,
                this.listOut);
    }

    @Override
    public int tone() {
        return LostTalesColors.rgb(LostTalesColors.TAN);
    }

    @Override
    public boolean answersLine(String key) {
        return TRACKING_LINES.contains(key) || COLLECT_LINES.contains(key);
    }

    @Override
    public void answerLine(String key, String words) {
        sayDone(words);
    }

    @Override
    public ToolStrip.Panel panel() {
        return LIST_PANEL;
    }

    @Override
    public boolean isPanelOut() {
        return this.listOut;
    }

    @Override
    public void togglePanel() {
        this.listOut = !this.listOut;
    }

    @Override
    public void resetPanel() {
        this.listOut = true;
    }

    @Override
    public Settings.Place settingsPlace() {
        return Settings.Place.QUESTS;
    }

    @Override
    public List<PageOption> options() {
        List<PageOption> options = new ArrayList<PageOption>(FILTERS.length);
        for (QuestFilter each : FILTERS) {
            options.add(PageOption.choice(each.name(),
                    translate(each.labelKey), each == this.filter, each.glyph)
                    .inGroup("filters", "gui.losttales.quest.menu.show"));
        }
        options.add(ChatInbox.option(ChatInbox.Kind.QUEST_NEWS).inGroup("inbox", ""));
        return options;
    }

    @Override
    public boolean takeOption(String id) {
        for (QuestFilter each : FILTERS) {
            if (each.name().equals(id)) {
                setFilter(each);
            }
        }
        return true;
    }

    @Override
    public List<PageKeys.Area> keyAreas() {
        return PageKeys.pageArea("gui.losttales.page.journal",
                PageKeys.pageKey(PAGE_ID, "track",
                        Keyboard.KEY_SPACE, PageKeys.OR, Keyboard.KEY_RETURN,
                        PageKeys.OR, PageKeys.DOUBLE_CLICK),
                PageKeys.pageKey(PAGE_ID, "filter", Keyboard.KEY_F),
                PageKeys.pageKey(PAGE_ID, "pick",
                        Keyboard.KEY_UP, PageKeys.OR, Keyboard.KEY_DOWN),
                PageKeys.pageKey(PAGE_ID, "scroll",
                        Keyboard.KEY_PRIOR, PageKeys.OR, Keyboard.KEY_NEXT),
                PageKeys.pageKey(PAGE_ID, "ends",
                        Keyboard.KEY_HOME, PageKeys.OR, Keyboard.KEY_END),
                PageKeys.pageKey(PAGE_ID, "fold", PageKeys.CLICK),
                PageKeys.pageKey(PAGE_ID, "wheel", PageKeys.WHEEL));
    }

    @Override
    public String searchPrompt() {
        return translate(this.filter.promptKey);
    }

    @Override
    public void search(String words) {
        String typed = words == null ? "" : words.trim();
        if (typed.equals(this.query)) {
            return;
        }
        this.query = typed;
        this.selectedQuestIndex = 0;
        this.listScroll = 0;
        this.detailScroll = 0;
        if (typed.length() > 0) {
            this.listOut = true;
        }
        if (this.fontRendererObj != null) {
            clampSelectionAndScroll();
        }
    }

    @Override
    public int found() {
        return this.query.length() == 0 ? -1 : getVisibleQuests().size();
    }

    @Override
    public boolean searchKey(int keyCode) {
        if (keyCode == Keyboard.KEY_UP) {
            setSelectedQuestIndex(this.selectedQuestIndex - 1);
            return true;
        }
        if (keyCode == Keyboard.KEY_DOWN) {
            setSelectedQuestIndex(this.selectedQuestIndex + 1);
            return true;
        }
        if (keyCode == Keyboard.KEY_RETURN
                || keyCode == Keyboard.KEY_NUMPADENTER) {
            if (!layout().isWide()) {
                this.listOut = false;
            }
            return true;
        }
        return false;
    }

    @Override
    public String findHeading() {
        return "gui.losttales.quest.find";
    }

    @Override
    public List<MenuWindow.Entry> find(String words) {
        PageSearch search = PageSearch.of(words);
        List<MenuWindow.Entry> found = new ArrayList<MenuWindow.Entry>();
        for (ClientQuestEntry quest : ClientQuestCatalog.getEntries(this.mc)) {
            if (search.matches(quest.getTitle(), quest.getCategory())) {
                found.add(new MenuWindow.Entry(quest.getReference(),
                        quest.getTitle()).withValue(statusWord(quest)));
            }
        }
        return found;
    }

    @Override
    public void show(String reference) {
        this.pendingShow = reference;
    }

    private void showPending() {
        String reference = this.pendingShow;
        this.pendingShow = null;
        if (reference == null) {
            return;
        }
        if (indexOfQuest(reference) < 0) {
            setFilter(QuestFilter.ALL);
        }
        int index = indexOfQuest(reference);
        if (index < 0) {
            return;
        }
        if (!layout().isWide()) {
            this.listOut = false;
        }
        setSelectedQuestIndex(index);
    }

    private int indexOfQuest(String reference) {
        List<ClientQuestEntry> quests = getVisibleQuests();
        for (int index = 0; index < quests.size(); index++) {
            if (reference.equals(quests.get(index).getReference())) {
                return index;
            }
        }
        return -1;
    }

    private static String statusWord(ClientQuestEntry quest) {
        if (quest.isRumour()) {
            return translate("gui.losttales.quest.status.rumour");
        }
        if (quest.isFailed()) {
            return translate("gui.losttales.quest.status.failed");
        }
        if (quest.isAbandoned()) {
            return translate("gui.losttales.quest.status.abandoned");
        }
        if (quest.isCompleted()) {
            return translate("gui.losttales.quest.status.completed");
        }
        return translate("gui.losttales.quest.status.active");
    }

    private static String translate(String key) {
        return StatCollector.translateToLocal(key);
    }

    private static String translate(String key, Object... args) {
        return StatCollector.translateToLocalFormatted(key, args);
    }

    private static void drawDivider(QuestJournalLayout layout, int alpha) {
        LostTalesUiHitBox divider = layout.divider();
        if (divider.width <= 0.0D || divider.height <= 0.0D) {
            return;
        }
        LostTalesUiRules.drawStandingRule((float)divider.left,
                (float)divider.right(), (float)divider.top,
                (float)divider.bottom(), alpha);
    }

    private void drawQuestList(Minecraft minecraft,
                               List<ClientQuestEntry> quests,
                               QuestJournalLayout layout, int alpha) {
        LostTalesUiHitBox list = layout.list();
        if (list.width <= 0.0D || list.height <= 0.0D) {
            return;
        }
        List<QuestListRow> rows = buildQuestListRows(quests);
        int maxScroll = Math.max(0, getRowsHeight(rows) - (int)list.height);
        this.listScroll = clamp(this.listScroll, 0, maxScroll);
        int bandTop = (int)list.top;
        int bandBottom = (int)list.bottom();
        int surfaceAlpha = WindowLists.pageSurfaceAlpha(minecraft, alpha);
        int y = listTop(list);
        for (QuestListRow row : rows) {
            int litTop = Math.max(bandTop, y);
            int litBottom = Math.min(bandBottom, y + row.height);
            if (litBottom > litTop && isLit(row)) {
                WindowLists.drawLitRow(0.0D, this.width, list.left, litTop,
                        list.right(), litBottom, surfaceAlpha);
            }
            y += row.height;
        }

        boolean cut = beginCut((int)list.left, bandTop, (int)list.width,
                bandBottom - bandTop);
        try {
            y = listTop(list);
            for (QuestListRow row : rows) {
                if (cut && y + row.height > bandTop && y < bandBottom) {
                    if (row.category) {
                        drawCategoryRow(row.label, layout, y, alpha);
                    } else if (row.quest != null) {
                        drawQuestRow(row, layout, y, alpha);
                    }
                }
                y += row.height;
            }
        } finally {
            endCut(cut);
        }
        WindowLists.drawScroll(list.left, 0.0D, list.right(), this.height,
                list.top, list.bottom(), this.listShown, maxScroll, alpha);

        if (rows.isEmpty()) {
            drawEmptyList(layout, alpha);
        }
    }

    private int listTop(LostTalesUiHitBox list) {
        return (int)list.top - (int)Math.round(this.listShown);
    }

    private boolean isLit(QuestListRow row) {
        if (row.category) {
            return this.hovered == Hovered.CATEGORY
                    && row.label.equals(this.hoveredCategory);
        }
        return row.questIndex == this.selectedQuestIndex
                || (this.hovered == Hovered.QUEST
                        && this.hoveredIndex == row.questIndex);
    }

    private void drawEmptyList(QuestJournalLayout layout, int alpha) {
        LostTalesUiHitBox rows = layout.listRows();
        FontRenderer font = this.fontRendererObj;
        boolean loaded = !LostTalesClientQuestDefinitionStore.getQuests().isEmpty();
        int left = (int)rows.left;
        int width = (int)rows.width;
        LostTalesUiCutName.drawText(font,
                translate("gui.losttales.quest.empty.title"), left,
                (int)rows.top + LostTalesUiInk.centredStart(rowHeight(),
                        LostTalesUiInk.CAP_HEIGHT),
                width, WindowStyle.asideRgb(), alpha);
        List<String> lines = font.listFormattedStringToWidth(translate(loaded
                        ? "gui.losttales.quest.empty.body"
                        : "gui.losttales.quest.empty.definitions"),
                Math.max(1, width));
        int y = (int)rows.top + rowHeight();
        for (String line : lines) {
            if (y + DETAIL_LINE_HEIGHT > rows.bottom()) {
                break;
            }
            LostTalesUiInk.drawText(font, line, left, y
                            + LostTalesUiInk.centredStart(DETAIL_LINE_HEIGHT,
                                    LostTalesUiInk.CAP_HEIGHT),
                    WindowStyle.asideRgb(), alpha);
            y += DETAIL_LINE_HEIGHT;
        }
    }

    private void drawCategoryRow(String label, QuestJournalLayout layout,
                                 int y, int alpha) {
        LostTalesUiHitBox rows = layout.listRows();
        boolean lit = this.hovered == Hovered.CATEGORY
                && label.equals(this.hoveredCategory);
        String sign = this.collapsedCategories.contains(label)
                ? FOLDED_SIGN : OPEN_SIGN;
        WindowLists.drawHeading(this.fontRendererObj,
                sign + categoryName(label), (int)rows.left, (int)rows.left,
                (int)rows.right(), (int)rows.right(), y, rowHeight(), lit,
                alpha, this, label, lit);
    }

    private void drawQuestRow(QuestListRow row, QuestJournalLayout layout,
                              int y, int alpha) {
        LostTalesUiHitBox list = layout.list();
        int top = Math.max((int)list.top, y);
        int bottom = Math.min((int)list.bottom(), y + row.height);
        if (bottom <= top) {
            return;
        }
        boolean cut = row.height < rowHeight()
                && beginCut((int)list.left, top, (int)list.width,
                        bottom - top);
        try {
            ClientQuestEntry quest = row.quest;
            FontRenderer font = this.fontRendererObj;
            LostTalesUiHitBox rows = layout.listRows();
            int left = (int)rows.left;
            int right = (int)rows.right();
            int textTop = y + LostTalesUiInk.centredStart(row.height,
                    LostTalesUiInk.CAP_HEIGHT);
            String glyph = stateGlyph(quest);
            LostTalesUiInk.drawText(font, glyph, left
                            + LostTalesUiInk.centredStart(TabIcons.SIZE,
                                    inkWidth(glyph)), textTop,
                    LostTalesColors.rgb(glyphRgb(quest)), alpha);
            int titleX = left + TabIcons.SLOT + TabIcons.GAP;
            int titleRight = right;
            if (quest.isTracked()) {
                int markX = right - inkWidth(TRACKED_MARK);
                LostTalesUiInk.drawText(font, TRACKED_MARK, markX, textTop,
                        LostTalesColors.rgb(LostTalesColors.GOLD), alpha);
                titleRight = markX - TabIcons.GAP;
            }
            LostTalesUiCutName.drawText(font, quest.getTitle(), titleX,
                    textTop, titleRight - titleX,
                    LostTalesColors.rgb(questRgb(quest,
                            row.questIndex == this.selectedQuestIndex)),
                    alpha, this, Integer.valueOf(row.questIndex),
                    this.hovered == Hovered.QUEST
                            && this.hoveredIndex == row.questIndex);
        } finally {
            endCut(cut);
        }
    }

    private int inkWidth(String text) {
        return Math.max(0, this.fontRendererObj.getStringWidth(text) - 1);
    }

    private static String stateGlyph(ClientQuestEntry quest) {
        if (quest.isRumour()) {
            return QuestMarks.AHEAD;
        }
        if (quest.isCompleted()) {
            return QuestMarks.DONE;
        }
        if (quest.isFailed() || quest.isAbandoned()) {
            return QuestMarks.ENDED;
        }
        return QuestMarks.OPEN;
    }

    private static int glyphRgb(ClientQuestEntry quest) {
        if (quest.isRumour()) {
            return LostTalesColors.TEXT_DIM;
        }
        if (quest.isCompleted()) {
            return LostTalesColors.GREEN;
        }
        if (quest.isFailed()) {
            return LostTalesColors.RED;
        }
        if (quest.isAbandoned()) {
            return LostTalesColors.GOLD;
        }
        return LostTalesColors.TEXT;
    }

    private static int questRgb(ClientQuestEntry quest, boolean selected) {
        if (quest.isFailed()) {
            return LostTalesColors.RED;
        }
        if (quest.isAbandoned()) {
            return LostTalesColors.GOLD;
        }
        if (quest.isCompleted()) {
            return LostTalesColors.TEXT_DIM;
        }
        return selected ? LostTalesColors.TEXT_BRIGHT : LostTalesColors.TEXT;
    }

    private static String categoryName(String category) {
        return ClientQuestCatalog.categoryName(category);
    }

    private static int clamp(int value, int least, int most) {
        return value < least ? least : value > most ? most : value;
    }

    private void drawQuestDetails(List<ClientQuestEntry> quests,
                                  QuestJournalLayout layout, int alpha) {
        LostTalesUiHitBox area = layout.detail();
        LostTalesUiHitBox rows = layout.detailRows();
        if (area.width <= 0.0D || area.height <= 0.0D) {
            return;
        }
        if (quests.isEmpty()) {
            LostTalesUiInk.beginContent();
            drawWrappedText(translate("gui.losttales.quest.empty.detail"),
                    (int)rows.left, (int)rows.top + MenuWindow.PADDING_Y
                            + MenuWindow.NOTE_PADDING, (int)rows.width,
                    WindowStyle.asideRgb(), (int)rows.height
                            - 2 * (MenuWindow.PADDING_Y + MenuWindow.NOTE_PADDING),
                    alpha);
            this.detailScroll = 0;
            return;
        }

        List<DetailLine> lines = buildDetailLines(
                quests.get(this.selectedQuestIndex), (int)rows.width);
        int maxScroll = Math.max(0, detailHeight(lines) - (int)area.height);
        this.detailScroll = clamp(this.detailScroll, 0, maxScroll);

        boolean cut = beginCut((int)area.left, (int)area.top,
                (int)area.width, (int)area.height);
        try {
            if (cut) {
                LostTalesUiInk.beginContent();
                double y = area.top - this.detailShown;
                for (DetailLine line : lines) {
                    if (y + line.height() >= area.top
                            && y <= area.bottom()) {
                        drawDetailLine(line, rows, (int)Math.round(y),
                                alpha);
                    }
                    y += line.height();
                }
            }
        } finally {
            endCut(cut);
        }
        WindowLists.drawScroll(area.left, 0.0D, area.right(), this.height,
                area.top, area.bottom(), this.detailShown, maxScroll, alpha);
    }

    private void drawDetailLine(DetailLine line, LostTalesUiHitBox rows, int y,
                                int alpha) {
        int left = (int)rows.left;
        int right = (int)rows.right();
        if (line.heading) {
            WindowLists.drawHeading(this.fontRendererObj, line.text, left, left,
                    right, y, line.height(), line.title, alpha);
            return;
        }
        int textTop = y + LostTalesUiInk.centredStart(DETAIL_LINE_HEIGHT,
                LostTalesUiInk.CAP_HEIGHT);
        if (line.fellows != null) {
            drawFellowLine(line, left, textTop, alpha);
            return;
        }
        if (line.objective) {
            LostTalesUiInk.drawText(this.fontRendererObj,
                    line.complete ? QuestMarks.DONE : line.active
                            ? QuestMarks.OPEN : QuestMarks.AHEAD,
                    left + line.indent, textTop,
                    LostTalesColors.rgb(line.complete ? LostTalesColors.GREEN
                            : line.active ? LostTalesColors.GOLD
                            : LostTalesColors.TEXT_DIM), alpha);
            LostTalesUiInk.drawText(this.fontRendererObj, line.text,
                    left + line.indent + 10, textTop, line.color, alpha);
            return;
        }
        LostTalesUiInk.drawText(this.fontRendererObj, line.text,
                left + line.indent, textTop, line.color, alpha);
    }

    private static int detailHeight(List<DetailLine> lines) {
        int height = 0;
        for (DetailLine line : lines) {
            height += line.height();
        }
        return height;
    }

    // Every action is always there, greyed with a reason when it can't be taken. A world quest
    // belongs to the whole server and takes none. Collect shows only while rewards wait.
    @Override
    public List<BarItem> barItems() {
        ClientQuestEntry quest = getSelectedQuest();
        List<BarItem> items = new ArrayList<BarItem>(4);
        String track = translate(quest != null && quest.isTracked()
                ? "gui.losttales.quest.action.untrack"
                : "gui.losttales.quest.action.track");
        items.add(runningOnly(BarItem.button(TRACK, track,
                        new ItemStack(Items.compass))
                .tip(WindowBar.withKey(track, TRACK_KEY)), quest,
                "gui.losttales.quest.action.why.track",
                "gui.losttales.quest.action.why.world_track"));
        String share = translate("gui.losttales.quest.action.share");
        items.add(runningOnly(BarItem.button(SHARE, share,
                        LostTalesUiSheet.SEND, LostTalesUiSheet.SEND_HOVER)
                .tip(share), quest, "gui.losttales.quest.action.why.share",
                "gui.losttales.quest.action.why.world_share"));
        if (quest != null && !LostTalesClientQuestProgressStore
                .getWaitingRewards(quest.getReference()).isEmpty()) {
            String collect = translate("gui.losttales.quest.action.collect");
            items.add(BarItem.button(COLLECT, collect,
                    new ItemStack(Blocks.chest)).tip(collect));
        }
        if (clears(quest)) {
            String clear = translate("gui.losttales.quest.action.clear");
            items.add(BarItem.button(CLEAR, clear, LostTalesUiSheet.CLOSE,
                    LostTalesUiSheet.CLOSE_HOVER).tip(clear).ending());
        } else {
            String abandon = translate("gui.losttales.quest.action.abandon");
            items.add(runningOnly(BarItem.button(ABANDON, abandon,
                            LostTalesUiSheet.CLOSE, LostTalesUiSheet.CLOSE_HOVER)
                    .tip(abandon).ending(), quest,
                    "gui.losttales.quest.action.why.abandon",
                    "gui.losttales.quest.action.why.world_abandon"));
        }
        return items;
    }

    private static BarItem runningOnly(BarItem item, ClientQuestEntry quest,
                                       String whyKey, String worldWhyKey) {
        if (quest == null) {
            return item.unavailable(translate(
                    "gui.losttales.quest.action.why.none"));
        }
        if (quest.getSource() == ClientQuestEntry.Source.WORLD) {
            return item.unavailable(translate(worldWhyKey));
        }
        return quest.isActive() ? item : item.unavailable(translate(whyKey));
    }

    // A Lost Tales quest's History decides whether it can be taken again, so it stays.
    private static boolean clears(ClientQuestEntry quest) {
        return quest != null && quest.getSource() == ClientQuestEntry.Source.LOTR
                && (quest.isCompleted() || quest.isFailed());
    }

    @Override
    public void barPressed(String id, int offer) {
        final ClientQuestEntry quest = getSelectedQuest();
        if (quest == null) {
            return;
        }
        if (TRACK.equals(id)) {
            toggleSelectedQuestTracking(quest);
        } else if (SHARE.equals(id)) {
            WindowScreen screen = WindowScreen.current();
            if (screen != null) {
                screen.insertIntoInput(ChatShareTokenParser.buildToken(
                        ChatShareKind.QUEST, quest.getTitle(), 1));
            }
        } else if (ABANDON.equals(id) || CLEAR.equals(id)) {
            ask(quest, CLEAR.equals(id));
        } else if (COLLECT.equals(id)) {
            LostTalesNetworkHandler.CHANNEL.sendToServer(new LostTalesQuestActionPacket(
                    LostTalesQuestActionPacket.ACTION_COLLECT, quest.getReference()));
        }
    }

    // Acts on the quest asked about, whatever is open by then.
    private void ask(final ClientQuestEntry quest, final boolean clear) {
        WindowScreen screen = WindowScreen.current();
        if (screen == null) {
            return;
        }
        String kind = clear ? "clear" : "abandon";
        screen.ask(tab(),
                translate("gui.losttales.quest.ask." + kind + ".title"),
                translate("gui.losttales.quest.ask." + kind + ".detail",
                        quest.getTitle()),
                translate("gui.losttales.quest.action." + kind),
                new Runnable() {
                    @Override
                    public void run() {
                        LostTalesNetworkHandler.CHANNEL.sendToServer(
                                new LostTalesQuestActionPacket(clear
                                        ? LostTalesQuestActionPacket.ACTION_CLEAR
                                        : LostTalesQuestActionPacket.ACTION_ABANDON,
                                        quest.getReference()));
                    }
                });
    }

    private Hovered hoverAt(QuestJournalLayout layout, int mouseX,
                            int mouseY) {
        this.hoveredIndex = -1;
        this.hoveredCategory = "";
        return questRowHover(layout, mouseX, mouseY);
    }

    private Hovered questRowHover(QuestJournalLayout layout, int mouseX,
                                  int mouseY) {
        QuestListRow row = rowAt(buildQuestListRows(getVisibleQuests()),
                layout, mouseX, mouseY);
        if (row == null) {
            return Hovered.NOTHING;
        }
        if (row.category) {
            this.hoveredCategory = row.label;
            return Hovered.CATEGORY;
        }
        this.hoveredIndex = row.questIndex;
        return Hovered.QUEST;
    }

    private List<DetailLine> buildDetailLines(ClientQuestEntry entry,
            int width) {
        LostTalesQuestDefinition quest = entry == null
                ? null : entry.getLostTalesDefinition();
        if (quest == null) {
            return buildExternalDetailLines(entry, width);
        }
        List<DetailLine> lines = new ArrayList<DetailLine>();
        LostTalesQuestProgress progress = entry.getLostTalesProgress();
        boolean completed = entry.isCompleted();
        boolean failed = entry.isFailed();
        boolean abandoned = entry.isAbandoned();
        boolean tracked = entry.isTracked();

        addTitleHeader(lines, LostTalesQuestWords.title(quest), width);
        addQuestStatusLines(lines, quest, progress, completed, failed,
                abandoned, tracked, width);
        addHistoryLines(lines, quest, entry.getHistoryEntry(), progress != null,
                width);
        addBlankLine(lines);

        for (String paragraph : getJournalTale(quest, progress,
                entry.getHistoryEntry(), completed)) {
            addWrappedLines(lines, paragraph, completed
                    ? WindowStyle.asideRgb() : LostTalesUiInk.IVORY, 8,
                    width - 16);
            addBlankLine(lines);
        }

        addStageSummary(lines, quest, progress, completed,
                entry.getHistoryEntry(), width);
        addRewardSummary(lines, quest, width);
        addWaitingRewards(lines, entry.getReference(), width);

        return lines;
    }

    private List<DetailLine> buildExternalDetailLines(
            ClientQuestEntry quest, int width) {
        List<DetailLine> lines = new ArrayList<DetailLine>();
        if (quest == null) {
            return lines;
        }
        addTitleHeader(lines, quest.getTitle(), width);
        String status = statusWord(quest);
        String tracking = translate(quest.isTracked()
                ? "gui.losttales.quest.status.tracked"
                : "gui.losttales.quest.status.untracked");
        String stage = quest.getStageCount() > 1
                ? " \u00b7 " + translate("gui.losttales.quest.stage",
                        String.valueOf(quest.getStageNumber()),
                        String.valueOf(quest.getStageCount())) : "";
        addWrappedLines(lines, status + " \u00b7 " + tracking
                + stage, quest.isFailed() ? LostTalesColors.rgb(LostTalesColors.RED)
                        : quest.isAbandoned() ? LostTalesColors.rgb(LostTalesColors.GOLD)
                        : WindowStyle.asideRgb(),
                8, width - 16);
        if (quest.getSubtitle().length() > 0) {
            addWrappedLines(lines, quest.getSubtitle(),
                    LostTalesColors.rgb(LostTalesColors.GOLD), 8, width - 16);
        }
        addBlankLine(lines);
        addWrappedLines(lines, quest.getJournalText(),
                quest.isCompleted() ? WindowStyle.asideRgb()
                        : LostTalesUiInk.IVORY,
                8, width - 16);
        if (quest.isRumour()) {
            return lines;
        }
        addSectionTitle(lines, translate("gui.losttales.quest.section.objectives"));
        for (ClientQuestEntry.Objective objective : quest.getObjectives()) {
            int color = objective.isComplete()
                    ? LostTalesColors.rgb(LostTalesColors.GREEN)
                    : LostTalesUiInk.IVORY;
            addObjectiveWrappedLines(lines, objective.getText(), color,
                    12, width - 16, objective.isComplete(),
                    quest.isActive() && !objective.isComplete());
        }
        if (!quest.getPodium().isEmpty()) {
            addSectionTitle(lines, translate("gui.losttales.quest.section.podium"));
            for (String place : quest.getPodium()) {
                addWrappedLines(lines, place, LostTalesUiInk.IVORY, 16, width - 16);
            }
            addBlankLine(lines);
        }
        if (!quest.getRewards().isEmpty()) {
            addSectionTitle(lines, translate("gui.losttales.quest.section.rewards"));
            for (String reward : quest.getRewards()) {
                addWrappedLines(lines, reward, WindowStyle.asideRgb(),
                        16, width - 16);
            }
            addBlankLine(lines);
        }
        addWaitingRewards(lines, quest.getReference(), width);
        return lines;
    }

    private void addTitleHeader(List<DetailLine> lines, String title, int width) {
        DetailLine line = new DetailLine(title, LostTalesUiInk.IVORY, 0);
        line.heading = true;
        line.title = true;
        lines.add(line);
    }

    private List<String> getJournalTale(LostTalesQuestDefinition quest,
            LostTalesQuestProgress progress, LostTalesQuestHistoryEntry history,
            boolean completed) {
        List<String> path = progress != null ? progress.getStagePath()
                : history != null ? history.getStagePath()
                : Collections.<String>emptyList();
        List<String> tale = LostTalesQuestWords.journalParagraphs(quest, path,
                completed);
        if (tale.isEmpty()) {
            String description = LostTalesQuestWords.description(quest);
            tale.add(description == null || description.length() == 0
                    ? translate("gui.losttales.quest.log.none") : description);
        }
        return tale;
    }

    private void addStageSummary(List<DetailLine> lines,
            LostTalesQuestDefinition quest, LostTalesQuestProgress progress,
            boolean completed, LostTalesQuestHistoryEntry history,
            int width) {
        addSectionTitle(lines, translate("gui.losttales.quest.section.objectives"));
        if (quest.getStages().isEmpty()) {
            addWrappedLines(lines, translate("gui.losttales.quest.objectives.none"), WindowStyle.asideRgb(), 16, width - 16);
            return;
        }

        int currentStageIndex = getCurrentStageIndex(progress, completed, quest);
        boolean addedAny = false;
        List<String> path = progress != null ? progress.getStagePath()
                : history != null ? history.getStagePath()
                : Collections.<String>emptyList();
        for (int i = 0; i < quest.getStages().size(); i++) {
            LostTalesQuestStageDefinition stage = quest.getStages().get(i);
            if (!path.isEmpty() && !path.contains(stage.getId())) {
                continue;
            }
            boolean stageComplete = completed || i < currentStageIndex;
            boolean current = progress != null && i == currentStageIndex && !completed;
            if (!completed && !stageComplete && !current) {
                continue;
            }

            for (LostTalesQuestObjectiveDefinition objective : stage.getObjectives()) {
                boolean lingeringOptional = !completed && i < currentStageIndex
                        && objective.isOptional();
                boolean objectiveActive = current || lingeringOptional;
                boolean recordedOptionalComplete = completed
                        && objective.isOptional() && history != null
                        && history.isOptionalObjectiveCompleted(
                        objective.getId());
                boolean implicitlyComplete = (stageComplete || completed)
                        && !objective.isOptional();
                boolean objectiveComplete = isObjectiveComplete(progress,
                        objective, objectiveActive,
                        implicitlyComplete || recordedOptionalComplete);
                int objectiveColor = completed
                        ? WindowStyle.asideRgb()
                        : objectiveComplete ? LostTalesColors.rgb(LostTalesColors.GREEN)
                        : objectiveActive ? LostTalesUiInk.IVORY
                        : WindowStyle.asideRgb();
                String line = buildObjectiveLine(progress, objective,
                        objectiveActive,
                        implicitlyComplete || recordedOptionalComplete);
                addObjectiveWrappedLines(lines, line, objectiveColor, 12,
                        width - 16, objectiveComplete,
                        objectiveActive && !objectiveComplete);
                if (current) {
                    addFellowLines(lines, ClientQuestFellows.partsFor(
                            quest.getId(), objective.getId(),
                            getObjectiveTargetCount(objective),
                            LostTalesQuestRules.sharesWithFellowship(quest, objective)),
                            20, width - 16);
                }
                addedAny = true;
            }
        }

        if (progress != null && (progress.isReturning() || progress.isChoosing())) {
            addObjectiveWrappedLines(lines, progress.isChoosing()
                    ? LostTalesQuestWords.chooseLine(quest, progress)
                    : LostTalesQuestWords.returnLine(quest, progress),
                    LostTalesUiInk.IVORY, 12, width - 16, false, true);
            addedAny = true;
        }
        if (!addedAny && !completed) {
            addWrappedLines(lines, translate("gui.losttales.quest.objective.none"), WindowStyle.asideRgb(), 16, width - 16);
        }
        if (completed) {
            addWrappedLines(lines, translate("gui.losttales.quest.status.completed"), WindowStyle.asideRgb(), 16, width - 16);
        }
        addBlankLine(lines);
    }

    private void addWaitingRewards(List<DetailLine> lines, String questId,
                                   int width) {
        List<WaitingReward> waiting =
                LostTalesClientQuestProgressStore.getWaitingRewards(questId);
        if (waiting.isEmpty()) {
            return;
        }
        addSectionTitle(lines, translate("gui.losttales.quest.section.waiting"));
        addWrappedLines(lines, translate("gui.losttales.quest.waiting.note"),
                WindowStyle.asideRgb(), 8, width - 16);
        for (WaitingReward reward : waiting) {
            addWrappedLines(lines, LostTalesQuestRewardText.waitingPhrase(reward),
                    LostTalesUiInk.IVORY, 16, width - 16);
        }
        addBlankLine(lines);
    }

    private void addRewardSummary(List<DetailLine> lines, LostTalesQuestDefinition quest, int width) {
        if (LostTalesQuestRewards.withOptionals(quest).isEmpty()) {
            return;
        }
        addSectionTitle(lines, translate("gui.losttales.quest.section.rewards"));
        for (String rewardLine : buildRewardLines(quest)) {
            addWrappedLines(lines, rewardLine, WindowStyle.asideRgb(), 16, width - 16);
        }
        addBlankLine(lines);
    }

    private void addQuestStatusLines(List<DetailLine> lines, LostTalesQuestDefinition quest, LostTalesQuestProgress progress, boolean completed, boolean failed, boolean abandoned, boolean tracked, int width) {
        String status = translate(failed ? "gui.losttales.quest.status.failed"
                : abandoned ? "gui.losttales.quest.status.abandoned"
                : completed ? "gui.losttales.quest.status.completed"
                : "gui.losttales.quest.status.active");
        String tracking = translate(tracked
                ? "gui.losttales.quest.status.tracked"
                : "gui.losttales.quest.status.untracked");
        int stageIndex = LostTalesQuestObjectiveSelection.getCurrentStageIndex(
                quest, progress);
        String stageText = stageIndex < 0 ? "" : " \u00b7 "
                + translate("gui.losttales.quest.stage",
                        String.valueOf(stageIndex + 1),
                        String.valueOf(Math.max(1, quest.getStages().size())));
        int color = failed ? LostTalesColors.rgb(LostTalesColors.RED)
                : abandoned ? LostTalesColors.rgb(LostTalesColors.GOLD)
                : WindowStyle.asideRgb();
        addWrappedLines(lines, status + " \u00b7 " + tracking + stageText,
                color, 8, width - 16);
        if (progress != null && progress.hasTimeLimit() && this.mc != null && this.mc.theWorld != null) {
            long left = progress.getRemainingTicks(this.mc.theWorld.getTotalWorldTime());
            addWrappedLines(lines, translate("gui.losttales.quest.remaining",
                    left > 0L ? LostTalesQuestTimeText.shortForm(left)
                            : translate("gui.losttales.quest.expired")),
                    left > 0L ? LostTalesColors.rgb(LostTalesColors.GOLD) : LostTalesColors.rgb(LostTalesColors.RED),
                    8, width - 16);
        }
    }

    private void addHistoryLines(List<DetailLine> lines,
            LostTalesQuestDefinition quest, LostTalesQuestHistoryEntry history,
            boolean running, int width) {
        if (history == null) {
            return;
        }
        int completions = history.getCompletions();
        String count = completions == 0 ? ""
                : completions == 1 ? translate("gui.losttales.quest.completions.one")
                : translate("gui.losttales.quest.completions.many",
                        String.valueOf(completions));
        if (running) {
            if (count.length() > 0) {
                addWrappedLines(lines, count, WindowStyle.asideRgb(), 8,
                        width - 16);
            }
            return;
        }
        String said = history.isCompleted()
                ? LostTalesQuestWords.outcomeLine(quest,
                        history.getCompletedOptionalObjectiveIds())
                : history.getDetail().length() == 0 ? ""
                : translate(history.getDetail());
        if (said.length() > 0) {
            addWrappedLines(lines,
                    translate(history.isCompleted()
                            ? "gui.losttales.quest.outcome"
                            : "gui.losttales.quest.reason", said),
                    history.isFailed() ? LostTalesColors.rgb(LostTalesColors.RED)
                            : history.isCompleted()
                            ? LostTalesColors.rgb(LostTalesColors.GREEN)
                            : LostTalesColors.rgb(LostTalesColors.GOLD),
                    8, width - 16);
        }
        addWrappedLines(lines, translate("gui.losttales.quest.recorded",
                formatWorldDate(history.getWorldTime())),
                WindowStyle.asideRgb(), 8, width - 16);
        if (completions > 1 || completions == 1 && !history.isCompleted()) {
            addWrappedLines(lines, count, WindowStyle.asideRgb(), 8, width - 16);
        }
    }

    private String formatWorldDate(long worldTime) {
        long safeTime = Math.max(0L, worldTime);
        long day = safeTime / 24000L + 1L;
        long timeOfDay = safeTime % 24000L;
        long totalMinutes = (timeOfDay * 60L / 1000L + 360L) % 1440L;
        long hour = totalMinutes / 60L;
        long minute = totalMinutes % 60L;
        return translate("gui.losttales.quest.worlddate",
                String.valueOf(day),
                (hour < 10L ? "0" : "") + hour,
                (minute < 10L ? "0" : "") + minute);
    }

    private List<String> buildRewardLines(LostTalesQuestDefinition quest) {
        List<String> result = quest == null ? new ArrayList<String>()
                : LostTalesQuestRewardText.phrases(
                        LostTalesQuestRewards.withOptionals(quest));
        if (result.isEmpty()) {
            result.add(translate("gui.losttales.quest.reward.pending"));
        }
        return result;
    }

    private String buildObjectiveLine(LostTalesQuestProgress progress, LostTalesQuestObjectiveDefinition objective, boolean currentStage, boolean questCompleted) {
        return LostTalesQuestObjectiveTextHelper.buildObjectiveLine(progress, objective, currentStage, questCompleted);
    }

    private boolean isObjectiveComplete(LostTalesQuestProgress progress, LostTalesQuestObjectiveDefinition objective, boolean currentStage, boolean stageComplete) {
        int target = getObjectiveTargetCount(objective);
        int current = stageComplete ? target : currentStage && progress != null ? progress.getObjectiveProgress(objective.getId()) : 0;
        return current >= target;
    }

    private int getObjectiveTargetCount(LostTalesQuestObjectiveDefinition objective) {
        return LostTalesQuestObjectiveTextHelper.getObjectiveTargetCount(objective);
    }

    private int getCurrentStageIndex(LostTalesQuestProgress progress, boolean completed, LostTalesQuestDefinition quest) {
        if (completed) {
            return Math.max(0, quest.getStages().size() - 1);
        }
        if (progress == null) {
            return 0;
        }
        return LostTalesQuestObjectiveSelection
                .getCurrentStageIndex(quest, progress);
    }

    private void addSectionTitle(List<DetailLine> lines, String title) {
        addBlankLine(lines);
        DetailLine line = new DetailLine(title, LostTalesUiInk.IVORY, 0);
        line.heading = true;
        lines.add(line);
    }

    private void addBlankLine(List<DetailLine> lines) {
        lines.add(new DetailLine("", LostTalesUiInk.IVORY, 0));
    }

    private void addObjectiveLine(List<DetailLine> lines, String text, int color, int indent, boolean complete, boolean active) {
        DetailLine line = new DetailLine(text, color, indent);
        line.objective = true;
        line.complete = complete;
        line.active = active;
        lines.add(line);
    }

    private void addObjectiveWrappedLines(List<DetailLine> lines, String text, int color, int indent, int width, boolean complete, boolean active) {
        if (text == null || text.length() == 0) {
            return;
        }
        int wrapWidth = Math.max(30, width - indent - 24);
        List<String> wrapped = this.fontRendererObj.listFormattedStringToWidth(text, wrapWidth);
        if (wrapped.isEmpty()) {
            addObjectiveLine(lines, text, color, indent, complete, active);
            return;
        }
        for (int i = 0; i < wrapped.size(); i++) {
            if (i == 0) {
                addObjectiveLine(lines, wrapped.get(i), color, indent, complete, active);
            } else {
                lines.add(new DetailLine(wrapped.get(i), color, indent + 22));
            }
        }
    }

    private void addFellowLines(List<DetailLine> lines,
                                List<ClientQuestFellows.Part> parts,
                                int indent, int width) {
        if (parts.isEmpty()) {
            return;
        }
        int room = Math.max(20, width - Math.max(0, indent));
        int gap = this.fontRendererObj.getStringWidth(FELLOW_GAP);
        List<ClientQuestFellows.Part> row = new ArrayList<ClientQuestFellows.Part>();
        int used = 0;
        for (ClientQuestFellows.Part part : parts) {
            int partWidth = this.fontRendererObj.getStringWidth(part.getText());
            if (!row.isEmpty() && used + gap + partWidth > room) {
                lines.add(DetailLine.fellows(row, indent));
                row = new ArrayList<ClientQuestFellows.Part>();
                used = 0;
            }
            used += (row.isEmpty() ? 0 : gap) + partWidth;
            row.add(part);
        }
        lines.add(DetailLine.fellows(row, indent));
    }

    private void drawFellowLine(DetailLine line, int left, int textTop,
                                int alpha) {
        int x = left + line.indent;
        int gap = this.fontRendererObj.getStringWidth(FELLOW_GAP);
        for (int index = 0; index < line.fellows.size(); index++) {
            if (index > 0) {
                LostTalesUiInk.drawText(this.fontRendererObj, FELLOW_GAP, x,
                        textTop, WindowStyle.asideRgb(), alpha);
                x += gap;
            }
            ClientQuestFellows.Part part = line.fellows.get(index);
            LostTalesUiInk.drawText(this.fontRendererObj, part.getText(), x,
                    textTop, part.isCounted() ? WindowStyle.asideRgb()
                            : LostTalesColors.rgb(LostTalesColors.TEXT_DIM),
                    alpha);
            x += this.fontRendererObj.getStringWidth(part.getText());
        }
    }

    private ClientQuestFellows.Part fellowAt(int mouseX, int mouseY) {
        QuestJournalLayout layout = layout();
        LostTalesUiHitBox area = layout.detail();
        LostTalesUiHitBox rows = layout.detailRows();
        ClientQuestEntry quest = getSelectedQuest();
        if (quest == null || !area.contains(mouseX, mouseY)) {
            return null;
        }
        int gap = this.fontRendererObj.getStringWidth(FELLOW_GAP);
        double y = area.top - this.detailShown;
        for (DetailLine line : buildDetailLines(quest, (int)rows.width)) {
            int top = (int)Math.round(y);
            y += line.height();
            if (line.fellows == null || mouseY < top
                    || mouseY >= top + line.height()) {
                continue;
            }
            int x = (int)rows.left + line.indent;
            for (int index = 0; index < line.fellows.size(); index++) {
                if (index > 0) {
                    x += gap;
                }
                ClientQuestFellows.Part part = line.fellows.get(index);
                int partWidth = this.fontRendererObj.getStringWidth(part.getText());
                if (LostTalesUiHitBox.contains(mouseX, mouseY, x, top,
                        partWidth, line.height())) {
                    return part;
                }
                x += partWidth;
            }
            return null;
        }
        return null;
    }

    @Override
    public String tipAt(LostTalesUiHitBox box, double x, double y) {
        if (this.fontRendererObj == null) {
            return "";
        }
        ClientQuestFellows.Part part = fellowAt(pageX(box, x), pageY(box, y));
        return part == null || part.isCounted() ? ""
                : translate(part.getTipKey());
    }

    private void addWrappedLines(List<DetailLine> lines, String text, int color, int indent, int width) {
        if (text == null || text.length() == 0) {
            return;
        }
        int wrapWidth = Math.max(20, width - Math.max(0, indent));
        List<String> wrapped = this.fontRendererObj.listFormattedStringToWidth(text, wrapWidth);
        for (String line : wrapped) {
            lines.add(new DetailLine(line, color, indent));
        }
    }

    private int drawWrappedText(String text, int x, int y, int width, int color,
                                int maxHeight, int alpha) {
        if (text == null || text.length() == 0 || maxHeight <= 0) {
            return y;
        }
        List<String> lines = this.fontRendererObj.listFormattedStringToWidth(text, width);
        int lineY = y;
        int bottom = y + maxHeight;
        int rise = LostTalesUiInk.centredStart(DETAIL_LINE_HEIGHT,
                LostTalesUiInk.CAP_HEIGHT);
        for (int index = 0; index < lines.size(); index++) {
            if (lineY + DETAIL_LINE_HEIGHT > bottom) {
                return bottom;
            }
            String line = lines.get(index);
            if (index + 1 < lines.size()
                    && lineY + 2 * DETAIL_LINE_HEIGHT > bottom) {
                LostTalesUiCutName.drawText(this.fontRendererObj,
                        line + " " + lines.get(index + 1), x, lineY + rise,
                        width, color, alpha);
                return bottom;
            }
            LostTalesUiInk.drawText(this.fontRendererObj, line, x,
                    lineY + rise, color, alpha);
            lineY += DETAIL_LINE_HEIGHT;
        }
        return lineY;
    }

    private List<ClientQuestEntry> getVisibleQuests() {
        String query = this.query;
        if (this.visibleQuests != null
                && this.visibleFrame == this.frameCounter
                && this.visibleFilter == this.filter
                && this.visibleQuery.equals(query)) {
            return this.visibleQuests;
        }
        this.visibleQuests = buildVisibleQuests(query);
        this.visibleFrame = this.frameCounter;
        this.visibleFilter = this.filter;
        this.visibleQuery = query;
        return this.visibleQuests;
    }

    private List<ClientQuestEntry> buildVisibleQuests(String rawQuery) {
        List<ClientQuestEntry> visible = new ArrayList<ClientQuestEntry>();
        PageSearch query = PageSearch.of(rawQuery);
        for (ClientQuestEntry quest : ClientQuestCatalog.getEntries(this.mc)) {
            if (!query.isEmpty() && !matchesSearch(quest, query)) {
                continue;
            }
            if (this.filter == QuestFilter.ACTIVE && !quest.isActive()) {
                continue;
            }
            if (this.filter == QuestFilter.COMPLETED && !quest.isCompleted()) {
                continue;
            }
            if (this.filter == QuestFilter.HISTORY
                    && !quest.isFailed() && !quest.isAbandoned()) {
                continue;
            }
            visible.add(quest);
        }
        return visible;
    }

    private static boolean matchesSearch(ClientQuestEntry quest,
                                         PageSearch query) {
        List<String> parts = new ArrayList<String>();
        parts.add(quest.getTitle());
        parts.add(quest.getCategory());
        parts.add(quest.getSubtitle());
        for (ClientQuestEntry.Objective objective : quest.getObjectives()) {
            parts.add(objective.getText());
        }
        return query.matches(parts.toArray(new String[parts.size()]));
    }

    private List<QuestListRow> buildQuestListRows(List<ClientQuestEntry> quests) {
        List<QuestListRow> rows = new ArrayList<QuestListRow>();
        int rowHeight = rowHeight();
        String lastCategory = null;
        for (int i = 0; i < quests.size(); i++) {
            ClientQuestEntry quest = quests.get(i);
            String category = quest.getCategory().length() == 0
                    ? translate("gui.losttales.quest.category.misc") : quest.getCategory();
            if (!category.equals(lastCategory)) {
                rows.add(QuestListRow.category(category, rowHeight));
                lastCategory = category;
            }
            int height = Math.round(rowHeight
                    * categoryOpenShare(category));
            if (height > 0) {
                rows.add(QuestListRow.quest(quest, i, height));
            }
        }
        return rows;
    }

    private int getRowsHeight(List<QuestListRow> rows) {
        int height = 0;
        for (QuestListRow row : rows) {
            height += row.height;
        }
        return height;
    }

    private int getQuestCategoryStartY(List<QuestListRow> rows, int questIndex) {
        int y = 0;
        for (QuestListRow row : rows) {
            if (!row.category && row.questIndex == questIndex) {
                return y;
            }
            y += row.height;
        }
        return 0;
    }


    private ClientQuestEntry getSelectedQuest() {
        List<ClientQuestEntry> quests = getVisibleQuests();
        if (quests.isEmpty() || this.selectedQuestIndex < 0 || this.selectedQuestIndex >= quests.size()) {
            return null;
        }
        return quests.get(this.selectedQuestIndex);
    }

    private void setSelectedQuestIndex(int index) {
        if (index != this.selectedQuestIndex) {
            this.detailScroll = 0;
        }
        this.selectedQuestIndex = index;
        clampSelectionAndScroll();
        ensureSelectedQuestVisible();
    }

    private void clampSelectionAndScroll() {
        List<ClientQuestEntry> quests = getVisibleQuests();
        if (quests.isEmpty()) {
            this.selectedQuestIndex = 0;
            this.listScroll = 0;
            this.detailScroll = 0;
            return;
        }

        if (this.selectedQuestIndex < 0) {
            this.selectedQuestIndex = 0;
        }
        if (this.selectedQuestIndex >= quests.size()) {
            this.selectedQuestIndex = quests.size() - 1;
        }

        List<QuestListRow> rows = buildQuestListRows(quests);
        int visibleHeight = listHeight();
        int maxScroll = Math.max(0, getRowsHeight(rows) - visibleHeight);
        this.listScroll = clamp(this.listScroll, 0, maxScroll);

        int maxDetailScroll = getDetailMaxScroll();
        if (this.detailScroll > maxDetailScroll) {
            this.detailScroll = maxDetailScroll;
        }
        if (this.detailScroll < 0) {
            this.detailScroll = 0;
        }
    }

    private void ensureSelectedQuestVisible() {
        List<ClientQuestEntry> quests = getVisibleQuests();
        if (quests.isEmpty()) {
            return;
        }
        List<QuestListRow> rows = buildQuestListRows(quests);
        int visibleHeight = listHeight();
        int selectedY = getQuestCategoryStartY(rows, this.selectedQuestIndex);
        int selectedBottom = selectedY + rowHeight();
        if (selectedY < this.listScroll + 32) {
            this.listScroll = Math.max(0, selectedY - 32);
        } else if (selectedBottom > this.listScroll + visibleHeight - 20) {
            this.listScroll = selectedBottom - visibleHeight + 20;
        }
        int maxScroll = Math.max(0, getRowsHeight(rows) - visibleHeight);
        if (this.listScroll > maxScroll) {
            this.listScroll = maxScroll;
        }
        if (this.listScroll < 0) {
            this.listScroll = 0;
        }
    }

    private int getDetailMaxScroll() {
        ClientQuestEntry quest = getSelectedQuest();
        if (quest == null || this.fontRendererObj == null) {
            return 0;
        }
        QuestJournalLayout layout = layout();
        List<DetailLine> lines = buildDetailLines(quest,
                (int)layout.detailRows().width);
        return Math.max(0, detailHeight(lines) - (int)layout.detail().height);
    }

    private int listHeight() {
        return Math.max(rowHeight(), (int)layout().list().height);
    }

    private QuestListRow rowAt(List<QuestListRow> rows,
                               QuestJournalLayout layout, int mouseX,
                               int mouseY) {
        LostTalesUiHitBox list = layout.list();
        if (rows == null || !list.contains(mouseX, mouseY)) {
            return null;
        }
        int y = listTop(list);
        for (QuestListRow row : rows) {
            if (mouseY >= y && mouseY < y + row.height) {
                return row;
            }
            y += row.height;
        }
        return null;
    }

    private void scrollDetails(int amount) {
        this.detailScroll += amount;
        int max = getDetailMaxScroll();
        if (this.detailScroll < 0) {
            this.detailScroll = 0;
        }
        if (this.detailScroll > max) {
            this.detailScroll = max;
        }
    }

    private void scrollList(int amount) {
        int content = getRowsHeight(buildQuestListRows(getVisibleQuests()));
        this.listScroll = clamp(this.listScroll + amount, 0,
                Math.max(0, content - listHeight()));
    }

    @Override
    public boolean mousePressed(Minecraft minecraft, LostTalesUiHitBox box,
                                double x, double y, int mouseButton) {
        int mouseX = pageX(box, x);
        int mouseY = pageY(box, y);
        if (mouseButton == 0) {
            QuestJournalLayout layout = layout();
            QuestListRow row = rowAt(buildQuestListRows(getVisibleQuests()),
                    layout, mouseX, mouseY);
            if (row != null && row.category) {
                toggleCategory(row.label);
                return true;
            }
            if (row != null && row.quest != null) {
                long now = System.currentTimeMillis();
                boolean doubleClick = this.lastClickedQuestIndex == row.questIndex && now - this.lastQuestClickMs <= DOUBLE_CLICK_TRACK_MS;
                setSelectedQuestIndex(row.questIndex);
                if (!layout.isWide()) {
                    this.listOut = false;
                }
                if (doubleClick) {
                    toggleSelectedQuestTracking(row.quest);
                }
                this.lastClickedQuestIndex = row.questIndex;
                this.lastQuestClickMs = now;
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean acts(LostTalesUiHitBox box, double x, double y) {
        return this.fontRendererObj != null && hoverAt(layout(),
                pageX(box, x), pageY(box, y)) != Hovered.NOTHING;
    }

    private void toggleCategory(String category) {
        if (category == null || category.length() == 0) {
            return;
        }
        if (this.collapsedCategories.contains(category)) {
            this.collapsedCategories.remove(category);
        } else {
            this.collapsedCategories.add(category);
        }
        clampSelectionAndScroll();
    }

    private void toggleSelectedQuestTracking(ClientQuestEntry quest) {
        if (quest == null || !quest.isActive()
                || quest.getSource() == ClientQuestEntry.Source.WORLD) {
            return;
        }
        if (quest.isTracked()) {
            LostTalesNetworkHandler.CHANNEL.sendToServer(
                    new LostTalesQuestActionPacket(
                            LostTalesQuestActionPacket.ACTION_UNTRACK,
                            quest.getReference()));
        } else {
            LostTalesNetworkHandler.CHANNEL.sendToServer(
                    new LostTalesQuestActionPacket(
                            LostTalesQuestActionPacket.ACTION_TRACK,
                            quest.getReference()));
        }
    }

    @Override
    public boolean scroll(LostTalesUiHitBox box, double x, double y,
                          int lines) {
        if (this.fontRendererObj == null || lines == 0) {
            return false;
        }
        if (layout().list().contains(pageX(box, x), pageY(box, y))) {
            scrollList(WheelStep.pixels(WheelStep.menuRows(lines),
                    rowHeight()));
        } else {
            scrollDetails(WheelStep.pixels(lines, DETAIL_LINE_HEIGHT));
        }
        return true;
    }

    @Override
    public boolean keyTyped(char typedChar, int keyCode) {
        if (this.fontRendererObj == null) {
            return false;
        }
        if (keyCode == Keyboard.KEY_SPACE || keyCode == Keyboard.KEY_RETURN) {
            toggleSelectedQuestTracking(getSelectedQuest());
            return true;
        }
        if (keyCode == Keyboard.KEY_F) {
            cycleFilter();
            return true;
        }
        if (keyCode == Keyboard.KEY_UP) {
            setSelectedQuestIndex(this.selectedQuestIndex - 1);
            return true;
        }
        if (keyCode == Keyboard.KEY_DOWN) {
            setSelectedQuestIndex(this.selectedQuestIndex + 1);
            return true;
        }
        if (keyCode == Keyboard.KEY_PRIOR) {
            scrollDetails(-80);
            return true;
        }
        if (keyCode == Keyboard.KEY_NEXT) {
            scrollDetails(80);
            return true;
        }
        if (keyCode == Keyboard.KEY_HOME) {
            this.detailScroll = 0;
            return true;
        }
        if (keyCode == Keyboard.KEY_END) {
            this.detailScroll = getDetailMaxScroll();
            return true;
        }
        return false;
    }

    private void cycleFilter() {
        setFilter(this.filter.next());
    }

    private void setFilter(QuestFilter chosen) {
        if (chosen == null || chosen == this.filter) {
            return;
        }
        this.filter = chosen;
        this.selectedQuestIndex = 0;
        this.listScroll = 0;
        this.detailScroll = 0;
        clampSelectionAndScroll();
    }

    private boolean beginCut(int x, int y, int width, int height) {
        return LostTalesUiClip.begin(this.mc, this.clipX + x,
                this.clipX + x + width, this.clipY + y,
                this.clipY + y + height, true);
    }

    private static void endCut(boolean cut) {
        LostTalesUiClip.end(cut);
    }

    private enum QuestFilter {
        ALL("gui.losttales.quest.filter.all",
                "gui.losttales.quest.search.all", OptionGlyph.pattern(
                        "#####",
                        ".....",
                        "#####",
                        ".....",
                        "#####")),
        ACTIVE("gui.losttales.quest.filter.active",
                "gui.losttales.quest.search.active", OptionGlyph.sprite(
                        LostTalesUiSheet.EXCLAMATION,
                        LostTalesUiSheet.EXCLAMATION_LIT)),
        COMPLETED("gui.losttales.quest.filter.completed",
                "gui.losttales.quest.search.completed", OptionGlyph.pattern(
                        "....#",
                        "...#.",
                        "#.#..",
                        ".#...")),
        HISTORY("gui.losttales.quest.filter.history",
                "gui.losttales.quest.search.history", OptionGlyph.pattern(
                        "#####",
                        ".#.#.",
                        "..#..",
                        ".#.#.",
                        "#####"));

        private final String labelKey;
        private final String promptKey;
        private final OptionGlyph glyph;

        QuestFilter(String labelKey, String promptKey, OptionGlyph glyph) {
            this.labelKey = labelKey;
            this.promptKey = promptKey;
            this.glyph = glyph;
        }

        private QuestFilter next() {
            QuestFilter[] values = values();
            return values[(ordinal() + 1) % values.length];
        }
    }

    private static final class QuestListRow {
        private final boolean category;
        private final String label;
        private final ClientQuestEntry quest;
        private final int questIndex;
        private final int height;

        private QuestListRow(boolean category, String label,
                ClientQuestEntry quest, int questIndex, int height) {
            this.category = category;
            this.label = label;
            this.quest = quest;
            this.questIndex = questIndex;
            this.height = height;
        }

        private static QuestListRow category(String label, int height) {
            return new QuestListRow(true, label == null ? translate("gui.losttales.quest.category.misc") : label, null, -1, height);
        }

        private static QuestListRow quest(ClientQuestEntry quest, int index,
                int height) {
            return new QuestListRow(false, null, quest, index, height);
        }
    }

    private static final class DetailLine {
        private final String text;
        private final int color;
        private final int indent;
        private boolean heading;
        private boolean title;
        private boolean objective;
        private boolean complete;
        private boolean active;
        private List<ClientQuestFellows.Part> fellows;

        private DetailLine(String text, int color, int indent) {
            this.text = text == null ? "" : text;
            this.color = color;
            this.indent = Math.max(0, indent);
        }

        private static DetailLine fellows(List<ClientQuestFellows.Part> parts,
                                          int indent) {
            DetailLine line = new DetailLine("", WindowStyle.asideRgb(), indent);
            line.fellows = Collections.unmodifiableList(
                    new ArrayList<ClientQuestFellows.Part>(parts));
            return line;
        }

        private int height() {
            return this.heading ? MenuWindow.rowHeight() : DETAIL_LINE_HEIGHT;
        }
    }
}
