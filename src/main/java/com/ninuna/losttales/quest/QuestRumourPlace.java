package com.ninuna.losttales.quest;

import com.ninuna.losttales.mapmarker.LostTalesMapMarkerNames;

public final class QuestRumourPlace {
    private final String questId;
    private final String markerId;
    private final String name;
    private final String namedAfter;
    private final int dimensionId;
    private final double x;
    private final double z;

    public QuestRumourPlace(String questId, String markerId, String name,
                            String namedAfter, int dimensionId, double x,
                            double z) {
        this.questId = questId == null ? "" : questId;
        this.markerId = markerId == null ? "" : markerId;
        this.name = name == null ? "" : name;
        this.namedAfter = namedAfter == null ? "" : namedAfter;
        this.dimensionId = dimensionId;
        this.x = x;
        this.z = z;
    }

    public String getQuestId() {
        return this.questId;
    }

    public String getMarkerId() {
        return this.markerId;
    }

    public boolean isMarker() {
        return this.markerId.length() > 0;
    }

    public String getName() {
        return this.name;
    }

    public String getNamedAfter() {
        return this.namedAfter;
    }

    public int getDimensionId() {
        return this.dimensionId;
    }

    public double getX() {
        return this.x;
    }

    public double getZ() {
        return this.z;
    }

    public boolean isValid() {
        return this.questId.length() > 0
                && (isMarker() || this.name.length() == 0
                        && this.namedAfter.length() == 0)
                && Double.isFinite(this.x) && Double.isFinite(this.z);
    }

    public String shownName() {
        if (!isMarker()) {
            return "";
        }
        return LostTalesMapMarkerNames.component(this.markerId, this.name,
                this.namedAfter).getUnformattedText();
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof QuestRumourPlace)) {
            return false;
        }
        QuestRumourPlace that = (QuestRumourPlace) other;
        return this.questId.equals(that.questId)
                && this.markerId.equals(that.markerId)
                && this.name.equals(that.name)
                && this.namedAfter.equals(that.namedAfter)
                && this.dimensionId == that.dimensionId
                && Double.compare(this.x, that.x) == 0
                && Double.compare(this.z, that.z) == 0;
    }

    @Override
    public int hashCode() {
        int hash = this.questId.hashCode();
        hash = hash * 31 + this.markerId.hashCode();
        hash = hash * 31 + this.name.hashCode();
        hash = hash * 31 + this.namedAfter.hashCode();
        hash = hash * 31 + this.dimensionId;
        long xBits = Double.doubleToLongBits(this.x);
        long zBits = Double.doubleToLongBits(this.z);
        hash = hash * 31 + (int) (xBits ^ (xBits >>> 32));
        return hash * 31 + (int) (zBits ^ (zBits >>> 32));
    }
}
