package com.ninuna.losttales.block.tileentity;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.ninuna.losttales.LostTalesMetaData;
import java.util.HashSet;
import java.util.Set;
import org.junit.Test;

public final class ELostTalesTileEntityTest {

    @Test
    public void everyTileEntityIdCarriesTheModPrefix() {
        for (ELostTalesTileEntity tileEntity : ELostTalesTileEntity.values()) {
            assertTrue(tileEntity.getId(),
                    tileEntity.getId().startsWith(LostTalesMetaData.MOD_ID + "_"));
        }
    }

    @Test
    public void eachTileEntitySavesUnderItsPrefixedId() {
        assertEquals("losttales_pot", ELostTalesTileEntity.URN.getId());
        assertEquals("losttales_lamp", ELostTalesTileEntity.LAMP.getId());
        assertEquals("losttales_statue", ELostTalesTileEntity.STATUE.getId());
        assertEquals("losttales_plushie", ELostTalesTileEntity.PLUSHIE.getId());
        assertEquals("losttales_missive_board", ELostTalesTileEntity.MISSIVE_BOARD.getId());
        assertEquals("losttales_waystone", ELostTalesTileEntity.WAYSTONE.getId());
    }

    @Test
    public void noTwoTileEntitiesShareAnId() {
        Set<String> ids = new HashSet<String>();
        for (ELostTalesTileEntity tileEntity : ELostTalesTileEntity.values()) {
            assertTrue(tileEntity.getId(), ids.add(tileEntity.getId()));
        }
    }
}
