package com.ninuna.losttales.mapmarker;

public final class LostTalesMapMarkerDefinition {
    public static final double AUTOMATIC_Y =
            LostTalesMapMarkerHeightResolver.AUTOMATIC_Y;
    public static final int MIN_PRIORITY = -1000000;
    public static final int MAX_PRIORITY = 1000000;

    private final String id;
    private final String name;
    private final String iconName;
    private final String colorName;
    private final String categoryName;
    private final String description;
    private final boolean hasFastTravel;
    private final int dimensionId;
    private final double x;
    private final double y;
    private final double z;
    private final double compassFadeInRadius;
    private final double discoveryRadius;
    private final boolean hiddenUntilDiscovered;
    private final boolean discoverable;
    private final boolean requiresRegionUnlock;
    private final LostTalesMapMarkerSource source;
    private final boolean hasWaystone;
    private final String waystoneStructureType;
    private final int priority;
    private final String namedAfter;

    public LostTalesMapMarkerDefinition(String id, String name, String iconName, String colorName, int dimensionId, double x, double y, double z, boolean hiddenUntilDiscovered) {
        this(id, name, iconName, colorName, "", "", false,
                dimensionId, x, y, z, 128.0D, 8.0D,
                hiddenUntilDiscovered, hiddenUntilDiscovered, false,
                LostTalesMapMarkerSource.QUEST_GIVER, false, "", 0);
    }

    public LostTalesMapMarkerDefinition(String id, String name,
                                        String iconName, String colorName,
                                        String categoryName,
                                        String description,
                                        boolean hasFastTravel,
                                        int dimensionId,
                                        double x, double y, double z,
                                        double compassFadeInRadius,
                                        double discoveryRadius,
                                        boolean hiddenUntilDiscovered,
                                        boolean discoverable,
                                        boolean requiresRegionUnlock,
                                        LostTalesMapMarkerSource source,
                                        boolean hasWaystone,
                                        String waystoneStructureType,
                                        int priority) {
        this(id, name, iconName, colorName, categoryName, description,
                hasFastTravel, dimensionId, x, y, z, compassFadeInRadius,
                discoveryRadius, hiddenUntilDiscovered, discoverable,
                requiresRegionUnlock, source, hasWaystone,
                waystoneStructureType, priority, "");
    }

    public LostTalesMapMarkerDefinition(String id, String name,
                                        String iconName, String colorName,
                                        String categoryName,
                                        String description,
                                        boolean hasFastTravel,
                                        int dimensionId,
                                        double x, double y, double z,
                                        double compassFadeInRadius,
                                        double discoveryRadius,
                                        boolean hiddenUntilDiscovered,
                                        boolean discoverable,
                                        boolean requiresRegionUnlock,
                                        LostTalesMapMarkerSource source,
                                        boolean hasWaystone,
                                        String waystoneStructureType,
                                        int priority, String namedAfter) {
        if (priority < MIN_PRIORITY || priority > MAX_PRIORITY) {
            throw new IllegalArgumentException("marker priority is out of range");
        }
        this.id = id;
        this.name = name;
        this.iconName = iconName;
        this.colorName = colorName;
        this.categoryName = categoryName == null ? "" : categoryName.trim();
        this.description = description == null ? "" : description.trim();
        this.hasFastTravel = hasFastTravel;
        this.dimensionId = dimensionId;
        this.x = x;
        this.y = y;
        this.z = z;
        this.compassFadeInRadius = compassFadeInRadius;
        this.discoveryRadius = discoveryRadius;
        this.hiddenUntilDiscovered = discoverable
                && hiddenUntilDiscovered;
        this.discoverable = discoverable;
        this.requiresRegionUnlock = requiresRegionUnlock;
        this.source = source == null
                ? LostTalesMapMarkerSource.QUEST_GIVER : source;
        this.hasWaystone = hasWaystone;
        this.waystoneStructureType = waystoneStructureType == null
                ? "" : waystoneStructureType.trim().toLowerCase();
        this.priority = priority;
        this.namedAfter = LostTalesMapMarkerNamedAfter.isValid(namedAfter)
                && namedAfter != null ? namedAfter : "";
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getNamedAfter() {
        return namedAfter;
    }

    public String getIconName() {
        return iconName;
    }

    public String getColorName() {
        return colorName;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public String getDescription() {
        return description;
    }

    public boolean hasFastTravel() {
        return hasFastTravel;
    }


    public String getLotrWaypointId() {
        return LostTalesMapMarkerIdResolver.resolveLotrWaypointId(this.id);
    }


    public int getDimensionId() {
        return dimensionId;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public double getZ() {
        return z;
    }

    public double getCompassFadeInRadius() {
        return compassFadeInRadius;
    }


    public double getDiscoveryRadius() {
        return discoveryRadius;
    }


    public boolean isHiddenUntilDiscovered() {
        return hiddenUntilDiscovered;
    }

    public boolean isDiscoverable() {
        return discoverable;
    }

    public boolean requiresRegionUnlock() {
        return requiresRegionUnlock;
    }

    public LostTalesMapMarkerSource getSource() {
        return this.source;
    }

    public boolean hasWaystone() {
        return this.hasWaystone;
    }

    public String getWaystoneStructureType() {
        return this.waystoneStructureType;
    }

    public int getPriority() {
        return this.priority;
    }

}
