package com.ninuna.losttales.client.window;

import com.ninuna.losttales.character.sync.CharacterAppearance;
import com.ninuna.losttales.client.camera.InspectionCameraMath;
import com.ninuna.losttales.client.camera.StageLayout;
import com.ninuna.losttales.client.camera.StageLight;
import com.ninuna.losttales.client.camera.StagePose;
import com.ninuna.losttales.client.camera.StageShot;
import com.ninuna.losttales.client.camera.ThirdPersonCameraInspection;
import com.ninuna.losttales.character.sync.CharacterGear;
import com.ninuna.losttales.client.character.CharacterGearPreview;
import com.ninuna.losttales.client.character.CharacterGuiPreviewLayout;
import com.ninuna.losttales.client.character.ClientCharacterAppearanceCache;
import com.ninuna.losttales.client.character.ClientCharacterGearCache;
import com.ninuna.losttales.client.render.player.LostTalesCharacterFigureRenderer;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.gui.style.LostTalesUiCutName;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiRules;
import com.ninuna.losttales.gui.style.LostTalesUiTheme;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.resources.I18n;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

public final class Stage extends ScreenPart {
    private static final long DOUBLE_CLICK_NANOS = 500L * 1000000L;
    private static final float FIGURE_HEIGHT_BLOCKS = 2.0F;
    private static final float HEAD_HEIGHT_BLOCKS = 1.6F;

    private static final ScreenPart.Maker MAKER = new ScreenPart.Maker() {
        @Override
        public ScreenPart make(WindowScreen screen) {
            return new Stage(screen);
        }
    };

    private final Minecraft mc = Minecraft.getMinecraft();
    private final StagePose pose = new StagePose();
    private boolean active;
    private boolean camera;
    private StageLayout layout;
    private CharacterAppearance shownPreview;
    private boolean turning;
    private boolean sliding;
    private int heldX;
    private int heldY;
    private long lastPressNanos;

    private Stage(WindowScreen screen) {
        super(screen);
    }

    public static void install() {
        WindowScreen.addPart(MAKER);
    }

    private static Stage shown() {
        WindowScreen screen = WindowScreen.current();
        Stage stage = screen == null ? null : screen.part(Stage.class);
        return stage != null && stage.active ? stage : null;
    }

    public static boolean isShown() {
        return shown() != null;
    }

    public static PageKeys.Area keyArea() {
        return PageKeys.area("gui.losttales.help.area.camera",
                PageKeys.shortcut("gui.losttales.help.keys.camera.turn",
                        PageKeys.DRAG),
                PageKeys.shortcut("gui.losttales.help.keys.camera.slide",
                        PageKeys.RIGHT_DRAG),
                PageKeys.shortcut("gui.losttales.help.keys.camera.zoom",
                        PageKeys.WHEEL),
                PageKeys.shortcut("gui.losttales.help.keys.camera.reset",
                        PageKeys.DOUBLE_CLICK));
    }

    public static void toggleLight() {
        Stage stage = shown();
        if (stage != null && stage.camera) {
            StageLight.toggle(stage.screen);
        }
    }

    @Override
    public void beginFrame() {
        boolean wanted = this.mc.theWorld != null && this.mc.thePlayer != null
                && ViewDefaults.isStage(WindowView.current());
        if (wanted && !this.active) {
            start();
        } else if (!wanted && this.active) {
            stop();
        }
    }

    @Override
    public void closed() {
        if (this.active) {
            stop();
        }
    }

    private void start() {
        this.active = true;
        this.pose.reset();
        this.camera = ThirdPersonCameraInspection.isAvailable();
        if (this.camera) {
            ThirdPersonCameraInspection.begin(this.screen, this.mc);
            StageLight.bind(this.screen);
        }
    }

    private void stop() {
        this.active = false;
        this.turning = false;
        this.sliding = false;
        StageLight.unbind(this.screen);
        ThirdPersonCameraInspection.end(this.screen, this.mc);
        CharacterGearPreview.clear(this.screen);
        if (this.mc.thePlayer != null) {
            ClientCharacterAppearanceCache.clearPreview(
                    this.mc.thePlayer.getUniqueID());
        }
        this.shownPreview = null;
    }

    @Override
    public void beforeWindows(double pointerX, double pointerY) {
        if (!this.active || this.mc.thePlayer == null) {
            return;
        }
        followHand();
        this.pose.advance(System.nanoTime());
        this.layout = StageLayout.of(this.screen.width, this.screen.height,
                coveredSpans());
        StageSubject subject = subject();
        StageShot shot = subject == null ? null : subject.stageShot();
        this.pose.setShot(shot == null ? StageShot.FULL_FRONT : shot);
        UUID player = this.mc.thePlayer.getUniqueID();
        CharacterAppearance look = subject == null ? null
                : subject.stageLook(player);
        if (this.camera) {
            frameCamera();
            wear(player, look);
            dress(look == null ? StageSubject.Gear.OWN : subject.stageGear());
        } else {
            drawFigure(player, look, pointerX, pointerY);
        }
        if (subject != null) {
            drawNameplate(subject.stageName(), subject.stageFacts());
        }
    }

