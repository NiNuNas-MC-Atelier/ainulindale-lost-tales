package com.ninuna.losttales.client.mapmarker;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.client.gui.animation.LostTalesControlBarAnimation;
import com.ninuna.losttales.core.LostTalesClassTransformer;
import com.ninuna.losttales.gui.style.LostTalesDisplayPixels;
import cpw.mods.fml.common.FMLLog;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.lang.reflect.Field;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import lotr.client.gui.LOTRGuiMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.util.StatCollector;
import lotr.client.gui.LOTRGuiMapWidget;
import org.lwjgl.opengl.GL11;

// Holds the LOTR v36.15 members the map layout needs. LOTR still does the coordinates and drawing.
@SideOnly(Side.CLIENT)
public final class LostTalesLotrMapLayout {
    private static final String TELEPORT_SUBTITLE_KEY = "lotr.gui.map.tp";
    private static final int INACTIVE_BOTTOM_TEXT = Integer.MIN_VALUE;

    private static final ThreadLocal<ArrayDeque<Integer>> bottomTextBounds =
            new ThreadLocal<ArrayDeque<Integer>>() {
                @Override
                protected ArrayDeque<Integer> initialValue() {
                    return new ArrayDeque<Integer>();
                }
            };
    private static final ThreadLocal<ArrayDeque<Boolean>>
            subtitleControlTransforms =
            new ThreadLocal<ArrayDeque<Boolean>>() {
                @Override
                protected ArrayDeque<Boolean> initialValue() {
                    return new ArrayDeque<Boolean>();
                }
            };

    private static boolean inWindow;
    private static int windowPixelLeft;
    private static int windowPixelBottom;
    private static int windowHeight;

    private static Field fullscreenField;
    private static Field mapWidthField;
    private static Field mapHeightField;
    private static Field mapXMinField;
    private static Field mapXMaxField;
    private static Field mapYMinField;
    private static Field mapYMaxField;
    private static Field conquestGridField;
    private static Field hasOverlayField;
    private static Field mapWidgetsField;
    private static Field widgetFullScreenField;
    private static Field widgetZoomInField;
    private static Field widgetZoomOutField;
    private static Field widgetAddWaypointField;
    private static Field widgetSepiaField;
    private static Field widgetToggleWaypointsField;
    private static Field widgetToggleCustomWaypointsField;
    private static Field widgetToggleHiddenSharedWaypointsField;
    private static Field widgetLabelsField;
    private static boolean reflectionReady;
    private static boolean reflectionFailed;

    private LostTalesLotrMapLayout() {
    }

    static boolean prepareBeforeInit(LOTRGuiMap gui) {
        if (!isFullscreenLayoutActive(gui)) {
            return false;
        }
        try {
            fullscreenField.setBoolean(null, true);
            return true;
        } catch (IllegalAccessException exception) {
            markReflectionFailed(exception);
            return false;
        } catch (RuntimeException exception) {
            markReflectionFailed(exception);
            return false;
        }
    }

    static boolean finishInit(LOTRGuiMap gui) {
        if (!isFullscreenLayoutActive(gui)) {
            return false;
        }
        try {
            fullscreenField.setBoolean(null, true);
            setFullscreenBounds(gui);
            Object widgets = mapWidgetsField.get(null);
            if (widgets instanceof List) {
                // LOTR adds these widgets again in every initGui, so they're removed again each
                // time. LOTR's sepia setting still decides the look.
                removeWidget((List<?>)widgets, widgetFullScreenField, gui);
                removeWidget((List<?>)widgets, widgetZoomInField, gui);
                removeWidget((List<?>)widgets, widgetZoomOutField, gui);
                removeWidget((List<?>)widgets, widgetAddWaypointField, gui);
                removeWidget((List<?>)widgets, widgetSepiaField, gui);
                removeWidget((List<?>)widgets,
                        widgetToggleWaypointsField, gui);
                removeWidget((List<?>)widgets,
                        widgetToggleCustomWaypointsField, gui);
                removeWidget((List<?>)widgets,
                        widgetToggleHiddenSharedWaypointsField, gui);
                removeWidget((List<?>)widgets, widgetLabelsField, gui);
            }
            return true;
        } catch (IllegalAccessException exception) {
            markReflectionFailed(exception);
            return false;
        } catch (RuntimeException exception) {
            markReflectionFailed(exception);
            return false;
        }
    }

    private static void removeWidget(
            List<?> widgets, Field widgetField, LOTRGuiMap gui)
            throws IllegalAccessException {
        Object widget = widgetField.get(gui);
        if (widget != null) {
            widgets.remove(widget);
        }
    }

