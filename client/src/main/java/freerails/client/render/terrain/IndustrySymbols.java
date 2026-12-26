/*
 * FreeRails
 * Copyright (C) 2000-2026 The FreeRails Team
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package freerails.client.render.terrain;

import java.awt.Shape;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Draws one bold shape for each industry, which can be recognized at the farthest zoom level. Each
 * is drawn around the origin and is a tile large.
 */
final class IndustrySymbols {

    static final int WHITE = 0xf4f0e6;
    private static final int GRAY = 0x77706c;
    private static final int WOOD = 0x6a4a30;
    private static final int CATTLE = 0x4a3226;
    private static final int LOG = 0xd0a068;
    private static final int GRAIN = 0xecd9a0;
    private static final double INK_WIDTH = 2.6;

    private final Pen pen;
    private final boolean vintage;

    /**
     * Creates the symbols.
     *
     * @param pen draws them
     */
    IndustrySymbols(Pen pen) {
        this.pen = pen;
        vintage = pen.palette().vintage();
    }

    /**
     * Returns the red of roofs.
     *
     * @return the color
     */
    int red() {
        return vintage ? 0xb8574a : 0xb0483a;
    }

    /**
     * Draws the symbol of an industry.
     *
     * @param kind the kind of the tile
     */
    void draw(TerrainKind kind) {
        int ground = vintage ? 0xf0e4c8 : kind == TerrainKind.CATTLE_RANCH || kind == TerrainKind.SUGAR_PLANT
                ? Colors.mix(pen.palette().grass(), 0xd8c890, 0.4) : 0xd6c8a4;
        pen.fill(new RoundRectangle2D.Double(-24, -24, 48, 48, 14, 14), ground, 0.95);
        int ink = vintage ? Palette.INK : 0x3a3230;
        switch (kind) {
            case FACTORY -> {
                box(-20, 0, 40, 18, red());
                for (int i = 0; i < 3; i++) {
                    pen.fill(Pen.polygon(-20 + i * 13.3, 0, -20 + i * 13.3, -10, -6.7 + i * 13.3, 0),
                            vintage ? Palette.INK : red(), 1);
                }
                box(9, -22, 8, 22, GRAY);
            }
            case REFINERY -> {
                disc(-9, -9, 11, WHITE);
                disc(11, 9, 11, WHITE);
                pen.line(4, ink, 1, -9, 9, -9, 18, 2, 18);
                box(9, -20, 8, 10, GRAY);
            }
            case STOCK_YARD -> {
                pen.line(4.5, WOOD, 1, -19, -19, 19, -19, 19, 19, -19, 19, -19, -19);
                pen.line(4.5, WOOD, 1, 0, -19, 0, 19);
                pen.line(4.5, WOOD, 1, -19, 0, 19, 0);
                for (int i = 0; i < 4; i++) {
                    pen.dot(-9.5 + i % 2 * 19, -9.5 + i / 2 * 19, 3.6, i % 3 == 0 ? WHITE : CATTLE, 1);
                }
            }
            case FOOD_PLANT -> {
                box(-20, -14, 28, 30, 0xd8894a);
                box(-20, -14, 28, 11, 0xeaa468);
                disc(15, -9, 7, WHITE);
                disc(15, 9, 7, WHITE);
            }
            case CATTLE_RANCH -> {
                pen.line(4, WOOD, 1, -20, -18, 20, -18, 20, 18, -20, 18, -20, -18);
                box(-13, -10, 17, 14, red());
                pen.dot(12, -6, 3.6, WHITE, 1);
                pen.dot(11, 9, 3.6, CATTLE, 1);
                pen.dot(-5, 12, 3.6, WHITE, 1);
            }
            case GRAIN_ELEVATOR -> {
                disc(-13, -7, 9.5, GRAIN);
                disc(11, -7, 9.5, GRAIN);
                box(-20, 8, 40, 10, 0xa8743c);
            }
            case OIL_WELL -> {
                pen.line(5, ink, 1, -15, 19, 0, -20, 15, 19);
                pen.line(3.6, ink, 1, -10, 7, 10, 7);
                pen.line(3.6, ink, 1, -6, -5, 6, -5);
                pen.dot(0, 16, 5, 0x1c1816, 1);
            }
            case LUMBER_MILL -> {
                // a pile of logs
                for (int row = 0; row < 3; row++) {
                    for (int i = 0; i < 3 - row; i++) {
                        disc(-13 + row * 6.5 + i * 13, 11 - row * 11, 6.6, LOG);
                    }
                }
            }
            case SUGAR_PLANT -> {
                for (int i = 0; i < 4; i++) {
                    pen.line(5, vintage ? 0x7f9460 : 0x4f8a3c, 1, -19 + i * 7.5, -18, -19 + i * 7.5, 18);
                }
                box(9, -4, 12, 22, WHITE);
                box(11, -20, 6, 16, GRAY);
            }
            case TERMINAL -> {
                box(-20, -18, 40, 13, 0xa8743c);
                box(-20, 6, 40, 13, GRAY);
            }
            default -> {
                // the other kinds have no symbol
            }
        }
    }

    /**
     * Draws a rectangle with a shadow or an outline.
     *
     * @param x the left edge
     * @param y the upper edge
     * @param width the width
     * @param height the height
     * @param color the color
     */
    void box(double x, double y, double width, double height, int color) {
        if (!vintage) {
            pen.fill(new Rectangle2D.Double(x + 4, y + 4, width, height), Pen.SHADOW, 0.35);
        }
        fillWithOutline(new Rectangle2D.Double(x, y, width, height), color);
    }

    /**
     * Draws a circle with a shadow or an outline.
     *
     * @param x the center
     * @param y the center
     * @param radius the radius
     * @param color the color
     */
    private void disc(double x, double y, double radius, int color) {
        if (!vintage) {
            pen.dot(x + 3.5, y + 3.5, radius, Pen.SHADOW, 0.4);
        }
        fillWithOutline(Pen.circle(x, y, radius), color);
    }

    /**
     * Fills a shape and draws a bold outline on an old map.
     *
     * @param shape the shape
     * @param color its color
     */
    private void fillWithOutline(Shape shape, int color) {
        pen.fill(shape, color, 1);
        if (vintage) {
            pen.draw(shape, INK_WIDTH, Palette.INK, 1);
        }
    }
}
