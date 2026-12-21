package com.ninuna.losttales.permission;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class LostTalesPermissionCatalog {

    public static final int MAX_PERMISSIONS = 256;

    private static volatile LostTalesPermissionCatalog current = empty();

    private final Map<String, Set<String>> capabilityIds;

    private LostTalesPermissionCatalog(Map<String, Set<String>> capabilityIds) {
        Map<String, Set<String>> copied = new LinkedHashMap<String, Set<String>>();
        for (Map.Entry<String, Set<String>> entry : capabilityIds.entrySet()) {
            copied.put(entry.getKey(), Collections.unmodifiableSet(
                    new LinkedHashSet<String>(entry.getValue())));
        }
        this.capabilityIds = Collections.unmodifiableMap(copied);
    }

    public static LostTalesPermissionCatalog empty() {
        return new LostTalesPermissionCatalog(
                Collections.<String, Set<String>>emptyMap());
    }

    // A permission that reaches no capability reaches nothing. A name with nothing behind it must
    // not read as everything.
    public static LostTalesPermissionCatalog of(Map<String, Set<String>> capabilityIds) {
        Map<String, Set<String>> byId = new LinkedHashMap<String, Set<String>>();
        if (capabilityIds != null) {
            for (Map.Entry<String, Set<String>> entry : capabilityIds.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null
                        && byId.size() < MAX_PERMISSIONS) {
                    byId.put(entry.getKey().trim().toLowerCase(Locale.ROOT),
                            entry.getValue());
                }
            }
        }
        return new LostTalesPermissionCatalog(byId);
    }

    public static LostTalesPermissionCatalog current() {
        return current;
    }

    public static void install(LostTalesPermissionCatalog catalog) {
        current = catalog == null ? empty() : catalog;
    }

    public List<String> ids() {
        return Collections.unmodifiableList(
                new ArrayList<String>(this.capabilityIds.keySet()));
    }

    public boolean isDefined(String permissionId) {
        return permissionId != null && this.capabilityIds.containsKey(
                permissionId.trim().toLowerCase(Locale.ROOT));
    }

    public boolean reaches(String grantedId, LostTalesCapability capability) {
        if (grantedId == null || capability == null) {
            return false;
        }
        String id = grantedId.trim().toLowerCase(Locale.ROOT);
        Set<String> defined = this.capabilityIds.get(id);
        if (defined != null) {
            return defined.contains(capability.getId());
        }
        return id.equals(capability.getId())
                && LostTalesCapability.byId(id) != null;
    }

    public boolean reachesAny(Collection<String> grantedIds,
                              LostTalesCapability capability) {
        if (grantedIds == null || capability == null) {
            return false;
        }
        for (String granted : grantedIds) {
            if (reaches(granted, capability)) {
                return true;
            }
        }
        return false;
    }

    public boolean isKnown(String grantedId) {
        return isDefined(grantedId) || LostTalesCapability.byId(grantedId) != null;
    }
}
