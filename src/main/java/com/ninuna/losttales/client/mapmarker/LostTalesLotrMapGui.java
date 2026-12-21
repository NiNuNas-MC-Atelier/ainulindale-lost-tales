package com.ninuna.losttales.client.mapmarker;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.compat.lotr.LotrClientCustomWaypoints;
import com.ninuna.losttales.client.keybinding.LostTalesKeyBindings;
import com.ninuna.losttales.client.gui.LostTalesGuiPointerTargets;
import com.ninuna.losttales.client.gui.LostTalesPointerInteractable;
import com.ninuna.losttales.client.gui.animation.LostTalesGuiAnimations;
import com.ninuna.losttales.client.fellowship.ClientFellowshipStateCache;
import com.ninuna.losttales.client.fellowship.ClientFellowshipMarks;
import com.ninuna.losttales.client.fellowship.FellowshipClientRequestManager;
import com.ninuna.losttales.client.fellowship.LostTalesLotrFellowshipShareRows;
import com.ninuna.losttales.chat.profanity.ChatProfanityCatalog;
import com.ninuna.losttales.client.fellowship.ClientFellowshipDisplayNames;
import com.ninuna.losttales.client.window.NamingWindow;
import com.ninuna.losttales.client.window.Views;
import com.ninuna.losttales.client.window.WindowScreen;
import com.ninuna.losttales.gui.screen.quest.QuestJournalPage;
import com.ninuna.losttales.fellowship.model.FellowshipMark;
import com.ninuna.losttales.fellowship.server.FellowshipErrorId;
import com.ninuna.losttales.fellowship.server.FellowshipNames;
import com.ninuna.losttales.fellowship.sync.FellowshipSnapshot;
import com.ninuna.losttales.fellowship.sync.FellowshipStateSnapshot;
import com.ninuna.losttales.world.map.waypoint.LostTalesMapCoordinateHelper;
import java.util.UUID;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.LostTalesWaystoneTravelRequestPacket;
import com.ninuna.losttales.client.motion.Motions;
import cpw.mods.fml.common.FMLLog;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lotr.client.LOTRKeyHandler;
import lotr.client.gui.LOTRGuiMap;
import lotr.common.LOTRDimension;
import lotr.common.LOTRLevelData;
import lotr.common.LOTRPlayerData;
import lotr.common.fellowship.LOTRFellowshipClient;
import lotr.common.network.LOTRPacketCreateCWP;
import lotr.common.network.LOTRPacketDeleteCWP;
import lotr.common.network.LOTRPacketHandler;
import lotr.common.network.LOTRPacketRenameCWP;
import lotr.common.network.LOTRPacketShareCWP;
import lotr.common.world.map.LOTRCustomWaypoint;
import lotr.common.world.map.LOTRFixedStructures;
import lotr.common.fac.LOTRFaction;
import lotr.common.world.map.LOTRAbstractWaypoint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

