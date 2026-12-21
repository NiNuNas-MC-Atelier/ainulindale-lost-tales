package com.ninuna.losttales.item;

import com.ninuna.losttales.quest.QuestStarters;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.util.List;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

public class LostTalesItemQuestStarter extends Item {
    public LostTalesItemQuestStarter() {
        this.setMaxStackSize(1);
    }

    @Override
    public String getItemStackDisplayName(ItemStack stack) {
        String title = QuestStarters.titleOf(stack);
        return title.length() == 0 ? super.getItemStackDisplayName(stack)
                : StatCollector.translateToLocalFormatted("item.quest_starter.named", title);
    }

    @Override
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void addInformation(ItemStack stack, EntityPlayer player, List list,
                               boolean advancedTooltips) {
        String questId = QuestStarters.questIdOf(stack);
        if (questId.length() == 0) {
            list.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal(
                    "item.quest_starter.blank"));
            return;
        }
        list.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal(
                "item.quest_starter.use"));
        if (advancedTooltips) {
            list.add(EnumChatFormatting.DARK_GRAY + questId);
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerIcons(IIconRegister register) {
        this.itemIcon = register.registerIcon("paper");
    }
}
