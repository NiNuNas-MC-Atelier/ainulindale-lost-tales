package com.ninuna.losttales.world.structure.odane;

import com.ninuna.losttales.world.waystone.LostTalesStructureScan;
import com.ninuna.losttales.world.waystone.LostTalesWaystoneHouse;
import java.util.List;

// The same glowstone_house a generated waystone stands in, so a server's own file of that name
// replaces it here too.
public final class OdaneHousePlan {
    public static final String HOUSE_ID = "losttales:glowstone_house";
    public static final int MAX_GROUND_STEP = 2;

    public interface Houses {
        LostTalesWaystoneHouse get(String id);
    }

    private final LostTalesWaystoneHouse house;

    private OdaneHousePlan(LostTalesWaystoneHouse house) {
        this.house = house;
    }

    public static OdaneHousePlan from(Houses houses) {
        return houses == null ? null : of(houses.get(HOUSE_ID));
    }

    public static OdaneHousePlan of(LostTalesWaystoneHouse house) {
        return house == null || house.getBlocks().isEmpty() ? null : new OdaneHousePlan(house);
    }

    public List<LostTalesStructureScan.Block> getBlocks() { return this.house.getBlocks(); }
    public int getMinX() { return this.house.getMinX(); }
    public int getMaxX() { return this.house.getMaxX(); }
    public int getMinZ() { return this.house.getMinZ(); }
    public int getMaxZ() { return this.house.getMaxZ(); }
    public int getClearance() { return this.house.getClearance(); }
    public int[] getResident() { return this.house.getWaystone(); }

    public static boolean isLevelEnough(int lowest, int highest) {
        return highest - lowest <= MAX_GROUND_STEP;
    }
}
