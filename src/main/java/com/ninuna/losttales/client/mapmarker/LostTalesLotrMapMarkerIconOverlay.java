package com.ninuna.losttales.client.mapmarker;

import com.mojang.authlib.GameProfile;
import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.client.cache.LostTalesClientMobAggroCache;
import com.ninuna.losttales.client.cache.LostTalesClientMobAggroCache.TrackedEnemy;
import com.ninuna.losttales.client.character.ClientRoleplayCharacterIdentityHook;
import com.ninuna.losttales.client.fellowship.ClientFellowshipMarks;
import com.ninuna.losttales.client.fellowship.ClientFellowshipTrackingCache;
import com.ninuna.losttales.client.fellowship.ClientFellowshipStateCache;
import com.ninuna.losttales.client.quest.ClientQuestCatalog;
import com.ninuna.losttales.client.render.player.LostTalesCharacterHeadIconRenderer;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.gui.hud.compass.marker.LostTalesCompassMarker;
import com.ninuna.losttales.gui.hud.compass.marker.LostTalesCompassMarkerIcon;
import com.ninuna.losttales.network.packet.LostTalesMobAggroSyncPacket;
import com.ninuna.losttales.quest.QuestRumourPlace;
import com.ninuna.losttales.fellowship.sync.FellowshipMemberSnapshot;
import com.ninuna.losttales.fellowship.sync.FellowshipSnapshot;
import com.ninuna.losttales.fellowship.sync.FellowshipStateSnapshot;
import com.ninuna.losttales.fellowship.sync.FellowshipTrackedMemberSnapshot;
import com.ninuna.losttales.world.map.waypoint.LostTalesMapCoordinateHelper;
import com.ninuna.losttales.fellowship.sync.FellowshipTrackingSnapshot;
import cpw.mods.fml.common.FMLLog;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.gui.style.LostTalesUiFramedButton;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiWindowFrame;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lotr.client.gui.LOTRGuiMap;
import lotr.common.LOTRConfig;
import lotr.common.LOTRDimension;
import lotr.common.LOTRLevelData;
import lotr.common.LOTRPlayerData;
import lotr.common.world.map.LOTRAbstractWaypoint;
import lotr.common.world.map.LOTRCustomWaypoint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.StatCollector;
import org.lwjgl.opengl.GL11;

// Removes undiscovered markers from LOTR's tooltip and selection pass, so a region can only show a
// question mark.
public final class LostTalesLotrMapMarkerIconOverlay {
    private static final int ICON_DRAW_SIZE = 13;
    public static final int EDITOR_ICON_SIZE = ICON_DRAW_SIZE;
    private static final float HIGHLIGHT_SCALE = 16.0F / ICON_DRAW_SIZE;
    private static final int ICON_HOVER_DRAW_SIZE =
            Math.round(ICON_DRAW_SIZE * HIGHLIGHT_SCALE);
    private static final int ICON_COMPANION_HOVER_DRAW_SIZE = 15;
    // Off unless started with -Dlosttales.mapmarker.groupingDebug=true, since a pan logs one line
    // per frame.
    private static final boolean GROUPING_DEBUG =
            Boolean.getBoolean("losttales.mapmarker.groupingDebug");
    private static final float UNGROUPED_CLOSE_ZOOM_EXP = 3.99F;
    private static final float GROUPING_FADE_PER_SECOND = 3.0F;
    private static final float GROUPING_ENABLE_ZOOM_EXP = 3.95F;
    private static final float GROUPING_DISABLE_ZOOM_EXP = 3.99F;
    private static final float GROUP_COMPANION_ALPHA = 0.5F;
    private static final float COMPANION_SPREAD_RATIO = 1.15F;
    private static final float COMPANION_RISE_RATIO = 0.40F;
    private static final String GROUP_MORE_LANG_KEY =
            "map.losttales.marker.group_more";
    private static final String RUMOUR_LANG_KEY = "gui.losttales.map.rumour";
    static final String PERSONAL_WAYPOINT_ID_PREFIX =
            "lotr_personal_waypoint:";
    static final String SHARED_WAYPOINT_ID_PREFIX =
            "lotr_shared_waypoint:";
    private static final String PERSONAL_WAYPOINT_LANG_KEY =
            "map.losttales.marker.personal_waypoint";
    private static final String SHARED_WAYPOINT_LANG_KEY =
            "map.losttales.marker.shared_waypoint";
    private static final int LABEL_COLOR = LostTalesColors.rgb(LostTalesColors.HUD_LABEL);
    private static final int LABEL_SHADOW_COLOR =
            LostTalesColors.rgb(LostTalesColors.HUD_SHADOW);
    private static final float LABEL_OPACITY = 0.8F;
    private static final float[] SHADOW_TINT = {
            ((LostTalesColors.HUD_SHADOW >> 16) & 0xFF) / 255.0F,
            ((LostTalesColors.HUD_SHADOW >> 8) & 0xFF) / 255.0F,
            (LostTalesColors.HUD_SHADOW & 0xFF) / 255.0F
    };
    private static final float[] WHITE_TINT = { 1.0F, 1.0F, 1.0F };
    private static final int MIN_LABEL_TEXT_ALPHA = 4;
    private static final float PLAYER_HEAD_DRAW_SIZE = 9.0F;
    private static final float PLAYER_HEAD_HOVER_DRAW_SIZE =
            highlightedSize(PLAYER_HEAD_DRAW_SIZE);
    private static final float NATIVE_WAYPOINT_DRAW_SIZE = 4.0F;
    private static final float NATIVE_WAYPOINT_HOVER_SCALE =
            highlightedSize(NATIVE_WAYPOINT_DRAW_SIZE)
                    / NATIVE_WAYPOINT_DRAW_SIZE;
    private static final float SELECTED_FRAME_PADDING = 2.0F;
    private static Method transformCoordsMethod;
    private static Field mapXMinField;
    private static Field mapXMaxField;
    private static Field mapYMinField;
    private static Field mapYMaxField;
    private static Field zoomExpField;
    private static Field selectedWaypointField;
    private static Field mouseXCoordField;
    private static Field mouseZCoordField;
    private static Field isMouseWithinMapField;
    private static Field hasOverlayField;
    private static Field loadingConquestGridField;
    private static Field playerLocationsField;
    private static Field playerLocationProfileField;
    private static Field playerLocationXField;
    private static Field playerLocationZField;
    private static boolean reflectionReady;
    private static boolean reflectionFailed;
    private static long nativeMappingCacheTick = Long.MIN_VALUE;
    private static EntityPlayer nativeMappingCachePlayer;
    private static Object nativeMappingCacheSnapshot;
    private static Set<String> nativeMappedMarkerIds =
            Collections.emptySet();
    private static GroupingFrame groupingFrame = GroupingFrame.empty();
    private static final Map<String, MarkerAnimationState> groupingAnimation =
            new HashMap<String, MarkerAnimationState>();
    private static String lastTracedGrouping = "";
    private static LOTRGuiMap groupingFadeGui;
    private static long groupingFadeLastNanos;
    private static float groupingAnimationStep = 1.0F;
    private static LOTRGuiMap roleplayPlayerHeadFrameGui;
    private static List<RoleplayPlayerHead> roleplayPlayerHeadFrame =
            Collections.emptyList();
    private static final LostTalesMapHoverFocus hoverFocus =
            new LostTalesMapHoverFocus();
    private static LOTRGuiMap hoverFocusGui;
    private static HoverCandidate activeHoverCandidate;
    private static LOTRGuiMap suppressedLotrSelectionGui;
    private static LOTRAbstractWaypoint suppressedLotrSelection;
    private static LOTRGuiMap selectedFrameGui;
    private static String selectedFrameMarkerId;
    private static LOTRAbstractWaypoint selectedFrameWaypoint;

    private LostTalesLotrMapMarkerIconOverlay() {}

    public static List<LOTRAbstractWaypoint> getWaypointsForLotrRender(
            List<LOTRAbstractWaypoint> waypoints, int pass) {
        if (waypoints == null || waypoints.isEmpty()) {
            return waypoints;
        }

        List<LOTRAbstractWaypoint> filtered = new ArrayList<LOTRAbstractWaypoint>(waypoints.size());
        for (LOTRAbstractWaypoint waypoint : waypoints) {
            if (waypoint instanceof LOTRCustomWaypoint) {
                continue;
            }
            LostTalesMapMarkerData marker = getMappedMarker(waypoint);
            if (marker != null || hasDecorativeMapping(waypoint)) {
                // We own the icon and hover box for every waypoint. Mixing JSON icon coordinates
                // with LOTR's pass gave markers that couldn't be hovered.
                continue;
            }
            if (!LostTalesMapLegendRegistry.isWaypointVisible(waypoint)) {
                continue;
            }
            filtered.add(waypoint);
        }
        return filtered;
    }

    // Built from the same checks as drawing and clicking, so arrow keys only reach places you could
    // click. It's not clipped to the viewport, since the camera follows.
    public static List<FastTravelCandidate> collectFastTravelCandidates(
            List<LOTRAbstractWaypoint> waypoints, boolean includeHidden,
            String excludedMarkerId) {
        ArrayList<FastTravelCandidate> candidates =
                new ArrayList<FastTravelCandidate>();
        HashSet<String> seen = new HashSet<String>();
        if (waypoints != null) {
            for (LOTRAbstractWaypoint waypoint : waypoints) {
                addFastTravelWaypoint(candidates, seen, waypoint,
                        includeHidden, excludedMarkerId);
            }
        }
        for (LostTalesMapMarkerData marker : getVisibleStandaloneMarkers()) {
            if (shouldRenderStandaloneMarker(marker)) {
                addFastTravelCandidate(candidates, seen, marker, null,
                        excludedMarkerId);
            }
        }
        return candidates;
    }

    private static void addFastTravelWaypoint(
            List<FastTravelCandidate> candidates, Set<String> seen,
            LOTRAbstractWaypoint waypoint, boolean includeHidden,
            String excludedMarkerId) {
        if (waypoint == null) {
            return;
        }
        if (waypoint instanceof LOTRCustomWaypoint) {
            LostTalesMapMarkerData marker;
            try {
                if (!includeHidden
                        && !isWaypointVisibleInLotrToggles(waypoint)) {
                    return;
                }
                marker = createCustomWaypointMarker(
                        (LOTRCustomWaypoint)waypoint,
                        ((LOTRCustomWaypoint)waypoint).isShared());
            } catch (Throwable ignored) {
                return;
            }
            if (LostTalesMapLegendRegistry.isMarkerVisible(marker)) {
                addFastTravelCandidate(candidates, seen, marker, waypoint,
                        excludedMarkerId);
            }
            return;
        }
        LostTalesMapMarkerData mapped = getReplacementMarker(waypoint);
        if (mapped != null) {
            if (shouldRenderReplacementWaypoint(
                    waypoint, mapped, includeHidden)) {
                addFastTravelCandidate(candidates, seen, mapped, waypoint,
                        excludedMarkerId);
            }
            return;
        }
        if (hasDecorativeMapping(waypoint)) {
            return;
        }
        if ((includeHidden || isWaypointVisibleInLotrToggles(waypoint))
                && LostTalesMapLegendRegistry.isWaypointVisible(waypoint)) {
            addFastTravelCandidate(candidates, seen, null, waypoint,
                    excludedMarkerId);
        }
    }

    private static void addFastTravelCandidate(
            List<FastTravelCandidate> candidates, Set<String> seen,
            LostTalesMapMarkerData marker, LOTRAbstractWaypoint waypoint,
            String excludedMarkerId) {
        if (marker != null) {
            if (!marker.hasFastTravel()
                    || isLockedMappedMarkerVisible(marker)
                    || isUndiscoveredButVisible(marker)) {
                return;
            }
            if (excludedMarkerId != null
                    && excludedMarkerId.equals(marker.getId())) {
                return;
            }
        } else if (waypoint == null) {
            return;
        }
        FastTravelCandidate candidate =
                FastTravelCandidate.of(marker, waypoint);
        if (candidate != null && seen.add(candidate.getKey())) {
            candidates.add(candidate);
        }
    }

    public static final class FastTravelCandidate {
        private final LostTalesMapMarkerData marker;
        private final LOTRAbstractWaypoint waypoint;
        private final String key;
        private final double worldX;
        private final double worldZ;

        private FastTravelCandidate(
                LostTalesMapMarkerData marker, LOTRAbstractWaypoint waypoint,
                String key, double worldX, double worldZ) {
            this.marker = marker;
            this.waypoint = waypoint;
            this.key = key;
            this.worldX = worldX;
            this.worldZ = worldZ;
        }

        static FastTravelCandidate of(
                LostTalesMapMarkerData marker,
                LOTRAbstractWaypoint waypoint) {
            try {
                if (marker != null) {
                    return new FastTravelCandidate(marker, waypoint,
                            "marker:" + safeString(marker.getId()),
                            marker.getX(), marker.getZ());
                }
                if (waypoint == null) {
                    return null;
                }
                return new FastTravelCandidate(null, waypoint,
                        "waypoint:" + safeString(waypoint.getCodeName())
                                + ':' + waypoint.getXCoord()
                                + ':' + waypoint.getZCoord(),
                        waypoint.getXCoord(), waypoint.getZCoord());
            } catch (Throwable ignored) {
                return null;
            }
        }

        public LostTalesMapMarkerData getMarker() {
            return this.marker;
        }

        public LOTRAbstractWaypoint getWaypoint() {
            return this.waypoint;
        }

        public String getKey() {
            return this.key;
        }

        public double getWorldX() {
            return this.worldX;
        }

        public double getWorldZ() {
            return this.worldZ;
        }

        public boolean isStillEligible() {
            try {
                if (this.marker != null) {
                    return this.marker.hasFastTravel()
                            && shouldShowLostTalesIcon(this.marker)
                            && !isUndiscoveredButVisible(this.marker)
                            && (this.waypoint == null
                                    || !isDeletedMappedWaypoint(
                                            this.waypoint));
                }
                return this.waypoint != null
                        && isWaypointVisibleInLotrToggles(this.waypoint)
                        && LostTalesMapLegendRegistry.isWaypointVisible(
                                this.waypoint);
            } catch (Throwable ignored) {
                return false;
            }
        }
    }

    public static void renderGroupedMarkers(
            LOTRGuiMap gui, List<LOTRAbstractWaypoint> waypoints,
            List<LOTRAbstractWaypoint> nativeWaypoints,
            int mouseX, int mouseY, boolean drawLabels,
            boolean includeHidden) {
        RenderContext context = createRenderContext(gui);
        if (context == null
                || !LostTalesMapZoomFade.isDrawable(context.alpha)) {
            groupingFrame = GroupingFrame.empty();
            updateHoverFocus(gui, nativeWaypoints,
                    mouseX, mouseY, includeHidden);
            return;
        }
        List<MarkerRenderCandidate> candidates;
        try {
            candidates = collectMarkerCandidates(
                    context, waypoints, includeHidden);
        } catch (Throwable ignored) {
            groupingFrame = GroupingFrame.empty();
            updateHoverFocus(gui, nativeWaypoints,
                    mouseX, mouseY, includeHidden);
            return;
        }
        long signature = calculateGroupingSignature(
                context, candidates, drawLabels, includeHidden);
        GroupingFrame previousFrame = groupingFrame;
        LostTalesMapMarkerGrouping.Result result;
        if (groupingFrame.gui == gui
                && groupingFrame.signature == signature) {
            result = groupingFrame.result;
        } else {
            ArrayList<LostTalesMapMarkerGrouping.Entry> entries =
                    new ArrayList<LostTalesMapMarkerGrouping.Entry>(
                            candidates.size());
            for (MarkerRenderCandidate candidate : candidates) {
                entries.add(candidate.groupingEntry);
            }
            Map<String, String> previous = groupingFrame.gui == gui
                    ? groupingFrame.result.getLinks()
                    : Collections.<String, String>emptyMap();
            boolean groupingEnabled = shouldGroupAtZoom(
                    gui, context.zoomExp);
            result = groupingEnabled
                    ? LostTalesMapMarkerGrouping.group(entries, previous)
                    : LostTalesMapMarkerGrouping.ungroup(entries);
        }
        boolean groupingEnabled = result.getMembership().size() > 0
                || shouldGroupAtZoom(gui, context.zoomExp);
        LostTalesMapMarkerRenderedGeometry.Frame renderedGeometry =
                previousFrame.gui == gui
                ? previousFrame.renderedGeometry
                : new LostTalesMapMarkerRenderedGeometry.Frame();
        groupingFrame = new GroupingFrame(
                gui, signature, candidates, result, groupingEnabled,
                context.zoomExp, renderedGeometry);
        traceGroupingDecision(candidates, result);
        boolean[] representatives = representativeFlags(
                candidates.size(), result);
        updateGroupingAnimation(gui, candidates, representatives, result);
        rebuildRenderedGeometry(context, candidates, result,
                renderedGeometry);
        updateHoverFocus(gui, nativeWaypoints,
                mouseX, mouseY, includeHidden);
    }