    static void prepareForDraw(LOTRGuiMap gui) {
        if (!isFullscreenLayoutActive(gui)) {
            return;
        }
        try {
            fullscreenField.setBoolean(null, true);
        } catch (IllegalAccessException exception) {
            markReflectionFailed(exception);
        } catch (RuntimeException exception) {
            markReflectionFailed(exception);
        }
    }

    public static void applyFullscreenBounds(LOTRGuiMap gui) {
        if (!isFullscreenLayoutActive(gui)) {
            return;
        }
        try {
            setFullscreenBounds(gui);
        } catch (IllegalAccessException exception) {
            markReflectionFailed(exception);
        } catch (RuntimeException exception) {
            markReflectionFailed(exception);
        }
    }

    public static String[] filterFullscreenSubtitles(String[] lines) {
        LostTalesLotrMapGui map = LostTalesLotrMapGui.drawing();
        if (lines == null || !isFullscreenLayoutActive(map)) {
            return lines;
        }
        if (lines.length == 0) {
            map.keepCursorLines(lines);
            return lines;
        }
        String template = translate(TELEPORT_SUBTITLE_KEY);
        String[] filtered = lines;
        if (template.length() > 0) {
            ArrayList<String> kept = new ArrayList<String>(lines.length);
            for (String line : lines) {
                if (!matchesTemplate(line, template)) {
                    kept.add(line);
                }
            }
            if (kept.size() != lines.length) {
                filtered = kept.toArray(new String[kept.size()]);
            }
        }
        String[] resolved = map.resolveCursorSubtitles(filtered);
        if (map.inWindow()) {
            map.keepCursorLines(resolved);
            return new String[0];
        }
        return resolved;
    }

    // The key in the sentence is whatever the player bound, so the line is matched by the text
    // around the placeholder.
    static boolean matchesTemplate(String line, String template) {
        if (line == null || template == null) {
            return false;
        }
        int placeholder = template.indexOf("%s");
        if (placeholder < 0) {
            return line.equals(template);
        }
        String prefix = template.substring(0, placeholder);
        String suffix = template.substring(placeholder + 2);
        return line.length() >= prefix.length() + suffix.length()
                && line.startsWith(prefix) && line.endsWith(suffix);
    }

    private static String translate(String key) {
        try {
            String translated = StatCollector.translateToLocal(key);
            return translated == null || translated.equals(key)
                    ? "" : translated;
        } catch (Throwable ignored) {
            return "";
        }
    }

    // Called from LOTR's border renderer before it draws the panel.
    public static boolean shouldSuppressMapFrame(LOTRGuiMap gui) {
        return isFullscreenLayoutActive(gui);
    }

    public static void beginFullscreenSubtitles(LOTRGuiMap gui) {
        if (gui instanceof LostTalesLotrMapGui) {
            LostTalesLotrMapGui lostTalesGui =
                    (LostTalesLotrMapGui)gui;
            lostTalesGui.renderVignette();
            lostTalesGui.renderControlBar(false);
        }
        boolean transformed = false;
        if (drawsControlBar(gui)) {
            try {
                LostTalesControlBarAnimation.pushFixed(gui);
                transformed = true;
            } catch (Throwable ignored) {
                transformed = false;
            }
        }
        subtitleControlTransforms.get().push(
                Boolean.valueOf(transformed));
        beginBottomReservedBounds(gui, isFullscreenLayoutActive(gui));
    }

    public static void beginMapTooltip(LOTRGuiMap gui) {
        beginBottomReservedBounds(gui, drawsControlBar(gui));
    }

    public static void endMapTooltip() {
        endBottomReservedBounds();
    }

    private static void beginBottomReservedBounds(
            LOTRGuiMap gui, boolean reserveBottom) {
        ArrayDeque<Integer> bounds = bottomTextBounds.get();
        int previous = INACTIVE_BOTTOM_TEXT;
        if (reserveBottom) {
            try {
                previous = mapYMaxField.getInt(null);
                mapYMaxField.setInt(null,
                        calculateBottomTextMapYMax(gui));
            } catch (IllegalAccessException exception) {
                markReflectionFailed(exception);
            } catch (RuntimeException exception) {
                markReflectionFailed(exception);
            }
        }
        bounds.push(Integer.valueOf(previous));
    }

    public static void endFullscreenSubtitles() {
        endBottomReservedBounds();
        ArrayDeque<Boolean> transforms =
                subtitleControlTransforms.get();
        if (transforms.isEmpty()) {
            return;
        }
        boolean transformed = transforms.pop().booleanValue();
        try {
            if (transformed) {
                LostTalesControlBarAnimation.pop();
            }
        } catch (Throwable ignored) {
            // Keeps LOTR's subtitle pass if another renderer already broke the matrix stack.
        } finally {
            if (transforms.isEmpty()) {
                subtitleControlTransforms.remove();
            }
        }
    }

