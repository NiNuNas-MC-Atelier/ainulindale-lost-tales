package com.ninuna.losttales.client.window;

import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import com.ninuna.losttales.gui.style.LostTalesUiTheme;
import net.minecraft.client.Minecraft;

public abstract class OptionGlyph {
    private static final int STRIKE_RGB = LostTalesColors.rgb(LostTalesColors.CRIMSON);

    public abstract int width();

    public abstract int height();

    public abstract void draw(float x, float y, float lit, int alpha);

    public LostTalesUiSheet sprite() {
        return null;
    }

    static final int MARK_GAP = 3;

    public static OptionGlyph withMark(final OptionGlyph glyph,
                                       final TabMark mark) {
        if (mark == null || mark.isNone()) {
            return glyph;
        }
        return new OptionGlyph() {
            @Override
            public LostTalesUiSheet sprite() {
                return glyph.sprite();
            }

            @Override
            public int width() {
                return glyph.width() + MARK_GAP + mark.width();
            }

            @Override
            public int height() {
                return glyph.height();
            }

            @Override
            public void draw(float x, float y, float lit, int alpha) {
                glyph.draw(x, y, lit, alpha);
                mark.drawAt(x + glyph.width() + MARK_GAP, y + Math.floorDiv(
                        glyph.height() - mark.height(), 2), alpha);
            }

            @Override
            MenuWindow.Picture asPicture() {
                return glyph.asPicture();
            }
        };
    }

    public static OptionGlyph sprite(final LostTalesUiSheet resting,
                                     final LostTalesUiSheet litSprite) {
        return new OptionGlyph() {
            @Override
            public LostTalesUiSheet sprite() {
                return resting;
            }

            @Override
            public int width() {
                return resting.getWidth();
            }

            @Override
            public int height() {
                return resting.getHeight();
            }

            @Override
            public void draw(float x, float y, float lit, int alpha) {
                LostTalesUiSheet.drawPairWithShadow(resting, litSprite, lit,
                        x, y, alpha);
            }
        };
    }

    public static OptionGlyph chip(final int rgb) {
        return new OptionGlyph() {
            @Override
            public int width() {
                return Pattern.SIZE;
            }

            @Override
            public int height() {
                return Pattern.SIZE;
            }

            @Override
            public void draw(float x, float y, float lit, int alpha) {
                int size = Pattern.SIZE;
                int shadow = LostTalesUiInk.argb(LostTalesUiInk.SHADOW,
                        LostTalesUiInk.shadowAlpha(alpha));
                LostTalesUiInk.fillRect(x + size, y + 1, x + size + 1,
                        y + size + 1, shadow);
                LostTalesUiInk.fillRect(x + 1, y + size, x + size,
                        y + size + 1, shadow);
                int edge = LostTalesUiInk.argb(LostTalesUiInk.blend(rgb,
                        LostTalesUiInk.IVORY, lit), alpha);
                LostTalesUiInk.fillRect(x, y, x + size, y + size, edge);
                LostTalesUiInk.fillRect(x + 1, y + 1, x + size - 1,
                        y + size - 1, LostTalesUiInk.argb(rgb, alpha));
            }
        };
    }

    public static OptionGlyph pattern(int rgb, String... rows) {
        return new Pattern(rgb, rows);
    }

    public static OptionGlyph pattern(String... rows) {
        return new Pattern(LostTalesUiInk.IVORY, rows);
    }

    public OptionGlyph struck() {
        final OptionGlyph plain = this;
        return new OptionGlyph() {
            @Override
            public int width() {
                return plain.width();
            }

            @Override
            public int height() {
                return plain.height();
            }

            @Override
            public void draw(float x, float y, float lit, int alpha) {
                plain.draw(x, y, lit, alpha);
                int steps = Math.min(plain.width(), plain.height());
                int ink = LostTalesUiInk.argb(STRIKE_RGB, alpha);
                for (int step = 0; step < steps; step++) {
                    float px = x + step * (plain.width() - 1)
                            / (float)Math.max(1, steps - 1);
                    float py = y + plain.height() - 1 - step;
                    LostTalesUiInk.fillRect(Math.round(px), py,
                            Math.round(px) + 1, py + 1, ink);
                }
            }
        };
    }

    MenuWindow.Picture asPicture() {
        final OptionGlyph glyph = this;
        return new MenuWindow.Picture() {
            @Override
            public void draw(Minecraft minecraft, float iconX, float labelTop,
                             int alpha) {
                glyph.draw(iconX + (TabIcons.SLOT - glyph.width()) / 2,
                        labelTop + LostTalesUiInk.centredStart(
                                LostTalesUiInk.CAP_HEIGHT, glyph.height()),
                        0.0F, alpha);
            }
        };
    }

    static final class Pattern extends OptionGlyph {
        static final int SIZE = 5;

        private final int rgb;
        private final boolean[][] ink;
        private final int width;

        Pattern(int rgb, String... rows) {
            this.rgb = rgb;
            int widest = 0;
            for (String row : rows) {
                widest = Math.max(widest, row.length());
            }
            this.width = widest;
            this.ink = new boolean[rows.length][widest];
            for (int y = 0; y < rows.length; y++) {
                for (int x = 0; x < rows[y].length(); x++) {
                    this.ink[y][x] = rows[y].charAt(x) == '#';
                }
            }
        }

        @Override
        public int width() {
            return this.width;
        }

        @Override
        public int height() {
            return this.ink.length;
        }

        private boolean inked(int x, int y) {
            return y >= 0 && y < this.ink.length && x >= 0 && x < this.width
                    && this.ink[y][x];
        }

        @Override
        public void draw(float x, float y, float lit, int alpha) {
            int shadow = LostTalesUiInk.argb(LostTalesUiInk.SHADOW,
                    LostTalesUiInk.shadowAlpha(alpha));
            int offset = LostTalesUiInk.SHADOW_OFFSET;
            for (int row = 0; row < this.ink.length; row++) {
                for (int column = 0; column < this.width; column++) {
                    if (inked(column, row)
                            && !inked(column + offset, row + offset)) {
                        LostTalesUiInk.fillRect(x + column + offset,
                                y + row + offset, x + column + offset + 1,
                                y + row + offset + 1, shadow);
                    }
                }
            }
            int color = LostTalesUiInk.argb(
                    LostTalesUiInk.blend(this.rgb, LostTalesUiTheme.accentRgb(), lit), alpha);
            for (int row = 0; row < this.ink.length; row++) {
                for (int column = 0; column < this.width; column++) {
                    if (this.ink[row][column]) {
                        LostTalesUiInk.fillRect(x + column, y + row,
                                x + column + 1, y + row + 1, color);
                    }
                }
            }
        }
    }
}
