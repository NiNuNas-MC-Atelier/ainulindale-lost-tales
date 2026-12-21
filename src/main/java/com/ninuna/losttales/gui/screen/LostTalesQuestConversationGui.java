package com.ninuna.losttales.gui.screen;

import com.ninuna.losttales.client.gui.LostTalesPointerInteractable;
import com.ninuna.losttales.client.gui.animation.LostTalesGuiAnimations;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.gui.screen.quest.QuestConversationLayout;
import com.ninuna.losttales.gui.screen.quest.QuestConversationModel;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.gui.style.LostTalesUiCutName;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.LostTalesQuestActionPacket;
import com.ninuna.losttales.client.motion.Motions;
import com.ninuna.losttales.client.motion.MotionIds;
import java.util.List;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

// One screen for both systems. A Middle-earth offer answers LOTR like its own screen would. A Lost
// Tales quest asks the server, which checks again that the player is beside the person.
public class LostTalesQuestConversationGui extends GuiScreen
        implements LostTalesPointerInteractable {

    public interface Action {
        void accept();

        void leave();

        void handOver(int choice);

        void choose(int choice);

        void says(String line);
    }

    private final GuiScreen parent;
    private final Action action;
    private QuestConversationModel model;
    private int chosen;
    private double chosenShown;
    private int hovered = -1;
    private long lastFrameNanos;

    public LostTalesQuestConversationGui(GuiScreen parent, QuestConversationModel model,
                                     Action action) {
        this.parent = parent;
        this.model = model;
        this.action = action;
    }

    public static Action questAction(final String questReference) {
        return new Action() {
            @Override
            public void accept() {
                send(LostTalesQuestActionPacket.ACTION_ACCEPT, questReference);
            }

            @Override
            public void handOver(int choice) {
                LostTalesNetworkHandler.CHANNEL.sendToServer(
                        new LostTalesQuestActionPacket(
                                LostTalesQuestActionPacket.ACTION_HAND_IN,
                                questReference, choice));
            }

            @Override
            public void choose(int choice) {
                LostTalesNetworkHandler.CHANNEL.sendToServer(
                        new LostTalesQuestActionPacket(
                                LostTalesQuestActionPacket.ACTION_CHOOSE,
                                questReference, choice));
            }

            @Override
            public void leave() {
            }

            @Override
            public void says(String line) {
            }
        };
    }

    private static void send(String action, String questReference) {
        LostTalesNetworkHandler.CHANNEL.sendToServer(
                new LostTalesQuestActionPacket(action, questReference));
    }

    @Override
    public void initGui() {
        super.initGui();
        if (!this.opened) {
            this.opened = true;
            say(this.model.getSaid());
        }
    }

    private boolean opened;

    private void say(String line) {
        if (this.action != null && line != null && line.length() > 0) {
            this.action.says(line);
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        advanceMotion();
        QuestConversationLayout layout = layout();
        this.hovered = replyAt(layout, mouseX, mouseY);

        if (!LostTalesGuiAnimations.isManagingBackdrop(this)) {
            drawRect(0, 0, this.width, this.height,
                    LostTalesColors.withAlpha(LostTalesColors.PLUM_BLACK, 0x66));
        }
        drawRule(layout);
        drawSpeaker(layout);
        drawReplies(layout);

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void advanceMotion() {
        long now = System.nanoTime();
        double elapsed = this.lastFrameNanos == 0L ? 0.0D
                : (now - this.lastFrameNanos) / 1000000000.0D;
        this.lastFrameNanos = now;
        this.chosenShown = Motions.followTravel(
                MotionIds.SCREEN_CONVERSATION_GLIDE, this.chosenShown,
                this.chosen, elapsed);
    }

    private QuestConversationLayout layout() {
        return new QuestConversationLayout(this.width, this.height,
                this.model.getReplies().size());
    }

    private void drawRule(QuestConversationLayout layout) {
        LostTalesUiHitBox rule = layout.rule();
        int rows = (int)rule.height;
        for (int row = 0; row < rows; row++) {
            double from = Math.abs(row - rows / 2.0D) / (rows / 2.0D);
            int alpha = (int)Math.round(0xB4 * (1.0D - from * from));
            if (alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
                continue;
            }
            drawRect((int)rule.left, (int)rule.top + row,
                    (int)rule.right(), (int)rule.top + row + 1,
                    LostTalesUiInk.argb(
                            LostTalesColors.rgb(LostTalesColors.SAND), alpha));
        }
    }

    private void drawSpeaker(QuestConversationLayout layout) {
        LostTalesUiInk.beginContent();
        drawRightAligned(layout, this.model.getSpeaker(), layout.nameY(),
                LostTalesColors.TEXT_BRIGHT);

        int row = 0;
        row += drawNote(layout, this.model.getSubtitle(), row,
                LostTalesColors.TEXT_MUTED);
        row += drawNote(layout, this.model.getQuestTitle(), row,
                LostTalesColors.TEXT_MUTED);
        drawNote(layout, this.model.getObjective(), row,
                LostTalesColors.TEXT_DIM);
    }

    private int drawNote(QuestConversationLayout layout, String note, int row,
                         int rgb) {
        if (note == null || note.length() == 0) {
            return 0;
        }
        drawRightAligned(layout, note, layout.noteY(row), rgb);
        return 1;
    }

    // Text too long for the room fades into the rule's end.
    private void drawRightAligned(QuestConversationLayout layout, String text,
                                  int y, int color) {
        int room = layout.nameWidth();
        int shown = (int)LostTalesUiCutName.shownWidth(
                this.fontRendererObj.getStringWidth(text), room);
        LostTalesUiCutName.drawShadowed(this.fontRendererObj, text,
                layout.nameRight() - shown, y, room, color);
    }

    private void drawReplies(QuestConversationLayout layout) {
        List<QuestConversationModel.Option> replies = this.model.getReplies();
        LostTalesUiInk.beginContent();
        for (int index = 0; index < replies.size(); index++) {
            LostTalesUiHitBox row = layout.replyAt(index, this.chosenShown);
            double distance = Math.abs(index - this.chosenShown);
            int alpha = (int)Math.round(0xFF * Math.max(0.35D,
                    1.0D - distance * 0.30D));
            boolean lit = index == this.chosen || index == this.hovered;
            int rgb = LostTalesColors.rgb(lit ? LostTalesColors.TEXT_BRIGHT
                    : LostTalesColors.TEXT_MUTED);
            LostTalesUiCutName.drawText(this.fontRendererObj,
                    replies.get(index).getLabel(), (int)row.left,
                    (int)Math.round(row.top + 2), (int)row.width, rgb, alpha,
                    this, Integer.valueOf(index), index == this.hovered);
        }
        drawMarker(layout);
    }

    private void drawMarker(QuestConversationLayout layout) {
        if (this.model.getReplies().isEmpty()) {
            return;
        }
        String mark = "\u00ab";
        LostTalesUiHitBox box = layout.marker(
                this.fontRendererObj.getStringWidth(mark), 8);
        drawShadowed(mark, (int)box.left, (int)Math.round(box.top),
                LostTalesColors.rgb(LostTalesColors.GOLD), 0xFF);
    }

    private void drawShadowed(String text, int x, int y, int rgb, int alpha) {
        int shadow = LostTalesUiInk.shadowAlpha(alpha);
        if (shadow >= LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            this.fontRendererObj.drawString(text,
                    x + LostTalesUiInk.SHADOW_OFFSET,
                    y + LostTalesUiInk.SHADOW_OFFSET,
                    LostTalesUiInk.argb(LostTalesUiInk.SHADOW, shadow));
        }
        this.fontRendererObj.drawString(text, x, y,
                LostTalesUiInk.argb(rgb, alpha));
    }

    private int replyAt(QuestConversationLayout layout, int mouseX, int mouseY) {
        for (int index = 0; index < this.model.getReplies().size(); index++) {
            if (layout.replyAt(index, this.chosenShown).contains(mouseX,
                    mouseY)) {
                return index;
            }
        }
        return -1;
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton == 0) {
            int index = replyAt(layout(), mouseX, mouseY);
            if (index >= 0) {
                this.chosen = index;
                choose(this.model.getReplies().get(index));
                return;
            }
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    public boolean isPointerOverInteractable(int mouseX, int mouseY) {
        return replyAt(layout(), mouseX, mouseY) >= 0;
    }

    @Override
    public void handleMouseInput() {
        int wheel = Mouse.getEventDWheel();
        int count = this.model.getReplies().size();
        if (wheel != 0 && count > 0) {
            this.chosen = clamp(this.chosen + (wheel > 0 ? -1 : 1), count);
        }
        super.handleMouseInput();
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        int count = this.model.getReplies().size();
        if (keyCode == Keyboard.KEY_ESCAPE) {
            leave();
            return;
        }
        if (keyCode == Keyboard.KEY_UP && count > 0) {
            this.chosen = clamp(this.chosen - 1, count);
            return;
        }
        if (keyCode == Keyboard.KEY_DOWN && count > 0) {
            this.chosen = clamp(this.chosen + 1, count);
            return;
        }
        if ((keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_SPACE)
                && this.chosen < count) {
            choose(this.model.getReplies().get(this.chosen));
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    private static int clamp(int index, int count) {
        return index < 0 ? 0 : index >= count ? count - 1 : index;
    }

    private void choose(QuestConversationModel.Option option) {
        QuestConversationModel.Reply reply = option.getReply();
        if (reply == QuestConversationModel.Reply.MORE) {
            this.model = this.model.told();
            this.chosen = 0;
            say(this.model.getSaid());
            return;
        }
        if (this.action != null) {
            if (reply == QuestConversationModel.Reply.ACCEPT) {
                this.action.accept();
            } else if (reply == QuestConversationModel.Reply.HAND_OVER) {
                this.action.handOver(option.getChoice());
            } else if (reply == QuestConversationModel.Reply.CHOOSE) {
                this.action.choose(option.getChoice());
            } else {
                this.action.leave();
            }
        }
        this.mc.displayGuiScreen(this.parent);
    }

    private void leave() {
        if (this.action != null) {
            this.action.leave();
        }
        this.mc.displayGuiScreen(this.parent);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    public static boolean isEnabled() {
        return LostTalesConfig.enableQuestConversation;
    }
}