    private static List<int[]> coveredSpans() {
        List<int[]> spans = new ArrayList<int[]>();
        for (WindowFrame frame : WindowFrame.frames()) {
            if (frame.drawn) {
                LostTalesUiHitBox box = frame.drawnBox();
                spans.add(new int[] {(int)Math.floor(box.left),
                        (int)Math.ceil(box.right())});
            }
        }
        return spans;
    }

    private static StageSubject subject() {
        View view = WindowView.current();
        List<Window> stacked = WindowLayout.stacked();
        for (int index = stacked.size() - 1; index >= 0; index--) {
            Window window = stacked.get(index);
            WindowFrame frame = WindowFrame.find(window.getId());
            if (frame == null || !frame.drawn
                    || WindowLayout.viewOf(window) != view) {
                continue;
            }
            WindowPage front = WindowFrame.activeTab(window,
                    WindowFrame.visibleTabs(window));
            PageContent content = WindowPages.contentOf(front);
            return content instanceof StageSubject ? (StageSubject)content
                    : null;
        }
        return null;
    }

    private void frameCamera() {
        double centreX = this.layout.getFigureCenterX() + this.pose.getShownPanX();
        double centreY = this.layout.getFigureMiddleY() + this.pose.getShownPanY();
        ThirdPersonCameraInspection.frame(this.screen, this.pose.getShownYaw(),
                this.pose.getShownPitch(), this.pose.getShownZoom(),
                InspectionCameraMath.screenX(centreX, this.screen.width),
                InspectionCameraMath.screenY(centreY, this.screen.height),
                this.layout.getFigureFitHeight()
                        / (double)Math.max(1, this.screen.height),
                this.pose.getShownFocus());
    }

    private void wear(UUID player, CharacterAppearance look) {
        if (look == null) {
            if (this.shownPreview != null) {
                ClientCharacterAppearanceCache.clearPreview(player);
                this.shownPreview = null;
            }
        } else if (this.shownPreview == null || !this.shownPreview.sameAs(look)) {
            ClientCharacterAppearanceCache.setPreview(look);
            this.shownPreview = look;
        }
    }

    private void dress(StageSubject.Gear gear) {
        if (gear == null || gear.isOwn()) {
            CharacterGearPreview.clear(this.screen);
            return;
        }
        CharacterGear worn = gear.getCharacterId() == null ? null
                : ClientCharacterGearCache.want(gear.getCharacterId());
        CharacterGearPreview.set(this.screen,
                worn == null ? CharacterGear.NONE : worn);
    }

