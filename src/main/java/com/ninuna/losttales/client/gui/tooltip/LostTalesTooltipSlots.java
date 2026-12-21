package com.ninuna.losttales.client.gui.tooltip;

import com.ninuna.losttales.block.vessel.VesselTooltip;
import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.gui.style.LostTalesUiFramedButton;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiItemIcon;
import com.ninuna.losttales.gui.style.LostTalesUiRules;
import com.ninuna.losttales.gui.style.LostTalesUiWindowFrame;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.item.ItemStack;
import org.lwjgl.opengl.GL11;

// A line can't carry NBT, so the stacks wait here under an id. The marks are private-use characters
// the font draws as nothing, so other renderers still show the words.
@SideOnly(Side.CLIENT)
public final class LostTalesTooltipSlots {
    static final char BLOCK = '';
    static final char PANEL = '';
    private static final int ID_BASE = 0xE400;
    private static final int ID_MASK = 0xFFFF;
    static final int KEPT = 16;

    public static final int SLOT_SIZE = LostTalesUiItemIcon.ICON_TEXELS + 2;
    public static final int SLOT_GAP = WindowStyle.DIVIDER_WIDTH;
    private static final int ITEM_INSET = (SLOT_SIZE - LostTalesUiItemIcon.ICON_TEXELS) / 2;
    static final int OUTER_RING = LostTalesUiFramedButton.EDGE
            - LostTalesUiWindowFrame.EDGE_WIDTH;
    static final int SLOTS_INSET = LostTalesUiFramedButton.INSET - OUTER_RING;
    // Vanilla's count placement.
    private static final int COUNT_RIGHT = LostTalesUiItemIcon.ICON_TEXELS + 1;
    private static final int COUNT_TOP = 9;

    private static final Slots[] KEPT_SLOTS = new Slots[KEPT];
    private static int nextId;
    private static Slots newest;

    static final class Slots {
        final int id;
        final ItemStack[] stacks;
        final String more;
        final VesselTooltip.Grid grid;
        final int width;
        final int height;

        Slots(int id, ItemStack[] stacks, String more) {
            this.id = id;
            this.stacks = stacks;
            this.more = more;
            this.grid = VesselTooltip.grid(stacks.length, SLOT_SIZE, SLOT_GAP);
            this.width = this.grid.width + 2 * SLOTS_INSET;
            this.height = this.grid.height + 2 * SLOTS_INSET;
        }

        boolean holds(ItemStack[] others, String otherMore) {
            if (others.length != this.stacks.length || !(this.more == null
                    ? otherMore == null : this.more.equals(otherMore))) {
                return false;
            }
            for (int slot = 0; slot < others.length; slot++) {
                if (!ItemStack.areItemStacksEqual(this.stacks[slot], others[slot])) {
                    return false;
                }
            }
            return true;
        }
    }

    private LostTalesTooltipSlots() {}

    public static List<String> mark(ItemStack[] stacks, String more,
                                    List<String> lines) {
        List<String> words = lines == null ? new ArrayList<String>() : lines;
        if (words.isEmpty() || stacks == null || stacks.length == 0
                || !LostTalesTooltipIcons.isAvailable()) {
            return words;
        }
        int id = keep(stacks, more);
        List<String> marked = new ArrayList<String>(words.size());
        for (int index = 0; index < words.size(); index++) {
            String line = words.get(index);
            marked.add(index == 0
                    ? String.valueOf(BLOCK) + PANEL + idChars(id) + line
                    : BLOCK + line);
        }
        return marked;
    }

    public static synchronized void clear() {
        for (int index = 0; index < KEPT; index++) {
            KEPT_SLOTS[index] = null;
        }
        newest = null;
        nextId = 0;
    }

    static synchronized int keep(ItemStack[] stacks, String more) {
        if (newest != null && newest.holds(stacks, more)) {
            return newest.id;
        }
        ItemStack[] copies = new ItemStack[stacks.length];
        for (int slot = 0; slot < stacks.length; slot++) {
            copies[slot] = stacks[slot] == null ? null : stacks[slot].copy();
        }
        int id = nextId;
        nextId = (nextId + 1) & ID_MASK;
        newest = new Slots(id, copies, more);
        KEPT_SLOTS[id % KEPT] = newest;
        return id;
    }

    static boolean inBlock(String line) {
        return line != null && line.indexOf(BLOCK) >= 0;
    }

