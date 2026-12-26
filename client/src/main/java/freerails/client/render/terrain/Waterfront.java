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

import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;

/**
 * Draws harbors and river landings, turned towards the land.
 */
final class Waterfront {

    private static final int PLANKS = 0x9c7850;

    private final TerrainSnapshot terrain;
    private final Pen pen;
    private final Palette palette;
    private final boolean vintage;

    /**
     * Creates the drawing of a block's waterfronts.
     *
     * @param terrain the terrain
     * @param pen draws them
     */
    Waterfront(TerrainSnapshot terrain, Pen pen) {
        this.terrain = terrain;
        this.pen = pen;
        palette = pen.palette();
        vintage = palette.vintage();
    }

    /**
     * Draws a harbor or a landing around the origin.
     *
     * @param kind the kind of the tile
     * @param x its column
     * @param y its row
     * @param far whether only a symbol is drawn
     */
    void draw(TerrainKind kind, int x, int y, boolean far) {
        Graphics2D graphics = pen.graphics();
        AffineTransform before = graphics.getTransform();
        // the drawings have the land on their left
        graphics.rotate((landSide(x, y) - 3) * Math.PI / 2);
        if (kind == TerrainKind.HARBOR) {
            if (far) {
                drawHarborSymbol();
            } else {
                drawHarbor();
            }
        } else if (far) {
            drawLandingSymbol();
        } else {
            drawLanding();
        }
        graphics.setTransform(before);
    }

    /**
     * Returns the side of a tile on which there is land.
     *
     * @param x the column
     * @param y the row
     * @return the number of the side as in {@link Rivers#SIDES}; the west if there is no land
     */
    private int landSide(int x, int y) {
        int land = 3;
        for (int side = 0; side < 4; side++) {
            TerrainKind kind = terrain.kindAt(x + Rivers.SIDES[side][0], y + Rivers.SIDES[side][1]);
            if (!kind.isSea() && !kind.isRiver()) {
                land = side;
            }
        }
        return land;
    }

    /** Draws a quay with warehouses, two piers, and two ships. */
    private void drawHarbor() {
        int quay = vintage ? 0xd8c6a0 : 0xb8b0a2;
        int planks = vintage ? 0xc4a878 : PLANKS;
        pen.roof(-28, -23, 14, 46, quay, 2, false);
        pen.roof(-14, -15, 28, 6, planks, 2, false);
        pen.roof(-14, 10, 28, 6, planks, 2, false);
        pen.roof(-26, -19, 9, 16, palette.roof(0), 3, true);
        pen.roof(-26, 3, 9, 16, palette.roof(1), 3, true);
        drawShip(2, -4);
        drawShip(9, 21);
    }

    /** Draws a jetty with a shed on the bank. */
    private void drawLanding() {
        int planks = vintage ? 0xc4a878 : PLANKS;
        pen.roof(-23, -14, 9, 28, planks, 1.5, false);
        pen.roof(-14, -3, 15, 6, planks, 1.5, false);
        pen.roof(-23, -12, 7, 12, palette.roof(1), 2.5, true);
        Graphics2D graphics = pen.graphics();
        AffineTransform before = graphics.getTransform();
        graphics.translate(3, 9);
        graphics.scale(0.6, 0.6);
        drawShip(0, 0);
        graphics.setTransform(before);
    }

    /** Draws the symbol of a harbor. */
    private void drawHarborSymbol() {
        IndustrySymbols symbols = new IndustrySymbols(pen);
        symbols.box(-26, -22, 12, 44, symbols.red());
        symbols.box(-14, -17, 30, 8, 0xb08a5c);
        symbols.box(-14, 9, 30, 8, 0xb08a5c);
        pen.fill(Pen.polygon(-6, -4, 12, -4, 20, 0, 12, 4, -6, 4), IndustrySymbols.WHITE, 1);
    }

    /** Draws the symbol of a landing. */
    private void drawLandingSymbol() {
        IndustrySymbols symbols = new IndustrySymbols(pen);
        symbols.box(-24, -13, 12, 26, symbols.red());
        symbols.box(-12, -4, 18, 8, 0xb08a5c);
    }

    /**
     * Draws a ship whose bow points to the right.
     *
     * @param x the center
     * @param y the center
     */
    private void drawShip(double x, double y) {
        Path2D shadow = hull(x + 1.5, y + 2);
        Path2D hull = hull(x, y);
        pen.fill(shadow, 0x12283a, 0.3);
        pen.fill(hull, vintage ? 0xb8574a : 0x7a4034, 1);
        pen.fill(new Rectangle2D.Double(x - 10, y - 2.2, 17, 4.4), 0xe8dcc0, 1);
        pen.dot(x - 4, y, 1.6, 0x303030, 1);
        pen.ink(hull);
    }

    /**
     * Returns the outline of a ship.
     *
     * @param x the center
     * @param y the center
     * @return the outline
     */
    private static Path2D hull(double x, double y) {
        return Pen.polygon(x - 13, y - 3.6, x + 8, y - 3.6, x + 14, y, x + 8, y + 3.6, x - 13, y + 3.6);
    }
}