    private static void endBottomReservedBounds() {
        ArrayDeque<Integer> bounds = bottomTextBounds.get();
        if (bounds.isEmpty()) {
            return;
        }
        int previous = bounds.pop().intValue();
        try {
            if (previous != INACTIVE_BOTTOM_TEXT && mapYMaxField != null) {
                mapYMaxField.setInt(null, previous);
            }
        } catch (IllegalAccessException exception) {
            markReflectionFailed(exception);
        } catch (RuntimeException exception) {
            markReflectionFailed(exception);
        } finally {
            if (bounds.isEmpty()) {
                bottomTextBounds.remove();
            }
        }
    }

    // The scissor is in framebuffer pixels and the map in GUI pixels, hence the scale factor. True
    // when the clip was applied and must be given back.
    static boolean beginViewportClip(
            int viewportXMin, int viewportXMax,
            int viewportYMin, int viewportYMax) {
        if (Minecraft.getMinecraft() == null) {
            return false;
        }
        GL11.glPushAttrib(GL11.GL_SCISSOR_BIT | GL11.GL_ENABLE_BIT);
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        scissor(viewportXMin, viewportYMin, viewportXMax, viewportYMax);
        return true;
    }

    static void beginWindow(double left, double top, int height) {
        Minecraft minecraft = Minecraft.getMinecraft();
        int scale = LostTalesDisplayPixels.scaleFactor();
        inWindow = minecraft != null;
        windowPixelLeft = (int)Math.round(left * scale);
        windowPixelBottom = minecraft == null ? 0 : minecraft.displayHeight
                - (int)Math.round((top + height) * scale);
        windowHeight = height;
    }

    static void endWindow() {
        inWindow = false;
    }

