package com.ninuna.losttales.gui.screen.character;

import com.ninuna.losttales.character.model.CharacterProfile;
import com.ninuna.losttales.character.model.CharacterRoster;
import com.ninuna.losttales.character.model.CharacterSlotState;
import com.ninuna.losttales.character.sync.CharacterAppearance;
import com.ninuna.losttales.character.sync.CharacterOperationFeedback;
import com.ninuna.losttales.character.sync.CharacterRosterSnapshot;
import com.ninuna.losttales.character.sync.CharacterSummary;
import com.ninuna.losttales.character.sync.DeletedCharacterSummary;
import com.ninuna.losttales.compat.lotr.LotrFactionColors;
import com.ninuna.losttales.client.character.ClientCharacterAppearanceCache;
import com.ninuna.losttales.client.character.ClientCharacterDisplayNames;
import com.ninuna.losttales.client.character.ClientCharacterNetwork;
import com.ninuna.losttales.client.character.ClientCharacterProfileCache;
import com.ninuna.losttales.client.character.ClientCharacterRosterCache;
import com.ninuna.losttales.client.character.ClientLoreCharacterCache;
import com.ninuna.losttales.client.camera.StageShot;
import com.ninuna.losttales.client.motion.MotionIds;
import com.ninuna.losttales.client.motion.Motions;
import com.ninuna.losttales.client.quest.LostTalesClientQuestDefinitionStore;
import com.ninuna.losttales.client.render.player.LostTalesCharacterHeadIconRenderer;
import com.ninuna.losttales.client.window.BarItem;
import com.ninuna.losttales.client.window.MenuWindow;
import com.ninuna.losttales.client.window.PageContent;
import com.ninuna.losttales.client.window.OtherPage;
import com.ninuna.losttales.client.window.PageKeys;
import com.ninuna.losttales.client.window.Stage;
import com.ninuna.losttales.client.window.StageSubject;
import com.ninuna.losttales.client.window.SubWindow;
import com.ninuna.losttales.client.window.TabIcons;
import com.ninuna.losttales.client.window.ToolStrip;
import com.ninuna.losttales.client.window.WheelStep;
import com.ninuna.losttales.client.window.WindowBar;
import com.ninuna.losttales.client.window.WindowLayout;
import com.ninuna.losttales.client.window.WindowLists;
import com.ninuna.losttales.client.window.WindowPages;
import com.ninuna.losttales.client.window.WindowScreen;
import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.gui.style.LostTalesUiRules;
import com.ninuna.losttales.gui.style.LostTalesUiClip;
import com.ninuna.losttales.gui.style.LostTalesUiCutName;
import com.ninuna.losttales.gui.style.LostTalesUiFlatLayers;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import com.ninuna.losttales.gui.style.LostTalesUiTheme;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.resources.I18n;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