    private void drawFigure(UUID player, CharacterAppearance look,
                            double pointerX, double pointerY) {
        CharacterAppearance appearance = look != null ? look
                : ClientCharacterAppearanceCache.getAuthoritative(player);
        if (appearance == null) {
            return;
        }
        float scale = this.layout.getFigureFitHeight() / FIGURE_HEIGHT_BLOCKS
                * this.pose.getShownZoom()
                * CharacterGuiPreviewLayout.scaleOf(appearance.getRaceId());
        float centreX = this.layout.getFigureCenterX() + this.pose.getShownPanX();
        float feetY = this.layout.getFigureMiddleY() + this.pose.getShownPanY()
                + this.pose.getShownFocus() * FIGURE_HEIGHT_BLOCKS * scale;
        drawFloor(centreX, feetY, scale);
        float headY = feetY - HEAD_HEIGHT_BLOCKS * scale;
        float headYaw = Double.isNaN(pointerX) ? 0.0F
                : -this.pose.headYawToward((float)pointerX - centreX);
        float headPitch = Double.isNaN(pointerY) ? 0.0F
                : this.pose.headPitchToward((float)pointerY - headY);
        GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
        try {
            LostTalesCharacterFigureRenderer.drawPosedFigure(this.mc, player,
                    appearance, centreX, feetY, scale,
                    this.pose.getShownYaw(), this.pose.getShownPitch(),
                    headYaw, headPitch, 1.0F, 1.0F);
        } finally {
            GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    private static void drawFloor(float centreX, float feetY, float scale) {
        float halfWidth = Math.max(24.0F, scale * 1.4F);
        float left = centreX - halfWidth;
        float right = centreX + halfWidth;
        int color = LostTalesColors.SAND;
        float red = LostTalesColors.redF(color);
        float green = LostTalesColors.greenF(color);
        float blue = LostTalesColors.blueF(color);
        float peak = 0.30F;
        Tessellator tessellator = LostTalesUiInk.beginQuads(true);
        floorQuad(tessellator, left, centreX, feetY - 1.0F, feetY + 1.5F,
                red, green, blue, 0.0F, peak, 0.0F, peak);
        floorQuad(tessellator, centreX, right, feetY - 1.0F, feetY + 1.5F,
                red, green, blue, peak, 0.0F, peak, 0.0F);
        floorQuad(tessellator, left, centreX, feetY + 1.5F, feetY + 9.0F,
                red, green, blue, 0.0F, peak * 0.5F, 0.0F, 0.0F);
        floorQuad(tessellator, centreX, right, feetY + 1.5F, feetY + 9.0F,
                red, green, blue, peak * 0.5F, 0.0F, 0.0F, 0.0F);
        LostTalesUiInk.endQuads(tessellator, true);
    }

    private static void floorQuad(Tessellator tessellator, float left,
                                  float right, float top, float bottom,
                                  float red, float green, float blue,
                                  float topLeft, float topRight,
                                  float bottomLeft, float bottomRight) {
        tessellator.setColorRGBA_F(red, green, blue, topRight);
        tessellator.addVertex(right, top, 0.0D);
        tessellator.setColorRGBA_F(red, green, blue, topLeft);
        tessellator.addVertex(left, top, 0.0D);
        tessellator.setColorRGBA_F(red, green, blue, bottomLeft);
        tessellator.addVertex(left, bottom, 0.0D);
        tessellator.setColorRGBA_F(red, green, blue, bottomRight);
        tessellator.addVertex(right, bottom, 0.0D);
    }

    private void drawNameplate(String name, String facts) {
        if (name == null || name.length() == 0) {
            return;
        }
        FontRenderer font = this.mc.fontRenderer;
        String shownFacts = facts == null ? "" : facts;
        int y = this.layout.getBottom() - 11;
        int left = this.layout.getLeft() + 6;
        int right = this.layout.getRight() - 6;
        String label = I18n.format("gui.losttales.character.name");
        int labelWidth = font.getStringWidth(label);
        int factsWidth = font.getStringWidth(shownFacts);
        int nameRoom = Math.max(30, right - left - labelWidth - factsWidth - 24);
        int shownName = (int)LostTalesUiCutName.shownWidth(
                font.getStringWidth(name), nameRoom);
        int factsRoom = Math.max(20, right - left - labelWidth - 6 - shownName - 12);
        LostTalesUiRules.drawRule(left, right, y - 4, y - 3,
                WindowStyle.DIVIDER_ALPHA);
        LostTalesUiInk.beginContent();
        LostTalesUiInk.drawText(font, label, left, y, WindowStyle.asideRgb(),
                255);
        LostTalesUiCutName.drawText(font, name, left + labelWidth + 6, y,
                nameRoom, LostTalesUiTheme.accentRgb(), 255);
        if (shownFacts.length() > 0) {
            LostTalesUiCutName.drawText(font, shownFacts,
                    right - (int)LostTalesUiCutName.shownWidth(factsWidth,
                            factsRoom), y, factsRoom, LostTalesUiInk.IVORY,
                    255);
        }
    }

    @Override
    public boolean pressControl(WindowHover press, double x, double y,
                                int mouseX, int mouseY, int button) {
        if (!this.active || !press.is(WindowHover.Kind.NONE)
                || (button != 0 && button != 1)) {
            return false;
        }
        if (button == 0) {
            long now = System.nanoTime();
            if (now - this.lastPressNanos <= DOUBLE_CLICK_NANOS) {
                this.lastPressNanos = 0L;
                this.pose.reset();
                return true;
            }
            this.lastPressNanos = now;
        }
        this.turning = button == 0;
        this.sliding = button == 1;
        this.heldX = Mouse.getX();
        this.heldY = Mouse.getY();
        return true;
    }

    @Override
    public boolean wheel(WindowHover under, double x, double y, int lines) {
        if (!this.active || !under.is(WindowHover.Kind.NONE) || lines == 0) {
            return false;
        }
        this.pose.wheel(lines > 0 ? 1 : -1);
        return true;
    }

    private void followHand() {
        if (!this.turning && !this.sliding) {
            return;
        }
        if (!Mouse.isButtonDown(this.turning ? 0 : 1)) {
            this.turning = false;
            this.sliding = false;
            return;
        }
        int x = Mouse.getX();
        int y = Mouse.getY();
        float toInterface = this.mc.displayWidth <= 0 ? 1.0F
                : this.screen.width / (float)this.mc.displayWidth;
        float deltaX = (x - this.heldX) * toInterface;
        float deltaY = -(y - this.heldY) * toInterface;
        if (this.turning) {
            this.pose.drag(deltaX, deltaY);
        } else {
            this.pose.pan(deltaX, deltaY);
        }
        this.heldX = x;
        this.heldY = y;
    }
}
