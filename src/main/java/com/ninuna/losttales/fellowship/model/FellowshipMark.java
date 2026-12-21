package com.ninuna.losttales.fellowship.model;

import java.util.UUID;

public final class FellowshipMark {

    public static final int CURRENT_DATA_VERSION = 1;
    public static final int MAX_PER_FELLOWSHIP = 4;
    public static final int MAX_NAME_LENGTH = Fellowship.MAX_NAME_LENGTH;
    public static final double MAX_HORIZONTAL_COORDINATE = 30000000.0D;
    public static final String MARKER_ID_PREFIX = "fellowship_mark:";

    private final UUID markId;
    private final FellowshipMarkKind kind;
    private final UUID fellowshipId;
    private final String name;
    private final UUID placedBy;
    private final int dimensionId;
    private final double x;
    private final double z;
    private final long placedAt;

    private FellowshipMark(UUID markId, FellowshipMarkKind kind, UUID fellowshipId,
                           String name, UUID placedBy, int dimensionId, double x,
                           double z, long placedAt) {
        if (markId == null || kind == null || placedBy == null) {
            throw new IllegalArgumentException("a mark needs its id, kind and placer");
        }
        if (kind == FellowshipMarkKind.FELLOWSHIP
                ? fellowshipId == null || !isValidName(name)
                : fellowshipId != null || name == null || name.length() > 0) {
            throw new IllegalArgumentException(kind == FellowshipMarkKind.FELLOWSHIP
                    ? "a fellowship's mark needs its fellowship and a short name"
                    : "a go-here mark must not have a fellowship or a name");
        }
        if (!isValidPosition(x, z)) {
            throw new IllegalArgumentException("mark position is invalid");
        }
        this.markId = markId;
        this.kind = kind;
        this.fellowshipId = fellowshipId;
        this.name = name;
        this.placedBy = placedBy;
        this.dimensionId = dimensionId;
        this.x = x;
        this.z = z;
        this.placedAt = Math.max(0L, placedAt);
    }

    public static FellowshipMark goHere(UUID markId, UUID owner, int dimensionId,
                                        double x, double z, long placedAt) {
        return new FellowshipMark(markId, FellowshipMarkKind.GO_HERE, null, "", owner,
                dimensionId, x, z, placedAt);
    }

    public static FellowshipMark ofFellowship(UUID markId, UUID fellowshipId, String name,
                                              UUID placedBy, int dimensionId, double x,
                                              double z, long placedAt) {
        return new FellowshipMark(markId, FellowshipMarkKind.FELLOWSHIP, fellowshipId,
                name, placedBy, dimensionId, x, z, placedAt);
    }

    public UUID getMarkId() {
        return this.markId;
    }

    public FellowshipMarkKind getKind() {
        return this.kind;
    }

    public boolean isGoHere() {
        return this.kind == FellowshipMarkKind.GO_HERE;
    }

    public UUID getFellowshipId() {
        return this.fellowshipId;
    }

    public String getName() {
        return this.name;
    }

    public UUID getPlacedBy() {
        return this.placedBy;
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

    public long getPlacedAt() {
        return this.placedAt;
    }

    public FellowshipMark movedTo(int dimension, double newX, double newZ,
                                  UUID by, long now) {
        return new FellowshipMark(this.markId, this.kind, this.fellowshipId, this.name,
                isGoHere() ? this.placedBy : by, dimension, newX, newZ, now);
    }

    public boolean standsAt(int dimension, double atX, double atZ) {
        return this.dimensionId == dimension
                && Double.doubleToLongBits(this.x) == Double.doubleToLongBits(atX)
                && Double.doubleToLongBits(this.z) == Double.doubleToLongBits(atZ);
    }

    public String getMarkerId() {
        return MARKER_ID_PREFIX + this.markId;
    }

    // No @ or square brackets, since the fellowship's conversation names each mark.
    public static boolean isValidName(String name) {
        return Fellowship.isWellFormedName(name)
                && name.indexOf('@') < 0 && name.indexOf('[') < 0
                && name.indexOf(']') < 0;
    }

    public static boolean isValidPosition(double x, double z) {
        return Double.isFinite(x) && Double.isFinite(z)
                && Math.abs(x) <= MAX_HORIZONTAL_COORDINATE
                && Math.abs(z) <= MAX_HORIZONTAL_COORDINATE;
    }
}
