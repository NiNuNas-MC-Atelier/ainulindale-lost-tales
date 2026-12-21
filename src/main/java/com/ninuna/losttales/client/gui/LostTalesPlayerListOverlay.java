package com.ninuna.losttales.client.gui;

import com.ninuna.losttales.gui.style.LostTalesUiCornerMark;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.character.sync.CharacterAppearance;
import com.ninuna.losttales.chat.ChatPresenceIdentity;
import com.ninuna.losttales.client.character.ClientCharacterAppearanceCache;
import com.ninuna.losttales.client.render.player.LostTalesCharacterHeadIconRenderer;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.client.chat.ChatPresenceMark;
import com.ninuna.losttales.client.chat.ClientChatPresence;
import com.ninuna.losttales.client.chat.LostTalesChatVisualStyle;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiPlayerInfo;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.StatCollector;
import org.lwjgl.opengl.GL11;

public final class LostTalesPlayerListOverlay extends Gui {
    static final int MAX_ROWS = 20;
    static final int LIST_WIDTH = 300;
    static final int MAX_COLUMN_WIDTH = 150;
    static final int ROW_HEIGHT = 9;
    static final int TOP = 10;
    static final int HEAD_SIZE = 8;
    static final int ICON_WIDTH = HEAD_SIZE + LostTalesUiCornerMark.OVERHANG_X;
    static final int HEAD_GAP = 2;
    private static final int PING_WIDTH = 10;
    private static final int PING_HEIGHT = 8;
    private static final int PING_ICON_V = 176;
    private static final int PANEL_ARGB =
            LostTalesColors.withAlpha(LostTalesColors.PLUM_BLACK, 0x80);
    private static final int CELL_ARGB =
            LostTalesColors.withAlpha(LostTalesColors.IVORY, 0x20);
    static final float GHOST_OPACITY = 0.5F;

    private static final LostTalesPlayerListOverlay DRAWER =
            new LostTalesPlayerListOverlay();

    private LostTalesPlayerListOverlay() {}

