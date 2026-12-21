package com.ninuna.losttales.block.tileentity;

import net.minecraft.inventory.IInventory;
import org.junit.Test;

import static org.junit.Assert.assertFalse;

public final class LostTalesTileEntityMissiveBoardTest {

    @Test
    public void theBoardIsNoInventory() {
        assertFalse(IInventory.class.isAssignableFrom(
                LostTalesTileEntityMissiveBoard.class));
    }
}