public class LostTalesLotrMapGui extends LOTRGuiMap
        implements LostTalesPointerInteractable {
    private static Field controlZoneFactionField;
    private static Field conquestGridField;
    private static boolean initialModeReflectionReady;
    private static boolean initialModeReflectionFailed;
    private static Field zoomPowerField;
    private static Field zoomTicksField;
    private static Field zoomExpField;
    private static Field zoomScaleField;
    private static Field zoomScaleStableField;
    private static Field hasOverlayField;
    private static Field mouseInFacScrollField;
    private static Field selectedWaypointField;
    private static Method hasConquestScrollBarMethod;
    private static boolean smoothZoomReflectionReady;
    private static boolean smoothZoomReflectionFailed;

    static final int CREATE_WAYPOINT_KEY = Keyboard.KEY_C;
    static final int CURRENT_LOCATION_KEY = Keyboard.KEY_R;
    static final int FIND_LOCATION_KEY = Keyboard.KEY_F;
    static final int ROTATE_MAP_BUTTON = 1;

    // LOTR's whole-step zoom stays in its own range. Only our eased exponent goes further.
    static final float SMOOTH_ZOOM_MIN = -2.25F;
    static final float SMOOTH_ZOOM_MAX = 9.25F;
    // LOTR's own zoom power, which its internals still read.
    private static final int LOTR_ZOOM_POWER_MIN = -3;
    private static final int LOTR_ZOOM_POWER_MAX = 4;
    static final float SMOOTH_ZOOM_WHEEL_INCREMENT = 0.12F;
    private static final float SMOOTH_ZOOM_EASING = 0.2F;
    private static final float SMOOTH_ZOOM_SNAP_EPSILON = 0.001F;
    static final float SMOOTH_ZOOM_ELASTIC_INPUT = 0.84F;
    static final float SMOOTH_ZOOM_ELASTIC_OVERSHOOT = 0.24F;
    static final long SMOOTH_ZOOM_RELEASE_NANOS = 90_000_000L;
    static final float FAST_TRAVEL_FOCUS_ZOOM_EXP = 2.6F;
    static final float LOCATION_FOCUS_ZOOM_EXP = 2.6F;
    private static final float LEAN_SMOOTHING_SCALE = 90.0F;

    private boolean finalMapIconsRendered;
    private boolean mapControlBarRendered;
    private boolean mapVignetteRendered;
    private boolean roadsRenderedBelowClouds;
    private boolean mapLegendOpen;
    private final Object mapLegendAnimationKey = new Object();
    private final LostTalesLotrMapLegend.Scroll mapLegendScroll =
            new LostTalesLotrMapLegend.Scroll();
    private boolean smoothZoomInitialized;
    private float smoothZoomPrevious;
    private float smoothZoomCurrent;
    private float smoothZoomTarget;
    private float smoothZoomWheelInput;
    private long smoothZoomLastWheelNanos;
    private List<LOTRAbstractWaypoint> clickableNativeWaypoints =
            Collections.emptyList();
    private LostTalesMapFastTravelPrompt fastTravelPrompt;
    private LostTalesMapWaypointPrompt waypointPrompt;
    private LostTalesMapMoveMarkerPrompt moveMarkerPrompt;
    private UUID promptedMarkId;
    private LostTalesMapSearchPrompt searchPrompt;
    private boolean searchSelectionFrameActive;
    private static boolean pendingFocus;
    private static String pendingFocusMarkerId = "";
    private static double pendingFocusX;
    private static double pendingFocusZ;
    private static int pendingFocusDimension;
    private int[] pendingGoHereDestination;
    private LOTRCustomWaypoint editedWaypoint;
    private LostTalesMapMarkerData promptCustomMarker;
    private LOTRAbstractWaypoint promptNativeWaypoint;
    private LostTalesMapFastTravelCycle fastTravelCycle;
    private List<LOTRAbstractWaypoint> lastRenderedWaypoints =
            Collections.emptyList();
    private boolean lastRenderedIncludeHidden;
    private final LostTalesMapInputTracker mapInput =
            new LostTalesMapInputTracker();
    private final LostTalesMapCameraFocus cameraFocus =
            new LostTalesMapCameraFocus();
    private final LostTalesPointerPosition cursorPosition =
            new LostTalesPointerPosition();
    private boolean goHerePressPending;
    private float mapRotationDegrees;
    private float mapRotationTargetDegrees;
    private float rotationInput;
    private long rotationLastNanos;
    private float mapLean;
    private float mapLeanTarget;
    private float leanInput;
    private int leanDragLastY;
    private boolean rotatingMap;
    private int rotationDragLastX;
    private float rotationDragTravel;
    private boolean panningMap;
    private int panLastX;
    private int panLastY;
    private LostTalesMapPage page;
    private boolean following;
    private String[] cursorLines = new String[0];
    private boolean teleportArmed;
    private boolean markArmed;
    private UUID movingMarkId;
    private List<LostTalesMapSearchPrompt.Entry> places;
    private List<LostTalesMapSearchPrompt.Entry> placesFound =
            Collections.emptyList();
    private String placeWords = "";
    private int placeShown = -1;
    private static LostTalesLotrMapGui drawing;

    // Keeps a mode LOTR set before GuiOpenEvent, like control zones. If the v36.15 fields are
    // missing, LOTR's screen stays.
    public static GuiScreen replace(LOTRGuiMap original) {
        if (original == null) {
            return null;
        }
        if (isOrdinary(original) && LostTalesMapPage.standsInWindow()) {
            GuiScreen window = WindowScreen.screenForPage(
                    LostTalesMapPage.PAGE_ID);
            if (window != null) {
                return window;
            }
        }
        LostTalesLotrMapGui replacement = new LostTalesLotrMapGui();
        return copyInitialMode(original, replacement)
                ? replacement : original;
    }

    // Every map opens through LOTR's screen and one GuiOpenEvent swap, so keybind, menu and
    // in-world paths get the same map.
    public static void open() {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null) {
            return;
        }
        if (minecraft.currentScreen instanceof WindowScreen
                && LostTalesMapPage.standsInWindow()) {
            WindowScreen.openPage(LostTalesMapPage.PAGE_ID);
            return;
        }
        minecraft.displayGuiScreen(new LOTRGuiMap());
    }

    boolean hasFieldPrompt() {
        return this.waypointPrompt != null || this.searchPrompt != null;
    }

    void embedIn(LostTalesMapPage owner) {
        this.page = owner;
    }

    boolean inWindow() {
        return this.page != null;
    }

    private LostTalesMapViewMemory viewMemory() {
        return this.page != null ? this.page.viewMemory()
                : LostTalesMapViewMemory.screen();
    }

    void setFollowing(boolean following) {
        this.following = following;
    }

    private void followPlayer(float partialTicks) {
        if (this.mc == null || this.mc.thePlayer == null
                || this.mc.thePlayer.dimension
                != LOTRDimension.MIDDLE_EARTH.dimensionID) {
            return;
        }
        float[] camera = new float[
                LostTalesMapCameraFocus.CAMERA_STATE_SIZE];
        if (!LostTalesMapCameraFocus.captureCamera(this, camera)) {
            return;
        }
        double x = this.mc.thePlayer.prevPosX + (this.mc.thePlayer.posX
                - this.mc.thePlayer.prevPosX) * partialTicks;
        double z = this.mc.thePlayer.prevPosZ + (this.mc.thePlayer.posZ
                - this.mc.thePlayer.prevPosZ) * partialTicks;
        float posX = LostTalesLotrMapRotation.clampToMapImage(
                (float)LostTalesMapCoordinateHelper
                        .worldToRenderedMapImageX(x),
                LostTalesLotrMapRotation.mapImageWidth());
        float posY = LostTalesLotrMapRotation.clampToMapImage(
                (float)LostTalesMapCoordinateHelper
                        .worldToRenderedMapImageZ(z),
                LostTalesLotrMapRotation.mapImageHeight());
        camera[0] = posX;
        camera[1] = posY;
        camera[2] = posX;
        camera[3] = posY;
        camera[4] = 0.0F;
        camera[5] = 0.0F;
        LostTalesMapCameraFocus.restoreCamera(this, camera);
    }

    void keepCursorLines(String[] lines) {
        this.cursorLines = lines == null ? new String[0] : lines;
    }

    String cursorWords() {
        StringBuilder words = new StringBuilder();
        for (String line : this.cursorLines) {
            if (line != null && line.trim().length() > 0) {
                if (words.length() > 0) {
                    words.append("   ");
                }
                words.append(line.trim());
            }
        }
        return words.toString();
    }

    boolean isInMiddleEarth() {
        return this.mc != null && this.mc.thePlayer != null
                && this.mc.thePlayer.dimension
                == LOTRDimension.MIDDLE_EARTH.dimensionID;
    }

    void zoomStep(int direction) {
        if (direction == 0 || isModalOpen() || !this.smoothZoomInitialized) {
            return;
        }
        clearSearchSelectionFrame();
        adjustSmoothZoom(Math.signum((float)direction)
                * SMOOTH_ZOOM_WHEEL_INCREMENT, System.nanoTime());
    }

    void toggleTeleport() {
        this.teleportArmed = this.isPlayerOp && !this.teleportArmed;
        if (this.teleportArmed) {
            disarmMark();
        }
    }

    boolean isTeleportArmed() {
        return this.teleportArmed && this.isPlayerOp;
    }

    boolean offersMarks() {
        FellowshipStateSnapshot state = ClientFellowshipStateCache.getSnapshot();
        return state != null && state.isAvailable()
                && !state.getFellowships().isEmpty();
    }

    String markRefusal() {
        FellowshipStateSnapshot state = ClientFellowshipStateCache.getSnapshot();
        FellowshipSnapshot fellowship = state == null || !state.isAvailable()
                ? null : state.getTravellingFellowship();
        if (fellowship == null) {
            return I18n.format("gui.losttales.map.mark.why.no_fellowship");
        }
        if (!fellowship.canManage(state.getActiveIdentityId())) {
            return I18n.format("gui.losttales.map.mark.why.not_guide");
        }
        if (state.getFellowshipMarks(fellowship.getFellowshipId()).size()
                >= FellowshipMark.MAX_PER_FELLOWSHIP) {
            return I18n.format("gui.losttales.map.mark.why.full",
                    Integer.valueOf(FellowshipMark.MAX_PER_FELLOWSHIP));
        }
        return null;
    }

    void toggleMarkPlacing() {
        boolean arm = !this.markArmed && markRefusal() == null;
        disarmMark();
        this.markArmed = arm;
        if (arm) {
            this.teleportArmed = false;
        }
    }

    boolean isMarkArmed() {
        return this.markArmed;
    }

    boolean isMovingMark() {
        return this.markArmed && this.movingMarkId != null;
    }

    private void disarmMark() {
        this.markArmed = false;
        this.movingMarkId = null;
    }

    void findPlaces(String words) {
        String typed = words == null ? "" : words.trim();
        if (typed.equals(this.placeWords)) {
            return;
        }
        this.placeWords = typed;
        if (typed.length() == 0) {
            this.placesFound = Collections.emptyList();
            this.placeShown = -1;
            return;
        }
        if (this.places == null) {
            this.places = findablePlaces();
        }
        this.placesFound = LostTalesMapSearchPrompt.filter(this.places,
                typed);
        this.placeShown = this.placesFound.isEmpty() ? -1 : 0;
        if (this.placeShown >= 0) {
            goToPlace(this.placesFound.get(0).getMarker());
        }
    }

    int placesFound() {
        return this.placeWords.length() == 0 ? -1 : this.placesFound.size();
    }

    void walkPlaces(int step) {
        if (this.placesFound.isEmpty()) {
            return;
        }
        int size = this.placesFound.size();
        this.placeShown = ((this.placeShown + step) % size + size) % size;
        goToPlace(this.placesFound.get(this.placeShown).getMarker());
    }

    static LostTalesLotrMapGui drawing() {
        return drawing;
    }

    private void closeMap() {
        if (this.page != null) {
            this.page.mapKeyPressed();
        } else {
            this.mc.displayGuiScreen(null);
        }
    }

    private static boolean isOrdinary(LOTRGuiMap original) {
        if (!ensureInitialModeReflection()) {
            return false;
        }
        try {
            return controlZoneFactionField.get(original) == null
                    && !conquestGridField.getBoolean(original);
        } catch (IllegalAccessException exception) {
            markInitialModeReflectionFailed(exception);
            return false;
        }
    }

    public static void openFocusedOn(String markerId, int dimensionId,
                                     double worldX, double worldZ) {
        pendingFocusMarkerId = markerId == null ? "" : markerId;
        pendingFocusDimension = dimensionId;
        pendingFocusX = worldX;
        pendingFocusZ = worldZ;
        pendingFocus = true;
        open();
    }

    private void consumePendingFocus() {
        if (!pendingFocus) {
            return;
        }
        pendingFocus = false;
        if (pendingFocusDimension != LOTRDimension.MIDDLE_EARTH.dimensionID) {
            return;
        }
        LostTalesMapMarkerData marker =
                LostTalesClientMapMarkerStore.getSharedMarker(
                        pendingFocusMarkerId);
        if (marker == null) {
            marker = ClientFellowshipMarks.markMarker(
                    pendingFocusMarkerId);
        }
        float[] target = marker != null
                ? LostTalesLotrMapMarkerIconOverlay
                        .resolveMapImagePosition(marker, null)
                : new float[] {
                        (float)LostTalesMapCoordinateHelper
                                .worldToRenderedMapImageX(pendingFocusX),
                        (float)LostTalesMapCoordinateHelper
                                .worldToRenderedMapImageZ(pendingFocusZ)};
        if (target == null) {
            return;
        }
        if (marker != null) {
            LostTalesLotrMapMarkerIconOverlay.setSelectedMarkerFrame(
                    this, marker, null);
            this.searchSelectionFrameActive = true;
        }
        focusMapPoint(target[0], target[1]);
    }

    static boolean copyInitialMode(
            LOTRGuiMap original, LostTalesLotrMapGui replacement) {
        if (!ensureInitialModeReflection()) {
            return false;
        }
        try {
            Object faction = controlZoneFactionField.get(original);
            if (faction instanceof LOTRFaction) {
                replacement.setControlZone((LOTRFaction)faction);
            }
            if (conquestGridField.getBoolean(original)) {
                replacement.setConquestGrid();
            }
            return true;
        } catch (IllegalAccessException exception) {
            markInitialModeReflectionFailed(exception);
            return false;
        } catch (RuntimeException exception) {
            markInitialModeReflectionFailed(exception);
            return false;
        } catch (LinkageError error) {
            markInitialModeReflectionFailed(error);
            return false;
        }
    }

    private static synchronized boolean ensureInitialModeReflection() {
        if (initialModeReflectionReady) {
            return true;
        }
        if (initialModeReflectionFailed) {
            return false;
        }
        try {
            controlZoneFactionField = LOTRGuiMap.class.getDeclaredField(
                    "controlZoneFaction");
            conquestGridField = LOTRGuiMap.class.getDeclaredField(
                    "isConquestGrid");
            controlZoneFactionField.setAccessible(true);
            conquestGridField.setAccessible(true);
            initialModeReflectionReady = true;
            return true;
        } catch (ReflectiveOperationException exception) {
            markInitialModeReflectionFailed(exception);
            return false;
        } catch (RuntimeException exception) {
            markInitialModeReflectionFailed(exception);
            return false;
        } catch (LinkageError error) {
            markInitialModeReflectionFailed(error);
            return false;
        }
    }

    private static void markInitialModeReflectionFailed(Throwable cause) {
        initialModeReflectionReady = false;
        initialModeReflectionFailed = true;
        FMLLog.warning(
                "[%s] LOTR map wrapper is off because the v36.15 map mode fields are missing,"
                        + " using the normal map (%s)",
                LostTalesMetaData.MOD_ID,
                cause == null ? "unknown error" : cause.toString());
    }

    @Override
    public void initGui() {
        if (this.page == null) {
            LostTalesPointer.acquire();
        }
        boolean preserveSmoothZoom = this.smoothZoomInitialized;
        LostTalesLotrMapLayout.prepareBeforeInit(this);
        super.initGui();
        if (LostTalesLotrMapLayout.finishInit(this)
                && this.buttonMenuReturn != null) {
            this.buttonList.remove(this.buttonMenuReturn);
        }
        if (!preserveSmoothZoom) {
            initializeSmoothZoom();
            restoreRememberedView();
        } else if (ensureSmoothZoomReflection()) {
            try {
                zoomTicksField.setInt(this, 0);
                syncNativeZoomPower();
            } catch (IllegalAccessException exception) {
                markSmoothZoomReflectionFailed(exception);
                this.smoothZoomInitialized = false;
            }
        }
    }

    // LOTR's initGui centres on the player, so the last view is put back.
    private void restoreRememberedView() {
        LostTalesMapViewMemory memory = viewMemory();
        if (!memory.isHeld()
                || !LostTalesLotrMapLayout.isFullscreenLayoutActive(this)) {
            return;
        }
        float[] camera = new float[
                LostTalesMapCameraFocus.CAMERA_STATE_SIZE];
        if (LostTalesMapCameraFocus.captureCamera(this, camera)) {
            float posX = LostTalesLotrMapRotation.clampToMapImage(
                    memory.getPosX(),
                    LostTalesLotrMapRotation.mapImageWidth());
            float posY = LostTalesLotrMapRotation.clampToMapImage(
                    memory.getPosY(),
                    LostTalesLotrMapRotation.mapImageHeight());
            camera[0] = posX;
            camera[1] = posY;
            camera[2] = posX;
            camera[3] = posY;
            camera[4] = 0.0F;
            camera[5] = 0.0F;
            LostTalesMapCameraFocus.restoreCamera(this, camera);
        }
        applyFocusZoom(memory.getZoomExp());
        if (this.smoothZoomInitialized && ensureSmoothZoomReflection()) {
            try {
                syncNativeZoomPower();
            } catch (IllegalAccessException exception) {
                markSmoothZoomReflectionFailed(exception);
                this.smoothZoomInitialized = false;
            }
            // LOTR worked its scale out from the zoom a moment ago, and the first frame's hit tests
            // read it.
            setupZoomVariables(1.0F);
        }
        this.rotationInput = LostTalesLotrMapRotation.releasedInput(
                memory.getRotationInput());
        this.mapRotationTargetDegrees =
                LostTalesLotrMapRotation.degreesForInput(this.rotationInput);
        this.mapRotationDegrees = this.mapRotationTargetDegrees;
        this.leanInput = Math.max(0.0F,
                LostTalesLotrMapRotation.releasedInput(
                        memory.getLeanInput()));
        this.mapLeanTarget =
                LostTalesLotrMapRotation.leanForInput(this.leanInput);
        this.mapLean = this.mapLeanTarget;
        this.rotationLastNanos = 0L;
    }

    private void syncNativeZoomPower() throws IllegalAccessException {
        zoomPowerField.setInt(null, Math.max(LOTR_ZOOM_POWER_MIN,
                Math.min(LOTR_ZOOM_POWER_MAX,
                        Math.round(this.smoothZoomTarget))));
    }

    private void initializeSmoothZoom() {
        if (!ensureSmoothZoomReflection()) {
            this.smoothZoomInitialized = false;
            return;
        }
        try {
            float initial = clampSmoothZoom(
                    zoomPowerField.getInt(null));
            this.smoothZoomPrevious = initial;
            this.smoothZoomCurrent = initial;
            this.smoothZoomTarget = initial;
            this.smoothZoomWheelInput = initial;
            this.smoothZoomLastWheelNanos = 0L;
            zoomTicksField.setInt(this, 0);
            this.smoothZoomInitialized = true;
        } catch (IllegalAccessException exception) {
            markSmoothZoomReflectionFailed(exception);
            this.smoothZoomInitialized = false;
        } catch (RuntimeException exception) {
            markSmoothZoomReflectionFailed(exception);
            this.smoothZoomInitialized = false;
        }
    }

    private boolean isModalOpen() {
        return this.fastTravelPrompt != null
                || this.waypointPrompt != null
                || this.moveMarkerPrompt != null
                || this.searchPrompt != null;
    }

    @Override
    public void updateScreen() {
        float[] camera = new float[
                LostTalesMapCameraFocus.CAMERA_STATE_SIZE];
        boolean keysElsewhere = this.page != null && !this.page.hasKeys();
        boolean frozen = (isModalOpen() || keysElsewhere)
                && LostTalesMapCameraFocus.captureCamera(this, camera);
        try {
            super.updateScreen();
        } finally {
            if (frozen) {
                // LOTR's keyboard movement runs inside its own tick, so the only way to hold the
                // map is to put back what it moved.
                if (keysElsewhere) {
                    camera[4] = 0.0F;
                    camera[5] = 0.0F;
                }
                LostTalesMapCameraFocus.restoreCamera(this, camera);
            }
        }
        if (this.waypointPrompt != null) {
            this.waypointPrompt.updateCursor();
        }
        if (this.searchPrompt != null) {
            this.searchPrompt.updateCursor();
        }
        if (!this.smoothZoomInitialized) {
            return;
        }
        releaseElasticZoomIfIdle(System.nanoTime());
        this.smoothZoomPrevious = this.smoothZoomCurrent;
        this.smoothZoomCurrent = advanceSmoothZoom(
                this.smoothZoomCurrent, this.smoothZoomTarget);
        LostTalesMapTerrainCache.update(this.mc, this.smoothZoomCurrent);
    }

    @Override
    public void setupZoomVariables(float partialTicks) {
        if (!this.smoothZoomInitialized || !ensureSmoothZoomReflection()) {
            super.setupZoomVariables(partialTicks);
            return;
        }
        float partial = Math.max(0.0F, Math.min(1.0F, partialTicks));
        float exponent = this.smoothZoomPrevious
                + (this.smoothZoomCurrent - this.smoothZoomPrevious)
                * partial;
        float scale = (float)Math.pow(2.0D, exponent);
        try {
            zoomExpField.setFloat(this, exponent);
            zoomScaleField.setFloat(this, scale);
            // LOTR pins this to a whole zoom during its six-tick animation. Matching the live scale
            // removes the steps.
            zoomScaleStableField.setFloat(this, scale);
        } catch (IllegalAccessException exception) {
            markSmoothZoomReflectionFailed(exception);
            this.smoothZoomInitialized = false;
            super.setupZoomVariables(partialTicks);
        } catch (RuntimeException exception) {
            markSmoothZoomReflectionFailed(exception);
            this.smoothZoomInitialized = false;
            super.setupZoomVariables(partialTicks);
        }
    }

    @Override
    public void renderMapAndOverlay(
            boolean sepia, float alpha, boolean drawOverlay) {
        if (!LostTalesMapScene.renderMap(
                        this, sepia, alpha, drawOverlay)) {
            super.renderMapAndOverlay(sepia, alpha, drawOverlay);
        }
    }

    @Override
    public void renderRoads(boolean labels) {
        LostTalesLotrRoadLabelRenderer.Prepared prepared = labels
                ? LostTalesLotrRoadLabelRenderer.prepare(this) : null;
        if (this.roadsRenderedBelowClouds) {
            if (prepared != null) {
                prepared.render();
            }
            return;
        }
        if (prepared == null) {
            renderRoadsWithSharedFade(labels);
            return;
        }
        renderRoadsWithSharedFade(false);
        prepared.render();
    }

    void renderRoadsBelowClouds() {
        if (this.roadsRenderedBelowClouds
                || !LostTalesLotrRoadLabelRenderer.canSeparateLabels()
                || (!LOTRGuiMap.showWP && !LOTRGuiMap.showCWP)
                || this.mc == null || this.mc.theWorld == null
                || !LOTRFixedStructures.hasMapFeatures(this.mc.theWorld)) {
            return;
        }
        renderRoadsWithSharedFade(false);
        this.roadsRenderedBelowClouds = true;
    }

    // LOTR works road opacity out from zoomExp against its own zoom range, so it's set for the
    // opacity we want and put straight back.
    private void renderRoadsWithSharedFade(boolean labels) {
        if (!this.smoothZoomInitialized || !ensureSmoothZoomReflection()) {
            super.renderRoads(labels);
            return;
        }
        float actual;
        try {
            actual = zoomExpField.getFloat(this);
            zoomExpField.setFloat(this,
                    LostTalesMapZoomFade.nativeZoomExpForAlpha(
                            LostTalesMapZoomFade.alpha(actual)));
        } catch (IllegalAccessException exception) {
            markSmoothZoomReflectionFailed(exception);
            this.smoothZoomInitialized = false;
            super.renderRoads(labels);
            return;
        }
        try {
            super.renderRoads(labels);
        } finally {
            try {
                zoomExpField.setFloat(this, actual);
            } catch (IllegalAccessException exception) {
                markSmoothZoomReflectionFailed(exception);
                this.smoothZoomInitialized = false;
            }
        }
    }

    @Override
    public void handleMouseInput() {
        int wheel = Mouse.getEventDWheel();
        if (isModalOpen() && wheel != 0) {
            wheelIntoPrompts(wheel);
            return;
        }
        if (wheel != 0) {
            clearSearchSelectionFrame();
        }
        if (wheel != 0 && LostTalesLotrMapLegend.handleMouseWheel(
                this, getEventMouseX(), getEventMouseY(), wheel)) {
            return;
        }
        if (!shouldHandleSmoothZoomWheel(wheel)) {
            super.handleMouseInput();
            return;
        }

        int oldZoomTicks;
        try {
            oldZoomTicks = zoomTicksField.getInt(this);
            // Makes LOTR skip only its whole-step zoom branch for the wheel.
            zoomTicksField.setInt(this, 1);
        } catch (IllegalAccessException exception) {
            markSmoothZoomReflectionFailed(exception);
            this.smoothZoomInitialized = false;
            super.handleMouseInput();
            return;
        }
        try {
            super.handleMouseInput();
        } finally {
            try {
                zoomTicksField.setInt(this, oldZoomTicks);
            } catch (IllegalAccessException exception) {
                markSmoothZoomReflectionFailed(exception);
                this.smoothZoomInitialized = false;
            }
        }
        float wheelSteps = Math.max(1.0F,
                Math.abs((float)wheel) / 120.0F);
        adjustSmoothZoom(Math.signum((float)wheel)
                * SMOOTH_ZOOM_WHEEL_INCREMENT * wheelSteps,
                System.nanoTime());
    }

    // wheel uses the game's own unit, 120 per notch.
    boolean wheelAt(int mouseX, int mouseY, int wheel) {
        if (wheel == 0) {
            return false;
        }
        if (isModalOpen()) {
            wheelIntoPrompts(wheel);
            return true;
        }
        clearSearchSelectionFrame();
        if (LostTalesLotrMapLegend.handleMouseWheel(
                this, mouseX, mouseY, wheel)) {
            return true;
        }
        if (!shouldHandleSmoothZoomWheel(wheel)) {
            return false;
        }
        adjustSmoothZoom(Math.signum((float)wheel)
                * SMOOTH_ZOOM_WHEEL_INCREMENT, System.nanoTime());
        return true;
    }

    private void wheelIntoPrompts(int wheel) {
        if (this.waypointPrompt != null) {
            this.waypointPrompt.mouseWheel(wheel);
        }
        if (this.searchPrompt != null) {
            this.searchPrompt.mouseWheel(wheel);
        }
    }

    private boolean shouldHandleSmoothZoomWheel(int wheel) {
        if (wheel == 0 || !this.smoothZoomInitialized
                || !ensureSmoothZoomReflection()) {
            return false;
        }
        try {
            if (hasOverlayField.getBoolean(this)) {
                return false;
            }
            return !conquestGridField.getBoolean(this)
                    || !mouseInFacScrollField.getBoolean(this)
                    || !((Boolean)hasConquestScrollBarMethod.invoke(this))
                            .booleanValue();
        } catch (ReflectiveOperationException exception) {
            markSmoothZoomReflectionFailed(exception);
            this.smoothZoomInitialized = false;
            return false;
        } catch (RuntimeException exception) {
            markSmoothZoomReflectionFailed(exception);
            this.smoothZoomInitialized = false;
            return false;
        }
    }

    private int getEventMouseX() {
        if (this.mc == null || this.mc.displayWidth <= 0) {
            return 0;
        }
        return Mouse.getEventX() * this.width / this.mc.displayWidth;
    }

    private int getEventMouseY() {
        if (this.mc == null || this.mc.displayHeight <= 0) {
            return 0;
        }
        return this.height - Mouse.getEventY() * this.height
                / this.mc.displayHeight - 1;
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (isModalOpen()
                || LostTalesGuiAnimations.isContentAnimating(this)) {
            return;
        }
        super.actionPerformed(button);
    }

    private void adjustSmoothZoom(float delta, long nowNanos) {
        this.cameraFocus.cancel();
        releaseElasticZoomIfIdle(nowNanos);
        this.smoothZoomWheelInput = clampElasticZoomInput(
                this.smoothZoomWheelInput + delta);
        this.smoothZoomLastWheelNanos = nowNanos;
        retargetSmoothZoom(elasticZoomTarget(this.smoothZoomWheelInput));
    }

    private void releaseElasticZoomIfIdle(long nowNanos) {
        if (this.smoothZoomLastWheelNanos == 0L
                || nowNanos - this.smoothZoomLastWheelNanos
                        < SMOOTH_ZOOM_RELEASE_NANOS) {
            return;
        }
        this.smoothZoomLastWheelNanos = 0L;
        float released = clampSmoothZoom(this.smoothZoomWheelInput);
        if (released == this.smoothZoomWheelInput) {
            return;
        }
        this.smoothZoomWheelInput = released;
        retargetSmoothZoom(released);
    }

    private void applyFocusZoom(float zoomExp) {
        if (!this.smoothZoomInitialized) {
            return;
        }
        float clamped = clampSmoothZoom(zoomExp);
        this.smoothZoomPrevious = clamped;
        this.smoothZoomCurrent = clamped;
        setSmoothZoomTarget(clamped);
    }

    private void setSmoothZoomTarget(float zoomExp) {
        if (!this.smoothZoomInitialized
                || !ensureSmoothZoomReflection()) {
            return;
        }
        float adjusted = clampSmoothZoom(zoomExp);
        this.smoothZoomWheelInput = adjusted;
        this.smoothZoomLastWheelNanos = 0L;
        retargetSmoothZoom(adjusted);
    }

    private void retargetSmoothZoom(float adjusted) {
        adjusted = clampElasticZoomVisual(adjusted);
        if (adjusted == this.smoothZoomTarget) {
            return;
        }
        this.smoothZoomTarget = adjusted;
        try {
            zoomPowerField.setInt(null, Math.max(LOTR_ZOOM_POWER_MIN,
                    Math.min(LOTR_ZOOM_POWER_MAX,
                            Math.round(adjusted))));
            selectedWaypointField.set(this, null);
        } catch (IllegalAccessException exception) {
            markSmoothZoomReflectionFailed(exception);
            this.smoothZoomInitialized = false;
        }
    }

    static float clampSmoothZoom(float value) {
        return Math.max(SMOOTH_ZOOM_MIN,
                Math.min(SMOOTH_ZOOM_MAX, value));
    }

    static float clampElasticZoomInput(float value) {
        return Math.max(SMOOTH_ZOOM_MIN - SMOOTH_ZOOM_ELASTIC_INPUT,
                Math.min(SMOOTH_ZOOM_MAX + SMOOTH_ZOOM_ELASTIC_INPUT,
                        value));
    }

    static float clampElasticZoomVisual(float value) {
        return Math.max(SMOOTH_ZOOM_MIN - SMOOTH_ZOOM_ELASTIC_OVERSHOOT,
                Math.min(SMOOTH_ZOOM_MAX + SMOOTH_ZOOM_ELASTIC_OVERSHOOT,
                        value));
    }

    static float elasticZoomTarget(float wheelInput) {
        float input = clampElasticZoomInput(wheelInput);
        if (input > SMOOTH_ZOOM_MAX) {
            return SMOOTH_ZOOM_MAX + elasticZoomDistance(
                    input - SMOOTH_ZOOM_MAX);
        }
        if (input < SMOOTH_ZOOM_MIN) {
            return SMOOTH_ZOOM_MIN - elasticZoomDistance(
                    SMOOTH_ZOOM_MIN - input);
        }
        return input;
    }

    private static float elasticZoomDistance(float excess) {
        return SMOOTH_ZOOM_ELASTIC_OVERSHOOT
                * (1.0F - (float)Math.exp(
                        -excess / SMOOTH_ZOOM_ELASTIC_OVERSHOOT));
    }

    static float advanceSmoothZoom(float current, float target) {
        target = clampElasticZoomVisual(target);
        float difference = target - current;
        if (Math.abs(difference) <= SMOOTH_ZOOM_SNAP_EPSILON
                || !Motions.enabled() || Motions.reduced()) {
            return target;
        }
        float easing = (float)(1.0D - Math.pow(1.0D - SMOOTH_ZOOM_EASING,
                Motions.speed()));
        float advanced = current + difference * easing;
        if ((difference > 0.0F && advanced > target)
                || (difference < 0.0F && advanced < target)) {
            return target;
        }
        return clampElasticZoomVisual(advanced);
    }

    private static synchronized boolean ensureSmoothZoomReflection() {
        if (smoothZoomReflectionReady) {
            return true;
        }
        if (smoothZoomReflectionFailed) {
            return false;
        }
        try {
            zoomPowerField = field("zoomPower");
            zoomTicksField = field("zoomTicks");
            zoomExpField = field("zoomExp");
            zoomScaleField = field("zoomScale");
            zoomScaleStableField = field("zoomScaleStable");
            hasOverlayField = field("hasOverlay");
            if (conquestGridField == null) {
                conquestGridField = field("isConquestGrid");
            }
            mouseInFacScrollField = field("mouseInFacScroll");
            selectedWaypointField = field("selectedWaypoint");
            hasConquestScrollBarMethod = LOTRGuiMap.class
                    .getDeclaredMethod("hasConquestScrollBar");
            hasConquestScrollBarMethod.setAccessible(true);
            smoothZoomReflectionReady = true;
            return true;
        } catch (ReflectiveOperationException exception) {
            markSmoothZoomReflectionFailed(exception);
            return false;
        } catch (RuntimeException exception) {
            markSmoothZoomReflectionFailed(exception);
            return false;
        } catch (LinkageError error) {
            markSmoothZoomReflectionFailed(error);
            return false;
        }
    }

    private static Field field(String name) throws NoSuchFieldException {
        Field field = LOTRGuiMap.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static void markSmoothZoomReflectionFailed(Throwable cause) {
        if (!smoothZoomReflectionFailed) {
            FMLLog.warning(
                    "[%s] Smooth LOTR map zoom is off, using the normal zoom (%s)",
                    LostTalesMetaData.MOD_ID,
                    cause == null ? "unknown error" : cause.toString());
        }
        smoothZoomReflectionReady = false;
        smoothZoomReflectionFailed = true;
    }

    @Override
    public void renderWaypoints(List<LOTRAbstractWaypoint> waypoints, int pass, int mouseX, int mouseY, boolean drawLabels, boolean includeHidden) {
        if (pass != 0) {
            List<LOTRAbstractWaypoint> lotrWaypoints =
                    LostTalesLotrMapMarkerIconOverlay
                            .getWaypointsForLotrRender(waypoints, pass);
            if (pass == 1) {
                // No waypoints passed, so LOTR's short hover card doesn't draw first.
                renderWaypointsWithSharedFade(
                        Collections.<LOTRAbstractWaypoint>emptyList(),
                        pass, mouseX, mouseY, drawLabels, includeHidden);
            } else {
                renderWaypointsWithSharedFade(
                        lotrWaypoints, pass, mouseX, mouseY,
                        drawLabels, includeHidden);
            }
            if (pass == 1) {
                renderFinalMapIconsOnce(
                        mouseX, mouseY, drawLabels, includeHidden);
                LostTalesLotrMapMarkerIconOverlay
                        .renderFocusedHoverTooltip(this, mouseX, mouseY);
            }
            return;
        }

        this.lastRenderedWaypoints = waypoints == null
                ? Collections.<LOTRAbstractWaypoint>emptyList()
                : Collections.unmodifiableList(
                        new ArrayList<LOTRAbstractWaypoint>(waypoints));
        this.lastRenderedIncludeHidden = includeHidden;
        List<LOTRAbstractWaypoint> baseWaypoints =
                LostTalesLotrMapMarkerIconOverlay
                        .getWaypointsForLotrRender(waypoints, pass);
        this.clickableNativeWaypoints = baseWaypoints == null
                ? Collections.<LOTRAbstractWaypoint>emptyList()
                : Collections.unmodifiableList(
                        new ArrayList<LOTRAbstractWaypoint>(baseWaypoints));
        // The artwork waits for LOTR's second waypoint pass. Its place names are drawn between the
        // two and must stay behind the icons.
        LostTalesLotrMapMarkerIconOverlay
                .prepareRoleplayPlayerHeads(this);
        LostTalesLotrMapMarkerIconOverlay.renderGroupedMarkers(
                this, waypoints, baseWaypoints, mouseX, mouseY,
                drawLabels, includeHidden);
        if (isModalOpen() || LostTalesGuiAnimations.isContentAnimating(this)) {
            LostTalesLotrMapMarkerIconOverlay.suspendHoverFocus(this);
        }
        LostTalesLotrMapMarkerIconOverlay
                .suppressSelectedLotrTooltipForFocusedHover(this);
    }

    // LOTR fades waypoints over its own shorter zoom range, so it gets the exponent for our fade
    // and the real one goes back at once.
    private void renderWaypointsWithSharedFade(
            List<LOTRAbstractWaypoint> waypoints, int pass,
            int mouseX, int mouseY, boolean drawLabels,
            boolean includeHidden) {
        if (!this.smoothZoomInitialized || !ensureSmoothZoomReflection()) {
            renderNativeWaypointsWithSmoothAlpha(waypoints, pass,
                    mouseX, mouseY, drawLabels, includeHidden);
            return;
        }
        float actual;
        try {
            actual = zoomExpField.getFloat(this);
            zoomExpField.setFloat(this,
                    LostTalesMapZoomFade.nativeZoomExpForAlpha(
                            LostTalesMapZoomFade.alpha(actual)));
        } catch (IllegalAccessException exception) {
            markSmoothZoomReflectionFailed(exception);
            this.smoothZoomInitialized = false;
            renderNativeWaypointsWithSmoothAlpha(waypoints, pass,
                    mouseX, mouseY, drawLabels, includeHidden);
            return;
        }
        try {
            renderNativeWaypointsWithSmoothAlpha(waypoints, pass,
                    mouseX, mouseY, drawLabels, includeHidden);
        } finally {
            try {
                zoomExpField.setFloat(this, actual);
            } catch (IllegalAccessException exception) {
                markSmoothZoomReflectionFailed(exception);
                this.smoothZoomInitialized = false;
            }
        }
    }

    // LOTR fades the icon texture but leaves the alpha test on, which cuts the soft backdrop first.
    // Alpha testing is off for the pass so the sprite fades as one.
    private void renderNativeWaypointsWithSmoothAlpha(
            List<LOTRAbstractWaypoint> waypoints, int pass,
            int mouseX, int mouseY, boolean drawLabels,
            boolean includeHidden) {
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT);
        try {
            if (pass == 0) {
                GL11.glDisable(GL11.GL_ALPHA_TEST);
            }
            super.renderWaypoints(waypoints, pass, mouseX, mouseY,
                    drawLabels, includeHidden);
        } finally {
            GL11.glPopAttrib();
        }
    }

    private void renderFinalMapIconsOnce(
            int mouseX, int mouseY, boolean drawLabels,
            boolean includeHidden) {
        if (this.finalMapIconsRendered) {
            return;
        }
        this.finalMapIconsRendered = true;
        LostTalesLotrMapMarkerIconOverlay.renderTransientEnemyMarkers(
                this, mouseX, mouseY, drawLabels);
        LostTalesLotrMapMarkerIconOverlay.renderRumourPlaces(this, drawLabels);
        renderWaypointsWithSharedFade(this.clickableNativeWaypoints, 0,
                mouseX, mouseY, drawLabels, includeHidden);
        LostTalesLotrMapMarkerIconOverlay.renderPreparedGroupedMarkers(
                this, drawLabels);
        LostTalesLotrMapMarkerIconOverlay
                .renderPreparedRoleplayPlayerHeads(this);
        LostTalesLotrMapMarkerIconOverlay.renderHoveredIconForeground(
                this, mouseX, mouseY, drawLabels);
        LostTalesLotrMapMarkerIconOverlay.renderSelectedMarkerFrame(this);

        LOTRAbstractWaypoint focusedNative =
                LostTalesLotrMapMarkerIconOverlay
                        .getFocusedNativeWaypoint(this);
        if (focusedNative == null) {
            return;
        }
        float[] transform = LostTalesLotrMapMarkerIconOverlay
                .getFocusedNativeIconTransform(this, focusedNative);
        if (transform == null) {
            renderWaypointsWithSharedFade(
                    Collections.singletonList(focusedNative),
                    0, mouseX, mouseY, false, includeHidden);
            return;
        }
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(transform[0], transform[1], 0.0F);
            GL11.glScalef(transform[2], transform[2], 1.0F);
            GL11.glTranslatef(-transform[0], -transform[1], 0.0F);
            renderWaypointsWithSharedFade(
                    Collections.singletonList(focusedNative),
                    0, mouseX, mouseY, false, includeHidden);
        } finally {
            GL11.glPopMatrix();
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        LostTalesLotrMapGui previous = drawing;
        drawing = this;
        try {
            drawMap(mouseX, mouseY, partialTicks);
        } finally {
            drawing = previous;
        }
    }

    private void drawMap(int mouseX, int mouseY, float partialTicks) {
        this.cursorLines = new String[0];
        this.cursorPosition.beginFrame(this, mouseX, mouseY);
        LostTalesLotrMapLayout.prepareForDraw(this);
        this.roadsRenderedBelowClouds = false;
        this.mapControlBarRendered = false;
        this.mapVignetteRendered = false;
        this.finalMapIconsRendered = false;
        LostTalesLotrMapMarkerIconOverlay
                .clearInvalidLotrSelection(this);
        long now = System.nanoTime();
        if (!this.following) {
            consumePendingFocus();
        }
        LostTalesLotrMapRotation.clearSheetPasses();
        advanceMapRotation(now);
        if (this.following) {
            followPlayer(partialTicks);
        } else if (this.cameraFocus.advance(this, now)) {
            applyFocusZoom(this.cameraFocus.getCurrentZoomExp());
        }
        boolean freezeCamera = this.following || isModalOpen()
                || LostTalesGuiAnimations.isContentAnimating(this);
        if (freezeCamera) {
            // LOTR drags by polling the mouse inside its draw. Telling it the pointer hasn't moved
            // is what holds the map. Putting the camera back only hid the move for a frame.
            LostTalesMapCameraFocus.holdPointer(this, mouseX, mouseY);
        } else {
            dragRotatedMap(mouseX, mouseY);
        }
        float[] camera = new float[
                LostTalesMapCameraFocus.CAMERA_STATE_SIZE];
        boolean captured =
                LostTalesMapCameraFocus.captureCamera(this, camera);
        boolean frozen = freezeCamera && captured;
        try {
            super.drawScreen(mouseX, mouseY, partialTicks);
        } finally {
            if (frozen) {
                LostTalesMapCameraFocus.restoreCamera(this, camera);
            } else if (captured) {
                alignCameraMovementWithRotation(camera);
            }
            LostTalesLotrMapMarkerIconOverlay
                    .restoreSelectedLotrWaypointAfterDraw(this);
        }
        renderVignette();
        renderControlBar(false);
        int fixedMouseX = LostTalesGuiAnimations.forwardMouseX(
                this, mouseX);
        int fixedMouseY = LostTalesGuiAnimations.forwardMouseY(
                this, mouseY);
        if (!this.following) {
            LostTalesLotrMapLegend.render(
                    this, fixedMouseX, fixedMouseY);
        }
        if (this.fastTravelPrompt != null) {
            this.fastTravelPrompt.render(
                    this, fixedMouseX, fixedMouseY,
                    canPlacePromptMarker());
        }
        if (this.waypointPrompt != null) {
            this.waypointPrompt.render(
                    this.width, this.height, fixedMouseX, fixedMouseY,
                    getUsedCustomWaypoints(), getMaxCustomWaypoints());
        }
        if (this.moveMarkerPrompt != null) {
            this.moveMarkerPrompt.render(
                    this.width, this.height, fixedMouseX, fixedMouseY);
        }
        if (this.searchPrompt != null) {
            this.searchPrompt.render(
                    this.width, this.height, fixedMouseX, fixedMouseY);
        }
        if (this.page == null) {
            LostTalesPointer.render(this.mc, fixedMouseX, fixedMouseY,
                    LostTalesGuiPointerTargets.isOverInteractable(
                            this, mouseX, mouseY));
        }
    }

    // Same order and hit tests as #mouseClicked, so the cursor and the click always agree.
    @Override
    public boolean isPointerOverInteractable(int mouseX, int mouseY) {
        int fixedMouseX = LostTalesGuiAnimations.forwardMouseX(
                this, mouseX);
        int fixedMouseY = LostTalesGuiAnimations.forwardMouseY(
                this, mouseY);
        if (this.waypointPrompt != null) {
            return this.waypointPrompt.isPointerOverAction(
                    this.width, this.height, fixedMouseX, fixedMouseY,
                    isWithinCustomWaypointLimit());
        }
        if (this.fastTravelPrompt != null) {
            return this.fastTravelPrompt.isPointerOverAction(
                    this.width, this.height, fixedMouseX, fixedMouseY,
                    canPlacePromptMarker());
        }
        if (this.moveMarkerPrompt != null) {
            return this.moveMarkerPrompt.isPointerOverAction(
                    this.width, this.height, fixedMouseX, fixedMouseY);
        }
        if (this.searchPrompt != null) {
            return this.searchPrompt.isPointerOverAction(
                    this.width, this.height, fixedMouseX, fixedMouseY);
        }
        if (LostTalesLotrMapLegend.isPointerOverAction(
                this, fixedMouseX, fixedMouseY)) {
            return true;
        }
        // Buttons are hit in untransformed screen space, like LOTR's click path.
        if (LostTalesGuiPointerTargets.isOverEnabledButton(
                this, mouseX, mouseY)) {
            return true;
        }
        return LostTalesLotrMapMarkerIconOverlay.isPointerOverIcon(
                        this, mouseX, mouseY)
                || LostTalesLotrMapMarkerIconOverlay
                        .getHoveredNativeWaypoint(
                                this, this.clickableNativeWaypoints,
                                mouseX, mouseY, false) != null;
    }

    void focusCurrentLocation() {
        if (this.mc == null || this.mc.thePlayer == null
                || this.mc.thePlayer.dimension
                != LOTRDimension.MIDDLE_EARTH.dimensionID) {
            return;
        }
        focusMapPoint(
                (float)LostTalesMapCoordinateHelper
                        .worldToRenderedMapImageX(this.mc.thePlayer.posX),
                (float)LostTalesMapCoordinateHelper
                        .worldToRenderedMapImageZ(this.mc.thePlayer.posZ));
    }

    private void focusMapPoint(float mapImageX, float mapImageY) {
        this.cameraFocus.focus(this, mapImageX, mapImageY,
                this.smoothZoomCurrent,
                clampSmoothZoom(Math.max(this.smoothZoomCurrent,
                        LOCATION_FOCUS_ZOOM_EXP)),
                Float.NaN, Float.NaN, System.nanoTime());
    }

    private void openSearchPrompt() {
        if (this.mc == null || this.mc.fontRenderer == null) {
            return;
        }
        this.searchPrompt = LostTalesMapSearchPrompt.open(findablePlaces());
        this.mapLegendOpen = false;
        LostTalesLotrMapMarkerIconOverlay.suspendHoverFocus(this);
    }

    private List<LostTalesMapSearchPrompt.Entry> findablePlaces() {
        return LostTalesMapSearchPrompt.places(
                LostTalesClientMapMarkerStore.getMapMarkers(
                        ClientFellowshipMarks.getMapMarkers()),
                LotrClientCustomWaypoints.read(this.mc),
                LotrClientCustomWaypoints.showsHiddenShared());
    }

    private void clearSearchPrompt() {
        this.searchPrompt = null;
        this.mapInput.cancelPress();
        this.goHerePressPending = false;
        LostTalesLotrMapMarkerIconOverlay.suspendHoverFocus(this);
    }

    private void handleSearchSelection() {
        if (this.searchPrompt == null) {
            return;
        }
        LostTalesMapMarkerData marker =
                this.searchPrompt.takeChosenMarker();
        if (marker == null) {
            return;
        }
        clearSearchPrompt();
        goToPlace(marker);
    }

    private void goToPlace(LostTalesMapMarkerData marker) {
        float[] target = LostTalesLotrMapMarkerIconOverlay
                .resolveMapImagePosition(marker, null);
        LostTalesLotrMapMarkerIconOverlay.setSelectedMarkerFrame(
                this, marker, null);
        this.searchSelectionFrameActive = true;
        if (target != null) {
            focusMapPoint(target[0], target[1]);
        }
    }

    private void clearSearchSelectionFrame() {
        if (!this.searchSelectionFrameActive) {
            return;
        }
        this.searchSelectionFrameActive = false;
        LostTalesLotrMapMarkerIconOverlay.clearSelectedMarkerFrame(this);
    }

    // LOTR pans along the map's axes, which aren't the screen's once the map is turned, so the drag
    // is turned back here. LOTR is then told the pointer didn't move.
    private void dragRotatedMap(int mouseX, int mouseY) {
        if (this.mapRotationDegrees == 0.0F || !this.panningMap) {
            return;
        }
        float[] delta = new float[] {
                mouseX - this.panLastX, mouseY - this.panLastY
        };
        this.panLastX = mouseX;
        this.panLastY = mouseY;
        float[] camera = new float[
                LostTalesMapCameraFocus.CAMERA_STATE_SIZE];
        if (!LostTalesMapCameraFocus.captureCamera(this, camera)) {
            return;
        }
        LostTalesLotrMapRotation.rotateCameraDelta(
                delta, this.mapRotationDegrees);
        float zoomScale = (float)Math.pow(2.0D, this.smoothZoomCurrent);
        float posX = LostTalesLotrMapRotation.clampToMapImage(
                camera[0] - delta[0] / zoomScale,
                LostTalesLotrMapRotation.mapImageWidth());
        float posY = LostTalesLotrMapRotation.clampToMapImage(
                camera[1] - delta[1] / zoomScale,
                LostTalesLotrMapRotation.mapImageHeight());
        camera[0] = posX;
        camera[1] = posY;
        camera[2] = posX;
        camera[3] = posY;
        LostTalesMapCameraFocus.restoreCamera(this, camera);
        LostTalesMapCameraFocus.holdPointer(this, mouseX, mouseY);
    }

    private void alignCameraMovementWithRotation(float[] before) {
        if (this.mapRotationDegrees == 0.0F) {
            return;
        }
        float[] after = new float[
                LostTalesMapCameraFocus.CAMERA_STATE_SIZE];
        if (!LostTalesMapCameraFocus.captureCamera(this, after)) {
            return;
        }
        float[] delta = new float[] {
                after[0] - before[0], after[1] - before[1]
        };
        if (delta[0] == 0.0F && delta[1] == 0.0F) {
            return;
        }
        LostTalesLotrMapRotation.rotateCameraDelta(
                delta, this.mapRotationDegrees);
        float posX = LostTalesLotrMapRotation.clampToMapImage(
                before[0] + delta[0],
                LostTalesLotrMapRotation.mapImageWidth());
        float posY = LostTalesLotrMapRotation.clampToMapImage(
                before[1] + delta[1],
                LostTalesLotrMapRotation.mapImageHeight());
        after[0] = posX;
        after[1] = posY;
        after[2] = posX;
        after[3] = posY;
        LostTalesMapCameraFocus.restoreCamera(this, after);
    }

    float getMapRotationDegrees() {
        return this.mapRotationDegrees;
    }

    private void dragMapRotation(int mouseX, int mouseY) {
        int delta = mouseX - this.rotationDragLastX;
        int verticalDelta = mouseY - this.leanDragLastY;
        this.rotationDragLastX = mouseX;
        this.leanDragLastY = mouseY;
        this.rotationDragTravel += Math.abs(delta)
                + Math.abs(verticalDelta);
        if (this.rotationDragTravel
                < LostTalesLotrMapRotation.DRAG_THRESHOLD_PIXELS) {
            return;
        }
        this.rotationInput = LostTalesLotrMapRotation.advanceInput(
                this.rotationInput,
                delta * LostTalesLotrMapRotation.inputPerPixel());
        this.mapRotationTargetDegrees =
                LostTalesLotrMapRotation.degreesForInput(
                        this.rotationInput);
        this.leanInput = Math.max(0.0F,
                LostTalesLotrMapRotation.advanceInput(this.leanInput,
                        verticalDelta
                                * LostTalesLotrMapRotation
                                        .leanInputPerPixel()));
        this.mapLeanTarget =
                LostTalesLotrMapRotation.leanForInput(this.leanInput);
    }

    private void advanceMapRotation(long nowNanos) {
        float elapsed = this.rotationLastNanos == 0L ? 0.0F
                : Math.min(0.25F,
                        (nowNanos - this.rotationLastNanos)
                                / 1000000000.0F);
        this.rotationLastNanos = nowNanos;
        if (!this.rotatingMap) {
            this.rotationInput =
                    LostTalesLotrMapRotation.releaseOvershootInput(
                            this.rotationInput, elapsed);
            this.leanInput = Math.max(0.0F,
                    LostTalesLotrMapRotation.releaseOvershootInput(
                            this.leanInput, elapsed));
            this.mapRotationTargetDegrees =
                    LostTalesLotrMapRotation.degreesForInput(
                            this.rotationInput);
            this.mapLeanTarget =
                    LostTalesLotrMapRotation.leanForInput(this.leanInput);
        }
        this.mapRotationDegrees =
                LostTalesLotrMapRotation.approachDegrees(
                        this.mapRotationDegrees,
                        this.mapRotationTargetDegrees, elapsed);
        this.mapLean = LostTalesLotrMapRotation.approachDegrees(
                this.mapLean * LEAN_SMOOTHING_SCALE,
                this.mapLeanTarget * LEAN_SMOOTHING_SCALE, elapsed)
                / LEAN_SMOOTHING_SCALE;
    }

    float getMapLean() {
        return this.mapLean;
    }

    void renderVignette() {
        if (!LostTalesLotrMapLayout.isFullscreenLayoutActive(this)) {
            return;
        }
        if (this.mapVignetteRendered) {
            return;
        }
        this.mapVignetteRendered = true;
        LostTalesLotrMapVignette.render(this.width, this.height);
    }

    void renderControlBar(boolean force) {
        if (this.mapControlBarRendered && !force) {
            return;
        }
        this.mapControlBarRendered |=
                LostTalesLotrMapControlBar.render(this);
    }

    // Empty map is decided on release. Until then a placement can't be told from the start of a
    // pan.
    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        if (LostTalesKeyBindings.isMapMouseButton(button)) {
            closeMap();
            return;
        }
        if (isTeleportArmed() && !isModalOpen()) {
            this.teleportArmed = false;
            if (button == 0) {
                this.cursorPosition.syncNativeCoordinates(this);
                super.keyTyped('\0',
                        LOTRKeyHandler.keyBindingMapTeleport.getKeyCode());
            }
            return;
        }
        if (this.markArmed && !isModalOpen()) {
            UUID moving = this.movingMarkId;
            disarmMark();
            if (button == 0) {
                pickMarkPlace(mouseX, mouseY, moving);
            }
            return;
        }
        int fixedMouseX = LostTalesGuiAnimations.forwardMouseX(
                this, mouseX);
        int fixedMouseY = LostTalesGuiAnimations.forwardMouseY(
                this, mouseY);
        if (this.waypointPrompt != null) {
            handleWaypointPromptAction(
                    this.waypointPrompt.mouseClicked(
                            this.width, this.height,
                            fixedMouseX, fixedMouseY, button,
                            isWithinCustomWaypointLimit()));
            return;
        }
        if (this.fastTravelPrompt != null) {
            handleFastTravelPromptAction(
                    this.fastTravelPrompt.mouseClicked(
                            this.width, this.height,
                            fixedMouseX, fixedMouseY, button,
                            canPlacePromptMarker()));
            return;
        }
        if (this.moveMarkerPrompt != null) {
            handleMoveMarkerPromptAction(
                    this.moveMarkerPrompt.mouseClicked(
                            this.width, this.height,
                            fixedMouseX, fixedMouseY, button));
            return;
        }
        if (this.searchPrompt != null) {
            this.searchPrompt.mouseClicked(
                    this.width, this.height,
                    fixedMouseX, fixedMouseY, button);
            handleSearchSelection();
            return;
        }
        clearSearchSelectionFrame();
        if (LostTalesKeyBindings.isMapLegendMouseButton(button)) {
            toggleMapLegend();
            return;
        }
        if (LostTalesLotrMapLegend.handleMouseClick(
                this, fixedMouseX, fixedMouseY, button)) {
            return;
        }
        if (button != 0) {
            // Needs both the transformer and the renderer. With only one, the ground and markers
            // would disagree.
            if (button == ROTATE_MAP_BUTTON && this.smoothZoomInitialized
                    && LostTalesLotrMapRotation.isSupported()) {
                // The press only arms the gesture, so LOTR still sees the click.
                this.rotatingMap = true;
                this.rotationDragLastX = mouseX;
                this.leanDragLastY = mouseY;
                this.rotationDragTravel = 0.0F;
            }
            super.mouseClicked(mouseX, mouseY, button);
            LostTalesLotrMapMarkerIconOverlay
                    .clearInvalidLotrSelection(this);
            return;
        }

        this.goHerePressPending = false;
        this.mapInput.press(mouseX, mouseY);
        FellowshipStateSnapshot state = ClientFellowshipStateCache.getSnapshot();
        if (handleMarkerClick(mouseX, mouseY, state)) {
            return;
        }
        // LOTR's widgets are inside the viewport, so they're left out here, otherwise a click on
        // them would drop a marker.
        this.goHerePressPending = personalMarkerOwnerId(state) != null
                && !LostTalesLotrMapLayout.isPointerOverMapWidget(
                        this, mouseX, mouseY)
                && LostTalesLotrMapMarkerIconOverlay
                        .getMapClickWorldPosition(this, mouseX, mouseY)
                        != null;
        super.mouseClicked(mouseX, mouseY, button);
        LostTalesLotrMapMarkerIconOverlay
                .clearInvalidLotrSelection(this);
    }

    @Override
    protected void mouseClickMove(
            int mouseX, int mouseY, int button, long timeSinceClick) {
        if (button == 0 && this.mapInput.moved(mouseX, mouseY)) {
            clearSearchSelectionFrame();
            this.cameraFocus.cancel();
            this.goHerePressPending = false;
            if (!this.panningMap) {
                this.panningMap = true;
                this.panLastX = mouseX;
                this.panLastY = mouseY;
            }
        }
        if (button == ROTATE_MAP_BUTTON && this.rotatingMap
                && !isModalOpen()) {
            clearSearchSelectionFrame();
            dragMapRotation(mouseX, mouseY);
        }
        super.mouseClickMove(mouseX, mouseY, button, timeSinceClick);
    }

    @Override
    protected void mouseMovedOrUp(int mouseX, int mouseY, int which) {
        if (which == 0) {
            this.panningMap = false;
            boolean click = this.mapInput.releaseAsClick(mouseX, mouseY);
            boolean place = click && this.goHerePressPending;
            this.goHerePressPending = false;
            if (place) {
                placeGoHereMarkAtPointer(mouseX, mouseY);
            }
        }
        if (which == ROTATE_MAP_BUTTON) {
            this.rotatingMap = false;
            this.rotationDragTravel = 0.0F;
        }
        super.mouseMovedOrUp(mouseX, mouseY, which);
    }

    private boolean handleMarkerClick(
            int mouseX, int mouseY, FellowshipStateSnapshot state) {
        if (this.mc == null || this.mc.thePlayer == null) {
            return false;
        }
        if (focusGroupUnderPointer(mouseX, mouseY)) {
            return true;
        }
        if (LostTalesLotrMapMarkerIconOverlay
                .getHoveredLockedMappedMarker(this, mouseX, mouseY)
                != null) {
            return true;
        }
        LostTalesLotrMapMarkerIconOverlay.HoveredWaypoint mapped =
                LostTalesLotrMapMarkerIconOverlay
                        .getHoveredMappedWaypoint(this, mouseX, mouseY);
        if (mapped != null) {
            if (!openWaypointEditor(mapped.getWaypoint())) {
                openFastTravelPrompt(
                        mapped.getMarker(), mapped.getWaypoint());
            }
            return true;
        }
        String localMarkerId = getLocalGoHereMarkId(state);
        LostTalesMapMarkerData marker =
                LostTalesLotrMapMarkerIconOverlay
                        .getHoveredStandaloneMarker(
                                this, mouseX, mouseY, localMarkerId);
        if (marker != null) {
            if (localMarkerId != null
                    && localMarkerId.equals(marker.getId())) {
                openMoveMarkerPrompt(null);
            } else if (!openMarkQuestion(state, marker)) {
                openFastTravelPrompt(marker, null);
            }
            LostTalesLotrMapMarkerIconOverlay
                    .clearLotrSelectedWaypoint(this);
            return true;
        }
        LOTRAbstractWaypoint nativeWaypoint =
                LostTalesLotrMapMarkerIconOverlay
                        .getHoveredNativeWaypoint(
                                this, this.clickableNativeWaypoints,
                                mouseX, mouseY, false);
        if (nativeWaypoint != null) {
            openFastTravelPrompt(null, nativeWaypoint);
            return true;
        }
        return false;
    }

    private boolean focusGroupUnderPointer(int mouseX, int mouseY) {
        float[] target = LostTalesLotrMapMarkerIconOverlay
                .resolveGroupFocusTarget(
                        this, mouseX, mouseY, SMOOTH_ZOOM_MAX);
        if (target == null) {
            return false;
        }
        this.cameraFocus.focus(this, target[0], target[1],
                this.smoothZoomCurrent,
                clampSmoothZoom(target[2]),
                Float.NaN, Float.NaN, System.nanoTime());
        return true;
    }

    private void focusFastTravelTarget(
            LostTalesMapMarkerData marker,
            LOTRAbstractWaypoint waypoint) {
        float[] target = LostTalesLotrMapMarkerIconOverlay
                .resolveMapImagePosition(marker, waypoint);
        if (target == null) {
            return;
        }
        this.cameraFocus.focus(this, target[0], target[1],
                this.smoothZoomCurrent,
                clampSmoothZoom(Math.max(this.smoothZoomCurrent,
                        FAST_TRAVEL_FOCUS_ZOOM_EXP)),
                this.width * 0.5F,
                LostTalesMapFastTravelPrompt.focusAnchorY(
                        this.width, this.height),
                System.nanoTime());
    }

    private void placeGoHereMarkAtPointer(int mouseX, int mouseY) {
        FellowshipStateSnapshot state = ClientFellowshipStateCache.getSnapshot();
        UUID ownerId = personalMarkerOwnerId(state);
        if (this.mc == null || this.mc.thePlayer == null
                || ownerId == null) {
            return;
        }
        int[] worldPosition = LostTalesLotrMapMarkerIconOverlay
                .getMapClickWorldPosition(this, mouseX, mouseY);
        if (worldPosition == null) {
            return;
        }
        int[] destination = new int[] {
                this.mc.thePlayer.dimension,
                worldPosition[0], worldPosition[1]
        };
        if (ClientFellowshipMarks.ownGoHere(state) != null) {
            openMoveMarkerPrompt(destination);
            return;
        }
        sendGoHereMark(ownerId, destination);
        LostTalesLotrMapMarkerIconOverlay
                .clearLotrSelectedWaypoint(this);
    }

    private void sendGoHereMark(UUID ownerId, int[] destination) {
        if (ownerId == null || destination == null
                || destination.length < 3) {
            return;
        }
        FellowshipClientRequestManager.setGoHereMark(
                ownerId, destination[0], destination[1], destination[2]);
    }

    private void openMoveMarkerPrompt(int[] destination) {
        this.pendingGoHereDestination = destination;
        this.promptedMarkId = null;
        this.moveMarkerPrompt = new LostTalesMapMoveMarkerPrompt(
                I18n.format("gui.losttales.map.move_marker.prompt"),
                destination != null);
        this.mapLegendOpen = false;
        LostTalesLotrMapMarkerIconOverlay
                .clearLotrSelectedWaypoint(this);
        LostTalesLotrMapMarkerIconOverlay.suspendHoverFocus(this);
    }

    private void handleMoveMarkerPromptAction(
            LostTalesMapMoveMarkerPrompt.Action action) {
        if (action == null
                || action == LostTalesMapMoveMarkerPrompt.Action.NONE) {
            return;
        }
        int[] destination = this.pendingGoHereDestination;
        UUID markId = this.promptedMarkId;
        UUID ownerId = personalMarkerOwnerId(
                ClientFellowshipStateCache.getSnapshot());
        clearMoveMarkerPrompt();
        if (markId != null) {
            if (action == LostTalesMapMoveMarkerPrompt.Action.MOVE) {
                this.markArmed = true;
                this.movingMarkId = markId;
                this.teleportArmed = false;
            } else if (action == LostTalesMapMoveMarkerPrompt.Action.REMOVE) {
                FellowshipStateSnapshot state =
                        ClientFellowshipStateCache.getSnapshot();
                FellowshipSnapshot fellowship = fellowshipOfMark(state, markId);
                if (fellowship != null) {
                    FellowshipClientRequestManager.removeMark(
                            state.getActiveIdentityId(),
                            fellowship.getFellowshipId(),
                            fellowship.getRevision(), markId);
                }
            }
            return;
        }
        if (action == LostTalesMapMoveMarkerPrompt.Action.MOVE) {
            sendGoHereMark(ownerId, destination);
        } else if (action
                == LostTalesMapMoveMarkerPrompt.Action.REMOVE) {
            FellowshipClientRequestManager.removeGoHereMark(ownerId);
        }
    }

    private void clearMoveMarkerPrompt() {
        this.moveMarkerPrompt = null;
        this.pendingGoHereDestination = null;
        this.promptedMarkId = null;
        this.mapInput.cancelPress();
        this.goHerePressPending = false;
        LostTalesLotrMapMarkerIconOverlay.suspendHoverFocus(this);
    }

    private boolean openMarkQuestion(FellowshipStateSnapshot state,
                                     LostTalesMapMarkerData marker) {
        if (!marker.getId().startsWith(FellowshipMark.MARKER_ID_PREFIX)) {
            return false;
        }
        UUID markId;
        try {
            markId = UUID.fromString(marker.getId().substring(
                    FellowshipMark.MARKER_ID_PREFIX.length()));
        } catch (IllegalArgumentException notAMark) {
            return false;
        }
        FellowshipSnapshot fellowship = fellowshipOfMark(state, markId);
        if (fellowship == null
                || !fellowship.canManage(state.getActiveIdentityId())) {
            return false;
        }
        this.pendingGoHereDestination = null;
        this.promptedMarkId = markId;
        this.moveMarkerPrompt = new LostTalesMapMoveMarkerPrompt(
                I18n.format("gui.losttales.map.mark.prompt",
                        marker.getName()), true);
        this.mapLegendOpen = false;
        LostTalesLotrMapMarkerIconOverlay.suspendHoverFocus(this);
        return true;
    }

    private static FellowshipSnapshot fellowshipOfMark(
            FellowshipStateSnapshot state, UUID markId) {
        FellowshipMark mark = state == null || !state.isAvailable() ? null
                : state.getMark(markId);
        return mark == null || mark.isGoHere() ? null
                : state.getFellowship(mark.getFellowshipId());
    }

    private void pickMarkPlace(int mouseX, int mouseY, UUID movingMark) {
        if (this.mc == null || this.mc.thePlayer == null) {
            return;
        }
        int[] position = LostTalesLotrMapMarkerIconOverlay
                .getMapClickWorldPosition(this, mouseX, mouseY);
        if (position == null) {
            return;
        }
        int dimension = this.mc.thePlayer.dimension;
        FellowshipStateSnapshot state = ClientFellowshipStateCache.getSnapshot();
        if (movingMark != null) {
            FellowshipSnapshot fellowship = fellowshipOfMark(state, movingMark);
            if (fellowship != null) {
                FellowshipClientRequestManager.moveMark(
                        state.getActiveIdentityId(),
                        fellowship.getFellowshipId(), fellowship.getRevision(),
                        movingMark, dimension, position[0], position[1]);
            }
            return;
        }
        FellowshipSnapshot fellowship = state == null || !state.isAvailable()
                ? null : state.getTravellingFellowship();
        WindowScreen screen = WindowScreen.current();
        if (fellowship == null || this.page == null || screen == null) {
            return;
        }
        this.mapInput.cancelPress();
        this.goHerePressPending = false;
        this.mapLegendOpen = false;
        LostTalesLotrMapMarkerIconOverlay.clearLotrSelectedWaypoint(this);
        LostTalesLotrMapMarkerIconOverlay.suspendHoverFocus(this);
        nameMark(screen, fellowship, dimension, position[0], position[1]);
    }

    private void nameMark(WindowScreen screen, FellowshipSnapshot fellowship,
                          final int dimension, final int x, final int z) {
        final UUID fellowshipId = fellowship.getFellowshipId();
        String key = this.page.tab().id();
        NamingWindow naming = screen.naming(key).ask(
                I18n.format("gui.losttales.map.mark.title", fellowship.getName()), "",
                FellowshipMark.MAX_NAME_LENGTH, new NamingWindow.Rule() {
                    @Override
                    public String refusal(String name) {
                        return markNameRefusal(fellowshipId, name);
                    }
                }, new NamingWindow.Keeper() {
                    @Override
                    public void keep(String name) {
                        FellowshipStateSnapshot state = ClientFellowshipStateCache.getSnapshot();
                        FellowshipSnapshot held = state == null || !state.isAvailable()
                                ? null : state.getFellowship(fellowshipId);
                        if (held != null) {
                            FellowshipClientRequestManager.placeMark(
                                    state.getActiveIdentityId(), fellowshipId,
                                    held.getRevision(), name, dimension, x, z);
                        }
                    }
                })
                .prompt(I18n.format("gui.losttales.map.mark.name_hint"))
                .about(fellowshipId);
        screen.nameOverPage(this.page.tab(), key, naming);
    }

    private String markNameRefusal(UUID fellowshipId, String name) {
        FellowshipStateSnapshot state = ClientFellowshipStateCache.getSnapshot();
        FellowshipSnapshot travelling = state == null || !state.isAvailable()
                ? null : state.getTravellingFellowship();
        String refusal = travelling == null
                || !travelling.getFellowshipId().equals(fellowshipId)
                ? I18n.format("gui.losttales.map.mark.why.no_fellowship") : markRefusal();
        if (refusal != null) {
            return refusal;
        }
        FellowshipErrorId error = FellowshipNames.markNameError(name,
                ChatProfanityCatalog.effective());
        return error == FellowshipErrorId.NONE ? ""
                : ClientFellowshipDisplayNames.error(error);
    }

    private UUID personalMarkerOwnerId(FellowshipStateSnapshot state) {
        return state != null && state.isAvailable()
                ? state.getActiveIdentityId() : null;
    }

    private static String getLocalGoHereMarkId(FellowshipStateSnapshot state) {
        FellowshipMark own = ClientFellowshipMarks.ownGoHere(state);
        return own == null ? null : own.getMarkerId();
    }

    // The server checks the request again, so this only decides what to offer.
    private void openFastTravelPrompt(
            LostTalesMapMarkerData marker,
            LOTRAbstractWaypoint waypoint) {
        if (!supportsFastTravel(marker, waypoint)) {
            return;
        }
        this.fastTravelCycle = buildFastTravelCycle(marker, waypoint);
        showFastTravelPrompt(marker, waypoint);
    }

    private void showFastTravelPrompt(
            LostTalesMapMarkerData marker,
            LOTRAbstractWaypoint waypoint) {
        String name = marker != null
                ? LostTalesLotrWaypointText.resolveTitle(
                        marker, marker.getName())
                : waypoint.getDisplayName();
        this.fastTravelPrompt = new LostTalesMapFastTravelPrompt(
                name, fastTravelBlockedReason(marker, waypoint),
                this.fastTravelCycle != null
                        && this.fastTravelCycle.hasAlternatives());
        this.promptCustomMarker = marker;
        this.promptNativeWaypoint = waypoint;
        this.mapLegendOpen = false;
        LostTalesLotrMapMarkerIconOverlay
                .clearLotrSelectedWaypoint(this);
        LostTalesLotrMapMarkerIconOverlay.suspendHoverFocus(this);
        LostTalesLotrMapMarkerIconOverlay.setSelectedMarkerFrame(
                this, marker, waypoint);
        focusFastTravelTarget(marker, waypoint);
    }

    private LostTalesMapFastTravelCycle buildFastTravelCycle(
            LostTalesMapMarkerData marker,
            LOTRAbstractWaypoint waypoint) {
        double anchorX;
        double anchorZ;
        if (marker != null) {
            anchorX = marker.getX();
            anchorZ = marker.getZ();
        } else {
            anchorX = waypoint.getXCoord();
            anchorZ = waypoint.getZCoord();
        }
        LostTalesLotrMapMarkerIconOverlay.FastTravelCandidate anchor =
                LostTalesLotrMapMarkerIconOverlay.FastTravelCandidate.of(
                        marker, waypoint);
        return LostTalesMapFastTravelCycle.around(
                LostTalesLotrMapMarkerIconOverlay
                        .collectFastTravelCandidates(
                                this.lastRenderedWaypoints,
                                this.lastRenderedIncludeHidden,
                                getLocalGoHereMarkId(
                                        ClientFellowshipStateCache
                                                .getSnapshot())),
                anchorX, anchorZ,
                anchor == null ? null : anchor.getKey());
    }

    private void stepFastTravelPrompt(int direction) {
        if (this.fastTravelPrompt == null
                || this.fastTravelCycle == null) {
            return;
        }
        LostTalesLotrMapMarkerIconOverlay.FastTravelCandidate next =
                this.fastTravelCycle.step(direction);
        if (next == null) {
            return;
        }
        showFastTravelPrompt(next.getMarker(), next.getWaypoint());
    }

    private static boolean supportsFastTravel(
            LostTalesMapMarkerData marker,
            LOTRAbstractWaypoint waypoint) {
        return marker != null ? marker.hasFastTravel() : waypoint != null;
    }

    private String fastTravelBlockedReason(
            LostTalesMapMarkerData marker,
            LOTRAbstractWaypoint waypoint) {
        if (this.mc == null || this.mc.thePlayer == null) {
            return "gui.losttales.map.fast_travel.blocked.unavailable";
        }
        if (marker != null && marker.isDiscoverable()
                && !LostTalesClientMapMarkerVisibility
                        .isDiscovered(marker)) {
            return "gui.losttales.map.fast_travel.blocked.undiscovered";
        }
        if (hasWaystoneTravelContext()) {
            return null;
        }
        if (waypoint == null) {
            return "gui.losttales.map.fast_travel.blocked.needs_waystone";
        }
        if (this.mc.thePlayer.dimension
                != LOTRDimension.MIDDLE_EARTH.dimensionID) {
            return "gui.losttales.map.fast_travel.blocked.unavailable";
        }
        try {
            if (!waypoint.hasPlayerUnlocked(this.mc.thePlayer)) {
                return "gui.losttales.map.fast_travel.blocked.locked";
            }
            LOTRPlayerData playerData = LOTRLevelData.getData(
                    this.mc.thePlayer);
            if (playerData == null) {
                return "gui.losttales.map.fast_travel.blocked.unavailable";
            }
            return playerData.getTimeSinceFT()
                    >= playerData.getWaypointFTTime(
                            waypoint, this.mc.thePlayer)
                    ? null
                    : "gui.losttales.map.fast_travel.blocked.cooldown";
        } catch (Throwable ignored) {
            return "gui.losttales.map.fast_travel.blocked.unavailable";
        }
    }

    private boolean hasWaystoneTravelContext() {
        return this.mc != null && this.mc.thePlayer != null
                && LostTalesClientWaystoneTravelContext.get(
                        this.mc.thePlayer.dimension) != null;
    }

    private boolean canPlacePromptMarker() {
        return this.fastTravelPrompt != null
                && (this.promptCustomMarker != null
                        || this.promptNativeWaypoint != null)
                && personalMarkerOwnerId(
                        ClientFellowshipStateCache.getSnapshot()) != null;
    }

    private void handleFastTravelPromptAction(
            LostTalesMapFastTravelPrompt.Action action) {
        if (action == null
                || action == LostTalesMapFastTravelPrompt.Action.NONE) {
            return;
        }
        if (action == LostTalesMapFastTravelPrompt.Action.PREVIOUS) {
            stepFastTravelPrompt(-1);
            return;
        }
        if (action == LostTalesMapFastTravelPrompt.Action.NEXT) {
            stepFastTravelPrompt(1);
            return;
        }
        LostTalesMapMarkerData customMarker = this.promptCustomMarker;
        LOTRAbstractWaypoint nativeWaypoint = this.promptNativeWaypoint;
        if (action == LostTalesMapFastTravelPrompt.Action.NO) {
            clearFastTravelPrompt();
            return;
        }
        if (action == LostTalesMapFastTravelPrompt.Action.PLACE_MARKER) {
            placePromptMarker(customMarker, nativeWaypoint);
            clearFastTravelPrompt();
            return;
        }
        clearFastTravelPrompt();
        if (fastTravelBlockedReason(customMarker, nativeWaypoint) != null) {
            return;
        }
        if (customMarker != null && hasWaystoneTravelContext()
                && sendWaystoneTravel(customMarker.getId())) {
            return;
        }
        if (nativeWaypoint != null
                && LostTalesLotrMapMarkerIconOverlay
                        .selectLotrWaypoint(this, nativeWaypoint)) {
            super.keyTyped('\0',
                    LOTRKeyHandler.keyBindingFastTravel.getKeyCode());
        }
    }

    private void placePromptMarker(
            LostTalesMapMarkerData customMarker,
            LOTRAbstractWaypoint nativeWaypoint) {
        UUID ownerId = personalMarkerOwnerId(
                ClientFellowshipStateCache.getSnapshot());
        if (ownerId == null) {
            return;
        }
        int dimensionId;
        double x;
        double z;
        if (customMarker != null) {
            dimensionId = customMarker.getDimensionId();
            x = customMarker.getX();
            z = customMarker.getZ();
        } else if (nativeWaypoint != null) {
            dimensionId = LOTRDimension.MIDDLE_EARTH.dimensionID;
            x = nativeWaypoint.getXCoord();
            z = nativeWaypoint.getZCoord();
        } else {
            return;
        }
        FellowshipClientRequestManager.setGoHereMark(
                ownerId, dimensionId, x, z);
    }

    // LOTR creates the waypoint where the player stands, so there's nothing to pick on the map.
    void openWaypointPrompt() {
        if (this.mc == null || this.mc.thePlayer == null
                || this.mc.fontRenderer == null
                || this.mc.thePlayer.dimension
                != LOTRDimension.MIDDLE_EARTH.dimensionID) {
            return;
        }
        this.editedWaypoint = null;
        this.waypointPrompt = LostTalesMapWaypointPrompt.forCreation();
        this.mapLegendOpen = false;
        LostTalesLotrMapMarkerIconOverlay.suspendHoverFocus(this);
    }

    private boolean openWaypointEditor(LOTRAbstractWaypoint waypoint) {
        if (!(waypoint instanceof LOTRCustomWaypoint)
                || this.mc == null || this.mc.fontRenderer == null) {
            return false;
        }
        LOTRCustomWaypoint custom = (LOTRCustomWaypoint)waypoint;
        String name;
        try {
            if (custom.isShared()) {
                return false;
            }
            // LOTR's display name wraps it in "(Custom)". The colour and note are stored under the
            // code name.
            name = custom.getCodeName();
        } catch (Throwable ignored) {
            return false;
        }
        this.editedWaypoint = custom;
        this.waypointPrompt = LostTalesMapWaypointPrompt.forEditing(
                name,
                LostTalesCustomWaypointStyle.getNote(name),
                LostTalesCustomWaypointStyle.getColor(name, false),
                collectShareTargets(custom));
        this.mapLegendOpen = false;
        LostTalesLotrMapMarkerIconOverlay
                .clearLotrSelectedWaypoint(this);
        LostTalesLotrMapMarkerIconOverlay.suspendHoverFocus(this);
        return true;
    }

    private List<LostTalesMapWaypointPrompt.ShareTarget>
    collectShareTargets(LOTRCustomWaypoint waypoint) {
        ArrayList<LostTalesMapWaypointPrompt.ShareTarget> targets =
                new ArrayList<LostTalesMapWaypointPrompt.ShareTarget>();
        LOTRPlayerData data = getLotrPlayerData();
        if (data == null) {
            return targets;
        }
        try {
            List<LOTRFellowshipClient> fellowships =
                    data.getClientFellowships();
            if (fellowships == null) {
                return targets;
            }
            for (LOTRFellowshipClient fellowship : fellowships) {
                if (fellowship == null
                        || fellowship.getName() == null
                        || !LostTalesLotrFellowshipShareRows.mayShareInto(
                                fellowship.getFellowshipID())) {
                    continue;
                }
                targets.add(new LostTalesMapWaypointPrompt.ShareTarget(
                        fellowship.getName(),
                        waypoint.hasSharedFellowship(
                                fellowship.getFellowshipID())));
            }
        } catch (Throwable ignored) {
            // A changed LOTR fellowship API only costs the share list.
            targets.clear();
        }
        return targets;
    }

    private void handleWaypointPromptAction(
            LostTalesMapWaypointPrompt.Action action) {
        LostTalesMapWaypointPrompt prompt = this.waypointPrompt;
        if (prompt == null) {
            return;
        }
        LostTalesMapWaypointPrompt.ShareTarget toggled =
                prompt.takePendingShareToggle();
        if (toggled != null) {
            sendShareRequest(toggled);
            return;
        }
        if (action == null
                || action == LostTalesMapWaypointPrompt.Action.NONE) {
            return;
        }
        LOTRCustomWaypoint waypoint = this.editedWaypoint;
        clearWaypointPrompt();
        if (action == LostTalesMapWaypointPrompt.Action.CANCEL) {
            return;
        }
        if (action == LostTalesMapWaypointPrompt.Action.TRAVEL) {
            openFastTravelPrompt(null, waypoint);
            return;
        }
        if (action == LostTalesMapWaypointPrompt.Action.DELETE) {
            if (waypoint != null) {
                sendWaypointRequest(new LOTRPacketDeleteCWP(waypoint));
                LostTalesCustomWaypointStyle.forget(
                        prompt.getOriginalName());
            }
            return;
        }
        if (!prompt.canConfirm(isWithinCustomWaypointLimit())) {
            return;
        }
        // Changes go through LOTR's own request, so the server keeps enforcing its rules. The
        // colour is only kept here.
        String name = prompt.getName();
        LostTalesCustomWaypointStyle.setColor(
                name, prompt.getColorName());
        LostTalesCustomWaypointStyle.setNote(name, prompt.getNote());
        if (action == LostTalesMapWaypointPrompt.Action.CREATE) {
            sendWaypointRequest(new LOTRPacketCreateCWP(name));
            return;
        }
        if (prompt.isRenamed() && waypoint != null) {
            sendWaypointRequest(new LOTRPacketRenameCWP(waypoint, name));
            LostTalesCustomWaypointStyle.forget(prompt.getOriginalName());
        }
    }

    private void sendShareRequest(
            LostTalesMapWaypointPrompt.ShareTarget target) {
        LOTRCustomWaypoint waypoint = this.editedWaypoint;
        if (waypoint == null || target == null
                || target.getName().length() == 0) {
            return;
        }
        sendWaypointRequest(new LOTRPacketShareCWP(
                waypoint, target.getName(), !target.isShared()));
        if (this.waypointPrompt != null) {
            this.waypointPrompt.setShareTargets(
                    collectShareTargets(waypoint));
        }
    }

    private void sendWaypointRequest(IMessage request) {
        if (request == null) {
            return;
        }
        try {
            LOTRPacketHandler.networkWrapper.sendToServer(request);
        } catch (Throwable ignored) {
            // A changed LOTR request must not break the map screen.
        }
    }

    private void clearWaypointPrompt() {
        this.waypointPrompt = null;
        this.editedWaypoint = null;
        this.mapInput.cancelPress();
        this.goHerePressPending = false;
        LostTalesLotrMapMarkerIconOverlay.suspendHoverFocus(this);
    }

    private boolean isWithinCustomWaypointLimit() {
        return getUsedCustomWaypoints() < getMaxCustomWaypoints();
    }

    private int getUsedCustomWaypoints() {
        LOTRPlayerData data = getLotrPlayerData();
        try {
            return data == null || data.getCustomWaypoints() == null
                    ? 0 : data.getCustomWaypoints().size();
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private int getMaxCustomWaypoints() {
        LOTRPlayerData data = getLotrPlayerData();
        try {
            return data == null ? 0 : data.getMaxCustomWaypoints();
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private LOTRPlayerData getLotrPlayerData() {
        if (this.mc == null || this.mc.thePlayer == null) {
            return null;
        }
        try {
            return LOTRLevelData.getData(this.mc.thePlayer);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private void clearFastTravelPrompt() {
        this.fastTravelPrompt = null;
        this.fastTravelCycle = null;
        this.promptCustomMarker = null;
        this.promptNativeWaypoint = null;
        LostTalesLotrMapMarkerIconOverlay
                .clearSelectedMarkerFrame(this);
        this.mapInput.cancelPress();
        this.goHerePressPending = false;
        LostTalesLotrMapMarkerIconOverlay.suspendHoverFocus(this);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (this.waypointPrompt != null) {
            handleWaypointPromptAction(
                    this.waypointPrompt.keyTyped(typedChar, keyCode,
                            isWithinCustomWaypointLimit()));
            return;
        }
        if (this.searchPrompt != null) {
            if (!this.searchPrompt.keyTyped(typedChar, keyCode)) {
                clearSearchPrompt();
                return;
            }
            handleSearchSelection();
            return;
        }
        if (LostTalesKeyBindings.isMapKey(keyCode)) {
            closeMap();
            return;
        }
        if (this.fastTravelPrompt != null) {
            handleFastTravelPromptAction(
                    this.fastTravelPrompt.keyTyped(keyCode));
            return;
        }
        if (this.moveMarkerPrompt != null) {
            handleMoveMarkerPromptAction(
                    this.moveMarkerPrompt.keyTyped(keyCode));
            return;
        }
        clearSearchSelectionFrame();
        int customView = Views.numberForKey(keyCode);
        if (customView > 0) {
            WindowScreen.openCustomView(customView);
            return;
        }
        if (LostTalesKeyBindings.isQuestJournalKey(keyCode)) {
            WindowScreen.openView(QuestJournalPage.PAGE_ID);
            return;
        }
        if (keyCode == CREATE_WAYPOINT_KEY) {
            openWaypointPrompt();
            return;
        }
        if (keyCode == CURRENT_LOCATION_KEY) {
            focusCurrentLocation();
            return;
        }
        if (keyCode == FIND_LOCATION_KEY) {
            openSearchPrompt();
            return;
        }
        if (LostTalesKeyBindings.isMapLegendKey(keyCode)) {
            toggleMapLegend();
            return;
        }
        if (this.teleportArmed && keyCode == Keyboard.KEY_ESCAPE) {
            this.teleportArmed = false;
            return;
        }
        if (this.markArmed && keyCode == Keyboard.KEY_ESCAPE) {
            disarmMark();
            return;
        }
        if (this.mapLegendOpen && keyCode == Keyboard.KEY_ESCAPE) {
            this.mapLegendOpen = false;
            return;
        }
        if (keyCode == LOTRKeyHandler.keyBindingFastTravel.getKeyCode()) {
            return;
        }
        if (keyCode == LOTRKeyHandler.keyBindingMapTeleport.getKeyCode()) {
            this.cursorPosition.syncNativeCoordinates(this);
        }
        super.keyTyped(typedChar, keyCode);
    }

    void toggleMapLegend() {
        if (!this.mapLegendOpen
                && !LostTalesLotrMapLayout.hasFooterLayout(this)) {
            return;
        }
        this.mapLegendOpen = !this.mapLegendOpen;
        if (this.mapLegendOpen) {
            LostTalesMapPopupAnimation.restart(
                    this.mapLegendAnimationKey);
        }
        if (!this.mapLegendOpen) {
            this.mapLegendScroll.reset();
        }
    }

    int[] getResolvedCursorWorldPosition(int mouseX, int mouseY) {
        return this.cursorPosition.worldPosition(this, mouseX, mouseY);
    }

    String[] resolveCursorSubtitles(String[] lines) {
        return this.cursorPosition.resolveSubtitles(this, lines);
    }

    boolean isMapLegendOpen() {
        return this.mapLegendOpen;
    }

    Object getMapLegendAnimationKey() {
        return this.mapLegendAnimationKey;
    }

    LostTalesLotrMapLegend.Scroll getMapLegendScroll() {
        return this.mapLegendScroll;
    }

    // A filtered marker must not stay selected in LOTR's state, otherwise its tooltip and travel
    // button stay active.
    void onMapLegendFiltersChanged() {
        LostTalesLotrMapMarkerIconOverlay.clearInvalidLotrSelection(this);
    }

    @Override
    public void onGuiClosed() {
        rememberView();
        if (this.page == null) {
            LostTalesPointer.release();
        }
        clearFastTravelPrompt();
        clearWaypointPrompt();
        clearMoveMarkerPrompt();
        disarmMark();
        clearSearchPrompt();
        this.mapInput.clear();
        this.cameraFocus.cancel();
        this.goHerePressPending = false;
        this.rotatingMap = false;
        this.panningMap = false;
        this.mapRotationDegrees = 0.0F;
        this.mapRotationTargetDegrees = 0.0F;
        this.rotationInput = 0.0F;
        this.rotationLastNanos = 0L;
        this.mapLean = 0.0F;
        this.mapLeanTarget = 0.0F;
        this.leanInput = 0.0F;
        this.clickableNativeWaypoints = Collections.emptyList();
        this.lastRenderedWaypoints = Collections.emptyList();
        LostTalesLotrMapMarkerIconOverlay.clearGrouping(this);
        LostTalesLotrRoadLabelRenderer.clear(this);
        super.onGuiClosed();
    }

    private void rememberView() {
        if (this.following || !this.smoothZoomInitialized
                || !LostTalesLotrMapLayout.isFullscreenLayoutActive(this)) {
            return;
        }
        float[] camera = new float[
                LostTalesMapCameraFocus.CAMERA_STATE_SIZE];
        if (!LostTalesMapCameraFocus.captureCamera(this, camera)) {
            return;
        }
        viewMemory().remember(camera[2], camera[3],
                this.smoothZoomCurrent,
                LostTalesLotrMapRotation.releasedInput(this.rotationInput),
                LostTalesLotrMapRotation.releasedInput(this.leanInput));
    }

    private boolean sendWaystoneTravel(String destinationMarkerId) {
        if (this.mc == null || this.mc.thePlayer == null
                || destinationMarkerId == null
                || destinationMarkerId.length() == 0) {
            return false;
        }
        LostTalesClientWaystoneTravelContext.Context context =
                LostTalesClientWaystoneTravelContext.get(
                        this.mc.thePlayer.dimension);
        if (context == null) {
            return false;
        }
        try {
            LostTalesNetworkHandler.CHANNEL.sendToServer(
                    new LostTalesWaystoneTravelRequestPacket(
                            context.getX(), context.getY(),
                            context.getZ(),
                            context.getSourceMarkerId(),
                            destinationMarkerId));
            LostTalesClientWaystoneTravelContext.clear();
            this.mc.thePlayer.closeScreen();
            return true;
        } catch (IllegalArgumentException exception) {
            LostTalesClientWaystoneTravelContext.clear();
            return false;
        }
    }
}
