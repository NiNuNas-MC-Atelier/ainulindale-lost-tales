package com.ninuna.losttales.block.custom;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.BlockCake;
import net.minecraft.item.Item;
import net.minecraft.world.World;

public class LostTalesBlockCheeseWheel extends BlockCake {
    public LostTalesBlockCheeseWheel() {
        super();
        this.setHardness(0.5F);
        this.setStepSound(soundTypeCloth);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public Item getItem(World world, int x, int y, int z) {
        return Item.getItemFromBlock(this);
    }
}