    // LOTR paints its place names after the first waypoint pass, so the artwork is drawn in the
    // later one.
    public static void renderPreparedGroupedMarkers(
            LOTRGuiMap gui, boolean drawLabels) {
        if (groupingFrame.gui != gui || groupingFrame.candidates.isEmpty()) {
            return;
        }
        RenderContext context = createRenderContext(gui);
        if (context == null
                || !LostTalesMapZoomFade.isDrawable(context.alpha)) {
            return;
        }
        List<MarkerRenderCandidate> candidates = groupingFrame.candidates;
        LostTalesMapMarkerGrouping.Result result = groupingFrame.result;
        LostTalesMapMarkerRenderedGeometry.Frame renderedGeometry =
                groupingFrame.renderedGeometry;
        beginIconRender();
        try {
            List<LostTalesMapMarkerGrouping.Group> groups =
                    result.getGroups();
            int highlighted = highlightedRepresentativeIndex(context.gui);
            for (Integer orderValue : groupingFrame.groupsBottomToTop) {
                LostTalesMapMarkerGrouping.Group group =
                        groups.get(orderValue.intValue());
                if (group.getRepresentativeIndex() != highlighted) {
                    drawStackCompanions(context, candidates,
                            renderedGeometry, group);
                }
            }
            for (Integer orderValue : groupingFrame.groupsBottomToTop) {
                LostTalesMapMarkerGrouping.Group group =
                        groups.get(orderValue.intValue());
                if (group.getRepresentativeIndex() != highlighted) {
                    drawStackRepresentative(context, candidates,
                            renderedGeometry, group);
                }
            }
            if (drawLabels && context.labelAlpha > 0.0F) {
                for (Integer orderValue : groupingFrame.groupsBottomToTop) {
                    LostTalesMapMarkerGrouping.Group group =
                            groups.get(orderValue.intValue());
                    if (group.getRepresentativeIndex() != highlighted) {
                        drawStackLabels(context, candidates,
                                renderedGeometry, group);
                    }
                }
            }
        } catch (Throwable ignored) {
            // Marker grouping is optional and must never break the LOTR map.
        } finally {
            endIconRender();
        }
    }

    private static void drawStackCompanions(
            RenderContext context,
            List<MarkerRenderCandidate> candidates,
            LostTalesMapMarkerRenderedGeometry.Frame renderedGeometry,
            LostTalesMapMarkerGrouping.Group group) {
        drawStackCompanions(context, candidates, renderedGeometry, group,
                true);
        drawStackCompanions(context, candidates, renderedGeometry, group,
                false);
    }

    private static void drawStackCompanions(
            RenderContext context,
            List<MarkerRenderCandidate> candidates,
            LostTalesMapMarkerRenderedGeometry.Frame renderedGeometry,
            LostTalesMapMarkerGrouping.Group group, boolean fanned) {
        int representativeIndex = group.getRepresentativeIndex();
        List<Integer> members = group.getMemberIndices();
        for (int position = members.size() - 1; position >= 0; position--) {
            int candidateIndex = members.get(position).intValue();
            if (candidateIndex == representativeIndex
                    || isFanSlot(position) != fanned) {
                continue;
            }
            LostTalesMapMarkerRenderedGeometry.Member geometry =
                    renderedGeometry.getMemberForCandidate(candidateIndex);
            if (geometry == null || !geometry.isVisible()) {
                continue;
            }
            drawMarkerIcon(context.minecraft,
                    candidates.get(candidateIndex).marker,
                    geometry.getCenterX(), geometry.getCenterY(),
                    geometry.getRenderAlpha(),
                    ICON_DRAW_SIZE * geometry.getVisualScale());
        }
    }

    private static boolean isFanSlot(int position) {
        return position < LostTalesMapMarkerGrouping.MAX_FAN_MEMBERS;
    }

    private static void drawStackRepresentative(
            RenderContext context,
            List<MarkerRenderCandidate> candidates,
            LostTalesMapMarkerRenderedGeometry.Frame renderedGeometry,
            LostTalesMapMarkerGrouping.Group group) {
        int representativeIndex = group.getRepresentativeIndex();
        LostTalesMapMarkerRenderedGeometry.Member geometry =
                renderedGeometry.getMemberForCandidate(representativeIndex);
        if (geometry == null || !geometry.isVisible()) {
            return;
        }
        drawMarkerIcon(context.minecraft,
                candidates.get(representativeIndex).marker,
                geometry.getCenterX(), geometry.getCenterY(),
                geometry.getRenderAlpha(), false);
    }

    private static void drawStackLabels(
            RenderContext context,
            List<MarkerRenderCandidate> candidates,
            LostTalesMapMarkerRenderedGeometry.Frame renderedGeometry,
            LostTalesMapMarkerGrouping.Group group) {
        int representativeIndex = group.getRepresentativeIndex();
        List<Integer> members = group.getMemberIndices();
        for (int position = members.size() - 1; position >= 0; position--) {
            int candidateIndex = members.get(position).intValue();
            if (candidateIndex == representativeIndex) {
                continue;
            }
            LostTalesMapMarkerRenderedGeometry.Member geometry =
                    renderedGeometry.getMemberForCandidate(candidateIndex);
            if (geometry == null || !geometry.isVisible()) {
                continue;
            }
            drawNameLabel(context,
                    candidates.get(candidateIndex).displayName,
                    geometry.getCenterX(), nameLabelAnchorY(geometry),
                    context.labelAlpha
                            * geometry.getTransitionVisibility());
        }
        LostTalesMapMarkerRenderedGeometry.RenderedObject object =
                renderedGeometry.getObjectForCandidate(
                        representativeIndex);
        LostTalesMapMarkerRenderedGeometry.Member representativeGeometry =
                renderedGeometry.getMemberForCandidate(
                        representativeIndex);
        if (representativeGeometry == null
                || !representativeGeometry.isVisible()) {
            return;
        }
        drawNameLabel(context,
                candidates.get(representativeIndex).displayName,
                object == null ? representativeGeometry.getCenterX()
                        : object.getNameAnchorX(),
                object == null
                        ? nameLabelAnchorY(representativeGeometry)
                        : object.getNameAnchorY(),
                context.labelAlpha
                        * representativeGeometry.getTransitionVisibility());
        if (object != null && group.getCondensedMemberCount() > 0) {
            drawMapLabel(context,
                    getCondensedMemberLabel(
                            group.getCondensedMemberCount()),
                    object.getStatusAnchorX(),
                    object.getStatusAnchorY(),
                    context.labelAlpha
                            * groupLabelFade(group, candidates));
        }
    }

    private static int highlightedRepresentativeIndex(LOTRGuiMap gui) {
        HoverCandidate focused = hoverFocusGui == gui
                ? activeHoverCandidate : null;
        if (focused == null || focused.kind != HoverKind.MARKER) {
            return -1;
        }
        LostTalesMapMarkerRenderedGeometry.RenderedObject object =
                groupingFrame.renderedGeometry.getObjectForCandidate(
                        findCandidateIndexById(
                                focused.marker.marker.getId()));
        return object == null ? -1 : object.getRepresentativeIndex();
    }

    private static float nameLabelAnchorY(
            LostTalesMapMarkerRenderedGeometry.Member member) {
        return member.getVisibleBounds().getTop()
                - LostTalesMapMarkerRenderedGeometry.LABEL_GAP;
    }

    public static void clearGrouping(LOTRGuiMap gui) {
        if (gui == null || groupingFrame.gui == gui) {
            groupingFrame = GroupingFrame.empty();
            groupingAnimation.clear();
            groupingFadeGui = null;
            groupingFadeLastNanos = 0L;
            lastTracedGrouping = "";
        }
        clearHoverFocus(gui);
        clearSuppressedLotrSelection(gui);
        clearSelectedMarkerFrame(gui);
    }

    public static void clearClientState() {
        clearGrouping(null);
        roleplayPlayerHeadFrameGui = null;
        roleplayPlayerHeadFrame = Collections.emptyList();
        nativeMappingCacheTick = Long.MIN_VALUE;
        nativeMappingCachePlayer = null;
        nativeMappingCacheSnapshot = null;
        nativeMappedMarkerIds = Collections.emptySet();
    }

    private static void traceGroupingDecision(
            List<MarkerRenderCandidate> candidates,
            LostTalesMapMarkerGrouping.Result result) {
        if (!GROUPING_DEBUG) {
            return;
        }
        int members = 0;
        StringBuilder stacks = new StringBuilder();
        for (LostTalesMapMarkerGrouping.Group group : result.getGroups()) {
            members += group.size();
            if (group.size() <= 1) {
                continue;
            }
            if (stacks.length() > 0) {
                stacks.append(" | ");
            }
            List<Integer> memberIndices = group.getMemberIndices();
            for (int position = 0;
                 position < memberIndices.size(); position++) {
                MarkerRenderCandidate member = candidates.get(
                        memberIndices.get(position).intValue());
                stacks.append(position == 0 ? "" : " + ")
                        .append(member.marker.getId())
                        .append('[')
                        .append(member.groupingEntry
                                .getGroupingCategory())
                        .append(']');
            }
        }
        String trace = candidates.size() + " markers, "
                + result.getGroups().size() + " stacks: "
                + (stacks.length() == 0 ? "none grouped" : stacks);
        if (trace.equals(lastTracedGrouping)) {
            return;
        }
        lastTracedGrouping = trace;
        if (members != candidates.size()) {
            FMLLog.warning("[%s] Map marker grouping covered %d of %d active markers: %s",
                    LostTalesMetaData.MOD_ID, Integer.valueOf(members),
                    Integer.valueOf(candidates.size()), trace);
            return;
        }
        FMLLog.info("[%s] Map marker grouping: %s",
                LostTalesMetaData.MOD_ID, trace);
    }

    private static boolean[] representativeFlags(
            int candidateCount,
            LostTalesMapMarkerGrouping.Result result) {
        boolean[] representatives = new boolean[candidateCount];
        for (LostTalesMapMarkerGrouping.Group group : result.getGroups()) {
            int index = group.getRepresentativeIndex();
            if (index >= 0 && index < representatives.length) {
                representatives[index] = true;
            }
        }
        return representatives;
    }

    private static float[] companionSides(
            int candidateCount, LostTalesMapMarkerGrouping.Result result) {
        float[] sides = new float[candidateCount];
        if (result == null) {
            return sides;
        }
        for (LostTalesMapMarkerGrouping.Group group : result.getGroups()) {
            for (Integer memberValue : group.getMemberIndices()) {
                int member = memberValue.intValue();
                if (member >= 0 && member < candidateCount) {
                    sides[member] = group.getCompanionSide(member);
                }
            }
        }
        return sides;
    }

    private static void updateGroupingAnimation(
            LOTRGuiMap gui, List<MarkerRenderCandidate> candidates,
            boolean[] representatives,
            LostTalesMapMarkerGrouping.Result result) {
        long now = System.nanoTime();
        boolean reset = groupingFadeGui != gui;
        float step = reset || groupingFadeLastNanos == 0L
                ? 1.0F
                : Math.min(1.0F,
                        (now - groupingFadeLastNanos) / 1000000000.0F
                                * GROUPING_FADE_PER_SECOND);
        if (reset) {
            groupingAnimation.clear();
            groupingFadeGui = gui;
        }
        float[] sides = companionSides(candidates.size(), result);
        HashSet<String> activeIds = new HashSet<String>();
        for (int index = 0; index < candidates.size(); index++) {
            String id = candidates.get(index).marker.getId();
            activeIds.add(id);
            boolean standsAlone = representatives[index];
            float targetSlot = standsAlone ? 0.0F : sides[index];
            MarkerAnimationState state = groupingAnimation.get(id);
            if (state == null) {
                groupingAnimation.put(id, MarkerAnimationState.settled(
                        standsAlone, targetSlot));
                continue;
            }
            stepMarkerAnimation(state, standsAlone, targetSlot, step);
        }
        groupingAnimation.keySet().retainAll(activeIds);
        groupingFadeLastNanos = now;
        groupingAnimationStep = step;
    }

    // Eases from the last drawn offset to the new one, so two stacks meeting visibly become one
    // instead of jumping.
    static void stepStackHandover(
            MarkerAnimationState state, String leaderId,
            float liveOffsetX, float liveOffsetY, float step,
            float[] result) {
        if (state == null) {
            result[0] = liveOffsetX;
            result[1] = liveOffsetY;
            return;
        }
        if (!state.hasStack || !safeString(leaderId)
                .equals(state.stackLeaderId)) {
            state.handoverFromX = state.hasStack
                    ? state.stackOffsetX : liveOffsetX;
            state.handoverFromY = state.hasStack
                    ? state.stackOffsetY : liveOffsetY;
            state.handoverProgress = state.hasStack ? 0.0F : 1.0F;
            state.stackLeaderId = safeString(leaderId);
            state.hasStack = true;
        }
        state.handoverProgress = Math.min(1.0F,
                state.handoverProgress + Math.max(0.0F, step));
        float eased = easeInOut(state.handoverProgress);
        state.stackOffsetX = state.handoverFromX
                + (liveOffsetX - state.handoverFromX) * eased;
        state.stackOffsetY = state.handoverFromY
                + (liveOffsetY - state.handoverFromY) * eased;
        result[0] = state.stackOffsetX;
        result[1] = state.stackOffsetY;
    }

    // The frame a member is released is the last chance to read where it was drawn, so the exit
    // offset is captured first.
    static void stepMarkerAnimation(
            MarkerAnimationState state, boolean standsAlone,
            float targetSlot, float step) {
        if (state == null) {
            return;
        }
        if (standsAlone && state.visibility < 1.0F
                && !state.leavingStack) {
            state.beginExit();
        }
        state.visibility = approach(
                state.visibility, standsAlone ? 1.0F : 0.0F, step);
        if (!state.leavingStack) {
            state.companionSlot = approach(
                    state.companionSlot, targetSlot, step);
            state.fanStrength = approach(state.fanStrength,
                    fanStrengthTarget(targetSlot), step);
        }
        if (state.leavingStack
                && (state.visibility >= 1.0F || !standsAlone)) {
            state.leavingStack = false;
        }
        if (standsAlone && !state.leavingStack) {
            state.companionSlot = 0.0F;
            state.fanStrength = 0.0F;
        }
    }

    static float approach(
            float current, float target, float step) {
        if (current < target) {
            return Math.min(target, current + step);
        }
        return current > target
                ? Math.max(target, current - step) : current;
    }

    static float fanStrengthTarget(float companionSide) {
        return companionSide == 0.0F ? 0.0F : 1.0F;
    }