    static synchronized Slots slotsOf(String line) {
        int at = line == null ? -1 : line.indexOf(PANEL);
        if (at < 0 || at + 2 >= line.length()) {
            return null;
        }
        int high = line.charAt(at + 1) - ID_BASE;
        int low = line.charAt(at + 2) - ID_BASE;
        if (high < 0 || high > 255 || low < 0 || low > 255) {
            return null;
        }
        int id = high << 8 | low;
        Slots kept = KEPT_SLOTS[id % KEPT];
        return kept != null && kept.id == id ? kept : null;
    }

    static String words(String line) {
        if (line == null) {
            return "";
        }
        StringBuilder words = new StringBuilder(line.length());
        for (int index = 0; index < line.length(); index++) {
            char at = line.charAt(index);
            if (at == PANEL) {
                index += 2;
            } else if (at != BLOCK) {
                words.append(at);
            }
        }
        return words.toString();
    }

    private static String idChars(int id) {
        return String.valueOf((char)(ID_BASE + (id >> 8 & 255)))
                + (char)(ID_BASE + (id & 255));
    }

    static void draw(Minecraft minecraft, FontRenderer font, Slots slots,
                     int x, int y) {
        VesselTooltip.Grid grid = slots.grid;
        LostTalesUiFramedButton.drawInk(x - OUTER_RING, y - OUTER_RING,
                slots.width + 2 * OUTER_RING, slots.height + 2 * OUTER_RING,
                0.0F, 255);
        int gridX = x + SLOTS_INSET;
        int gridY = y + SLOTS_INSET;
        drawHairlines(grid, gridX, gridY);
        GL11.glPushAttrib(GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_ENABLE_BIT);
        try {
            // Clears depth so nothing the screen drew hides the slots, and the items' depth doesn't
            // hide what follows.
            clearDepth();
            for (int slot = 0; slot < grid.slots; slot++) {
                ItemStack stack = slots.stacks[slot];
                if (stack != null) {
                    LostTalesUiItemIcon.drawFitted(minecraft, stack,
                            gridX + grid.slotX(slot) + ITEM_INSET,
                            gridY + grid.slotY(slot) + ITEM_INSET,
                            LostTalesUiItemIcon.ICON_TEXELS, 255);
                }
            }
            clearDepth();
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            for (int slot = 0; slot < grid.slots; slot++) {
                ItemStack stack = slots.stacks[slot];
                if (stack != null) {
                    drawOverlay(minecraft, font, stack,
                            gridX + grid.slotX(slot) + ITEM_INSET,
                            gridY + grid.slotY(slot) + ITEM_INSET);
                }
            }
        } finally {
            GL11.glPopAttrib();
        }
    }

    private static void drawHairlines(VesselTooltip.Grid grid, int x, int y) {
        for (int slot = 0; slot + 1 < grid.slots; slot++) {
            if (grid.slotY(slot + 1) == grid.slotY(slot)) {
                WindowStyle.drawDivider(x + grid.slotX(slot) + grid.size,
                        y + grid.slotY(slot), grid.size,
                        WindowStyle.DIVIDER_ALPHA);
            }
        }
        for (int row = 1; row < grid.rows; row++) {
            int top = y + row * (grid.size + grid.gap) - grid.gap;
            LostTalesUiRules.drawRule(x, x + grid.width, top, top + grid.gap,
                    WindowStyle.DIVIDER_ALPHA);
        }
    }

    private static void clearDepth() {
        GL11.glDepthMask(true);
        GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
    }

    private static void drawOverlay(Minecraft minecraft, FontRenderer font,
                                    ItemStack stack, int x, int y) {
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT
                | GL11.GL_COLOR_BUFFER_BIT);
        try {
            RenderItem.getInstance().renderItemOverlayIntoGUI(font,
                    minecraft.getTextureManager(), stack, x, y, "");
        } catch (RuntimeException ignored) {
            // A broken modded bar must never take the tooltip down.
        } finally {
            GL11.glPopAttrib();
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        }
        if (stack.stackSize > 1) {
            String count = String.valueOf(stack.stackSize);
            LostTalesUiInk.drawText(font, count,
                    x + COUNT_RIGHT - font.getStringWidth(count),
                    y + COUNT_TOP, LostTalesUiInk.IVORY, 255);
        }
    }
}
