package com.ninuna.losttales.client.mapmarker;

import com.ninuna.losttales.mapmarker.LostTalesMapMarkerHeightResolver;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerIdResolver;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerDefinition;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerNamedAfter;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerNames;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerSource;
import net.minecraft.world.World;

public final class LostTalesMapMarkerData {
    private final String id;
    private final String name;
    private final String nameKey;
    private final String descriptionKey;
    private final String namedAfter;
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
    private final boolean hasWaystone;
    private final int priority;
    private final LostTalesMapMarkerSource source;

    public LostTalesMapMarkerData(String id, String name, String iconName, String colorName, int dimensionId, double x, double y, double z, double compassFadeInRadius, double discoveryRadius) {
        this(id, name, iconName, colorName, "", "", false,
                dimensionId, x, y, z, compassFadeInRadius, discoveryRadius,
                false, false, false, false, 0,
                LostTalesMapMarkerSource.CUSTOM_PRESET);
    }

    public LostTalesMapMarkerData(String id, String name, String iconName, String colorName, String categoryName, String description, boolean hasFastTravel, int dimensionId, double x, double y, double z, double compassFadeInRadius, double discoveryRadius, boolean hiddenUntilDiscovered, boolean discoverable) {
        this(id, name, iconName, colorName, categoryName, description,
                hasFastTravel, dimensionId,
                x, y, z, compassFadeInRadius, discoveryRadius,
                hiddenUntilDiscovered, discoverable, false, false, 0,
                LostTalesMapMarkerSource.CUSTOM_PRESET);
    }

    public LostTalesMapMarkerData(String id, String name, String iconName,
                                  String colorName, String categoryName,
                                  String description,
                                  boolean hasFastTravel,
                                  int dimensionId,
                                  double x, double y, double z,
                                  double compassFadeInRadius,
                                  double discoveryRadius,
                                  boolean hiddenUntilDiscovered,
                                  boolean discoverable,
                                  boolean requiresRegionUnlock,
                                  boolean hasWaystone,
                                  int priority,
                                  LostTalesMapMarkerSource source) {
        this(id, name, iconName, colorName, categoryName, description,
                hasFastTravel, dimensionId, x, y, z, compassFadeInRadius,
                discoveryRadius, hiddenUntilDiscovered, discoverable,
                requiresRegionUnlock, hasWaystone, priority, source,
                LostTalesMapMarkerNames.nameKey(id),
                LostTalesMapMarkerNames.descriptionKey(id));
    }

    public LostTalesMapMarkerData(String id, String name, String iconName,
                                  String colorName, String categoryName,
                                  String description,
                                  boolean hasFastTravel,
                                  int dimensionId,
                                  double x, double y, double z,
                                  double compassFadeInRadius,
                                  double discoveryRadius,
                                  boolean hiddenUntilDiscovered,
                                  boolean discoverable,
                                  boolean requiresRegionUnlock,
                                  boolean hasWaystone,
                                  int priority,
                                  LostTalesMapMarkerSource source,
                                  String nameKey, String descriptionKey) {
        this(id, name, iconName, colorName, categoryName, description,
                hasFastTravel, dimensionId, x, y, z, compassFadeInRadius,
                discoveryRadius, hiddenUntilDiscovered, discoverable,
                requiresRegionUnlock, hasWaystone, priority, source, nameKey,
                descriptionKey, "");
    }

    public LostTalesMapMarkerData(String id, String name, String iconName,
                                  String colorName, String categoryName,
                                  String description,
                                  boolean hasFastTravel,
                                  int dimensionId,
                                  double x, double y, double z,
                                  double compassFadeInRadius,
                                  double discoveryRadius,
                                  boolean hiddenUntilDiscovered,
                                  boolean discoverable,
                                  boolean requiresRegionUnlock,
                                  boolean hasWaystone,
                                  int priority,
                                  LostTalesMapMarkerSource source,
                                  String nameKey, String descriptionKey,
                                  String namedAfter) {
        if (priority < LostTalesMapMarkerDefinition.MIN_PRIORITY
                || priority > LostTalesMapMarkerDefinition.MAX_PRIORITY) {
            throw new IllegalArgumentException("marker priority is out of range");
        }
        this.id = id;
        this.name = name == null ? "" : name;
        this.nameKey = nameKey == null ? "" : nameKey;
        this.descriptionKey = descriptionKey == null ? "" : descriptionKey;
        this.namedAfter = LostTalesMapMarkerNamedAfter.isValid(namedAfter)
                && namedAfter != null ? namedAfter : "";
        this.iconName = iconName;
        this.colorName = colorName;
        this.categoryName = categoryName == null ? "" : categoryName.trim();
        this.description = normalizeDescription(description);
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
        this.hasWaystone = hasWaystone;
        this.priority = priority;
        this.source = source == null
                ? LostTalesMapMarkerSource.CUSTOM_PRESET : source;
    }


    private static String normalizeDescription(String description) {
        return description == null ? "" : description.trim();
    }

    public String getId() {
        return this.id;
    }

    public String getName() {
        if (this.name.trim().length() == 0) {
            String called = LostTalesMapMarkerNamedAfter.shownName(this.namedAfter);
            return called.length() > 0 ? called : this.id;
        }
        return LostTalesMapMarkerNames.translated(this.nameKey, this.name);
    }

    public String getGivenName() {
        return this.name;
    }

    public String getIconName() {
        return this.iconName;
    }

    public String getColorName() {
        return this.colorName;
    }

    public String getCategoryName() {
        return this.categoryName;
    }

    public String getNamedAfter() {
        return this.namedAfter;
    }

    public String getDescription() {
        String description = LostTalesMapMarkerNames.translated(
                this.descriptionKey, this.description);
        return description.length() > 0 ? description
                : LostTalesMapMarkerNames.defaultDescription(this.source);
    }

    public boolean hasFastTravel() {
        return this.hasFastTravel;
    }


    public String getLotrWaypointId() {
        return LostTalesMapMarkerIdResolver.resolveLotrWaypointId(this.id);
    }


    public int getDimensionId() {
        return this.dimensionId;
    }

    public double getX() {
        return this.x;
    }

    public double getEffectiveY(World world, double fallbackY) {
        return LostTalesMapMarkerHeightResolver.resolveOr(
                world, this.dimensionId,
                this.x, this.y, this.z, fallbackY);
    }

    public double getZ() {
        return this.z;
    }

    public double getCompassFadeInRadius() {
        return this.compassFadeInRadius;
    }


    public double getDiscoveryRadius() {
        return this.discoveryRadius;
    }


    public boolean isHiddenUntilDiscovered() {
        return this.hiddenUntilDiscovered;
    }

    public boolean isDiscoverable() {
        return this.discoverable;
    }

    public boolean requiresRegionUnlock() {
        return this.requiresRegionUnlock;
    }

    public int getPriority() {
        return this.priority;
    }

    public LostTalesMapMarkerSource getSource() {
        return this.source;
    }

    public double getCompassTargetX() {
        return this.hasWaystone ? this.x + 0.5D : this.x;
    }

    public double getCompassTargetZ() {
        return this.hasWaystone ? this.z + 0.5D : this.z;
    }

}
