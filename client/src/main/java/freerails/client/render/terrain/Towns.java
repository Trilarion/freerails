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

import java.awt.geom.Area;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Draws cities, whose tiles grow together, and villages.
 */
final class Towns {

    private static final int TILE = BlockFrame.TILE;
    /** Where the houses of a village may stand, from the center of the tile. */
    private static final double[][] HOUSES = {{-19, -9}, {-10, -15}, {7, -13}, {14, -6}, {-17, 8}, {-5, 9}, {7, 7},
            {12, 14}, {-9, 17}};

    private final TerrainSnapshot terrain;
    private final BlockFrame frame;
    private final Pen pen;
    private final Palette palette;

    /**
     * Creates the towns of a block.
     *
     * @param terrain the terrain
     * @param frame the block
     * @param pen draws them
     */
    Towns(TerrainSnapshot terrain, BlockFrame frame, Pen pen) {
        this.terrain = terrain;
        this.frame = frame;
        this.pen = pen;
        palette = pen.palette();
    }

    /** Draws all cities of the block, in units on the map. */
    void drawCities() {
        Area streets = new Area();
        for (int y = frame.top; y < frame.top + frame.tiles; y++) {
            for (int x = frame.left; x < frame.left + frame.tiles; x++) {
                if (isCity(x, y)) {
                    addStreets(streets, x, y);
                }
            }
        }
        if (streets.isEmpty()) {
            return;
        }
        pen.fill(streets, palette.street(), 1);
        if (palette.vintage()) {
            pen.draw(streets, 0.8, Palette.INK, 0.6);
        }
        for (int y = frame.top; y < frame.top + frame.tiles; y++) {
            for (int x = frame.left; x < frame.left + frame.tiles; x++) {
                if (isCity(x, y)) {
                    drawQuarters(x, y);
                }
            }
        }
    }

    /**
     * Adds the ground of a city tile, connected with the city tiles in the east and south.
     *
     * @param streets the ground so far
     * @param x the column
     * @param y the row
     */
    private void addStreets(Area streets, int x, int y) {
        streets.add(new Area(new RoundRectangle2D.Double(x * TILE - 2, y * TILE - 2, TILE + 4, TILE + 4, 20, 20)));
        if (isCity(x + 1, y)) {
            streets.add(new Area(new Rectangle2D.Double(x * TILE + TILE / 2.0, y * TILE - 2, TILE, TILE + 4)));
        }
        if (isCity(x, y + 1)) {
            streets.add(new Area(new Rectangle2D.Double(x * TILE - 2, y * TILE + TILE / 2.0, TILE + 4, TILE)));
        }
    }

    /**
     * Draws the four quarters of a city tile, with streets between them.
     *
     * @param x the column
     * @param y the row
     */
    private void drawQuarters(int x, int y) {
        double half = TILE / 2.0;
        double size = half - 4.4;
        for (int row = 0; row < 2; row++) {
            for (int column = 0; column < 2; column++) {
                double left = x * TILE + column * half + 2.2;
                double top = y * TILE + row * half + 2.2;
                if (!palette.vintage()) {
                    pen.fill(new Rectangle2D.Double(left, top, size, size),
                            Colors.mix(palette.street(), palette.grass(), 0.45), 1);
                }
                drawLot(left, top, size, size, x * 131 + y * 37 + row * 2 + column, 0);
            }
        }
    }

    /**
     * Divides a piece of land until its parts have the size of a house, and builds on them.
     *
     * @param x the left edge
     * @param y the upper edge
     * @param width the width
     * @param depth the depth
     * @param seed tells the pieces apart
     * @param level how often the land was divided before
     */
    private void drawLot(double x, double y, double width, double depth, int seed, int level) {
        double chance = Noise.at(seed, level, 601);
        double large = 15 * frame.houseSize;
        if (width > large || depth > large
                || width * depth > 120 * frame.houseSize * frame.houseSize && chance < 0.75) {
            double share = 0.38 + 0.24 * Noise.at(seed, level, 602);
            if (width >= depth) {
                drawLot(x, y, width * share - 0.7, depth, seed * 2 + 1, level + 1);
                drawLot(x + width * share + 0.7, y, width * (1 - share) - 0.7, depth, seed * 2 + 2, level + 1);
            } else {
                drawLot(x, y, width, depth * share - 0.7, seed * 2 + 1, level + 1);
                drawLot(x, y + depth * share + 0.7, width, depth * (1 - share) - 0.7, seed * 2 + 2, level + 1);
            }
        } else if (chance > 0.93) {
            // a small park
            pen.fill(new Rectangle2D.Double(x, y, width, depth), Colors.mix(palette.grass(), palette.jungle(), 0.4), 1);
            TreeSprites.drawTree(pen, x + width / 2, y + depth / 2, 0.1, 1, frame.treeSize);
        } else {
            pen.roof(x + 0.4, y + 0.4, width - 0.8, depth - 0.8,
                    Colors.scale(palette.roof((int) (Noise.at(seed, level, 603) * 50)),
                            0.94 + 0.12 * Noise.at(seed, level, 604)),
                    1.8 + 2.4 * Noise.at(seed, level, 605), Noise.at(seed, level, 606) < 0.62);
        }
    }

    /**
     * Draws a village around the origin.
     *
     * @param seed tells the villages apart
     */
    void drawVillage(int seed) {
        boolean vintage = palette.vintage();
        int road = vintage ? 0xcbb48c : Colors.mix(palette.street(), 0xb89a6c, 0.5);
        pen.yard(Colors.mix(palette.grass(), road, 0.35), 0.6, 20);
        double bend = (Noise.at(seed, 0, 701) - 0.5) * 14;
        pen.line(3, road, 0.95, -24, bend, 0, 2, 24, -bend * 0.6);
        pen.line(2.4, road, 0.95, 0, 2, (Noise.at(seed, 1, 701) - 0.5) * 16, -23);
        for (int i = 0; i < HOUSES.length; i++) {
            if (Noise.at(seed, i, 702) < 0.12) {
                continue;
            }
            boolean wide = Noise.at(seed, i, 703) < 0.5;
            double width = wide ? 9 : 6.5;
            double depth = wide ? 6.5 : 9;
            pen.roof(HOUSES[i][0] - width / 2 + (Noise.at(seed, i, 704) - 0.5) * 3,
                    HOUSES[i][1] - depth / 2 + (Noise.at(seed, i, 705) - 0.5) * 3, width, depth,
                    palette.roof((int) (Noise.at(seed, i, 706) * 3)), 2.2, true);
        }
        for (int i = 0; i < 4; i++) {
            TreeSprites.drawTree(pen, (Noise.at(seed, i, 707) - 0.5) * 42,
                    (i % 2 == 0 ? -20 : 20) + (Noise.at(seed, i, 708) - 0.5) * 5, 0.1, 1, frame.treeSize);
        }
    }

    /**
     * Returns whether a tile is a city.
     *
     * @param x the column
     * @param y the row
     * @return whether it exists and is a city
     */
    private boolean isCity(int x, int y) {
        return terrain.isOnMap(x, y) && terrain.kindAt(x, y) == TerrainKind.CITY;
    }
}
