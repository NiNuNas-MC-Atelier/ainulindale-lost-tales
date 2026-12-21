package com.ninuna.losttales.client.window;

import com.ninuna.losttales.client.input.LostTalesKeyPress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiTextField;

public final class WindowFields {
    public interface Kit {
        GuiTextField make(int height, int limit, boolean showsEmoji);

        void draw(GuiTextField field, int alpha);

        FieldList listFor(GuiTextField field, boolean showsEmoji);
    }

    public interface FieldList {
        void update(GuiTextField field);

        boolean isActive();

        void dismiss();

        boolean serve(GuiTextField field, LostTalesKeyPress press);

        void take(GuiTextField field, int row);

        void draw(Minecraft minecraft, PointerRegions regions, int left,
                  int fieldTop, double pointerX, double pointerY);

        int rowAt(double x, double y, int left, int fieldTop);
    }

    private static final Kit PLAIN = new Kit() {
        @Override
        public GuiTextField make(int height, int limit, boolean showsEmoji) {
            GuiTextField field = new GuiTextField(
                    Minecraft.getMinecraft().fontRenderer, 0, 0, 10, height);
            if (limit > 0) {
                field.setMaxStringLength(limit);
            }
            field.setEnableBackgroundDrawing(false);
            return field;
        }

        @Override
        public void draw(GuiTextField field, int alpha) {
            field.drawTextBox();
        }

        @Override
        public FieldList listFor(GuiTextField field, boolean showsEmoji) {
            return null;
        }
    };

    private static Kit kit = PLAIN;

    private WindowFields() {}

    public static synchronized void install(Kit made) {
        kit = made == null ? PLAIN : made;
    }

    public static synchronized GuiTextField make(int height, int limit,
                                                 boolean showsEmoji) {
        return kit.make(height, limit, showsEmoji);
    }

    public static synchronized void draw(GuiTextField field, int alpha) {
        if (field != null) {
            kit.draw(field, alpha);
        }
    }

    public static synchronized FieldList listFor(GuiTextField field,
                                                 boolean showsEmoji) {
        return field == null ? null : kit.listFor(field, showsEmoji);
    }
}