    public static boolean draw(Minecraft minecraft, int width) {
        if (minecraft == null || minecraft.thePlayer == null
                || minecraft.theWorld == null || minecraft.fontRenderer == null
                || minecraft.thePlayer.sendQueue == null) {
            return false;
        }
        NetHandlerPlayClient handler = minecraft.thePlayer.sendQueue;
        @SuppressWarnings("unchecked")
        List<GuiPlayerInfo> players =
                new ArrayList<GuiPlayerInfo>(handler.playerInfoList);
        List<GuiPlayerInfo> ghosts = new ArrayList<GuiPlayerInfo>();
        Iterator<GuiPlayerInfo> listed = players.iterator();
        while (listed.hasNext()) {
            GuiPlayerInfo player = listed.next();
            if (isGhost(ClientCharacterAppearanceCache.appearanceFor(player.name))) {
                listed.remove();
                ghosts.add(player);
            }
        }
        players.addAll(ghosts);
        int maxPlayers = handler.currentServerMaxPlayers;
        int columns = columns(maxPlayers);
        int rows = rows(maxPlayers, columns);
        int columnWidth = columnWidth(columns);
        int left = LostTalesUiInk.centredStart(width,
                columns * columnWidth + 1) + 1;
        Scoreboard scoreboard = minecraft.theWorld.getScoreboard();
        ScoreObjective objective = scoreboard.func_96539_a(0);
        FontRenderer font = minecraft.fontRenderer;
        drawRect(left - 1, TOP - 1, left + columnWidth * columns,
                TOP + ROW_HEIGHT * rows, PANEL_ARGB);
        for (int index = 0; index < maxPlayers; index++) {
            int x = left + index % columns * columnWidth;
            int y = TOP + index / columns * ROW_HEIGHT;
            drawRect(x, y, x + columnWidth - 1, y + 8, CELL_ARGB);
            if (index >= players.size()) {
                continue;
            }
            GuiPlayerInfo player = players.get(index);
            CharacterAppearance appearance =
                    ClientCharacterAppearanceCache.appearanceFor(player.name);
            boolean ghost = isGhost(appearance);
            float strength = ghost ? GHOST_OPACITY : 1.0F;
            int textAlpha = Math.round(255 * strength);
            LostTalesUiInk.beginContent();
            boolean known = appearance != null
                    && appearance.getPlayerId() != null;
            if (known) {
                ChatPresenceMark.beginHeadCut(x, y, HEAD_SIZE);
            }
            try {
                drawHead(minecraft, appearance, x, y, strength);
            } finally {
                if (known) {
                    ChatPresenceMark.endHeadCut();
                }
            }
            if (known) {
                ChatPresenceMark.draw(x, y, HEAD_SIZE,
                        ClientChatPresence.presenceOf(
                                appearance.getPlayerId(),
                                ChatPresenceIdentity.character(
                                        appearance.getCharacterId())),
                        textAlpha);
            }
            int nameX = x + ICON_WIDTH + HEAD_GAP;
            ScorePlayerTeam team = scoreboard.getPlayersTeam(player.name);
            String shown = ScorePlayerTeam.formatPlayerName(team,
                    shownNameOf(appearance, player.name));
            LostTalesUiInk.beginContent();
            font.drawStringWithShadow(shown, nameX, y,
                    textAlpha << 24 | LostTalesColors.TEXT_BRIGHT & 0xFFFFFF);
            if (ghost) {
                String doing = StatCollector.translateToLocal(
                        "gui.losttales.character.ghost");
                int doingX = nameX + font.getStringWidth(shown) + 5;
                if (doingX + font.getStringWidth(doing)
                        <= x + columnWidth - PING_WIDTH - 2 - 5) {
                    font.drawStringWithShadow(doing, doingX, y,
                            textAlpha << 24 | LostTalesChatVisualStyle.asideRgb());
                }
            }
            if (objective != null && !ghost) {
                int endX = nameX + font.getStringWidth(shown) + 5;
                int maxX = x + columnWidth - PING_WIDTH - 2 - 5;
                if (maxX - endX > 5) {
                    Score score = scoreboard.func_96529_a(player.name, objective);
                    String points = String.valueOf(score.getScorePoints());
                    font.drawStringWithShadow(points,
                            maxX - font.getStringWidth(points), y,
                            LostTalesColors.GOLD);
                }
            }
            LostTalesUiInk.beginContent();
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            minecraft.getTextureManager().bindTexture(Gui.icons);
            DRAWER.zLevel += 100.0F;
            DRAWER.drawTexturedModalRect(x + columnWidth - PING_WIDTH - 2, y, 0,
                    PING_ICON_V + pingIndex(player.responseTime) * PING_HEIGHT,
                    PING_WIDTH, PING_HEIGHT);
            DRAWER.zLevel -= 100.0F;
        }
        return true;
    }

    static boolean isGhost(CharacterAppearance appearance) {
        return appearance != null && appearance.isAccount();
    }

    static String shownNameOf(CharacterAppearance appearance, String account) {
        String character = appearance == null || !appearance.hasCharacter()
                ? "" : appearance.getCharacterName().trim();
        return character.length() == 0 ? account : character;
    }

    private static void drawHead(Minecraft minecraft, CharacterAppearance appearance,
                                 int x, int y, float strength) {
        if (appearance == null || appearance.getPlayerId() == null) {
            return;
        }
        if (appearance.hasCharacter() && appearance.getSkinId().length() > 0) {
            LostTalesCharacterHeadIconRenderer.drawSnapshotHead(minecraft,
                    appearance.getPlayerId(), appearance.getSkinId(), x, y,
                    HEAD_SIZE, 1.0F, strength);
        } else {
            LostTalesCharacterHeadIconRenderer.drawAccountHead(minecraft,
                    appearance.getPlayerId(), x, y, HEAD_SIZE, 1.0F, strength);
        }
    }

    static int columns(int maxPlayers) {
        int columns = 1;
        while (rows(maxPlayers, columns) > MAX_ROWS) {
            columns++;
        }
        return columns;
    }

    static int rows(int maxPlayers, int columns) {
        return columns <= 1 ? maxPlayers : (maxPlayers + columns - 1) / columns;
    }

    static int columnWidth(int columns) {
        return Math.min(MAX_COLUMN_WIDTH, LIST_WIDTH / Math.max(1, columns));
    }

    static int pingIndex(int ping) {
        if (ping < 0) {
            return 5;
        }
        if (ping < 150) {
            return 0;
        }
        if (ping < 300) {
            return 1;
        }
        if (ping < 600) {
            return 2;
        }
        if (ping < 1000) {
            return 3;
        }
        return 4;
    }
}
