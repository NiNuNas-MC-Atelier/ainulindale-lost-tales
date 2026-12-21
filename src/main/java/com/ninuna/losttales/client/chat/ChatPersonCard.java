package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.character.model.CharacterProfile;
import com.ninuna.losttales.client.window.MenuWindow;
import com.ninuna.losttales.client.window.PointerTip;
import com.ninuna.losttales.client.window.SubWindowContent;
import com.ninuna.losttales.client.window.WindowHover;
import com.ninuna.losttales.client.window.WindowScreen;
import com.ninuna.losttales.client.window.WordButton;
import com.ninuna.losttales.gui.screen.character.CharactersPage;
import com.ninuna.losttales.gui.style.LostTalesUiButtonMotion;
import com.ninuna.losttales.gui.style.LostTalesUiFramedButton;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.util.StatCollector;

final class ChatPersonCard extends SubWindowContent {
    private static final int MIN_WIDTH = 80;
    private static final String VIEW = "view_profile";
    private static final String COPY_ADDRESS = "copy_address";
    private static final String GLANCE_PREFIX = "glance:";

    final LostTalesChatCard.Target target;
    private final LostTalesUiButtonMotion viewMotion =
            new LostTalesUiButtonMotion(LostTalesUiButtonMotion.Character.LIFT);
    private CharacterProfile.Glance hoveredGlance;

    ChatPersonCard(LostTalesChatCard.Target target) {
        this.target = target;
    }

    @Override
    public String stripTitle() {
        return this.target.windowTitle();
    }

    @Override
    public LostTalesUiSheet stripIcon() {
        return null;
    }

    private String buttonLabel() {
        return this.target.hasProfile()
                ? StatCollector.translateToLocal(
                        "gui.losttales.chat.card.view_profile")
                : isServer() ? StatCollector.translateToLocal(
                        "gui.losttales.chat.card.server.copy_address")
                : "";
    }

    private String buttonPart() {
        return this.target.hasProfile() ? VIEW : COPY_ADDRESS;
    }

    private boolean isServer() {
        return LostTalesChatMessagePacket.isServerSender(this.target.playerId);
    }

    private static String addressToCopy() {
        String named = ClientServerStatus.address();
        if (named.length() > 0) {
            return named;
        }
        ServerData joined = Minecraft.getMinecraft().func_147104_D();
        return joined == null || joined.serverIP == null ? ""
                : joined.serverIP.trim();
    }

    private int footer() {
        return buttonLabel().length() > 0
                ? LostTalesUiFramedButton.HEIGHT + MenuWindow.PADDING_Y
                : 0;
    }

    @Override
    public int naturalWidth() {
        return LostTalesChatCard.layOut(Minecraft.getMinecraft(),
                this.target, true, 0, LostTalesChatCard.MAX_WIDTH).width;
    }

    @Override
    public int naturalHeight(int width) {
        return LostTalesChatCard.layOut(Minecraft.getMinecraft(),
                this.target, true, width, width).height + footer();
    }

    @Override
    public int minWidth() {
        return MIN_WIDTH;
    }

    @Override
    public int minHeight() {
        return MenuWindow.PADDING_Y * 2
                + LostTalesChatCard.HEAD_ROWS * MenuWindow.rowHeight();
    }

    private LostTalesUiHitBox buttonBox(FontRenderer font, LostTalesUiHitBox box,
                                        LostTalesChatCard.Laid laid) {
        return new LostTalesUiHitBox(
                Math.floor(box.left) + MenuWindow.PADDING_X,
                Math.floor(box.top) + laid.height,
                WordButton.width(font, buttonLabel()),
                LostTalesUiFramedButton.HEIGHT);
    }

    private boolean buttonActs() {
        return !COPY_ADDRESS.equals(buttonPart()) || addressToCopy().length() > 0;
    }

    @Override
    public void draw(Minecraft minecraft, LostTalesUiHitBox box, double clipX,
              double clipY, double pointerX, double pointerY, int alpha,
              int surfaceAlpha) {
        int width = (int)Math.floor(box.width);
        LostTalesChatCard.Laid laid = LostTalesChatCard.layOut(
                minecraft, this.target, true, width, width);
        boolean clipped = beginClip(minecraft, clipX, clipY, box.width,
                box.height);
        try {
            LostTalesChatCard.drawLaid(minecraft, laid,
                    (int)Math.floor(box.left), (int)Math.floor(box.top),
                    alpha);
            String label = buttonLabel();
            if (label.length() > 0) {
                LostTalesUiHitBox button = buttonBox(minecraft.fontRenderer,
                        box, laid);
                boolean acts = buttonActs();
                WordButton.draw(minecraft.fontRenderer, button, label,
                        false, acts, acts && button.contains(pointerX, pointerY),
                        this.viewMotion, alpha, surfaceAlpha);
            }
        } finally {
            endClip(clipped);
        }
    }

    @Override
    public WindowHover hoverAt(LostTalesUiHitBox box, double x, double y) {
        Minecraft minecraft = Minecraft.getMinecraft();
        int width = (int)Math.floor(box.width);
        LostTalesChatCard.Laid laid = LostTalesChatCard.layOut(
                minecraft, this.target, true, width, width);
        int glance = LostTalesChatCard.glanceAt(laid,
                (int)Math.floor(box.left), (int)Math.floor(box.top), x, y);
        this.hoveredGlance = glance < 0 ? null : laid.glances.get(glance);
        String part = glance >= 0 ? GLANCE_PREFIX + glance
                : buttonLabel().length() > 0
                        && buttonBox(minecraft.fontRenderer, box, laid)
                                .contains(x, y) ? buttonPart() : null;
        if (part == null) {
            return null;
        }
        WindowHover hover = new WindowHover(WindowHover.Kind.SUB_WINDOW);
        hover.part = part;
        hover.acts = VIEW.equals(part)
                || COPY_ADDRESS.equals(part) && buttonActs();
        if (COPY_ADDRESS.equals(part) && !buttonActs()) {
            hover.tip = StatCollector.translateToLocal(
                    "gui.losttales.chat.card.server.no_address");
        }
        return hover;
    }

    @Override
    public boolean pressed(WindowHover hover, double x, double y,
                           int button) {
        if (VIEW.equals(hover.part) && button == 0
                && this.target.hasProfile()) {
            CharactersPage.visit(this.target.visit());
            return true;
        }
        if (COPY_ADDRESS.equals(hover.part) && button == 0 && buttonActs()) {
            if (LostTalesChatClipboard.copy(addressToCopy())) {
                WindowScreen screen = WindowScreen.current();
                ChatScreenPart chat = screen == null ? null
                        : screen.part(ChatScreenPart.class);
                if (chat != null) {
                    chat.showNotice(StatCollector.translateToLocal(
                            "gui.losttales.chat.copied"));
                }
            }
            return true;
        }
        return hover.part != null && hover.part.startsWith(GLANCE_PREFIX);
    }

    @Override
    public PointerTip tip(FontRenderer font) {
        CharacterProfile.Glance glance = this.hoveredGlance;
        if (glance == null) {
            return null;
        }
        return PointerTip.titled(font,
                ClientChatProfanity.filter(glance.getTitle()),
                ClientChatProfanity.filter(glance.getLine()));
    }

    @Override
    public Object sessionState() {
        return this.target;
    }
}