    private static float getGroupingFanStrength(String markerId) {
        MarkerAnimationState state = groupingAnimation.get(markerId);
        return state == null
                ? 0.0F : easeInOut(clamp01(state.fanStrength));
    }

    private static float getGroupingFade(String markerId) {
        MarkerAnimationState state = groupingAnimation.get(markerId);
        return easeInOut(state == null ? 1.0F : state.visibility);
    }

    private static float getGroupingCompanionSlot(String markerId) {
        MarkerAnimationState state = groupingAnimation.get(markerId);
        if (state == null) {
            return 0.0F;
        }
        float linear = state.companionSlot;
        float sign = linear < 0.0F ? -1.0F : 1.0F;
        return sign * easeInOut(Math.abs(linear));
    }

    static float easeInOut(float linear) {
        float progress = clamp01(linear);
        return progress * progress * (3.0F - 2.0F * progress);
    }

    // Opacity comes from membership, not the signed offset. A companion crossing sides passes
    // through zero and would blink.
    static float groupedIconAlpha(
            float visibility, float fanStrength) {
        float released = clamp01(visibility);
        float companionFloor = clamp01(fanStrength)
                * GROUP_COMPANION_ALPHA;
        return companionFloor + (1.0F - companionFloor) * released;
    }

    static float groupedIconScale(
            float visibility, float fanStrength) {
        float settled = clamp01(fanStrength)
                * (1.0F - clamp01(visibility));
        return 1.0F - settled
                * (1.0F - LostTalesMapMarkerGrouping.COMPANION_SCALE);
    }

