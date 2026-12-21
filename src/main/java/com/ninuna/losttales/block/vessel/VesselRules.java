package com.ninuna.losttales.block.vessel;

public final class VesselRules {
    public static final int EMPTY_STACK_LIMIT = 16;
    public static final int FILLED_STACK_LIMIT = 1;

    public enum Way {
        QUICK_LOOT,
        BREAKING,
        RIGHT_CLICK,
        HOPPER
    }

    public enum Break {
        SPILL_AND_DROP_EMPTY,
        SPILL,
        DROP_FILLED,
        DROP_EMPTY,
        NOTHING;

        public boolean spills() {
            return this == SPILL_AND_DROP_EMPTY || this == SPILL;
        }

        public boolean dropsEmptyVessel() {
            return this == SPILL_AND_DROP_EMPTY || this == DROP_EMPTY;
        }
    }

    private VesselRules() {}

    public static boolean givesUp(Way way, boolean sealed) {
        if (way == null) {
            return false;
        }
        return sealed ? way == Way.BREAKING : way == Way.QUICK_LOOT;
    }

    public static Break onBreak(boolean sealed, boolean holdsItems,
                                boolean byCreativePlayer, boolean blocksDrop) {
        boolean vesselDrops = blocksDrop && !byCreativePlayer;
        if (!holdsItems) {
            return vesselDrops ? Break.DROP_EMPTY : Break.NOTHING;
        }
        if (sealed) {
            return vesselDrops ? Break.SPILL_AND_DROP_EMPTY : Break.SPILL;
        }
        return blocksDrop ? Break.DROP_FILLED : Break.SPILL;
    }

    public static int stackLimit(boolean holdsItems) {
        return holdsItems ? FILLED_STACK_LIMIT : EMPTY_STACK_LIMIT;
    }

    public static boolean mayHold(boolean isVessel, boolean vesselHoldsItems) {
        return !(isVessel && vesselHoldsItems);
    }
}
