package com.ninuna.losttales.client.armour;

import com.ninuna.losttales.armour.Armour;
import com.ninuna.losttales.armour.ArmourSlot;
import com.ninuna.losttales.armour.SetBonusesInForce;
import com.ninuna.losttales.client.gui.inventory.ContainerScreenAccess;
import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.gui.style.LostTalesUiCutName;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiItemIcon;
import com.ninuna.losttales.util.LostTalesLog;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.InventoryEffectRenderer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import org.lwjgl.opengl.GL11;

// Sits in the screen's button list so it's drawn under the slots and tooltip. It never takes a
// click.
@SideOnly(Side.CLIENT)
public final class SetBonusColumn extends GuiButton {
    private static final int ID = -24187;
    private static boolean failureLogged;

    private final GuiContainer screen;
    private boolean failed;

    public SetBonusColumn(GuiContainer screen) {
        super(ID, 0, 0, 0, 0, "");
        this.screen = screen;
        this.enabled = false;
    }

    @Override
    public boolean mousePressed(Minecraft minecraft, int mouseX, int mouseY) {
        return false;
    }

    @Override
    public void drawButton(Minecraft minecraft, int mouseX, int mouseY) {
        if (!this.visible || this.failed || minecraft == null || minecraft.thePlayer == null
                || minecraft.fontRenderer == null) {
            return;
        }
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        try {
            draw(minecraft, minecraft.thePlayer, mouseX, mouseY);
        } catch (ContainerScreenAccess.Unavailable unavailable) {
            this.failed = true;
        } catch (RuntimeException exception) {
            this.failed = true;
            if (!failureLogged) {
                failureLogged = true;
                LostTalesLog.warning("Could not draw the set bonuses beside %s: %s",
                        this.screen.getClass().getName(), exception.toString());
            }
        } finally {
            GL11.glPopAttrib();
        }
    }

    private void draw(Minecraft minecraft, EntityPlayer player, int mouseX, int mouseY)
            throws ContainerScreenAccess.Unavailable {
        List<SetBonusesInForce.Entry> entries = SetBonusesInForce.of(Armour.worn(player),
                Armour.settings(player));
        if (entries.isEmpty()) {
            return;
        }
        int[] lines = new int[entries.size()];
        for (int index = 0; index < lines.length; index++) {
            lines[index] = entries.get(index).effectLines();
        }
        List<SetBonusColumnLayout.Box> boxes = SetBonusColumnLayout.place(
                ContainerScreenAccess.guiLeft(this.screen),
                ContainerScreenAccess.guiTop(this.screen), this.screen.height,
                potionsShown(player), lines);
        ItemStack icon = icon(player);
        for (int index = 0; index < boxes.size(); index++) {
            drawEntry(minecraft, entries.get(index), boxes.get(index), icon, mouseX, mouseY);
        }
    }

    private int potionsShown(EntityPlayer player) throws ContainerScreenAccess.Unavailable {
        if (!(this.screen instanceof InventoryEffectRenderer)
                || !ContainerScreenAccess.showsEffects((InventoryEffectRenderer) this.screen)) {
            return 0;
        }
        return player.getActivePotionEffects().size();
    }

    private void drawEntry(Minecraft minecraft, SetBonusesInForce.Entry entry,
                           SetBonusColumnLayout.Box box, ItemStack icon, int mouseX, int mouseY) {
        WindowStyle.drawPopup(box.left, box.top, box.right(), box.bottom(), 1.0F);
        if (icon != null) {
            LostTalesUiInk.beginContent();
            LostTalesUiItemIcon.drawFitted(minecraft, icon, box.iconLeft(), box.iconTop(),
                    SetBonusColumnLayout.ICON, 255);
        }
        LostTalesUiInk.beginContent();
        FontRenderer font = minecraft.fontRenderer;
        boolean rested = LostTalesUiHitBox.contains(mouseX, mouseY, box.left, box.top,
                box.width, box.height);
        String key = entry.key();
        LostTalesUiCutName.drawText(font, SetBonusWords.name(entry), box.textLeft(),
                box.textTop(), box.textRoom(), LostTalesUiInk.IVORY, 255, this, key, rested);
        List<String> effects = SetBonusWords.effects(entry);
        for (int line = 0; line < box.effectLines && line < effects.size(); line++) {
            LostTalesUiCutName.drawText(font, effects.get(line), box.textLeft(),
                    box.textTop() + (line + 1) * WindowStyle.LINE_HEIGHT, box.textRoom(),
                    WindowStyle.asideRgb(), 255, this, key + "#" + line, rested);
        }
    }

    private static ItemStack icon(EntityPlayer player) {
        ItemStack helmet = player.getCurrentArmor(ArmourSlot.HELMET.getInventoryIndex());
        if (helmet != null) {
            return helmet;
        }
        for (ArmourSlot slot : ArmourSlot.values()) {
            ItemStack worn = player.getCurrentArmor(slot.getInventoryIndex());
            if (worn != null) {
                return worn;
            }
        }
        return null;
    }
}