    private static float clamp01(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    private static void rebuildRenderedGeometry(
            RenderContext context,
            List<MarkerRenderCandidate> candidates,
            LostTalesMapMarkerGrouping.Result result,
            LostTalesMapMarkerRenderedGeometry.Frame geometry) {
        geometry.begin(candidates.size());
        float[] point = new float[2];
        for (LostTalesMapMarkerGrouping.Group group
                : result.getGroups()) {
            int representativeIndex = group.getRepresentativeIndex();
            MarkerRenderCandidate representative =
                    candidates.get(representativeIndex);
            LostTalesMapMarkerRenderedGeometry.RenderedObject object =
                    geometry.beginObject(representativeIndex);
            LostTalesCompassMarkerIcon leaderIcon =
                    getMarkerIcon(representative.marker);
            releasedPosition(representative.marker.getId(),
                    representative.position.x,
                    representative.position.y, point);
            float anchorX = point[0];
            float anchorY = point[1];
            for (Integer indexValue : group.getMemberIndices()) {
                int candidateIndex = indexValue.intValue();
                MarkerRenderCandidate candidate =
                        candidates.get(candidateIndex);
                String markerId = candidate.marker.getId();
                float visibility = getGroupingFade(markerId);
                boolean isRepresentative =
                        candidateIndex == representativeIndex;
                float companionSlot = getGroupingCompanionSlot(markerId);
                float fanStrength = getGroupingFanStrength(markerId);
                float localAlpha = groupedIconAlpha(
                        visibility, fanStrength);
                float drawSize = ICON_DRAW_SIZE
                        * groupedIconScale(visibility, fanStrength);
                float fanOffsetX = fanOffsetX(
                        leaderIcon, ICON_DRAW_SIZE, companionSlot);
                float fanOffsetY = fanOffsetY(
                        leaderIcon, ICON_DRAW_SIZE, companionSlot);
                float finalX;
                float finalY;
                if (isRepresentative) {
                    finalX = anchorX;
                    finalY = anchorY;
                    stepStackHandover(groupingAnimation.get(markerId),
                            markerId,
                            anchorX - candidate.position.x,
                            anchorY - candidate.position.y,
                            groupingAnimationStep, point);
                } else {
                    stepStackHandover(groupingAnimation.get(markerId),
                            representative.marker.getId(),
                            anchorX - candidate.position.x,
                            anchorY - candidate.position.y,
                            groupingAnimationStep, point);
                    companionPoint(
                            candidate.position.x + point[0],
                            candidate.position.y + point[1],
                            candidate.position.x, candidate.position.y,
                            fanOffsetX, fanOffsetY, visibility, point);
                    finalX = point[0];
                    finalY = point[1];
                    fanOffsetX *= gatheredShare(visibility);
                    fanOffsetY *= gatheredShare(visibility);
                }
                LostTalesCompassMarkerIcon icon =
                        getMarkerIcon(candidate.marker);
                geometry.addMember(object, candidateIndex,
                        finalX, finalY,
                        artHalfWidth(icon, drawSize),
                        artAbove(icon, drawSize),
                        artBelow(icon, drawSize),
                        drawSize / ICON_DRAW_SIZE,
                        visibility, context.alpha * localAlpha,
                        fanOffsetX, fanOffsetY);
                recordRenderedOffset(markerId,
                        finalX - candidate.position.x,
                        finalY - candidate.position.y);
            }
            geometry.finishObject(object);
        }
    }

    static void companionPoint(
            float anchorX, float anchorY,
            float markerX, float markerY,
            float fanOffsetX, float fanOffsetY,
            float visibility, float[] result) {
        LostTalesMapMarkerGrouping.transitionPoint(
                anchorX, anchorY, markerX, markerY, visibility, result);
        float gathered = gatheredShare(visibility);
        result[0] += fanOffsetX * gathered;
        result[1] += fanOffsetY * gathered;
    }

    static float gatheredShare(float visibility) {
        return 1.0F - clamp01(visibility);
    }

    private static void releasedPosition(
            String markerId, float markerX, float markerY,
            float[] result) {
        MarkerAnimationState state = groupingAnimation.get(markerId);
        if (state == null || !state.leavingStack) {
            result[0] = markerX;
            result[1] = markerY;
            return;
        }
        LostTalesMapMarkerGrouping.transitionPoint(
                markerX + state.exitOffsetX,
                markerY + state.exitOffsetY,
                markerX, markerY,
                getGroupingFade(markerId), result);
    }

    private static void recordRenderedOffset(
            String markerId, float offsetX, float offsetY) {
        MarkerAnimationState state = groupingAnimation.get(markerId);
        if (state != null) {
            state.recordRendered(offsetX, offsetY);
        }
    }

    private static int findCandidateIndexById(String id) {
        return groupingFrame.indexOf(id);
    }

    private static boolean shouldGroupAtZoom(
            LOTRGuiMap gui, float zoomExp) {
        if (groupingFrame.gui != gui) {
            return zoomExp < UNGROUPED_CLOSE_ZOOM_EXP;
        }
        return groupingFrame.groupingEnabled
                ? zoomExp < GROUPING_DISABLE_ZOOM_EXP
                : zoomExp < GROUPING_ENABLE_ZOOM_EXP;
    }

    private static float groupLabelFade(
            LostTalesMapMarkerGrouping.Group group,
            List<MarkerRenderCandidate> candidates) {
        List<Integer> members = group.getMemberIndices();
        float emerged = 0.0F;
        for (int position = LostTalesMapMarkerGrouping.MAX_FAN_MEMBERS;
             position < members.size(); position++) {
            emerged = Math.max(emerged, getGroupingFade(
                    candidates.get(members.get(position).intValue())
                            .marker.getId()));
        }
        return condensedLabelFade(emerged);
    }

    static float condensedLabelFade(float emergedVisibility) {
        return 1.0F - clamp01(emergedVisibility);
    }

    private static List<MarkerRenderCandidate> collectMarkerCandidates(
            RenderContext context, List<LOTRAbstractWaypoint> waypoints,
            boolean includeHidden) {
        ArrayList<MarkerRenderCandidate> candidates =
                new ArrayList<MarkerRenderCandidate>();
        HashSet<String> includedIds = new HashSet<String>();
        if (waypoints != null) {
            for (LOTRAbstractWaypoint waypoint : waypoints) {
                if (waypoint instanceof LOTRCustomWaypoint) {
                    addCustomWaypointCandidate(
                            context, candidates, includedIds,
                            (LOTRCustomWaypoint)waypoint, includeHidden);
                    continue;
                }
                LostTalesMapMarkerData marker =
                        getReplacementMarker(waypoint);
                if (marker == null || !shouldRenderReplacementWaypoint(
                        waypoint, marker, includeHidden)) {
                    continue;
                }
                addMarkerCandidate(context, candidates, includedIds,
                        marker, waypoint,
                        getWaypointDisplayName(waypoint, marker));
            }
        }
        for (LostTalesMapMarkerData marker : getVisibleStandaloneMarkers()) {
            if (shouldRenderStandaloneMarker(marker)) {
                addMarkerCandidate(context, candidates, includedIds,
                        marker, null, getMarkerDisplayName(marker));
            }
        }
        return candidates;
    }

    // LOTR still owns the waypoint and its fast travel. This is only the icon and the chosen
    // colour.
    private static void addCustomWaypointCandidate(
            RenderContext context,
            List<MarkerRenderCandidate> candidates,
            Set<String> includedIds,
            LOTRCustomWaypoint waypoint, boolean includeHidden) {
        LostTalesMapMarkerData marker;
        boolean shared;
        try {
            if (!includeHidden
                    && !isWaypointVisibleInLotrToggles(waypoint)) {
                return;
            }
            shared = waypoint.isShared();
            marker = createCustomWaypointMarker(waypoint, shared);
        } catch (Throwable ignored) {
            return;
        }
        if (!LostTalesMapLegendRegistry.isMarkerVisible(marker)) {
            return;
        }
        addMarkerCandidate(context, candidates, includedIds,
                marker, waypoint,
                StatCollector.translateToLocalFormatted(
                        shared ? SHARED_WAYPOINT_LANG_KEY
                                : PERSONAL_WAYPOINT_LANG_KEY,
                        marker.getName()));
    }

    private static LostTalesMapMarkerData createCustomWaypointMarker(
            LOTRCustomWaypoint waypoint, boolean shared) {
        // LOTR's display name adds "(Custom)". The colour and note are stored under the code name.
        String name = safeString(waypoint.getCodeName());
        return new LostTalesMapMarkerData(
                (shared ? SHARED_WAYPOINT_ID_PREFIX
                        : PERSONAL_WAYPOINT_ID_PREFIX)
                        + waypoint.getID(),
                name,
                LostTalesCompassMarkerIcon.PERSONAL.name(),
                LostTalesCustomWaypointStyle.getColor(name, shared),
                "",
                LostTalesCustomWaypointStyle.getNote(name),
                true,
                LOTRDimension.MIDDLE_EARTH.dimensionID,
                waypoint.getXCoord(),
                waypoint.getYCoordSaved(),
                waypoint.getZCoord(),
                0.0D, 0.0D, false, false);
    }

    private static void addMarkerCandidate(
            RenderContext context,
            List<MarkerRenderCandidate> candidates, Set<String> includedIds,
            LostTalesMapMarkerData marker, LOTRAbstractWaypoint waypoint,
            String displayName) {
        String markerId = safeString(marker.getId());
        if (markerId.length() == 0 || !includedIds.add(markerId)) {
            return;
        }
        ScreenPosition position = transformMarker(context, marker);
        if (position == null
                || !isInsideMap(position.x, position.y, context)) {
            return;
        }
        // Groups by the visible pixels that would cover another icon. The atlas cell made every
        // glyph a few transparent pixels too big.
        LostTalesCompassMarkerIcon icon = getMarkerIcon(marker);
        float halfWidth = artHalfWidth(icon, ICON_DRAW_SIZE);
        float left = LostTalesMapMarkerRenderedGeometry.artLeft(
                position.x, halfWidth);
        float right = LostTalesMapMarkerRenderedGeometry.artRight(
                position.x, halfWidth);
        float top = LostTalesMapMarkerRenderedGeometry.artTop(
                position.y, artAbove(icon, ICON_DRAW_SIZE));
        float bottom = LostTalesMapMarkerRenderedGeometry.artBottom(
                position.y, artBelow(icon, ICON_DRAW_SIZE));
        LostTalesMapMarkerGrouping.Entry entry =
                new LostTalesMapMarkerGrouping.Entry(
                        markerId, displayName, marker.getPriority(),
                        LostTalesMapMarkerGrouping.GroupingCategory
                                .forLegendCategory(
                                        LostTalesMapLegendRegistry
                                                .categoryFor(marker)),
                        left, top, right, bottom);
        candidates.add(new MarkerRenderCandidate(
                marker, waypoint, position, displayName, entry));
    }

    // Hashed in list order, since the result addresses members by index.
    private static long calculateGroupingSignature(
            RenderContext context,
            List<MarkerRenderCandidate> candidates,
            boolean drawLabels, boolean includeHidden) {
        long hash = 1125899906842597L;
        hash = hash * 31L + System.identityHashCode(context.gui);
        hash = hash * 31L + System.identityHashCode(context.fontRenderer);
        hash = hash * 31L + context.gui.width;
        hash = hash * 31L + context.gui.height;
        hash = hash * 31L + context.minecraft.displayWidth;
        hash = hash * 31L + context.minecraft.displayHeight;
        hash = hash * 31L + Float.floatToIntBits(context.zoomExp);
        hash = hash * 31L + context.mapXMin;
        hash = hash * 31L + context.mapXMax;
        hash = hash * 31L + context.mapYMin;
        hash = hash * 31L + context.mapYMax;
        hash = hash * 31L + (drawLabels ? 1 : 0);
        hash = hash * 31L + (includeHidden ? 1 : 0);
        for (MarkerRenderCandidate candidate : candidates) {
            hash = hash * 31L + candidate.marker.getId().hashCode();
            hash = hash * 31L + candidate.displayName.hashCode();
            hash = hash * 31L + candidate.marker.getPriority();
            hash = hash * 31L + Float.floatToIntBits(
                    candidate.groupingEntry.getLeft());
            hash = hash * 31L + Float.floatToIntBits(
                    candidate.groupingEntry.getTop());
            hash = hash * 31L + (candidate.waypoint == null ? 0 : 1);
        }
        return hash * 31L + candidates.size();
    }

    // Decoration only. Markers hidden until discovered are left out, since showing them here would
    // give away secret places.
    public static void renderDecorativeBackgroundMarkers(
            LOTRGuiMap gui, boolean sepia) {
        RenderContext context = createMenuRenderContext(gui);
        if (context == null) {
            return;
        }
        beginMenuMapClipping(context);
        try {
            beginIconRender();
            try {
                for (LostTalesMapMarkerData marker :
                        LostTalesMapScene.backgroundMarkers(gui)) {
                    if (!shouldRenderDecorativeMarker(marker)) {
                        continue;
                    }
                    ScreenPosition position =
                            transformMarker(context, marker);
                    if (position == null || !iconOverlapsMap(
                            position.x, position.y,
                            ICON_DRAW_SIZE + 2, context)) {
                        continue;
                    }
                    drawDecorativeMarkerIcon(
                            context.minecraft, marker,
                            position.x, position.y, sepia);
                }
            } finally {
                endIconRender();
            }
        } catch (Throwable ignored) {
            // The menu stays usable if LOTR changes its fake-map internals.
        } finally {
            endMenuMapClipping();
        }
    }

    static boolean shouldRenderDecorativeMarker(
            LostTalesMapMarkerData marker) {
        return marker != null
                && !marker.isHiddenUntilDiscovered()
                && marker.getDimensionId()
                        == LOTRDimension.MIDDLE_EARTH.dimensionID;
    }

    public static void prepareRoleplayPlayerHeads(LOTRGuiMap gui) {
        roleplayPlayerHeadFrameGui = gui;
        roleplayPlayerHeadFrame = Collections.emptyList();
        RenderContext context = createRenderContext(gui);
        if (context == null) {
            return;
        }
        ArrayList<RoleplayPlayerHead> renderedHeads =
                new ArrayList<RoleplayPlayerHead>();
        roleplayPlayerHeadFrame = renderedHeads;
        try {
            Set<UUID> renderedOwners = new HashSet<UUID>();
            // LOTR renders the local player outside playerLocations, so that path is covered first.
            EntityPlayer localPlayer = context.minecraft.thePlayer;
            UUID localOwnerId = localPlayer == null
                    ? null : localPlayer.getUniqueID();
            if (localPlayer != null && localOwnerId != null) {
                collectRoleplayPlayerHead(
                        context, localOwnerId,
                        ClientRoleplayCharacterIdentityHook
                                .resolveMapPlayerName(
                                localPlayer.getGameProfile()),
                        localPlayer.posX, localPlayer.posZ,
                        renderedHeads);
                renderedOwners.add(localOwnerId);
            }

            // LOTR's playerLocations only holds the players LOTR shows.
            FellowshipStateSnapshot fellowshipState =
                    ClientFellowshipStateCache.getSnapshot();
            FellowshipTrackingSnapshot tracking =
                    ClientFellowshipTrackingCache.getMatching(fellowshipState);
            FellowshipSnapshot travelling = fellowshipState == null
                    ? null : fellowshipState.getTravellingFellowship();
            if (tracking != null && travelling != null) {
                for (FellowshipTrackedMemberSnapshot tracked
                        : tracking.getTrackedMembers()) {
                    if (tracked.getDimensionId()
                            != LOTRDimension.MIDDLE_EARTH.dimensionID) {
                        continue;
                    }
                    FellowshipMemberSnapshot member =
                            travelling.getMember(tracked.getIdentityId());
                    if (member == null
                            || !renderedOwners.add(member.getOwnerId())) {
                        continue;
                    }
                    collectRoleplayPlayerHead(
                            context, member.getOwnerId(),
                            member.getCharacterName(),
                            tracked.getX(), tracked.getZ(),
                            renderedHeads);
                }
            }

            Map<?, ?> locations = (Map<?, ?>)
                    playerLocationsField.get(null);
            if (locations == null) {
                return;
            }
            for (Map.Entry<?, ?> entry : locations.entrySet()) {
                if (!(entry.getKey() instanceof UUID)
                        || entry.getValue() == null) {
                    continue;
                }
                UUID ownerId = (UUID) entry.getKey();
                if (!renderedOwners.add(ownerId)) {
                    continue;
                }
                Object location = entry.getValue();
                Object profileValue =
                        playerLocationProfileField.get(location);
                GameProfile profile = profileValue instanceof GameProfile
                        ? (GameProfile)profileValue : null;
                double worldX = playerLocationXField.getDouble(location);
                double worldZ = playerLocationZField.getDouble(location);
                collectRoleplayPlayerHead(
                        context, ownerId,
                        ClientRoleplayCharacterIdentityHook
                                .resolveMapPlayerName(profile),
                        worldX, worldZ,
                        renderedHeads);
            }
        } catch (Throwable ignored) {
            // If LOTR's internals change, the map stays usable.
        }
    }

    public static void renderPreparedRoleplayPlayerHeads(LOTRGuiMap gui) {
        if (roleplayPlayerHeadFrameGui != gui
                || roleplayPlayerHeadFrame.isEmpty()) {
            return;
        }
        RenderContext context = createRenderContext(gui);
        if (context == null) {
            return;
        }
        beginIconRender();
        try {
            for (RoleplayPlayerHead head : roleplayPlayerHeadFrame) {
                drawRoleplayPlayerHead(context, head, PLAYER_HEAD_DRAW_SIZE);
            }
        } catch (Throwable ignored) {
            // Portraits are optional.
        } finally {
            endIconRender();
        }
    }

    public static boolean shouldSuppressNativePlayerRendering(
            LOTRGuiMap gui) {
        return gui instanceof LostTalesLotrMapGui && ensureReflection();
    }

    private static void collectRoleplayPlayerHead(
            RenderContext context, UUID ownerId,
            String displayName,
            double worldX, double worldZ,
            List<RoleplayPlayerHead> renderedHeads) {
        ScreenPosition position = transformWorldCoords(
                context, worldX, worldZ);
        if (position == null) {
            return;
        }
        // Kept fractional. LOTR rounds it, which makes the portrait jitter while zooming.
        float centerX = clampPlayerIconCoordinate(
                position.x, context.mapXMin, context.mapXMax)
                + 0.5F;
        float centerY = clampPlayerIconCoordinate(
                position.y, context.mapYMin, context.mapYMax)
                + 0.5F;
        RoleplayPlayerHead head = new RoleplayPlayerHead(
                ownerId, displayName, centerX, centerY);
        renderedHeads.add(head);
    }

    private static void drawRoleplayPlayerHead(
            RenderContext context, RoleplayPlayerHead head, float size) {
        float offset = LostTalesMapMarkerRenderedGeometry
                .ICON_SHADOW_OFFSET;
        LostTalesCharacterHeadIconRenderer.drawTintedHead(
                context.minecraft, head.ownerId,
                head.centerX - size * 0.5F + offset,
                head.centerY - size * 0.5F + offset,
                size, SHADOW_TINT[0], SHADOW_TINT[1], SHADOW_TINT[2],
                1.0F);
        LostTalesCharacterHeadIconRenderer.drawHead(
                context.minecraft, head.ownerId,
                head.centerX - size * 0.5F,
                head.centerY - size * 0.5F,
                size, 1.0F, 1.0F);
    }

    public static void updateHoverFocus(
            LOTRGuiMap gui, List<LOTRAbstractWaypoint> nativeWaypoints,
            int mouseX, int mouseY, boolean includeHidden) {
        RenderContext context = createRenderContext(gui);
        if (context == null
                || !LostTalesMapZoomFade.isInteractive(context.alpha)) {
            clearHoverFocus(gui);
            return;
        }
        if (hoverFocusGui != gui) {
            hoverFocus.clear();
            hoverFocusGui = gui;
            activeHoverCandidate = null;
        }
        HoverCandidate best = null;
        MarkerRenderCandidate marker = getHoveredGroupedCandidate(
                gui, mouseX, mouseY, null, CandidateKind.ANY);
        if (marker != null) {
            LostTalesMapMarkerRenderedGeometry.RenderedObject object =
                    getRenderedObject(marker);
            LostTalesMapMarkerRenderedGeometry.Member representative =
                    object == null ? null
                    : object.getRepresentativeMember();
            float markerFade = getGroupingFade(marker.marker.getId());
            if (representative != null) {
                ScreenPosition markerPosition = new ScreenPosition(
                        representative.getCenterX(),
                        representative.getCenterY());
                best = HoverCandidate.marker(marker, markerPosition,
                        markerFade,
                        object.distanceSqToVisibleMemberCenter(
                                mouseX, mouseY));
            }
        }
        if (LostTalesConfig.showHostileMapMarkers) {
            EnemyMarkerPosition enemy = getHoveredTransientEnemy(
                    context, mouseX, mouseY);
            if (enemy != null) {
                ScreenPosition enemyPosition = transformWorldCoords(
                        context, enemy.x, enemy.z);
                if (enemyPosition != null) {
                    best = chooseBetterHover(best,
                            HoverCandidate.enemy(enemy, enemyPosition,
                            distanceSq(
                            enemyPosition.x, enemyPosition.y,
                            mouseX, mouseY)));
                }
            }
        }
        if (roleplayPlayerHeadFrameGui == gui) {
            for (RoleplayPlayerHead head : roleplayPlayerHeadFrame) {
                if (!isMouseOverPlayerHead(
                        head.centerX, head.centerY, mouseX, mouseY)) {
                    continue;
                }
                best = chooseBetterHover(best,
                        HoverCandidate.player(head, distanceSq(
                                head.centerX, head.centerY,
                                mouseX, mouseY)));
            }
        }
        best = chooseBetterHover(best, findHoveredNativeWaypoint(
                context, nativeWaypoints, mouseX, mouseY,
                includeHidden));
        String candidateKey = best == null ? "" : best.key;
        String activeKey = hoverFocus.update(
                candidateKey, System.nanoTime());
        activeHoverCandidate = best != null
                && best.key.equals(activeKey) ? best : null;
        LostTalesMapInteractionSounds.updateHover(gui, activeKey);
    }

    // LOTR draws its selected-waypoint tooltip outside renderWaypoints, so the field is hidden for
    // this draw and put back right after.
    public static void suppressSelectedLotrTooltipForFocusedHover(
            LOTRGuiMap gui) {
        HoverCandidate focused = hoverFocusGui == gui
                ? activeHoverCandidate : null;
        if (gui == null || focused == null || !ensureReflection()
                || selectedWaypointField == null
                || suppressedLotrSelectionGui == gui) {
            return;
        }
        try {
            Object selected = selectedWaypointField.get(gui);
            if (!(selected instanceof LOTRAbstractWaypoint)) {
                return;
            }
            suppressedLotrSelectionGui = gui;
            suppressedLotrSelection = (LOTRAbstractWaypoint)selected;
            selectedWaypointField.set(gui, null);
        } catch (Throwable ignored) {
            clearSuppressedLotrSelection(gui);
        }
    }

    public static LOTRAbstractWaypoint restoreSelectedLotrWaypointAfterDraw(
            LOTRGuiMap gui) {
        if (gui == null || suppressedLotrSelectionGui != gui) {
            return null;
        }
        LOTRAbstractWaypoint selected = suppressedLotrSelection;
        try {
            if (selected != null && ensureReflection()
                    && selectedWaypointField != null
                    && selectedWaypointField.get(gui) == null) {
                selectedWaypointField.set(gui, selected);
            }
        } catch (Throwable ignored) {
            // Focus rendering is best effort.
        } finally {
            clearSuppressedLotrSelection(gui);
        }
        return selected;
    }

    public static void renderHoveredIconForeground(
            LOTRGuiMap gui, int mouseX, int mouseY,
            boolean drawLabels) {
        HoverCandidate focused = hoverFocusGui == gui
                ? activeHoverCandidate : null;
        if (focused == null) {
            return;
        }
        RenderContext context = createRenderContext(gui);
        if (context == null
                || !LostTalesMapZoomFade.isInteractive(context.alpha)) {
            return;
        }
        beginIconRender();
        try {
            if (focused.kind == HoverKind.MARKER) {
                drawFocusedMarkerStack(context, focused, drawLabels);
            } else if (focused.kind == HoverKind.ENEMY) {
                drawFixedScreenIcon(context.minecraft,
                        focused.position.x, focused.position.y,
                        ICON_HOVER_DRAW_SIZE,
                        LostTalesCompassMarkerIcon.HOSTILE,
                        1.0F, 1.0F, 1.0F, context.alpha);
            } else if (focused.kind == HoverKind.PLAYER) {
                drawRoleplayPlayerHead(context, focused.playerHead,
                        PLAYER_HEAD_HOVER_DRAW_SIZE);
            }
        } catch (Throwable ignored) {
            // Foreground emphasis is optional and must not break the map.
        } finally {
            endIconRender();
        }
    }

    private static void drawFocusedMarkerStack(
            RenderContext context, HoverCandidate focused,
            boolean drawLabels) {
        LostTalesMapMarkerRenderedGeometry.RenderedObject object =
                groupingFrame.renderedGeometry.getObjectForCandidate(
                        findCandidateIndexById(
                                focused.marker.marker.getId()));
        int representativeIndex = object == null
                ? -1 : object.getRepresentativeIndex();
        LostTalesMapMarkerGrouping.Group group =
                findGroupForRepresentative(representativeIndex);
        if (object != null) {
            // The fan spacing is rebuilt at hover size, otherwise the bigger sprites overlap.
            float hoverScale = (float)ICON_COMPANION_HOVER_DRAW_SIZE
                    / (float)ICON_DRAW_SIZE;
            List<LostTalesMapMarkerRenderedGeometry.Member> members =
                    object.getMembers();
            for (int memberIndex = members.size() - 1;
                 memberIndex >= 0; memberIndex--) {
                LostTalesMapMarkerRenderedGeometry.Member geometry =
                        members.get(memberIndex);
                int candidateIndex = geometry.getCandidateIndex();
                if (candidateIndex == representativeIndex
                        || !geometry.isVisible()) {
                    continue;
                }
                MarkerRenderCandidate companion =
                        groupingFrame.candidates.get(candidateIndex);
                drawMarkerIcon(context.minecraft, companion.marker,
                        geometry.getCenterX()
                                + geometry.getFanOffsetX()
                                * (hoverScale - 1.0F),
                        geometry.getCenterY()
                                + geometry.getFanOffsetY()
                                * (hoverScale - 1.0F),
                        geometry.getRenderAlpha(),
                        ICON_COMPANION_HOVER_DRAW_SIZE);
            }
        }
        LostTalesMapMarkerRenderedGeometry.Member representativeGeometry =
                object == null ? null : object.getRepresentativeMember();
        drawMarkerIcon(context.minecraft,
                focused.marker.marker,
                focused.position.x, focused.position.y,
                representativeGeometry == null
                        ? context.alpha * focused.markerFade
                        : representativeGeometry.getRenderAlpha(),
                true);
        // Only the artwork is highlighted, so the text doesn't jump on hover.
        if (drawLabels && context.labelAlpha > 0.0F
                && group != null) {
            drawStackLabels(context, groupingFrame.candidates,
                    groupingFrame.renderedGeometry, group);
        }
    }

    public static LOTRAbstractWaypoint getFocusedNativeWaypoint(
            LOTRGuiMap gui) {
        HoverCandidate focused = hoverFocusGui == gui
                ? activeHoverCandidate : null;
        return focused != null && focused.kind == HoverKind.NATIVE
                ? focused.nativeWaypoint : null;
    }

    public static float[] getFocusedNativeIconTransform(
            LOTRGuiMap gui, LOTRAbstractWaypoint waypoint) {
        RenderContext context = createRenderContext(gui);
        ScreenPosition position = context == null || waypoint == null
                ? null : transformWorldCoords(context,
                waypoint.getXCoord(), waypoint.getZCoord());
        return position == null ? null : new float[] {
                position.x, position.y, NATIVE_WAYPOINT_HOVER_SCALE
        };
    }

    public static void renderFocusedHoverTooltip(
            LOTRGuiMap gui, int mouseX, int mouseY) {
        HoverCandidate focused = hoverFocusGui == gui
                ? activeHoverCandidate : null;
        if (focused == null) {
            return;
        }
        RenderContext context = createRenderContext(gui);
        if (context == null
                || !LostTalesMapZoomFade.isInteractive(context.alpha)) {
            return;
        }
        if (focused.kind == HoverKind.MARKER) {
            LostTalesMapMarkerData marker = focused.marker.marker;
            drawTooltip(context,
                    LostTalesLotrWaypointText.resolveTitle(
                            marker, focused.marker.displayName),
                    LostTalesLotrWaypointText.resolveTooltipBody(
                            marker, context.minecraft.thePlayer),
                    focused.position.x,
                    hoveredArtBottom(context, focused,
                            getMarkerIcon(marker)));
        } else if (focused.kind == HoverKind.ENEMY) {
            drawTooltip(context, focused.enemy.name, "",
                    focused.position.x,
                    hoveredArtBottom(context, focused,
                            LostTalesCompassMarkerIcon.HOSTILE));
        } else if (focused.kind == HoverKind.NATIVE) {
            drawNativeWaypointTooltip(context, focused);
        } else if (focused.kind == HoverKind.PLAYER) {
            drawTooltip(context, focused.playerHead.displayName, "",
                    focused.playerHead.centerX,
                    focused.playerHead.centerY
                            + PLAYER_HEAD_HOVER_DRAW_SIZE * 0.5F);
        }
    }

    private static void drawNativeWaypointTooltip(
            RenderContext context, HoverCandidate focused) {
        String title;
        String body;
        try {
            title = safeString(
                    focused.nativeWaypoint.getDisplayName());
            body = safeString(focused.nativeWaypoint.getLoreText(
                    context.minecraft.thePlayer));
        } catch (Throwable ignored) {
            // A waypoint LOTR can't describe gets an empty card instead of crashing the map.
            return;
        }
        drawTooltip(context, title, body, focused.position.x,
                LostTalesMapMarkerRenderedGeometry.artBottom(
                        focused.position.y,
                        NATIVE_WAYPOINT_DRAW_SIZE * 0.5F
                                * NATIVE_WAYPOINT_HOVER_SCALE));
    }

    private static float hoveredArtBottom(
            RenderContext context, HoverCandidate focused,
            LostTalesCompassMarkerIcon icon) {
        return LostTalesMapMarkerRenderedGeometry.artBottom(
                focused.position.y,
                artBelow(icon, ICON_HOVER_DRAW_SIZE));
    }

    private static void drawTooltip(
            RenderContext context, String title, String body,
            float anchorX, float anchorY) {
        int bottom = context.mapYMax
                - LostTalesLotrMapLayout.controlBarHeight(context.gui);
        LostTalesMapMarkerTooltip.render(
                context.fontRenderer, title, body, anchorX, anchorY,
                context.mapXMin, context.mapXMax,
                context.mapYMin, bottom);
    }

    private static HoverCandidate chooseBetterHover(
            HoverCandidate current, HoverCandidate candidate) {
        if (candidate == null) {
            return current;
        }
        return current == null || isBetterForegroundHit(
                candidate.distanceSq, candidate.priority,
                current.distanceSq, current.priority)
                ? candidate : current;
    }

    static boolean isBetterForegroundHit(
            double distanceSq, int priority,
            double currentDistanceSq, int currentPriority) {
        double difference = distanceSq - currentDistanceSq;
        return difference < -0.0001D
                || (Math.abs(difference) <= 0.0001D
                    && priority > currentPriority);
    }

    private static double distanceSq(
            float centerX, float centerY, int mouseX, int mouseY) {
        double deltaX = centerX - mouseX;
        double deltaY = centerY - mouseY;
        return deltaX * deltaX + deltaY * deltaY;
    }

    private static HoverCandidate findHoveredNativeWaypoint(
            RenderContext context,
            List<LOTRAbstractWaypoint> waypoints,
            int mouseX, int mouseY, boolean includeHidden) {
        if (context == null || waypoints == null) {
            return null;
        }
        HoverCandidate nearest = null;
        for (LOTRAbstractWaypoint waypoint : waypoints) {
            try {
                if (waypoint == null
                        || (!includeHidden
                        && !isWaypointVisibleInLotrToggles(waypoint))
                        || (waypoint.isHidden()
                        && !waypoint.hasPlayerUnlocked(
                                context.minecraft.thePlayer))) {
                    continue;
                }
                ScreenPosition position = transformWorldCoords(
                        context, waypoint.getXCoord(),
                        waypoint.getZCoord());
                if (position == null
                        || position.x < context.mapXMin - 2
                        || position.x > context.mapXMax + 2
                        || position.y < context.mapYMin - 2
                        || position.y > context.mapYMax + 2) {
                    continue;
                }
                double distanceSq = distanceSq(
                        position.x, position.y, mouseX, mouseY);
                if (distanceSq > 25.0D) {
                    continue;
                }
                HoverCandidate candidate = HoverCandidate.nativeWaypoint(
                        waypoint, position, distanceSq);
                nearest = chooseBetterHover(nearest, candidate);
            } catch (Throwable ignored) {
                // One broken waypoint must not break hovering for the rest.
            }
        }
        return nearest;
    }

    public static LOTRAbstractWaypoint getHoveredNativeWaypoint(
            LOTRGuiMap gui, List<LOTRAbstractWaypoint> waypoints,
            int mouseX, int mouseY, boolean includeHidden) {
        HoverCandidate candidate = findHoveredNativeWaypoint(
                createRenderContext(gui), waypoints,
                mouseX, mouseY, includeHidden);
        return candidate == null ? null : candidate.nativeWaypoint;
    }

    public static void suspendHoverFocus(LOTRGuiMap gui) {
        clearHoverFocus(gui);
    }

    private static void clearHoverFocus(LOTRGuiMap gui) {
        if (gui == null || hoverFocusGui == gui) {
            hoverFocus.clear();
            hoverFocusGui = null;
            activeHoverCandidate = null;
            LostTalesMapInteractionSounds.clear(gui);
        }
    }

    private static void clearSuppressedLotrSelection(LOTRGuiMap gui) {
        if (gui == null || suppressedLotrSelectionGui == gui) {
            suppressedLotrSelectionGui = null;
            suppressedLotrSelection = null;
        }
    }

    private static float clampPlayerIconCoordinate(
            float coordinate, int minimum, int maximum) {
        return Math.max(minimum + 5.0F,
                Math.min(maximum - 6, coordinate));
    }

    // LOTR still decides whether the click counts. Where it landed comes from our transform, LOTR's
    // mouse coordinates ignore the rotation.
    public static int[] getMapClickWorldPosition(
            LOTRGuiMap gui, int mouseX, int mouseY) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (gui == null || minecraft == null || minecraft.theWorld == null
                || minecraft.theWorld.provider.dimensionId
                != LOTRDimension.MIDDLE_EARTH.dimensionID
                || !ensureReflection()) {
            return null;
        }
        try {
            if (!isMouseWithinMapField.getBoolean(gui)
                    || hasOverlayField.getBoolean(gui)
                    || loadingConquestGridField.getBoolean(gui)) {
                return null;
            }
            if (gui instanceof LostTalesLotrMapGui) {
                return ((LostTalesLotrMapGui)gui)
                        .getResolvedCursorWorldPosition(mouseX, mouseY);
            }
            float[] mapImage = new float[2];
            if (!LostTalesLotrMapRotation.screenToMapImage(
                    gui, mouseX, mouseY, mapImage)) {
                return null;
            }
            return new int[] {
                    LostTalesMapCoordinateHelper.renderedMapImageXToWorld(
                            mapImage[0]),
                    LostTalesMapCoordinateHelper.renderedMapImageZToWorld(
                            mapImage[1])
            };
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean isMouseOverPlayerHead(
            float screenX, float screenY, int mouseX, int mouseY) {
        return isMouseOverSquareIcon(screenX, screenY,
                PLAYER_HEAD_DRAW_SIZE, mouseX, mouseY);
    }

    public static void renderTransientEnemyMarkers(LOTRGuiMap gui, int mouseX, int mouseY, boolean drawLabels) {
        if (!LostTalesConfig.showHostileMapMarkers) {
            return;
        }

        RenderContext context = createRenderContext(gui);
        if (context == null
                || !LostTalesMapZoomFade.isDrawable(context.alpha)) {
            return;
        }

        List<TrackedEnemy> trackedEnemies = LostTalesClientMobAggroCache.getTrackedEnemies();
        if (trackedEnemies.isEmpty()) {
            return;
        }

        double displayRadiusSq = getTransientEnemyDisplayRadiusSq();
        if (displayRadiusSq < 0.0D) {
            return;
        }

        beginIconRender();
        float[] tint = toMapTint(WHITE_TINT);
        try {
            for (TrackedEnemy trackedEnemy : trackedEnemies) {
                EnemyMarkerPosition enemy = resolveVisibleTransientEnemy(
                        context, trackedEnemy, displayRadiusSq);
                if (enemy == null) {
                    continue;
                }

                ScreenPosition position = transformWorldCoords(
                        context, enemy.x, enemy.z);
                if (position == null || !iconOverlapsMap(
                        position.x, position.y,
                        ICON_HOVER_DRAW_SIZE, context)) {
                    continue;
                }

                drawFixedScreenIcon(context.minecraft,
                        position.x, position.y, ICON_DRAW_SIZE,
                        LostTalesCompassMarkerIcon.HOSTILE,
                        tint[0], tint[1], tint[2], context.alpha);
            }
        } catch (Throwable ignored) {
            // Visual only, never break LOTR's map.
        } finally {
            endIconRender();
        }
    }

    public static void renderRumourPlaces(LOTRGuiMap gui, boolean drawLabels) {
        if (!LostTalesMapLegendRegistry.isCategoryEnabled(
                LostTalesMapLegendRegistry.QUESTS)) {
            return;
        }
        RenderContext context = createRenderContext(gui);
        if (context == null
                || !LostTalesMapZoomFade.isDrawable(context.alpha)) {
            return;
        }
        List<ClientQuestCatalog.RumourMarker> rumours = ClientQuestCatalog.rumourMarkers();
        if (rumours.isEmpty()) {
            return;
        }

        beginIconRender();
        float[] tint = toMapTint(new float[] {
                LostTalesColors.redF(LostTalesColors.TEXT_DIM),
                LostTalesColors.greenF(LostTalesColors.TEXT_DIM),
                LostTalesColors.blueF(LostTalesColors.TEXT_DIM) });
        float labelLift = artAbove(LostTalesCompassMarkerIcon.QUEST,
                ICON_DRAW_SIZE) + LostTalesMapMarkerRenderedGeometry.LABEL_GAP;
        try {
            for (ClientQuestCatalog.RumourMarker rumour : rumours) {
                QuestRumourPlace place = rumour.getPlace();
                if (place.getDimensionId() != LOTRDimension.MIDDLE_EARTH.dimensionID) {
                    continue;
                }
                ScreenPosition position = transformWorldCoords(
                        context, place.getX(), place.getZ());
                if (position == null || !iconOverlapsMap(
                        position.x, position.y,
                        ICON_HOVER_DRAW_SIZE, context)) {
                    continue;
                }
                drawIconWithShadow(context.minecraft,
                        position.x, position.y, ICON_DRAW_SIZE,
                        LostTalesCompassMarkerIcon.QUEST,
                        tint[0], tint[1], tint[2], context.alpha);
                if (!drawLabels) {
                    continue;
                }
                float lift = showsOwnMark(place.getMarkerId())
                        ? labelLift + context.fontRenderer.FONT_HEIGHT
                                * context.labelAlpha
                                + LostTalesMapMarkerRenderedGeometry.LABEL_GAP
                        : labelLift;
                drawNameLabel(context, StatCollector.translateToLocalFormatted(
                                RUMOUR_LANG_KEY, rumour.getTitle()),
                        position.x, position.y - lift,
                        context.labelAlpha);
            }
        } catch (Throwable ignored) {
            // Visual only, never break LOTR's map.
        } finally {
            endIconRender();
        }
    }

    private static boolean showsOwnMark(String markerId) {
        LostTalesMapMarkerData marker =
                LostTalesClientMapMarkerStore.getSharedMarker(markerId);
        return marker != null
                && LostTalesClientMapMarkerVisibility.isUndiscoveredRegionVisible(marker)
                && LostTalesMapLegendRegistry.isMarkerVisible(marker);
    }

    public static LostTalesMapMarkerData getHoveredStandaloneMarker(
            LOTRGuiMap gui, int mouseX, int mouseY,
            String preferredMarkerId) {
        MarkerRenderCandidate candidate = getHoveredGroupedCandidate(
                gui, mouseX, mouseY, preferredMarkerId,
                CandidateKind.STANDALONE);
        return candidate == null ? null : candidate.marker;
    }

    public static boolean isPointerOverIcon(
            LOTRGuiMap gui, int mouseX, int mouseY) {
        return getHoveredGroupedCandidate(
                gui, mouseX, mouseY, null, CandidateKind.ANY) != null;
    }

    public static LostTalesMapMarkerData getHoveredLockedMappedMarker(
            LOTRGuiMap gui, int mouseX, int mouseY) {
        MarkerRenderCandidate candidate = getHoveredGroupedCandidate(
                gui, mouseX, mouseY, null, CandidateKind.LOCKED_MAPPED);
        return candidate == null ? null : candidate.marker;
    }

    // Both come from one hit test, since a player's own waypoints aren't in the shared store.
    public static HoveredWaypoint getHoveredMappedWaypoint(
            LOTRGuiMap gui, int mouseX, int mouseY) {
        MarkerRenderCandidate candidate = getHoveredGroupedCandidate(
                gui, mouseX, mouseY, null, CandidateKind.MAPPED);
        return candidate == null ? null
                : new HoveredWaypoint(
                        candidate.marker, candidate.waypoint);
    }

    public static final class HoveredWaypoint {
        private final LostTalesMapMarkerData marker;
        private final LOTRAbstractWaypoint waypoint;

        private HoveredWaypoint(LostTalesMapMarkerData marker,
                                LOTRAbstractWaypoint waypoint) {
            this.marker = marker;
            this.waypoint = waypoint;
        }

        public LostTalesMapMarkerData getMarker() {
            return this.marker;
        }

        public LOTRAbstractWaypoint getWaypoint() {
            return this.waypoint;
        }
    }

    private static MarkerRenderCandidate getHoveredGroupedCandidate(
            LOTRGuiMap gui, int mouseX, int mouseY,
            String preferredMarkerId, CandidateKind kind) {
        if (gui == null || groupingFrame.gui != gui) {
            return null;
        }
        MarkerRenderCandidate best = null;
        int bestTier = 0;
        int bestDepth = -1;
        LostTalesMapMarkerRenderedGeometry.Frame geometry =
                groupingFrame.renderedGeometry;
        for (int objectIndex = 0;
             objectIndex < geometry.getObjectCount(); objectIndex++) {
            LostTalesMapMarkerRenderedGeometry.RenderedObject object =
                    geometry.getObject(objectIndex);
            MarkerRenderCandidate candidate =
                    groupingFrame.candidates.get(
                            object.getRepresentativeIndex());
            if (!kind.matches(candidate)) {
                continue;
            }
            int tier = hitTier(object, mouseX, mouseY);
            if (tier == 0) {
                continue;
            }
            if (preferredMarkerId != null
                    && preferredMarkerId.equals(candidate.marker.getId())) {
                return candidate;
            }
            int depth = groupingFrame.drawDepthOfGroup(objectIndex);
            if (tier > bestTier
                    || (tier == bestTier && depth > bestDepth)) {
                best = candidate;
                bestTier = tier;
                bestDepth = depth;
            }
        }
        return best;
    }

    private static int hitTier(
            LostTalesMapMarkerRenderedGeometry.RenderedObject object,
            int mouseX, int mouseY) {
        LostTalesMapMarkerRenderedGeometry.Member representative =
                object.getRepresentativeMember();
        if (representative != null
                && representative.containsInteractionPoint(
                        mouseX, mouseY)) {
            return 2;
        }
        return object.containsInteractionPoint(mouseX, mouseY) ? 1 : 0;
    }

    public static float[] resolveGroupFocusTarget(
            LOTRGuiMap gui, int mouseX, int mouseY, float maxZoomExp) {
        LostTalesMapMarkerGrouping.Group group =
                findClusterUnderPointer(gui, mouseX, mouseY);
        if (group == null) {
            return null;
        }
        List<LostTalesMapMarkerGrouping.Entry> entries =
                new ArrayList<LostTalesMapMarkerGrouping.Entry>(
                        group.size());
        for (Integer memberValue : group.getMemberIndices()) {
            entries.add(groupingFrame.candidates.get(
                    memberValue.intValue()).groupingEntry);
        }
        MarkerRenderCandidate representative =
                groupingFrame.candidates.get(
                        group.getRepresentativeIndex());
        return new float[] {
                (float)LostTalesMapCoordinateHelper.worldToRenderedMapImageX(
                        representative.marker.getX()),
                (float)LostTalesMapCoordinateHelper.worldToRenderedMapImageZ(
                        representative.marker.getZ()),
                LostTalesMapGroupFocus.separatingZoomExponent(
                        entries, groupingFrame.zoomExp, maxZoomExp,
                        representative.position.x,
                        representative.position.y)
        };
    }

    // Map image coordinates, not screen ones, since this feeds the camera.
    public static float[] resolveMapImagePosition(
            LostTalesMapMarkerData marker, LOTRAbstractWaypoint waypoint) {
        double worldX;
        double worldZ;
        if (marker != null) {
            worldX = marker.getX();
            worldZ = marker.getZ();
        } else if (waypoint != null) {
            try {
                worldX = waypoint.getXCoord();
                worldZ = waypoint.getZCoord();
            } catch (Throwable ignored) {
                return null;
            }
        } else {
            return null;
        }
        return new float[] {
                (float)LostTalesMapCoordinateHelper.worldToRenderedMapImageX(worldX),
                (float)LostTalesMapCoordinateHelper.worldToRenderedMapImageZ(worldZ)
        };
    }

    public static void setSelectedMarkerFrame(
            LOTRGuiMap gui, LostTalesMapMarkerData marker,
            LOTRAbstractWaypoint waypoint) {
        selectedFrameGui = gui;
        selectedFrameMarkerId = marker == null
                ? null : safeString(marker.getId());
        selectedFrameWaypoint = marker == null ? waypoint : null;
    }

    public static void clearSelectedMarkerFrame(LOTRGuiMap gui) {
        if (gui == null || selectedFrameGui == gui) {
            selectedFrameGui = null;
            selectedFrameMarkerId = null;
            selectedFrameWaypoint = null;
        }
    }

    public static boolean getSelectedMarkerFrame(
            LOTRGuiMap gui, int[] result) {
        if (gui == null || selectedFrameGui != gui
                || result == null || result.length < 4) {
            return false;
        }
        RenderContext context = createRenderContext(gui);
        if (context == null) {
            return false;
        }
        try {
            float left;
            float top;
            float right;
            float bottom;
            LostTalesMapMarkerRenderedGeometry.Member member =
                    selectedFrameMarkerId == null ? null
                            : groupingFrame.renderedGeometry
                                    .getMemberForCandidate(
                                            findCandidateIndexById(
                                                    selectedFrameMarkerId));
            if (member != null && member.isVisible()) {
                LostTalesMapMarkerRenderedGeometry.Bounds bounds =
                        member.getVisibleBounds();
                left = bounds.getLeft();
                top = bounds.getTop();
                right = bounds.getRight();
                bottom = bounds.getBottom();
            } else if (selectedFrameWaypoint != null) {
                ScreenPosition position = transformWorldCoords(context,
                        selectedFrameWaypoint.getXCoord(),
                        selectedFrameWaypoint.getZCoord());
                if (position == null) {
                    return false;
                }
                float extent = NATIVE_WAYPOINT_DRAW_SIZE;
                left = position.x - extent;
                top = position.y - extent;
                right = position.x + extent;
                bottom = position.y + extent;
            } else {
                return false;
            }
            float padding = SELECTED_FRAME_PADDING;
            int least = LostTalesUiFramedButton.MIN_SIZE;
            int x = Math.round(left - padding);
            int y = Math.round(top - padding);
            int width = Math.round(right + padding) - x;
            int height = Math.round(bottom + padding) - y;
            result[0] = width < least ? x - (least - width) / 2 : x;
            result[1] = height < least ? y - (least - height) / 2 : y;
            result[2] = Math.max(least, width);
            result[3] = Math.max(least, height);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void renderSelectedMarkerFrame(LOTRGuiMap gui) {
        int[] frame = new int[4];
        if (!getSelectedMarkerFrame(gui, frame)) {
            return;
        }
        try {
            int edge = LostTalesUiWindowFrame.EDGE_WIDTH;
            LostTalesUiInk.beginContent();
            LostTalesUiWindowFrame.drawEdges(frame[0] + edge,
                    frame[1] + edge, frame[0] + frame[2] - edge,
                    frame[1] + frame[3] - edge, 255);
        } catch (Throwable ignored) {
            // The selection frame is just decoration, so it must never take the map down.
        }
    }

    private static LostTalesMapMarkerGrouping.Group
    findClusterUnderPointer(LOTRGuiMap gui, int mouseX, int mouseY) {
        if (gui == null || groupingFrame.gui != gui) {
            return null;
        }
        MarkerRenderCandidate hovered = getHoveredGroupedCandidate(
                gui, mouseX, mouseY, null, CandidateKind.ANY);
        if (hovered == null) {
            return null;
        }
        LostTalesMapMarkerGrouping.Group group =
                findGroupForRepresentative(
                        findCandidateIndexById(hovered.marker.getId()));
        return group == null || group.size() <= 1 ? null : group;
    }

    private static LostTalesMapMarkerGrouping.Group
    findGroupForRepresentative(int representativeIndex) {
        if (representativeIndex < 0) {
            return null;
        }
        for (LostTalesMapMarkerGrouping.Group group
                : groupingFrame.result.getGroups()) {
            if (group.getRepresentativeIndex() == representativeIndex) {
                return group;
            }
        }
        return null;
    }

    private static LostTalesMapMarkerRenderedGeometry.RenderedObject
    getRenderedObject(
            MarkerRenderCandidate representative) {
        int index = findCandidateIndexById(
                representative.marker.getId());
        return groupingFrame.renderedGeometry
                .getObjectForCandidate(index);
    }

    public static void clearLotrSelectedWaypoint(LOTRGuiMap gui) {
        if (gui == null || !ensureReflection() || selectedWaypointField == null) {
            return;
        }
        try {
            selectedWaypointField.set(gui, null);
        } catch (Throwable ignored) {
            // Best effort.
        }
    }

    public static boolean selectLotrWaypoint(
            LOTRGuiMap gui, LOTRAbstractWaypoint waypoint) {
        if (gui == null || waypoint == null || !ensureReflection()
                || selectedWaypointField == null) {
            return false;
        }
        try {
            selectedWaypointField.set(gui, waypoint);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    // Deleted native waypoints are still known here, so their invisible LOTR hitboxes can't stay
    // selectable.
    public static void clearInvalidLotrSelection(LOTRGuiMap gui) {
        if (gui == null || !ensureReflection() || selectedWaypointField == null) {
            return;
        }
        try {
            Object selected = selectedWaypointField.get(gui);
            if (!(selected instanceof LOTRAbstractWaypoint)) {
                return;
            }
            LostTalesMapMarkerData marker = getMappedMarker(
                    (LOTRAbstractWaypoint)selected);
            if ((marker == null
                    && hasDecorativeMapping(
                            (LOTRAbstractWaypoint)selected))
                    || !LostTalesMapLegendRegistry.isWaypointVisible(
                            (LOTRAbstractWaypoint)selected)
                    || (marker != null
                    && !LostTalesMapLegendRegistry.isMarkerVisible(marker))
                    || (marker != null && marker.isDiscoverable()
                    && !isDiscovered(marker))) {
                selectedWaypointField.set(gui, null);
            }
        } catch (Throwable ignored) {
            // Best effort. The server still refuses it if needed.
        }
    }

    public static boolean isDeletedMappedWaypoint(
            LOTRAbstractWaypoint waypoint) {
        return waypoint != null
                && getMappedMarker(waypoint) == null
                && hasDecorativeMapping(waypoint);
    }

    private static List<LostTalesMapMarkerData> getVisibleStandaloneMarkers() {
        List<LostTalesMapMarkerData> fellowship =
                ClientFellowshipMarks.getMapMarkers();
        return LostTalesClientMapMarkerStore.getMapMarkers(fellowship);
    }

    private static LostTalesMapMarkerData getReplacementMarker(LOTRAbstractWaypoint waypoint) {
        LostTalesMapMarkerData marker = getMappedMarker(waypoint);
        return isReplacementMarkerEligible(marker) ? marker : null;
    }

    private static LostTalesMapMarkerData getMappedMarker(LOTRAbstractWaypoint waypoint) {
        if (waypoint == null) {
            return null;
        }
        return LostTalesClientMapMarkerStore.findMappedWaypointMarker(
                safeString(waypoint.getCodeName()),
                safeString(waypoint.getDisplayName()),
                waypoint.getXCoord(), waypoint.getZCoord());
    }

    private static boolean hasDecorativeMapping(
            LOTRAbstractWaypoint waypoint) {
        return waypoint != null
                && LostTalesClientMapMarkerStore
                        .hasDecorativeWaypointMapping(
                                safeString(waypoint.getCodeName()),
                                safeString(waypoint.getDisplayName()),
                                waypoint.getXCoord(),
                                waypoint.getZCoord());
    }

    private static boolean isReplacementMarkerEligible(LostTalesMapMarkerData marker) {
        return isWaypointMappingEligible(marker) && shouldShowLostTalesIcon(marker);
    }

    private static boolean isWaypointMappingEligible(LostTalesMapMarkerData marker) {
        if (marker == null) {
            return false;
        }
        if (marker.getDimensionId() != LOTRDimension.MIDDLE_EARTH.dimensionID) {
            return false;
        }
        return true;
    }

    private static boolean shouldRenderStandaloneMarker(LostTalesMapMarkerData marker) {
        if (marker == null) {
            return false;
        }
        if (marker.getDimensionId() != LOTRDimension.MIDDLE_EARTH.dimensionID) {
            return false;
        }
        if (hasNativeWaypointMapping(marker)) {
            return false;
        }
        return shouldShowLostTalesIcon(marker);
    }

    private static boolean hasNativeWaypointMapping(
            LostTalesMapMarkerData marker) {
        return marker != null && marker.getId() != null
                && getNativeMappedMarkerIds().contains(marker.getId());
    }

    private static Set<String> getNativeMappedMarkerIds() {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null || minecraft.thePlayer == null
                || minecraft.theWorld == null) {
            return Collections.emptySet();
        }
        EntityPlayer player = minecraft.thePlayer;
        long tick = minecraft.theWorld.getTotalWorldTime();
        Object snapshot =
                LostTalesClientMapMarkerStore.getSnapshotIdentity();
        if (nativeMappingCachePlayer == player
                && nativeMappingCacheTick == tick
                && nativeMappingCacheSnapshot == snapshot) {
            return nativeMappedMarkerIds;
        }
        HashSet<String> mapped = new HashSet<String>();
        LOTRPlayerData data = LOTRLevelData.getData(player);
        if (data != null) {
            for (LOTRAbstractWaypoint waypoint
                    : data.getAllAvailableWaypoints()) {
                LostTalesMapMarkerData marker =
                        getMappedMarker(waypoint);
                if (marker != null && marker.getId() != null) {
                    mapped.add(marker.getId());
                }
            }
        }
        nativeMappingCachePlayer = player;
        nativeMappingCacheTick = tick;
        nativeMappingCacheSnapshot = snapshot;
        nativeMappedMarkerIds = mapped.isEmpty()
                ? Collections.<String>emptySet() : mapped;
        return nativeMappedMarkerIds;
    }

    private static boolean shouldShowLostTalesIcon(LostTalesMapMarkerData marker) {
        return LostTalesClientMapMarkerVisibility.isMapVisible(marker)
                && LostTalesMapLegendRegistry.isMarkerVisible(marker);
    }

    private static boolean isDiscovered(LostTalesMapMarkerData marker) {
        return LostTalesClientMapMarkerVisibility.isDiscovered(marker);
    }

    private static boolean isUndiscoveredButVisible(LostTalesMapMarkerData marker) {
        return marker != null && marker.isDiscoverable()
                && !isDiscovered(marker)
                && !marker.isHiddenUntilDiscovered()
                && isVisibilityRegionUnlocked(marker);
    }

    private static boolean isLockedMappedMarkerVisible(
            LostTalesMapMarkerData marker) {
        return isWaypointMappingEligible(marker)
                && isUndiscoveredButVisible(marker);
    }

    private static boolean isVisibilityRegionUnlocked(
            LostTalesMapMarkerData marker) {
        return LostTalesClientMapMarkerVisibility
                .isUndiscoveredRegionVisible(marker);
    }

    private static boolean shouldRenderReplacementWaypoint(
            LOTRAbstractWaypoint waypoint,
            LostTalesMapMarkerData marker, boolean includeHidden) {
        if (waypoint == null
                || !includeHidden && !isWaypointVisibleInLotrToggles(waypoint)) {
            return false;
        }
        return shouldShowLostTalesIcon(marker);
    }

    private static boolean isWaypointVisibleInLotrToggles(LOTRAbstractWaypoint waypoint) {
        if (waypoint instanceof LOTRCustomWaypoint) {
            LOTRCustomWaypoint customWaypoint = (LOTRCustomWaypoint) waypoint;
            try {
                if (customWaypoint.isShared() && customWaypoint.isSharedHidden() && !LOTRGuiMap.showHiddenSWP) {
                    return false;
                }
            } catch (Throwable ignored) {
                return false;
            }
            return LOTRGuiMap.showCWP;
        }
        return LOTRGuiMap.showWP;
    }

    private static RenderContext createRenderContext(LOTRGuiMap gui) {
        if (gui == null) {
            return null;
        }

        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null || minecraft.thePlayer == null || minecraft.theWorld == null) {
            return null;
        }
        if (minecraft.theWorld.provider.dimensionId != LOTRDimension.MIDDLE_EARTH.dimensionID) {
            return null;
        }
        if (!ensureReflection()) {
            return null;
        }

        try {
            float zoomExp = getZoomExp(gui);
            float alpha = getWaypointAlpha(gui, zoomExp);
            int mapXMin = mapXMinField.getInt(null);
            int mapXMax = mapXMaxField.getInt(null);
            int mapYMin = mapYMinField.getInt(null);
            int mapYMax = mapYMaxField.getInt(null);
            return new RenderContext(gui, minecraft, minecraft.fontRenderer, zoomExp, alpha, getLabelAlpha(gui, zoomExp), mapXMin, mapXMax, mapYMin, mapYMax);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static RenderContext createMenuRenderContext(LOTRGuiMap gui) {
        if (gui == null || !ensureReflection()) {
            return null;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null || minecraft.fontRenderer == null) {
            return null;
        }
        try {
            float zoomExp = getZoomExp(gui);
            return new RenderContext(
                    gui, minecraft, minecraft.fontRenderer,
                    zoomExp, 1.0F, 0.0F,
                    mapXMinField.getInt(null),
                    mapXMaxField.getInt(null),
                    mapYMinField.getInt(null),
                    mapYMaxField.getInt(null));
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static ScreenPosition transformMarker(RenderContext context, LostTalesMapMarkerData marker) {
        if (context == null || marker == null) {
            return null;
        }
        return transformWorldCoords(context, marker.getX(), marker.getZ());
    }

    private static ScreenPosition transformMapCoords(RenderContext context, int mapX, int mapZ) {
        return transformWorldCoords(context, (double) mapX, (double) mapZ);
    }

    private static ScreenPosition transformWorldCoords(RenderContext context, double worldX, double worldZ) {
        try {
            float[] pos = (float[]) transformCoordsMethod.invoke(context.gui, Float.valueOf((float) worldX), Float.valueOf((float) worldZ));
            if (pos == null || pos.length < 2) {
                return null;
            }
            return new ScreenPosition(pos[0], pos[1]);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static float getZoomExp(LOTRGuiMap gui) throws IllegalAccessException {
        return ((Float) zoomExpField.get(gui)).floatValue();
    }

    // Uses our zoom fade, since LOTR's hides icons long before this map's range ends. Below
    // INTERACTIVE_ALPHA nothing reacts to the pointer, so you can click exactly what you can see.
    private static float getWaypointAlpha(LOTRGuiMap gui, float zoomExp) {
        if (!gui.enableZoomOutWPFading) {
            return 1.0F;
        }
        return LostTalesMapZoomFade.alpha(zoomExp);
    }

    // LOTR's (zoomExp + 1) / 4 hides labels a third of the way in on this map, so names fade with
    // their icon instead.
    private static float getLabelAlpha(LOTRGuiMap gui, float zoomExp) {
        return LostTalesMapZoomFade.alpha(zoomExp);
    }

    private static boolean isInsideMap(float x, float y, RenderContext context) {
        return markerStackOverlapsMapBounds(
                x, y, context.mapXMin, context.mapXMax,
                context.mapYMin, context.mapYMax);
    }

    static boolean markerStackOverlapsMapBounds(
            float x, float y, float mapXMin, float mapXMax,
            float mapYMin, float mapYMax) {
        float iconExtent = ICON_HOVER_DRAW_SIZE * 0.5F;
        float horizontalExtent =
                iconExtent * (1.0F + COMPANION_SPREAD_RATIO);
        float topExtent = iconExtent * (1.0F + COMPANION_RISE_RATIO);
        float bottomExtent = iconExtent;
        return x + horizontalExtent >= mapXMin
                && x - horizontalExtent <= mapXMax
                && y + bottomExtent >= mapYMin
                && y - topExtent <= mapYMax;
    }

    private static boolean iconOverlapsMap(
            float centerX, float centerY, int drawSize,
            RenderContext context) {
        float extent = (float)drawSize / 2.0F;
        return centerX + extent >= context.mapXMin
                && centerX - extent <= context.mapXMax
                && centerY + extent >= context.mapYMin
                && centerY - extent <= context.mapYMax;
    }

    private static void beginMenuMapClipping(RenderContext context) {
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_SCISSOR_BIT);
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        LostTalesLotrMapLayout.scissor(context.mapXMin, context.mapYMin,
                context.mapXMax, context.mapYMax);
    }

    private static void endMenuMapClipping() {
        GL11.glPopAttrib();
    }

    static boolean isMouseOverArt(
            float centerX, float centerY, float artHalfWidth,
            float artAbove, float artBelow, int mouseX, int mouseY) {
        float padding =
                LostTalesMapMarkerRenderedGeometry.INTERACTION_PADDING;
        return mouseX >= LostTalesMapMarkerRenderedGeometry.artLeft(
                        centerX, artHalfWidth) - padding
                && mouseX <= LostTalesMapMarkerRenderedGeometry.artRight(
                        centerX, artHalfWidth) + padding
                && mouseY >= LostTalesMapMarkerRenderedGeometry.artTop(
                        centerY, artAbove) - padding
                && mouseY <= LostTalesMapMarkerRenderedGeometry.artBottom(
                        centerY, artBelow) + padding;
    }

    static boolean isMouseOverAtlasIcon(
            LostTalesCompassMarkerIcon icon,
            float centerX, float centerY, float size,
            int mouseX, int mouseY) {
        return isMouseOverArt(centerX, centerY,
                artHalfWidth(icon, size), artAbove(icon, size),
                artBelow(icon, size), mouseX, mouseY);
    }

    private static boolean isMouseOverSquareIcon(
            float centerX, float centerY, float size,
            int mouseX, int mouseY) {
        float half = size * 0.5F;
        return isMouseOverArt(centerX, centerY, half, half, half,
                mouseX, mouseY);
    }

    private static EnemyMarkerPosition getHoveredTransientEnemy(
            RenderContext context, int mouseX, int mouseY) {
        List<TrackedEnemy> trackedEnemies =
                LostTalesClientMobAggroCache.getTrackedEnemies();
        if (trackedEnemies.isEmpty()) {
            return null;
        }
        double displayRadiusSq = getTransientEnemyDisplayRadiusSq();
        if (displayRadiusSq < 0.0D) {
            return null;
        }

        EnemyMarkerPosition nearest = null;
        double nearestDistanceSq = Double.MAX_VALUE;
        for (TrackedEnemy trackedEnemy : trackedEnemies) {
            EnemyMarkerPosition enemy = resolveVisibleTransientEnemy(
                    context, trackedEnemy, displayRadiusSq);
            if (enemy == null) {
                continue;
            }
            ScreenPosition position = transformWorldCoords(
                    context, enemy.x, enemy.z);
            if (position == null
                    || !iconOverlapsMap(position.x, position.y,
                    ICON_HOVER_DRAW_SIZE, context)) {
                continue;
            }
            if (!isMouseOverAtlasIcon(
                    LostTalesCompassMarkerIcon.HOSTILE,
                    position.x, position.y, ICON_DRAW_SIZE,
                    mouseX, mouseY)) {
                continue;
            }
            double dx = position.x - mouseX;
            double dy = position.y - mouseY;
            double distanceSq = dx * dx + dy * dy;
            if (distanceSq < nearestDistanceSq) {
                nearest = enemy;
                nearestDistanceSq = distanceSq;
            }
        }
        return nearest;
    }

    private static EnemyMarkerPosition resolveVisibleTransientEnemy(
            RenderContext context, TrackedEnemy trackedEnemy,
            double displayRadiusSq) {
        if (context == null || trackedEnemy == null
                || context.minecraft.theWorld == null
                || context.minecraft.thePlayer == null) {
            return null;
        }

        double x = trackedEnemy.getX();
        double y = trackedEnemy.getY();
        double z = trackedEnemy.getZ();
        String name = trackedEnemy.getName();
        Entity entity = context.minecraft.theWorld.getEntityByID(
                trackedEnemy.getEntityId());
        if (entity instanceof EntityLivingBase
                && entity != context.minecraft.thePlayer) {
            EntityLivingBase living = (EntityLivingBase) entity;
            if (!living.isEntityAlive() || living.isDead
                    || living.dimension
                    != context.minecraft.thePlayer.dimension) {
                return null;
            }
            x = living.posX;
            y = living.posY;
            z = living.posZ;
            name = living.getCommandSenderName();
        }

        if (!trackedEnemy.isSharedFromFellowship()) {
            double dx = x - context.minecraft.thePlayer.posX;
            double dy = y - context.minecraft.thePlayer.posY;
            double dz = z - context.minecraft.thePlayer.posZ;
            if (dx * dx + dy * dy + dz * dz > displayRadiusSq) {
                return null;
            }
        }
        return new EnemyMarkerPosition(
                trackedEnemy.getEntityId(), name, x, z);
    }

    private static double getTransientEnemyDisplayRadiusSq() {
        int serverRadius = LostTalesClientMobAggroCache.getServerTrackingRadius();
        if (serverRadius < LostTalesMobAggroSyncPacket.MIN_TRACKING_RADIUS) {
            return -1.0D;
        }
        double configuredRadius = Math.max(8.0D, LostTalesConfig.hostileMapMarkerDisplayRadius);
        double displayRadius = Math.min(configuredRadius, (double) serverRadius);
        return displayRadius * displayRadius;
    }

    private static void beginIconRender() {
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT
                | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_LIGHTING_BIT
                | GL11.GL_CURRENT_BIT
                | GL11.GL_TEXTURE_BIT);
        GL11.glPushMatrix();
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        // The atlas has semi-transparent backdrop pixels. Alpha testing would cut those first and
        // take the icon apart during the fade.
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
    }

    private static void endIconRender() {
        GL11.glPopMatrix();
        GL11.glPopAttrib();
    }

    private static void drawMarkerIcon(Minecraft minecraft, LostTalesMapMarkerData marker, float centerX, float centerY, float alpha, boolean hover) {
        drawMarkerIcon(minecraft, marker, centerX, centerY, alpha,
                hover ? (float)ICON_HOVER_DRAW_SIZE
                        : (float)ICON_DRAW_SIZE);
    }

    private static void drawMarkerIcon(
            Minecraft minecraft, LostTalesMapMarkerData marker,
            float centerX, float centerY, float alpha, float size) {
        boolean undiscovered = isUndiscoveredButVisible(marker);
        LostTalesCompassMarkerIcon icon = getMarkerIcon(marker);
        float[] color = toMapTint(LostTalesCompassMarker.parseColor(
                undiscovered ? "white" : marker.getColorName()));
        drawIconWithShadow(minecraft, centerX, centerY, size, icon,
                color[0], color[1], color[2], alpha);
    }

    // On a sepia map every colour goes through LOTR's conversion. Sepia is read where LOTR reads
    // it, so they can't disagree.
    private static float[] toMapTint(float[] color) {
        if (color == null || color.length < 3 || !isSepiaMap()) {
            return color;
        }
        return toLotrSepiaTint(color[0], color[1], color[2]);
    }

    static boolean isSepiaMap() {
        try {
            return LOTRConfig.enableSepiaMap || LOTRConfig.osrsMap;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static int toMapTint(int rgb) {
        if (!isSepiaMap()) {
            return rgb;
        }
        float[] tinted = toLotrSepiaTint(
                ((rgb >> 16) & 0xFF) / 255.0F,
                ((rgb >> 8) & 0xFF) / 255.0F,
                (rgb & 0xFF) / 255.0F);
        return (Math.round(tinted[0] * 255.0F) << 16)
                | (Math.round(tinted[1] * 255.0F) << 8)
                | Math.round(tinted[2] * 255.0F);
    }

    public static void renderEditorIconPreview(
            Minecraft minecraft, String iconName, String colorName,
            float centerX, float centerY) {
        renderEditorIconPreview(minecraft, iconName, colorName, centerX,
                centerY, 1.0F);
    }

    public static void renderEditorIconPreview(
            Minecraft minecraft, String iconName, String colorName,
            float centerX, float centerY, float alpha) {
        if (minecraft == null || alpha <= 0.0F) {
            return;
        }
        LostTalesCompassMarkerIcon icon =
                LostTalesCompassMarkerIcon.fromName(iconName);
        float[] color = LostTalesCompassMarker.parseColor(colorName);
        beginIconRender();
        try {
            drawIconWithShadow(minecraft, centerX, centerY,
                    ICON_DRAW_SIZE, icon,
                    color[0], color[1], color[2], Math.min(1.0F, alpha));
        } finally {
            endIconRender();
        }
    }

    private static void drawDecorativeMarkerIcon(
            Minecraft minecraft, LostTalesMapMarkerData marker,
            float centerX, float centerY, boolean sepia) {
        LostTalesCompassMarkerIcon icon =
                LostTalesCompassMarkerIcon.fromName(
                        marker.getIconName());
        float[] color = LostTalesCompassMarker.parseColor(
                marker.getColorName());
        if (sepia) {
            color = toLotrSepiaTint(
                    color[0], color[1], color[2]);
        }
        drawIconWithShadow(minecraft, centerX, centerY,
                ICON_DRAW_SIZE, icon,
                color[0], color[1], color[2], 1.0F);
    }

    static float[] toLotrSepiaTint(
            float red, float green, float blue) {
        return new float[] {
                clampColor(red * 0.79F + green * 0.39F
                        + blue * 0.26F),
                clampColor(red * 0.52F + green * 0.35F
                        + blue * 0.19F),
                clampColor(red * 0.35F + green * 0.26F
                        + blue * 0.15F)
        };
    }

    private static float clampColor(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    // Fixed GUI pixels like LOTR's dots. The zoom is already in centerX/centerY, so the icon size
    // must not use zoomExp or zoomScale.
    private static void drawIconWithShadow(
            Minecraft minecraft, float centerX, float centerY, float size,
            LostTalesCompassMarkerIcon icon,
            float red, float green, float blue, float alpha) {
        drawFixedScreenIcon(minecraft,
                centerX + LostTalesMapMarkerRenderedGeometry
                        .ICON_SHADOW_OFFSET,
                centerY + LostTalesMapMarkerRenderedGeometry
                        .ICON_SHADOW_OFFSET,
                size, icon,
                SHADOW_TINT[0], SHADOW_TINT[1], SHADOW_TINT[2], alpha);
        drawFixedScreenIcon(minecraft, centerX, centerY, size, icon,
                red, green, blue, alpha);
    }

    private static void drawFixedScreenIcon(Minecraft minecraft, float centerX, float centerY, float size, LostTalesCompassMarkerIcon icon, float red, float green, float blue, float alpha) {
        drawIcon(minecraft,
                centerX - icon.getArtCenterX() * artScaleX(size),
                centerY - icon.getArtCenterY() * artScaleY(size),
                size, icon, red, green, blue, alpha);
    }

    private static LostTalesCompassMarkerIcon getMarkerIcon(
            LostTalesMapMarkerData marker) {
        return isUndiscoveredButVisible(marker)
                ? LostTalesCompassMarkerIcon.UNDISCOVERED
                : LostTalesCompassMarkerIcon.fromName(
                        marker.getIconName());
    }

    private static float artScaleX(float size) {
        return size / (float)LostTalesCompassMarkerIcon.WIDTH;
    }

    private static float artScaleY(float size) {
        return size / (float)LostTalesCompassMarkerIcon.HEIGHT;
    }

    static float artHalfWidth(
            LostTalesCompassMarkerIcon icon, float size) {
        return (icon.getArtRight() - icon.getArtLeft())
                * 0.5F * artScaleX(size);
    }

    static float artAbove(LostTalesCompassMarkerIcon icon, float size) {
        return (icon.getArtCenterY() - icon.getArtTop())
                * artScaleY(size);
    }

    static float artBelow(LostTalesCompassMarkerIcon icon, float size) {
        return (icon.getArtBottom() - icon.getArtCenterY())
                * artScaleY(size);
    }

    static float fanOffsetX(
            LostTalesCompassMarkerIcon icon, float size, float slot) {
        return slot * artHalfWidth(icon, size) * COMPANION_SPREAD_RATIO;
    }

    static float fanOffsetY(
            LostTalesCompassMarkerIcon icon, float size, float slot) {
        return -Math.abs(slot) * artAbove(icon, size)
                * COMPANION_RISE_RATIO;
    }

    private static void drawIcon(Minecraft minecraft, float x, float y, float size, LostTalesCompassMarkerIcon icon, float red, float green, float blue, float alpha) {
        float u0 = (float) icon.getU() / (float) LostTalesCompassMarkerIcon.TEXTURE_WIDTH;
        float v0 = (float) icon.getV() / (float) LostTalesCompassMarkerIcon.TEXTURE_HEIGHT;
        float u1 = (float) (icon.getU() + LostTalesCompassMarkerIcon.WIDTH) / (float) LostTalesCompassMarkerIcon.TEXTURE_WIDTH;
        float v1 = (float) (icon.getV() + LostTalesCompassMarkerIcon.HEIGHT) / (float) LostTalesCompassMarkerIcon.TEXTURE_HEIGHT;

        minecraft.getTextureManager().bindTexture(LostTalesCompassMarkerIcon.TEXTURE);
        GL11.glColor4f(red, green, blue, alpha);
        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        tessellator.addVertexWithUV(x, y + size, 0.0D, u0, v1);
        tessellator.addVertexWithUV(x + size, y + size, 0.0D, u1, v1);
        tessellator.addVertexWithUV(x + size, y, 0.0D, u1, v0);
        tessellator.addVertexWithUV(x, y, 0.0D, u0, v0);
        tessellator.draw();
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private static void drawNameLabel(
            RenderContext context, String label,
            float anchorX, float anchorBottomY, float scale) {
        drawNameLabel(context, label, anchorX, anchorBottomY,
                scale, LABEL_OPACITY);
    }

    private static void drawNameLabel(
            RenderContext context, String label,
            float anchorX, float anchorBottomY,
            float scale, float opacity) {
        if (context.fontRenderer == null) {
            return;
        }
        drawMapLabel(context, label, anchorX,
                anchorBottomY - context.fontRenderer.FONT_HEIGHT * scale,
                scale, opacity);
    }

    private static void drawMapLabel(
            RenderContext context, String label,
            float anchorX, float topY, float scale) {
        drawMapLabel(context, label, anchorX, topY, scale, LABEL_OPACITY);
    }

    private static void drawMapLabel(
            RenderContext context, String label,
            float anchorX, float topY, float scale, float opacity) {
        FontRenderer fontRenderer = context.fontRenderer;
        if (fontRenderer == null || label == null || label.length() == 0
                || scale <= 0.0F || opacity <= 0.0F) {
            return;
        }
        int textWidth = fontRenderer.getStringWidth(label);
        float halfWidth = textWidth * scale / 2.0F;
        float bottom = topY + fontRenderer.FONT_HEIGHT * scale;
        if (anchorX + halfWidth < context.mapXMin
                || anchorX - halfWidth > context.mapXMax
                || bottom < context.mapYMin
                || topY > context.mapYMax) {
            return;
        }
        int alphaByte = Math.max(MIN_LABEL_TEXT_ALPHA, Math.min(255,
                (int)(Math.min(1.0F, scale) * opacity * 255.0F)));
        int color = (alphaByte << 24) | toMapTint(LABEL_COLOR);
        int shadowColor = (alphaByte << 24) | toMapTint(LABEL_SHADOW_COLOR);
        GL11.glPushMatrix();
        GL11.glTranslatef(anchorX, topY, 0.0F);
        GL11.glScalef(scale, scale, scale);
        try {
            int x = -textWidth / 2;
            fontRenderer.drawString(label, x + 1, 1, shadowColor);
            fontRenderer.drawString(label, x, 0, color);
        } finally {
            GL11.glPopMatrix();
        }
    }

    static String getCondensedMemberLabel(int condensedMemberCount) {
        return StatCollector.translateToLocalFormatted(
                GROUP_MORE_LANG_KEY,
                Integer.valueOf(condensedMemberCount));
    }

    static float highlightedSize(float normalSize) {
        return normalSize * HIGHLIGHT_SCALE;
    }

    private static String getWaypointDisplayName(LOTRAbstractWaypoint waypoint, LostTalesMapMarkerData marker) {
        return LostTalesLotrWaypointText.resolveMapLabel(
                marker, discoveredWaypointName(waypoint, marker));
    }

    private static String discoveredWaypointName(
            LOTRAbstractWaypoint waypoint, LostTalesMapMarkerData marker) {
        if (marker != null && marker.getName() != null
                && marker.getName().length() > 0) {
            return marker.getName();
        }
        String displayName = safeString(waypoint.getDisplayName());
        return displayName.length() > 0
                ? displayName : safeString(waypoint.getCodeName());
    }

    private static String getMarkerDisplayName(LostTalesMapMarkerData marker) {
        return LostTalesLotrWaypointText.resolveMapLabel(
                marker, marker.getName());
    }

    private static boolean ensureReflection() {
        if (reflectionReady) {
            return true;
        }
        if (reflectionFailed) {
            return false;
        }
        try {
            transformCoordsMethod = LOTRGuiMap.class.getDeclaredMethod("transformCoords", float.class, float.class);
            transformCoordsMethod.setAccessible(true);
            mapXMinField = LOTRGuiMap.class.getDeclaredField("mapXMin");
            mapXMaxField = LOTRGuiMap.class.getDeclaredField("mapXMax");
            mapYMinField = LOTRGuiMap.class.getDeclaredField("mapYMin");
            mapYMaxField = LOTRGuiMap.class.getDeclaredField("mapYMax");
            zoomExpField = LOTRGuiMap.class.getDeclaredField("zoomExp");
            selectedWaypointField = LOTRGuiMap.class.getDeclaredField("selectedWaypoint");
            mouseXCoordField = LOTRGuiMap.class.getDeclaredField("mouseXCoord");
            mouseZCoordField = LOTRGuiMap.class.getDeclaredField("mouseZCoord");
            isMouseWithinMapField = LOTRGuiMap.class.getDeclaredField("isMouseWithinMap");
            hasOverlayField = LOTRGuiMap.class.getDeclaredField("hasOverlay");
            loadingConquestGridField = LOTRGuiMap.class.getDeclaredField("loadingConquestGrid");
            playerLocationsField = LOTRGuiMap.class.getDeclaredField("playerLocations");
            Class<?> playerLocationClass = Class.forName(
                    "lotr.client.gui.LOTRGuiMap$PlayerLocationInfo");
            playerLocationProfileField = playerLocationClass
                    .getDeclaredField("profile");
            playerLocationXField = playerLocationClass
                    .getDeclaredField("posX");
            playerLocationZField = playerLocationClass
                    .getDeclaredField("posZ");
            mapXMinField.setAccessible(true);
            mapXMaxField.setAccessible(true);
            mapYMinField.setAccessible(true);
            mapYMaxField.setAccessible(true);
            zoomExpField.setAccessible(true);
            selectedWaypointField.setAccessible(true);
            mouseXCoordField.setAccessible(true);
            mouseZCoordField.setAccessible(true);
            isMouseWithinMapField.setAccessible(true);
            hasOverlayField.setAccessible(true);
            loadingConquestGridField.setAccessible(true);
            playerLocationsField.setAccessible(true);
            playerLocationProfileField.setAccessible(true);
            playerLocationXField.setAccessible(true);
            playerLocationZField.setAccessible(true);
            reflectionReady = true;
            return true;
        } catch (Throwable throwable) {
            reflectionFailed = true;
            FMLLog.warning("[%s] LOTR map marker support is off because the LOTR Legacy v36.15"
                    + " map members are missing (%s)",
                    LostTalesMetaData.MOD_ID, throwable.toString());
            return false;
        }
    }

    private static String safeString(String value) {
        return value == null ? "" : value.trim();
    }

    private static final class RenderContext {
        private final LOTRGuiMap gui;
        private final Minecraft minecraft;
        private final FontRenderer fontRenderer;
        private final float zoomExp;
        private final float alpha;
        private final float labelAlpha;
        private final int mapXMin;
        private final int mapXMax;
        private final int mapYMin;
        private final int mapYMax;

        private RenderContext(LOTRGuiMap gui, Minecraft minecraft, FontRenderer fontRenderer, float zoomExp, float alpha, float labelAlpha, int mapXMin, int mapXMax, int mapYMin, int mapYMax) {
            this.gui = gui;
            this.minecraft = minecraft;
            this.fontRenderer = fontRenderer;
            this.zoomExp = zoomExp;
            this.alpha = alpha;
            this.labelAlpha = labelAlpha;
            this.mapXMin = mapXMin;
            this.mapXMax = mapXMax;
            this.mapYMin = mapYMin;
            this.mapYMax = mapYMax;
        }
    }

    private enum HoverKind {
        MARKER,
        ENEMY,
        PLAYER,
        NATIVE
    }

    private static final class HoverCandidate {
        private final HoverKind kind;
        private final String key;
        private final int priority;
        private final double distanceSq;
        private final ScreenPosition position;
        private final MarkerRenderCandidate marker;
        private final float markerFade;
        private final EnemyMarkerPosition enemy;
        private final RoleplayPlayerHead playerHead;
        private final LOTRAbstractWaypoint nativeWaypoint;

        private HoverCandidate(
                HoverKind kind, String key, int priority,
                double distanceSq, ScreenPosition position,
                MarkerRenderCandidate marker, float markerFade,
                EnemyMarkerPosition enemy,
                RoleplayPlayerHead playerHead,
                LOTRAbstractWaypoint nativeWaypoint) {
            this.kind = kind;
            this.key = key;
            this.priority = priority;
            this.distanceSq = distanceSq;
            this.position = position;
            this.marker = marker;
            this.markerFade = markerFade;
            this.enemy = enemy;
            this.playerHead = playerHead;
            this.nativeWaypoint = nativeWaypoint;
        }

        private static HoverCandidate marker(
                MarkerRenderCandidate marker,
                ScreenPosition position, float fade,
                double distanceSq) {
            return new HoverCandidate(HoverKind.MARKER,
                    "marker:" + marker.marker.getId(), 2,
                    distanceSq, position, marker, fade,
                    null, null, null);
        }

        private static HoverCandidate enemy(
                EnemyMarkerPosition enemy,
                ScreenPosition position, double distanceSq) {
            return new HoverCandidate(HoverKind.ENEMY,
                    "enemy:" + enemy.entityId, 1,
                    distanceSq, position, null, 0.0F,
                    enemy, null, null);
        }

        private static HoverCandidate player(
                RoleplayPlayerHead playerHead,
                double distanceSq) {
            return new HoverCandidate(HoverKind.PLAYER,
                    "player:" + playerHead.ownerId, 3,
                    distanceSq,
                    new ScreenPosition(playerHead.centerX,
                            playerHead.centerY),
                    null, 0.0F, null, playerHead, null);
        }

        private static HoverCandidate nativeWaypoint(
                LOTRAbstractWaypoint waypoint,
                ScreenPosition position, double distanceSq) {
            String code = safeString(waypoint.getCodeName());
            String key = "native:" + waypoint.getClass().getName()
                    + ':' + waypoint.getID() + ':' + code
                    + ':' + waypoint.getXCoord()
                    + ':' + waypoint.getZCoord();
            return new HoverCandidate(HoverKind.NATIVE,
                    key, 2, distanceSq, position,
                    null, 0.0F, null, null, waypoint);
        }
    }

    private enum CandidateKind {
        ANY {
            @Override
            boolean matches(MarkerRenderCandidate candidate) {
                return true;
            }
        },
        STANDALONE {
            @Override
            boolean matches(MarkerRenderCandidate candidate) {
                return candidate.waypoint == null;
            }
        },
        MAPPED {
            @Override
            boolean matches(MarkerRenderCandidate candidate) {
                return candidate.waypoint != null
                        && !isLockedMappedMarkerVisible(candidate.marker);
            }
        },
        LOCKED_MAPPED {
            @Override
            boolean matches(MarkerRenderCandidate candidate) {
                return candidate.waypoint != null
                        && isLockedMappedMarkerVisible(candidate.marker);
            }
        };

        abstract boolean matches(MarkerRenderCandidate candidate);
    }

    private static final class MarkerRenderCandidate {
        private final LostTalesMapMarkerData marker;
        private final LOTRAbstractWaypoint waypoint;
        private final ScreenPosition position;
        private final String displayName;
        private final LostTalesMapMarkerGrouping.Entry groupingEntry;

        private MarkerRenderCandidate(
                LostTalesMapMarkerData marker,
                LOTRAbstractWaypoint waypoint,
                ScreenPosition position, String displayName,
                LostTalesMapMarkerGrouping.Entry groupingEntry) {
            this.marker = marker;
            this.waypoint = waypoint;
            this.position = position;
            this.displayName = displayName == null ? "" : displayName;
            this.groupingEntry = groupingEntry;
        }
    }

    static final class MarkerAnimationState {
        static MarkerAnimationState settled(
                boolean standsAlone, float companionSlot) {
            MarkerAnimationState state = new MarkerAnimationState();
            state.visibility = standsAlone ? 1.0F : 0.0F;
            state.companionSlot = standsAlone ? 0.0F : companionSlot;
            state.fanStrength = fanStrengthTarget(state.companionSlot);
            return state;
        }

        float visibility;
        float companionSlot;
        float fanStrength;
        private float renderedOffsetX;
        private float renderedOffsetY;
        private boolean hasRenderedOffset;
        float exitOffsetX;
        float exitOffsetY;
        boolean leavingStack;
        private String stackLeaderId = "";
        private boolean hasStack;
        private float stackOffsetX;
        private float stackOffsetY;
        private float handoverFromX;
        private float handoverFromY;
        float handoverProgress = 1.0F;

        private void beginExit() {
            this.exitOffsetX = this.hasRenderedOffset
                    ? this.renderedOffsetX : 0.0F;
            this.exitOffsetY = this.hasRenderedOffset
                    ? this.renderedOffsetY : 0.0F;
            this.leavingStack = true;
        }

        void recordRendered(float offsetX, float offsetY) {
            this.renderedOffsetX = offsetX;
            this.renderedOffsetY = offsetY;
            this.hasRenderedOffset = true;
        }
    }

    private static final class RoleplayPlayerHead {
        private final UUID ownerId;
        private final String displayName;
        private final float centerX;
        private final float centerY;

        private RoleplayPlayerHead(
                UUID ownerId, String displayName,
                float centerX, float centerY) {
            this.ownerId = ownerId;
            this.displayName = safeString(displayName);
            this.centerX = centerX;
            this.centerY = centerY;
        }
    }

    private static final class GroupingFrame {
        private static final GroupingFrame EMPTY = new GroupingFrame(
                null, Long.MIN_VALUE,
                Collections.<MarkerRenderCandidate>emptyList(),
                LostTalesMapMarkerGrouping.Result.empty(), false,
                Float.NaN,
                new LostTalesMapMarkerRenderedGeometry.Frame());
        private final LOTRGuiMap gui;
        private final long signature;
        private final List<MarkerRenderCandidate> candidates;
        private final LostTalesMapMarkerGrouping.Result result;
        private final boolean groupingEnabled;
        private final float zoomExp;
        private final LostTalesMapMarkerRenderedGeometry.Frame
                renderedGeometry;
        private final Map<String, Integer> indexById;
        private final List<Integer> groupsBottomToTop;
        private final int[] drawDepthByGroup;

        private GroupingFrame(
                LOTRGuiMap gui, long signature,
                List<MarkerRenderCandidate> candidates,
                LostTalesMapMarkerGrouping.Result result,
                boolean groupingEnabled, float zoomExp,
                LostTalesMapMarkerRenderedGeometry.Frame
                        renderedGeometry) {
            this.gui = gui;
            this.signature = signature;
            this.candidates = Collections.unmodifiableList(
                    new ArrayList<MarkerRenderCandidate>(candidates));
            this.result = result;
            this.groupingEnabled = groupingEnabled;
            this.zoomExp = zoomExp;
            this.renderedGeometry = renderedGeometry == null
                    ? new LostTalesMapMarkerRenderedGeometry.Frame()
                    : renderedGeometry;
            this.indexById = new HashMap<String, Integer>(
                    Math.max(4, this.candidates.size() * 2));
            ArrayList<LostTalesMapMarkerGrouping.Entry> entries =
                    new ArrayList<LostTalesMapMarkerGrouping.Entry>(
                            this.candidates.size());
            for (int index = 0; index < this.candidates.size(); index++) {
                MarkerRenderCandidate candidate =
                        this.candidates.get(index);
                this.indexById.put(candidate.marker.getId(),
                        Integer.valueOf(index));
                entries.add(candidate.groupingEntry);
            }
            this.groupsBottomToTop =
                    LostTalesMapMarkerGrouping.groupsBottomToTop(
                            entries, result.getGroups());
            this.drawDepthByGroup = new int[result.getGroups().size()];
            Arrays.fill(this.drawDepthByGroup, -1);
            for (int depth = 0;
                 depth < this.groupsBottomToTop.size(); depth++) {
                int groupIndex =
                        this.groupsBottomToTop.get(depth).intValue();
                if (groupIndex >= 0
                        && groupIndex < this.drawDepthByGroup.length) {
                    this.drawDepthByGroup[groupIndex] = depth;
                }
            }
        }

        private int indexOf(String markerId) {
            Integer index = markerId == null
                    ? null : this.indexById.get(markerId);
            return index == null ? -1 : index.intValue();
        }

        private int drawDepthOfGroup(int groupIndex) {
            return groupIndex < 0
                    || groupIndex >= this.drawDepthByGroup.length
                    ? -1 : this.drawDepthByGroup[groupIndex];
        }

        private static GroupingFrame empty() { return EMPTY; }
    }

    private static final class EnemyMarkerPosition {
        private final int entityId;
        private final String name;
        private final double x;
        private final double z;

        private EnemyMarkerPosition(int entityId, String name,
                                    double x, double z) {
            this.entityId = entityId;
            this.name = name == null || name.length() == 0
                    ? LostTalesClientMobAggroCache.enemyWord() : name;
            this.x = x;
            this.z = z;
        }
    }

    private static final class ScreenPosition {
        private final float x;
        private final float y;

        private ScreenPosition(float x, float y) {
            this.x = x;
            this.y = y;
        }
    }
}