public final class CharactersPage extends PageContent
        implements StageSubject {
    public static final String PAGE_ID = "characters";

    public static final ItemStack ICON = new ItemStack(Items.skull, 1, 3);

    private static final int NOTE_LINE = 10;
    private static final double ARRIVED = 0.01D;
    private static final int HEAD = 8;

    private static final ToolStrip.Panel ROSTER_PANEL = new ToolStrip.Panel(
            LostTalesUiSheet.AREA, LostTalesUiSheet.AREA_HOVER,
            "gui.losttales.character.roster.show",
            "gui.losttales.character.roster.hide");

    private static final String PLAY_AS = "play_as";
    private static final String CREATE = "create";
    private static final String EDIT = "edit";
    private static final String LOOK = "look";
    private static final String CAPES = "capes";
    private static final String RESTORE = "restore";
    private static final String DELETE = "delete";
    private static final String REFRESH = "refresh";
    private static final String BACK = "back";

    public static final class Visit {
        final UUID playerId;
        final UUID characterId;
        final String name;
        final String skinId;

        public Visit(UUID playerId, UUID characterId, String name,
                     String skinId) {
            this.playerId = playerId;
            this.characterId = characterId;
            this.name = name == null ? "" : name;
            this.skinId = skinId == null ? "" : skinId;
        }
    }

    private final Minecraft mc = Minecraft.getMinecraft();
    private FontRenderer font;
    private int width = -1;
    private int height = -1;
    private boolean rosterOut = true;
    private String pickedKey;
    private int rosterScroll;
    private int profileScroll;
    private double shownRosterScroll;
    private double shownProfileScroll;
    private long glideNanos;
    private double frameSeconds;
    private CharacterRosterRows.Row hovered;
    private String query = "";
    private int pendingRequestId;
    private int rosterRequestId;
    private Visit visit;
    private final Set<UUID> openHistories = new HashSet<UUID>();
    private UUID historyShown;
    private int historyFolded;
    private double shownHistory;
    private LostTalesUiHitBox foldBox;

    static CharactersPage current() {
        WindowPages.Page page = WindowPages.byId(PAGE_ID);
        PageContent content = page == null ? null : page.content();
        return content instanceof CharactersPage ? (CharactersPage)content
                : null;
    }

    private static CharacterRosterSnapshot snapshot() {
        return ClientCharacterRosterCache.getState()
                == ClientCharacterRosterCache.SyncState.READY
                ? ClientCharacterRosterCache.getSnapshot() : null;
    }

    private String accountName() {
        return this.mc.thePlayer == null
                ? I18n.format("gui.losttales.character.unknown")
                : this.mc.thePlayer.getCommandSenderName();
    }

    private List<CharacterRosterRows.Row> rows(CharacterRosterSnapshot snapshot) {
        return CharacterRosterRows.of(snapshot, this.query);
    }

    private CharacterRosterRows.Row picked(CharacterRosterSnapshot snapshot,
                                           List<CharacterRosterRows.Row> rows) {
        CharacterRosterRows.Row row = CharacterRosterRows.atKey(rows,
                this.pickedKey);
        if (row == null && snapshot != null && this.query.length() == 0) {
            row = CharacterRosterRows.played(snapshot, rows);
            if (row != null) {
                pick(row.key());
            }
        }
        return row;
    }

    private void pick(String key) {
        if (key != null && !key.equals(this.pickedKey)) {
            this.pickedKey = key;
            this.profileScroll = 0;
            this.shownProfileScroll = 0.0D;
        }
    }

    void afterEditor(int slot, UUID changed, String done) {
        CharacterRosterSnapshot snapshot = snapshot();
        if (snapshot != null && slot >= 0) {
            CharacterSummary made = snapshot.getCharacterAtSlot(slot);
            if (made != null) {
                this.query = "";
                pick(new CharacterRosterRows.Row(
                        CharacterRosterRows.Kind.CHARACTER, slot, made).key());
            }
        }
        sayDone(done);
    }

    int claimSlot() {
        CharacterRosterSnapshot snapshot = snapshot();
        CharacterRosterRows.Row row = snapshot == null ? null
                : CharacterRosterRows.atKey(CharacterRosterRows.of(snapshot,
                        ""), this.pickedKey);
        if (row != null && row.kind == CharacterRosterRows.Kind.EMPTY
                && CharacterRoster.isValidSlotIndex(row.slot)
                && snapshot.getSlotState(row.slot)
                        == CharacterSlotState.UNLOCKED) {
            return row.slot;
        }
        return CharacterRosterRows.firstEmptySlot(snapshot);
    }

    public static void visit(Visit visit) {
        if (visit == null || visit.characterId == null) {
            return;
        }
        WindowScreen.openPage(PAGE_ID);
        CharactersPage page = current();
        if (page != null) {
            page.startVisit(visit);
        }
    }

    private void startVisit(Visit visit) {
        UUID self = this.mc.thePlayer == null ? null
                : this.mc.thePlayer.getUniqueID();
        if (visit.playerId != null && visit.playerId.equals(self)) {
            CharacterRosterSnapshot snapshot =
                    ClientCharacterRosterCache.getSnapshot();
            CharacterSummary own = snapshot == null ? null
                    : snapshot.getCharacter(visit.characterId);
            this.visit = null;
            if (own != null) {
                this.query = "";
                pick(new CharacterRosterRows.Row(
                        CharacterRosterRows.Kind.CHARACTER,
                        own.getSlotIndex(), own).key());
            }
            return;
        }
        this.visit = visit;
        this.profileScroll = 0;
        this.shownProfileScroll = 0.0D;
        ClientCharacterProfileCache.refresh(visit.characterId);
    }

    private void endVisit() {
        if (this.visit != null) {
            this.visit = null;
            this.profileScroll = 0;
            this.shownProfileScroll = 0.0D;
        }
    }

    private static boolean isLore(CharacterSummary character) {
        return character != null && ClientLoreCharacterCache
                .findOwnedCharacter(character.getCharacterId()) != null;
    }

    void track(int requestId, String workingKey) {
        this.pendingRequestId = requestId;
        if (workingKey == null) {
            clearAnswer();
        } else {
            sayWorking(I18n.format(workingKey));
        }
    }

    boolean isPending() {
        return this.pendingRequestId != 0
                && ClientCharacterRosterCache.isRequestPending(
                        this.pendingRequestId);
    }

    @Override
    public void tick() {
        if (this.pendingRequestId == 0
                || ClientCharacterRosterCache.isRequestPending(
                        this.pendingRequestId)) {
            return;
        }
        int completed = this.pendingRequestId;
        this.pendingRequestId = 0;
        CharacterOperationFeedback feedback =
                ClientCharacterRosterCache.getOperation(completed);
        if (feedback == null) {
            clearAnswer();
            return;
        }
        ClientCharacterRosterCache.clearOperation(completed);
        if (feedback.isSuccessful()) {
            sayDone(ClientCharacterDisplayNames.operationSuccess(
                    feedback.getOperationType().getId()));
        } else {
            sayRefused(ClientCharacterDisplayNames.error(feedback));
        }
    }

    private void requestRosterIfNeeded() {
        ClientCharacterRosterCache.SyncState state =
                ClientCharacterRosterCache.getState();
        boolean asked = this.rosterRequestId != 0
                && ClientCharacterRosterCache.isRequestPending(
                        this.rosterRequestId);
        if (!asked && (state == ClientCharacterRosterCache.SyncState.UNKNOWN
                || (state == ClientCharacterRosterCache.SyncState.ERROR
                        && this.rosterRequestId == 0))) {
            this.rosterRequestId = ClientCharacterNetwork.requestRoster();
        }
    }

    private void refresh() {
        clearAnswer();
        this.rosterRequestId = ClientCharacterNetwork.requestRoster();
    }

    @Override
    public void draw(Minecraft minecraft, LostTalesUiHitBox box, double clipX,
                     double clipY, double pointerX, double pointerY,
                     float partialTicks, int alpha) {
        this.font = minecraft.fontRenderer;
        this.width = (int)Math.floor(box.width);
        this.height = (int)Math.floor(box.height);
        LostTalesClientQuestDefinitionStore.ensureLoaded(
                minecraft.getResourceManager());
        requestRosterIfNeeded();
        long now = System.nanoTime();
        this.frameSeconds = this.glideNanos == 0L ? 0.0D
                : (now - this.glideNanos) / 1.0E9D;
        this.glideNanos = now;
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef((float)box.left, (float)box.top, 0.0F);
            drawPage(clipX, clipY, pointerX - box.left, pointerY - box.top,
                    alpha);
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

    private CharactersLayout layout() {
        return new CharactersLayout(this.width, this.height,
                this.rosterOut && this.visit == null);
    }

    private void drawPage(double clipX, double clipY, double mouseX,
                          double mouseY, int alpha) {
        this.foldBox = null;
        CharacterRosterSnapshot snapshot = snapshot();
        if (snapshot == null) {
            drawCentred(I18n.format(ClientCharacterRosterCache.getState()
                    == ClientCharacterRosterCache.SyncState.ERROR
                    ? "gui.losttales.character.sync_failed_detail"
                    : "gui.losttales.character.loading_detail"), alpha);
            return;
        }
        CharactersLayout layout = layout();
        List<CharacterRosterRows.Row> rows = rows(snapshot);
        CharacterRosterRows.Row picked = picked(snapshot, rows);
        LostTalesUiHitBox list = rosterList(layout);
        if (list.width > 0) {
            clampRosterScroll(rows, list);
            this.hovered = rowAt(rows, list, mouseX, mouseY);
            drawRoster(snapshot, rows, picked, list, alpha);
        } else {
            this.hovered = null;
        }
        LostTalesUiHitBox divider = layout.divider();
        if (divider.width > 0) {
            LostTalesUiRules.drawStandingRule((float)divider.left,
                    (float)divider.right(), (float)divider.top,
                    (float)divider.bottom(), alpha);
        }
        if (layout.profile().width > 0) {
            if (this.visit != null) {
                drawVisit(layout, clipX, clipY, alpha);
            } else {
                drawProfile(snapshot, picked, layout, clipX, clipY, alpha);
            }
        }
    }

    private void drawCentred(String text, int alpha) {
        List<?> lines = this.font.listFormattedStringToWidth(text,
                Math.max(1, this.width - 2 * CharactersLayout.MARGIN_X));
        int y = (this.height - lines.size() * NOTE_LINE) / 2;
        for (Object line : lines) {
            String each = String.valueOf(line);
            LostTalesUiInk.drawText(this.font, each,
                    (this.width - this.font.getStringWidth(each)) / 2, y,
                    WindowStyle.asideRgb(), alpha);
            y += NOTE_LINE;
        }
    }

    private LostTalesUiHitBox rosterList(CharactersLayout layout) {
        LostTalesUiHitBox roster = layout.roster();
        if (roster.width <= 0) {
            return roster;
        }
        LostTalesUiHitBox divider = layout.divider();
        int right = divider.width > 0 ? (int)divider.left : this.width;
        return new LostTalesUiHitBox(0, MenuWindow.PADDING_Y, right,
                Math.max(0, this.height - 2 * MenuWindow.PADDING_Y));
    }

    private static boolean isHeading(CharacterRosterRows.Row row) {
        return row.kind == CharacterRosterRows.Kind.HEADING
                || row.kind == CharacterRosterRows.Kind.DELETED_HEADING;
    }

    private static int mostRosterScroll(List<CharacterRosterRows.Row> rows,
                                        LostTalesUiHitBox list) {
        return Math.max(0, rows.size() * MenuWindow.rowHeight()
                - (int)list.height);
    }

    private void clampRosterScroll(List<CharacterRosterRows.Row> rows,
                                   LostTalesUiHitBox list) {
        int most = mostRosterScroll(rows, list);
        this.rosterScroll = Math.max(0, Math.min(this.rosterScroll, most));
        this.shownRosterScroll = glide(Math.max(0.0D, Math.min(most,
                this.shownRosterScroll)), this.rosterScroll);
    }

    private double glide(double shown, int target) {
        return Motions.followTravel(MotionIds.SCREEN_CHARACTERS_GLIDE, shown,
                target, this.frameSeconds);
    }

    private static int whole(double scroll) {
        return (int)Math.floor(scroll);
    }

    private void drawRoster(CharacterRosterSnapshot snapshot,
                            List<CharacterRosterRows.Row> rows,
                            CharacterRosterRows.Row picked,
                            LostTalesUiHitBox list, int alpha) {
        int rowHeight = MenuWindow.rowHeight();
        double firstTop = list.top - this.shownRosterScroll;
        int surfaceAlpha = WindowLists.pageSurfaceAlpha(this.mc, alpha);
        for (int index = 0; index < rows.size(); index++) {
            CharacterRosterRows.Row row = rows.get(index);
            if (row != picked && row != this.hovered) {
                continue;
            }
            double rowTop = firstTop + index * rowHeight;
            double litTop = Math.max(list.top, rowTop);
            double litBottom = Math.min(list.bottom(), rowTop + rowHeight);
            if (litBottom > litTop) {
                WindowLists.drawLitRow(0.0D, this.width, list.left, litTop,
                        list.right(), litBottom, surfaceAlpha);
            }
        }
        if (LostTalesUiClip.beginLocal(this.mc, (float)list.left,
                (float)list.top, (float)list.right(), (float)list.bottom())) {
            int scrolled = whole(this.shownRosterScroll);
            GL11.glPushMatrix();
            try {
                GL11.glTranslatef(0.0F,
                        (float)(scrolled - this.shownRosterScroll), 0.0F);
                int y = (int)list.top - scrolled;
                for (int index = 0; index < rows.size(); index++) {
                    CharacterRosterRows.Row row = rows.get(index);
                    if (y > list.bottom()) {
                        break;
                    }
                    if (y + rowHeight > list.top) {
                        drawRow(snapshot, row, index, list, y, row == picked,
                                row == this.hovered, alpha);
                    }
                    y += rowHeight;
                }
            } finally {
                GL11.glPopMatrix();
                LostTalesUiClip.end(true);
            }
        }
        WindowLists.drawScroll(list.left, 0.0D, list.right(), this.height,
                list.top, list.bottom(), this.shownRosterScroll,
                mostRosterScroll(rows, list), alpha);
    }

    private void drawRow(CharacterRosterSnapshot snapshot,
                         CharacterRosterRows.Row row, int index,
                         LostTalesUiHitBox list, int y, boolean picked,
                         boolean hovered, int alpha) {
        Integer key = Integer.valueOf(index);
        int rowHeight = MenuWindow.rowHeight();
        int left = (int)list.left + MenuWindow.PADDING_X;
        int right = (int)list.right() - MenuWindow.PADDING_X;
        if (isHeading(row)) {
            String name = row.kind == CharacterRosterRows.Kind.DELETED_HEADING
                    ? I18n.format("gui.losttales.character.heading.deleted")
                    : I18n.format("gui.losttales.character.heading.slots",
                            Integer.valueOf(CharacterRosterRows
                                    .filledSlots(snapshot)),
                            Integer.valueOf(snapshot.getUnlockedSlotCount()));
            WindowLists.drawHeading(this.font, name, left, left, right, y,
                    rowHeight, false, alpha);
            return;
        }
        int textTop = y + LostTalesUiInk.centredStart(rowHeight,
                LostTalesUiInk.CAP_HEIGHT);
        int nameX = left + TabIcons.SLOT + TabIcons.GAP;
        if (row.kind == CharacterRosterRows.Kind.EMPTY
                || row.kind == CharacterRosterRows.Kind.LORE) {
            boolean lit = picked || hovered;
            LostTalesUiSheet sprite = row.kind == CharacterRosterRows.Kind.EMPTY
                    ? (lit ? LostTalesUiSheet.PLUS_ADD : LostTalesUiSheet.PLUS)
                    : (lit ? LostTalesUiSheet.MEMBERS_HOVER
                            : LostTalesUiSheet.MEMBERS);
            LostTalesUiInk.beginContent();
            sprite.drawWithShadow(left + LostTalesUiInk.centredStart(
                    TabIcons.SIZE, sprite.getWidth()), textTop + Math.floorDiv(
                            LostTalesUiInk.CAP_HEIGHT - sprite.getHeight(), 2),
                    alpha);
            String words = I18n.format(row.kind == CharacterRosterRows.Kind.EMPTY
                    ? "gui.losttales.character.create"
                    : "gui.losttales.lore.open");
            LostTalesUiCutName.drawText(this.font, "§o" + words, nameX,
                    textTop, right - nameX, WindowStyle.asideRgb(), alpha);
            return;
        }
        drawHead(row, left + LostTalesUiInk.centredStart(TabIcons.SIZE, HEAD),
                textTop + Math.floorDiv(LostTalesUiInk.CAP_HEIGHT - HEAD, 2),
                alpha);
        if (row.kind == CharacterRosterRows.Kind.DELETED) {
            String daysLeft = daysText(row.deleted.getDaysLeft());
            int daysWidth = this.font.getStringWidth(daysLeft) + MenuWindow.VALUE_GAP;
            LostTalesUiCutName.drawText(this.font,
                    "\u00a7o" + row.deleted.getName(), nameX, textTop,
                    right - nameX - daysWidth, picked ? LostTalesUiInk.IVORY
                            : WindowStyle.asideRgb(), alpha, this, key,
                    hovered);
            LostTalesUiInk.drawText(this.font, daysLeft,
                    right - this.font.getStringWidth(daysLeft), textTop,
                    WindowStyle.asideRgb(), alpha);
            return;
        }
        boolean played = CharacterRosterRows.isPlayed(snapshot, row);
        String name = row.character == null ? ""
                : row.character.getName();
        String aside = asideOf(row, played);
        int asideWidth = aside.length() == 0 ? 0
                : this.font.getStringWidth(aside) + MenuWindow.VALUE_GAP;
        LostTalesUiCutName.drawText(this.font, name, nameX, textTop,
                right - nameX - asideWidth, played ? LostTalesUiTheme.accentRgb()
                        : picked ? LostTalesUiInk.IVORY
                        : LostTalesColors.rgb(LostTalesColors.TEXT), alpha,
                this, key, hovered);
        if (aside.length() > 0) {
            LostTalesUiInk.drawText(this.font, aside,
                    right - this.font.getStringWidth(aside), textTop,
                    WindowStyle.asideRgb(), alpha);
        }
    }

    private static String asideOf(CharacterRosterRows.Row row, boolean played) {
        List<String> words = new ArrayList<String>(2);
        if (isLore(row.character)) {
            words.add(I18n.format("gui.losttales.character.lore"));
        }
        if (played) {
            words.add(I18n.format("gui.losttales.character.playing"));
        }
        StringBuilder aside = new StringBuilder();
        for (String word : words) {
            aside.append(aside.length() == 0 ? "" : ", ").append(word);
        }
        return aside.toString();
    }

    private void drawHead(CharacterRosterRows.Row row, final float x,
                          final float y, int alpha) {
        final UUID owner = this.mc.thePlayer == null ? null
                : this.mc.thePlayer.getUniqueID();
        if (owner == null) {
            return;
        }
        final String skinId = row.deleted != null ? row.deleted.getSkinId()
                : row.character == null ? "" : row.character.getSkinId();
        final float opacity = alpha / 255.0F;
        final Minecraft minecraft = this.mc;
        LostTalesUiFlatLayers.draw(alpha, x - 1.0F, y - 1.0F, x + HEAD + 2.0F,
                y + HEAD + 2.0F, new LostTalesUiFlatLayers.Layers() {
                    @Override
                    public void draw() {
                        if (skinId.length() == 0) {
                            LostTalesCharacterHeadIconRenderer.drawAccountHead(
                                    minecraft, owner, x, y, HEAD, 1.0F,
                                    opacity);
                        } else {
                            LostTalesCharacterHeadIconRenderer.drawSnapshotHead(
                                    minecraft, owner, skinId, x, y, HEAD, 1.0F,
                                    opacity);
                        }
                    }
                });
    }

    private CharacterRosterRows.Row rowAt(List<CharacterRosterRows.Row> rows,
                                          LostTalesUiHitBox list, double x,
                                          double y) {
        if (!list.contains(x, y)) {
            return null;
        }
        int index = (int)Math.floor((y - list.top + this.shownRosterScroll)
                / MenuWindow.rowHeight());
        if (index < 0 || index >= rows.size()) {
            return null;
        }
        CharacterRosterRows.Row row = rows.get(index);
        return isHeading(row) ? null : row;
    }

    private void drawProfile(CharacterRosterSnapshot snapshot,
                             CharacterRosterRows.Row picked,
                             CharactersLayout layout, double clipX,
                             double clipY, int alpha) {
        LostTalesUiHitBox profile = layout.profile();
        if (picked == null) {
            drawNote(profile, I18n.format(this.query.length() > 0
                    ? "gui.losttales.character.search.none"
                    : "gui.losttales.character.pick"), alpha);
            return;
        }
        if (picked.kind == CharacterRosterRows.Kind.EMPTY) {
            drawNote(profile, I18n.format("gui.losttales.character.empty_detail"),
                    alpha);
            return;
        }
        if (picked.kind == CharacterRosterRows.Kind.DELETED) {
            drawDeleted(profile, picked.deleted, alpha);
            return;
        }
        boolean played = CharacterRosterRows.isPlayed(snapshot, picked);
        CharacterSummary character = picked.character;
        UUID characterId = character.getCharacterId();
        ClientCharacterProfileCache.want(characterId);
        CharacterProfileColumn column = new CharacterProfileColumn(this.mc,
                this.font, (int)profile.width, ProfileSubject.of(character),
                ClientCharacterProfileCache.get(characterId),
                ClientCharacterProfileCache.isUnavailable(characterId),
                accountName(), played, isLore(character),
                this.openHistories.contains(characterId));
        drawColumn(layout, column, characterId, alpha);
    }

    private static String daysText(int days) {
        return days == 1 ? I18n.format("gui.losttales.character.deleted.day")
                : I18n.format("gui.losttales.character.deleted.days",
                        Integer.valueOf(days));
    }

    private void drawDeleted(LostTalesUiHitBox box,
                             DeletedCharacterSummary deleted, int alpha) {
        int y = (int)box.top;
        LostTalesUiCutName.drawText(this.font, deleted.getName(),
                (int)box.left, y, (int)box.width, LostTalesUiInk.IVORY, alpha);
        y += NOTE_LINE + 2;
        LostTalesUiCutName.drawText(this.font,
                I18n.format("gui.losttales.character.deleted.facts",
                        ClientCharacterDisplayNames.race(deleted.getRaceId())),
                (int)box.left, y, (int)box.width, WindowStyle.asideRgb(),
                alpha);
        y += NOTE_LINE + 6;
        for (Object line : this.font.listFormattedStringToWidth(I18n.format(
                        "gui.losttales.character.deleted.detail",
                        daysText(deleted.getDaysLeft())),
                Math.max(1, (int)box.width))) {
            LostTalesUiInk.drawText(this.font, String.valueOf(line),
                    (int)box.left, y, WindowStyle.asideRgb(), alpha);
            y += NOTE_LINE;
        }
    }

    private void drawVisit(CharactersLayout layout, double clipX, double clipY,
                           int alpha) {
        CharacterAppearance look = visitedLook();
        boolean known = look != null;
        ClientCharacterProfileCache.want(this.visit.characterId);
        CharacterProfile profile = ClientCharacterProfileCache.get(
                this.visit.characterId);
        CharacterProfileColumn column = new CharacterProfileColumn(this.mc,
                this.font, (int)layout.profile().width, known
                        ? ProfileSubject.of(look)
                        : ProfileSubject.named(this.visit.name,
                                this.visit.skinId),
                profile, ClientCharacterProfileCache.isUnavailable(
                        this.visit.characterId), "", false, false,
                this.openHistories.contains(this.visit.characterId));
        drawColumn(layout, column, this.visit.characterId, alpha);
    }

    private CharacterAppearance visitedLook() {
        CharacterAppearance look = ClientCharacterAppearanceCache
                .getAuthoritative(this.visit.playerId);
        return look != null
                && this.visit.characterId.equals(look.getCharacterId())
                ? look : null;
    }

    private void drawColumn(CharactersLayout layout,
                            CharacterProfileColumn column, UUID characterId,
                            int alpha) {
        LostTalesUiHitBox profile = layout.profile();
        revealHistory(column, characterId);
        int most = Math.max(0, column.height() - (int)profile.height);
        this.profileScroll = Math.max(0, Math.min(this.profileScroll, most));
        this.shownProfileScroll = glide(this.shownProfileScroll,
                this.profileScroll);
        int scrolled = whole(this.shownProfileScroll);
        float fraction = (float)(this.shownProfileScroll - scrolled);
        this.foldBox = column.foldBox(this.font, profile.left, profile.top
                - this.shownProfileScroll);
        boolean clipped = LostTalesUiClip.beginLocal(this.mc,
                (float)profile.left, (float)profile.top,
                (float)profile.right(), (float)profile.bottom());
        try {
            GL11.glPushMatrix();
            try {
                GL11.glTranslatef(0.0F, -fraction, 0.0F);
                column.draw(this.font, (int)profile.left, (int)profile.top
                        - scrolled, (int)profile.width, alpha);
            } finally {
                GL11.glPopMatrix();
            }
        } finally {
            LostTalesUiClip.end(clipped);
        }
    }

    private void revealHistory(CharacterProfileColumn column,
                               UUID characterId) {
        int folded = column.foldedHeight();
        int target = this.openHistories.contains(characterId) ? folded : 0;
        if (!characterId.equals(this.historyShown)
                || this.historyFolded == 0) {
            this.shownHistory = target;
        } else {
            this.shownHistory = glide(Math.min(folded, this.shownHistory),
                    target);
            if (Math.abs(this.shownHistory - target) < ARRIVED) {
                this.shownHistory = target;
            }
        }
        this.historyShown = characterId;
        this.historyFolded = folded;
        column.reveal(this.shownHistory);
    }

    private void flipHistory() {
        UUID characterId = this.historyShown;
        if (characterId == null) {
            return;
        }
        if (this.openHistories.remove(characterId)) {
            this.profileScroll = Math.max(0,
                    this.profileScroll - this.historyFolded);
        } else {
            this.openHistories.add(characterId);
        }
    }

    private boolean onFold(CharactersLayout layout, double x, double y) {
        return this.foldBox != null && this.foldBox.contains(x, y)
                && layout.profile().contains(x, y);
    }

    private static CharacterAppearance lookOf(UUID playerId,
                                              CharacterSummary character) {
        return character == null ? null : CharacterAppearance.preview(
                playerId, character.getRaceId(), character.getBodyTypeId(),
                character.getSkinId(), character.getArmsId(),
                character.getChestTypeId(),
                character.isMinecraftCapeVisible(),
                character.getCosmeticCapeId());
    }

    private void drawNote(LostTalesUiHitBox box, String text, int alpha) {
        int y = (int)box.top;
        for (Object line : this.font.listFormattedStringToWidth(text,
                Math.max(1, (int)box.width))) {
            LostTalesUiInk.drawText(this.font, String.valueOf(line),
                    (int)box.left, y, WindowStyle.asideRgb(), alpha);
            y += NOTE_LINE;
        }
    }

    @Override
    public boolean mousePressed(Minecraft minecraft, LostTalesUiHitBox box,
                                double x, double y, int button) {
        if (this.width < 0 || button != 0) {
            return false;
        }
        int pageX = pageX(box, x);
        int pageY = pageY(box, y);
        CharacterRosterSnapshot snapshot = snapshot();
        CharactersLayout layout = layout();
        CharacterRosterRows.Row row = snapshot == null ? null
                : rowAt(rows(snapshot), rosterList(layout), x - box.left,
                        y - box.top);
        if (row != null) {
            if (row.kind == CharacterRosterRows.Kind.LORE) {
                openLoreCharacters();
            } else {
                pick(row.key());
            }
            return true;
        }
        if (onFold(layout, x - box.left, y - box.top)) {
            flipHistory();
            return true;
        }
        return false;
    }

    @Override
    public boolean acts(LostTalesUiHitBox box, double x, double y) {
        if (this.width < 0) {
            return false;
        }
        CharactersLayout layout = layout();
        CharacterRosterSnapshot snapshot = snapshot();
        return snapshot != null && (rowAt(rows(snapshot), rosterList(layout),
                x - box.left, y - box.top) != null
                || onFold(layout, x - box.left, y - box.top));
    }

    @Override
    public void hidden() {
        if (!WindowLayout.isOpen(tab())) {
            this.openHistories.clear();
        }
    }

    @Override
    public boolean scroll(LostTalesUiHitBox box, double x, double y,
                          int lines) {
        if (lines == 0 || this.width < 0) {
            return false;
        }
        int pageX = pageX(box, x);
        int pageY = pageY(box, y);
        CharactersLayout layout = layout();
        if (rosterList(layout).contains(x - box.left, y - box.top)) {
            this.rosterScroll += WheelStep.pixels(WheelStep.menuRows(lines),
                    MenuWindow.rowHeight());
            return true;
        }
        if (layout.profile().contains(pageX, pageY)) {
            this.profileScroll = Math.max(0,
                    this.profileScroll + lines * NOTE_LINE);
            return true;
        }
        return false;
    }

    @Override
    public List<PageKeys.Area> keyAreas() {
        List<PageKeys.Area> areas = new ArrayList<PageKeys.Area>();
        areas.add(PageKeys.area("gui.losttales.page.characters",
                PageKeys.pageKey(PAGE_ID, "pick",
                        Keyboard.KEY_UP, PageKeys.OR, Keyboard.KEY_DOWN),
                PageKeys.pageKey(PAGE_ID, "refresh", Keyboard.KEY_R),
                PageKeys.pageKey(PAGE_ID, "light", Keyboard.KEY_L),
                PageKeys.pageKey(PAGE_ID, "wheel", PageKeys.WHEEL)));
        areas.add(Stage.keyArea());
        return areas;
    }

    @Override
    public boolean keyTyped(char typedChar, int keyCode) {
        if (this.width < 0) {
            return false;
        }
        if (keyCode == Keyboard.KEY_R) {
            refresh();
            return true;
        }
        if (keyCode == Keyboard.KEY_L) {
            Stage.toggleLight();
            return true;
        }
        if (keyCode == Keyboard.KEY_UP || keyCode == Keyboard.KEY_DOWN) {
            walkRows(keyCode == Keyboard.KEY_UP ? -1 : 1);
            return true;
        }
        return false;
    }

    private void walkRows(int step) {
        CharacterRosterSnapshot snapshot = snapshot();
        List<CharacterRosterRows.Row> pickable =
                new ArrayList<CharacterRosterRows.Row>();
        for (CharacterRosterRows.Row row : rows(snapshot)) {
            if (row.pickable()) {
                pickable.add(row);
            }
        }
        if (pickable.isEmpty()) {
            return;
        }
        int at = pickable.indexOf(CharacterRosterRows.atKey(pickable,
                this.pickedKey));
        int next = at < 0 ? 0 : Math.max(0, Math.min(pickable.size() - 1,
                at + step));
        pick(pickable.get(next).key());
    }

    @Override
    public int tone() {
        CharacterRosterSnapshot snapshot = snapshot();
        CharacterSummary played = snapshot == null ? null
                : snapshot.getActiveCharacter();
        return played == null ? LostTalesUiInk.IVORY
                : LotrFactionColors.forFactionId(played.getFactionId(),
                        LostTalesUiInk.IVORY);
    }

    @Override
    public ToolStrip.Panel panel() {
        return ROSTER_PANEL;
    }

    @Override
    public boolean isPanelOut() {
        return this.rosterOut && this.visit == null;
    }

    @Override
    public void resetPanel() {
        this.rosterOut = true;
    }

    @Override
    public void togglePanel() {
        if (this.visit != null) {
            endVisit();
            this.rosterOut = true;
            return;
        }
        this.rosterOut = !this.rosterOut;
    }

    @Override
    public String searchPrompt() {
        return I18n.format("gui.losttales.character.search");
    }

    @Override
    public void search(String words) {
        String typed = words == null ? "" : words.trim();
        if (typed.equals(this.query)) {
            return;
        }
        this.query = typed;
        this.rosterScroll = 0;
        if (typed.length() > 0) {
            endVisit();
            for (CharacterRosterRows.Row row : rows(snapshot())) {
                if (row.pickable()) {
                    pick(row.key());
                    break;
                }
            }
        }
    }

    @Override
    public int found() {
        return this.query.length() == 0 ? -1
                : CharacterRosterRows.found(rows(snapshot()));
    }

    @Override
    public boolean searchKey(int keyCode) {
        if (keyCode == Keyboard.KEY_UP || keyCode == Keyboard.KEY_DOWN) {
            walkRows(keyCode == Keyboard.KEY_UP ? -1 : 1);
            return true;
        }
        return keyCode == Keyboard.KEY_RETURN
                || keyCode == Keyboard.KEY_NUMPADENTER;
    }

    @Override
    public String findHeading() {
        return "gui.losttales.character.find";
    }

    @Override
    public List<MenuWindow.Entry> find(String words) {
        List<MenuWindow.Entry> found = new ArrayList<MenuWindow.Entry>();
        for (CharacterRosterRows.Row row : CharacterRosterRows.of(snapshot(),
                words)) {
            if (row.kind == CharacterRosterRows.Kind.CHARACTER) {
                found.add(new MenuWindow.Entry(row.key(),
                        row.character.getName()).withValue(
                        ClientCharacterDisplayNames.race(
                                row.character.getRaceId())));
            }
        }
        return found;
    }

    @Override
    public void show(String id) {
        endVisit();
        pick(id);
    }

    @Override
    public List<BarItem> barItems() {
        List<BarItem> items = new ArrayList<BarItem>(5);
        if (this.visit != null) {
            String back = I18n.format("gui.losttales.character.profile.back");
            items.add(BarItem.button(BACK, back, LostTalesUiSheet.AREA,
                    LostTalesUiSheet.AREA_HOVER).tip(back));
            return items;
        }
        CharacterRosterSnapshot snapshot = snapshot();
        String busy = isPending()
                ? I18n.format("gui.losttales.character.working")
                : snapshot != null && snapshot.isJournalHeld()
                ? I18n.format("gui.losttales.character.error.switch_journal_held") : "";
        if (snapshot == null) {
            String refresh = I18n.format("gui.losttales.character.refresh");
            items.add(orBusy(BarItem.button(REFRESH, refresh,
                    new ItemStack(Items.clock))
                    .tip(WindowBar.withKey(refresh, Keyboard.KEY_R)), busy));
            return items;
        }
        CharacterRosterRows.Row picked = picked(snapshot, rows(snapshot));
        if (picked != null && picked.kind == CharacterRosterRows.Kind.DELETED) {
            String restore = I18n.format("gui.losttales.character.restore");
            items.add(orBusy(BarItem.button(RESTORE, restore,
                    new ItemStack(Items.nether_star)).tip(I18n.format(
                            "gui.losttales.character.restore_tip",
                            picked.deleted.getName())),
                    CharacterRosterRows.firstEmptySlot(snapshot) < 0
                            ? I18n.format("gui.losttales.character.error.restore_no_slot")
                            : busy));
            return items;
        }
        CharacterSummary character = picked == null ? null : picked.character;
        boolean played = CharacterRosterRows.isPlayed(snapshot, picked);
        boolean lore = isLore(character);
        String name = character == null ? "" : character.getName();
        if (picked != null && picked.kind == CharacterRosterRows.Kind.EMPTY) {
            String create = I18n.format("gui.losttales.character.create");
            items.add(orBusy(BarItem.button(CREATE, create,
                    LostTalesUiSheet.PLUS, LostTalesUiSheet.PLUS_ADD)
                    .tip(create), busy));
        } else {
            String playAs = I18n.format("gui.losttales.character.play_as");
            BarItem item = BarItem.button(PLAY_AS, playAs,
                    new ItemStack(Items.name_tag))
                    .lit(played)
                    .tip(played ? I18n.format(
                            "gui.losttales.character.playing_as", name)
                            : I18n.format("gui.losttales.character.play_as_tip",
                                    name));
            items.add(character == null ? item.unavailable(I18n.format(
                    "gui.losttales.character.pick")) : played ? item
                    : orBusy(item, busy));
        }
        String edit = I18n.format("gui.losttales.character.profile_edit.button");
        items.add(orBusy(BarItem.button(EDIT, edit, new ItemStack(
                Items.feather)).tip(edit), character == null
                ? I18n.format("gui.losttales.character.pick")
                : lore ? I18n.format(
                        "gui.losttales.character.error.lore_character_cannot_edit")
                : busy));
        String look = I18n.format("gui.losttales.character.look.button");
        items.add(orBusy(BarItem.button(LOOK, look, new ItemStack(
                Items.leather_chestplate)).tip(look), character == null
                ? I18n.format("gui.losttales.character.pick")
                : lore ? I18n.format(
                        "gui.losttales.character.error.lore_character_keeps_look")
                : busy));
        String capes = I18n.format("gui.losttales.character.cape.button");
        items.add(orBusy(BarItem.button(CAPES, capes, new ItemStack(
                Items.leather)).tip(capes), character == null
                ? I18n.format("gui.losttales.character.pick") : busy));
        String delete = I18n.format("gui.losttales.character.delete");
        items.add(orBusy(BarItem.button(DELETE, delete,
                LostTalesUiSheet.TRASH, LostTalesUiSheet.TRASH_LIT)
                .tip(delete).ending(), character == null
                ? I18n.format("gui.losttales.character.pick")
                : lore ? I18n.format(
                        "gui.losttales.character.error.lore_character_cannot_delete")
                : played ? I18n.format(
                        "gui.losttales.character.error.delete_active_character")
                : busy));
        return items;
    }

    private static BarItem orBusy(BarItem item, String why) {
        return why == null || why.length() == 0 ? item : item.unavailable(why);
    }

    @Override
    public void barPressed(String id, int offer) {
        if (REFRESH.equals(id)) {
            refresh();
            return;
        }
        if (BACK.equals(id)) {
            endVisit();
            return;
        }
        CharacterRosterSnapshot snapshot = snapshot();
        if (snapshot == null || isPending()) {
            return;
        }
        CharacterRosterRows.Row picked = picked(snapshot, rows(snapshot));
        if (picked == null) {
            return;
        }
        CharacterSummary character = picked.character;
        if (CREATE.equals(id) && picked.kind == CharacterRosterRows.Kind.EMPTY) {
            CharacterEditorPage.openToCreate(picked.slot);
        } else if (PLAY_AS.equals(id) && character != null
                && !CharacterRosterRows.isPlayed(snapshot, picked)) {
            track(ClientCharacterNetwork.selectCharacter(
                    snapshot.getRevision(), character.getCharacterId()),
                    "gui.losttales.character.selecting");
        } else if (EDIT.equals(id) && character != null && !isLore(character)) {
            openEditor(character);
        } else if (LOOK.equals(id) && character != null && !isLore(character)) {
            CharacterEditorPage.openToChange(character.getCharacterId(),
                    EditorSection.SKIN);
        } else if (CAPES.equals(id) && character != null) {
            CharacterEditorPage.openToChange(character.getCharacterId(),
                    EditorSection.CAPES);
        } else if (DELETE.equals(id) && character != null
                && !isLore(character)
                && !CharacterRosterRows.isPlayed(snapshot, picked)) {
            askToDelete(snapshot, character);
        } else if (RESTORE.equals(id)
                && picked.kind == CharacterRosterRows.Kind.DELETED) {
            askToRestore(snapshot, picked.deleted);
        }
    }

    private void openEditor(CharacterSummary character) {
        WindowScreen screen = WindowScreen.current();
        OtherPage tab = tab();
        if (screen == null || tab == null) {
            return;
        }
        String key = character.getCharacterId().toString();
        SubWindow open = screen.subWindows().find(
                CharacterSubWindows.PROFILE_EDIT, key);
        ProfileEditWindow editor = open != null
                && open.content instanceof ProfileEditWindow
                ? (ProfileEditWindow)open.content
                : new ProfileEditWindow(character.getCharacterId());
        editor.restart();
        screen.openOverPage(tab, CharacterSubWindows.PROFILE_EDIT, key, editor);
    }

    private void openLoreCharacters() {
        WindowScreen screen = WindowScreen.current();
        OtherPage tab = tab();
        if (screen == null || tab == null) {
            return;
        }
        SubWindow open = screen.subWindows().find(CharacterSubWindows.LORE, "");
        LoreCharactersWindow lore = open != null
                && open.content instanceof LoreCharactersWindow
                ? (LoreCharactersWindow)open.content : new LoreCharactersWindow();
        lore.restart(this);
        screen.openOverPage(tab, CharacterSubWindows.LORE, "", lore);
    }

    private void askToRestore(final CharacterRosterSnapshot snapshot,
                              final DeletedCharacterSummary deleted) {
        WindowScreen screen = WindowScreen.current();
        if (screen == null) {
            return;
        }
        screen.ask(tab(),
                I18n.format("gui.losttales.character.restore_question",
                        deleted.getName()),
                I18n.format("gui.losttales.character.restore_detail"),
                I18n.format("gui.losttales.character.confirm_restore"),
                new Runnable() {
                    @Override
                    public void run() {
                        track(ClientCharacterNetwork.restoreCharacter(
                                snapshot.getRevision(),
                                deleted.getCharacterId()),
                                "gui.losttales.character.restoring");
                    }
                });
    }

    @Override
    public CharacterAppearance stageLook(UUID playerId) {
        if (this.visit != null) {
            CharacterAppearance look = visitedLook();
            return look == null ? null : CharacterAppearance.preview(playerId,
                    look.getRaceId(), look.getBodyTypeId(), look.getSkinId(),
                    look.getArmsId(), look.getChestTypeId(),
                    look.isMinecraftCapeVisible(), look.getCosmeticCapeId());
        }
        CharacterRosterSnapshot snapshot = snapshot();
        CharacterRosterRows.Row picked = snapshot == null ? null
                : picked(snapshot, rows(snapshot));
        if (picked == null || picked.character == null
                || CharacterRosterRows.isPlayed(snapshot, picked)) {
            return null;
        }
        return lookOf(playerId, picked.character);
    }

    @Override
    public StageSubject.Gear stageGear() {
        if (this.visit != null) {
            return StageSubject.Gear.NONE;
        }
        CharacterRosterSnapshot snapshot = snapshot();
        CharacterRosterRows.Row picked = snapshot == null ? null
                : picked(snapshot, rows(snapshot));
        if (picked == null || picked.character == null
                || CharacterRosterRows.isPlayed(snapshot, picked)) {
            return StageSubject.Gear.OWN;
        }
        return StageSubject.Gear.of(picked.character.getCharacterId());
    }

    @Override
    public StageShot stageShot() {
        return StageShot.FULL_FRONT;
    }

    @Override
    public String stageName() {
        if (this.visit != null) {
            return this.visit.name;
        }
        CharacterSummary character = pickedCharacter();
        return character == null ? "" : character.getName();
    }

    @Override
    public String stageFacts() {
        CharacterSummary character = this.visit == null ? pickedCharacter()
                : null;
        CharacterAppearance look = this.visit == null ? null : visitedLook();
        String raceId = character != null ? character.getRaceId()
                : look != null ? look.getRaceId() : "";
        if (raceId.length() == 0) {
            return "";
        }
        return I18n.format("gui.losttales.character.creator.nameplate.facts",
                ClientCharacterDisplayNames.race(raceId),
                ClientCharacterDisplayNames.bodyType(character != null
                        ? character.getBodyTypeId() : look.getBodyTypeId()),
                Integer.valueOf(Math.max(1, character != null
                        ? character.getAge() : look.getAge())));
    }

    private CharacterSummary pickedCharacter() {
        CharacterRosterSnapshot snapshot = snapshot();
        CharacterRosterRows.Row picked = snapshot == null ? null
                : picked(snapshot, rows(snapshot));
        return picked == null ? null : picked.character;
    }

    @Override
    public boolean isAvailable() {
        CharacterRosterSnapshot roster = ClientCharacterRosterCache.getSnapshot();
        return roster == null || !roster.isWaitingForFirstCharacter();
    }

    private void askToDelete(final CharacterRosterSnapshot snapshot,
                             final CharacterSummary character) {
        WindowScreen screen = WindowScreen.current();
        if (screen == null) {
            return;
        }
        screen.ask(tab(),
                I18n.format("gui.losttales.character.delete_question",
                        character.getName()),
                I18n.format("gui.losttales.character.delete_slot_remains"),
                I18n.format("gui.losttales.character.confirm_delete"),
                new Runnable() {
                    @Override
                    public void run() {
                        track(ClientCharacterNetwork.deleteCharacter(
                                snapshot.getRevision(),
                                character.getCharacterId()),
                                "gui.losttales.character.deleting");
                    }
                });
    }
}