    static void scissor(int xMin, int yMin, int xMax, int yMax) {
        int scale = LostTalesDisplayPixels.scaleFactor();
        int width = Math.max(0, xMax - xMin) * scale;
        int height = Math.max(0, yMax - yMin) * scale;
        if (inWindow) {
            GL11.glScissor(windowPixelLeft + xMin * scale,
                    windowPixelBottom + (windowHeight - yMax) * scale,
                    width, height);
            return;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        ScaledResolution resolution = new ScaledResolution(minecraft,
                minecraft.displayWidth, minecraft.displayHeight);
        GL11.glScissor(xMin * scale,
                (resolution.getScaledHeight() - yMax) * scale, width, height);
    }

    // LOTR's map scissor, called in its place by the transformer.
    public static void lotrScissor(int x, int y, int width, int height) {
        if (inWindow) {
            GL11.glScissor(x + windowPixelLeft, y + windowPixelBottom,
                    width, height);
        } else {
            GL11.glScissor(x, y, width, height);
        }
    }

    static boolean canStandInWindow() {
        return ensureReflection()
                && Boolean.getBoolean(LostTalesClassTransformer
                        .LOTR_MAP_FULLSCREEN_ACTIVE_PROPERTY)
                && Boolean.getBoolean(LostTalesClassTransformer
                        .LOTR_MAP_WINDOW_CLIP_ACTIVE_PROPERTY);
    }

    static void endViewportClip(boolean clipped) {
        if (!clipped) {
            return;
        }
        try {
            GL11.glPopAttrib();
        } catch (Throwable ignored) {
            // Nothing useful left to do with an attribute stack this broken, and throwing would
            // take the map down.
        }
    }

    static boolean isFullscreenLayoutActive(LOTRGuiMap gui) {
        if (!(gui instanceof LostTalesLotrMapGui)
                || !Boolean.getBoolean(
                LostTalesClassTransformer.LOTR_MAP_FULLSCREEN_ACTIVE_PROPERTY)
                || !ensureReflection()) {
            return false;
        }
        try {
            return !conquestGridField.getBoolean(gui);
        } catch (IllegalAccessException exception) {
            markReflectionFailed(exception);
            return false;
        } catch (RuntimeException exception) {
            markReflectionFailed(exception);
            return false;
        }
    }

    static boolean drawsControlBar(LOTRGuiMap gui) {
        return hasFooterLayout(gui) && !(gui instanceof LostTalesLotrMapGui
                && ((LostTalesLotrMapGui)gui).inWindow());
    }

    static int controlBarHeight(LOTRGuiMap gui) {
        return drawsControlBar(gui) ? LostTalesLotrMapControlBar.HEIGHT : 0;
    }

    static boolean hasFooterLayout(LOTRGuiMap gui) {
        if (!Boolean.getBoolean(
                LostTalesClassTransformer.LOTR_MAP_CONTROL_BAR_ACTIVE_PROPERTY)
                || !isFullscreenLayoutActive(gui)) {
            return false;
        }
        try {
            return !hasOverlayField.getBoolean(gui);
        } catch (IllegalAccessException exception) {
            markReflectionFailed(exception);
            return false;
        } catch (RuntimeException exception) {
            markReflectionFailed(exception);
            return false;
        }
    }

    // Uses LOTR's own hit test for its widgets, since they sit inside the viewport.
    static boolean isPointerOverMapWidget(
            LOTRGuiMap gui, int mouseX, int mouseY) {
        if (gui == null || !ensureReflection()) {
            return false;
        }
        try {
            Object widgets = mapWidgetsField.get(null);
            if (!(widgets instanceof List)) {
                return false;
            }
            int mapXMin = mapXMinField.getInt(null);
            int mapYMin = mapYMinField.getInt(null);
            int mapWidth = mapWidthField.getInt(null);
            int mapHeight = mapHeightField.getInt(null);
            for (Object entry : (List<?>)widgets) {
                if (entry instanceof LOTRGuiMapWidget
                        && ((LOTRGuiMapWidget)entry).isMouseOver(
                                mouseX - mapXMin, mouseY - mapYMin,
                                mapWidth, mapHeight)) {
                    return true;
                }
            }
            return false;
        } catch (IllegalAccessException exception) {
            markReflectionFailed(exception);
            return false;
        } catch (RuntimeException exception) {
            markReflectionFailed(exception);
            return false;
        }
    }

    private static int calculateBottomTextMapYMax(LOTRGuiMap gui) {
        return Math.max(0,
                gui.height - LostTalesLotrMapControlBar.HEIGHT);
    }

    private static void setFullscreenBounds(LOTRGuiMap gui)
            throws IllegalAccessException {
        int width = Math.max(0, gui.width);
        int height = Math.max(0, gui.height);
        mapXMinField.setInt(null, 0);
        mapXMaxField.setInt(null, width);
        mapYMinField.setInt(null, 0);
        mapYMaxField.setInt(null, height);
        mapWidthField.setInt(null, width);
        mapHeightField.setInt(null, height);
    }

    private static synchronized boolean ensureReflection() {
        if (reflectionReady) {
            return true;
        }
        if (reflectionFailed) {
            return false;
        }
        try {
            Class<LOTRGuiMap> mapClass = LOTRGuiMap.class;
            fullscreenField = field(mapClass, "fullscreen");
            mapWidthField = field(mapClass, "mapWidth");
            mapHeightField = field(mapClass, "mapHeight");
            mapXMinField = field(mapClass, "mapXMin");
            mapXMaxField = field(mapClass, "mapXMax");
            mapYMinField = field(mapClass, "mapYMin");
            mapYMaxField = field(mapClass, "mapYMax");
            conquestGridField = field(mapClass, "isConquestGrid");
            hasOverlayField = field(mapClass, "hasOverlay");
            mapWidgetsField = field(mapClass, "mapWidgets");
            widgetFullScreenField = field(mapClass, "widgetFullScreen");
            widgetZoomInField = field(mapClass, "widgetZoomIn");
            widgetZoomOutField = field(mapClass, "widgetZoomOut");
            widgetAddWaypointField = field(mapClass, "widgetAddCWP");
            widgetSepiaField = field(mapClass, "widgetSepia");
            widgetToggleWaypointsField = field(
                    mapClass, "widgetToggleWPs");
            widgetToggleCustomWaypointsField = field(
                    mapClass, "widgetToggleCWPs");
            widgetToggleHiddenSharedWaypointsField = field(
                    mapClass, "widgetToggleHiddenSWPs");
            widgetLabelsField = field(mapClass, "widgetLabels");
            reflectionReady = true;
            return true;
        } catch (ReflectiveOperationException exception) {
            markReflectionFailed(exception);
            return false;
        } catch (RuntimeException exception) {
            markReflectionFailed(exception);
            return false;
        } catch (LinkageError error) {
            markReflectionFailed(error);
            return false;
        }
    }

    private static Field field(Class<?> owner, String name)
            throws NoSuchFieldException {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static synchronized void markReflectionFailed(Throwable cause) {
        if (reflectionFailed) {
            return;
        }
        reflectionReady = false;
        reflectionFailed = true;
        FMLLog.warning(
                "[%s] Fullscreen LOTR map layout is off because the v36.15 GUI members are"
                        + " missing (%s)",
                LostTalesMetaData.MOD_ID,
                cause == null ? "unknown error" : cause.toString());
    }
}
