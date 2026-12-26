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

/**
 * Measures how far each pixel of a block is from the coast.
 */
final class Coast {

    /** The distance if there is no coast in the block. */
    static final float NONE = 999;

    private static final int UNKNOWN = 1 << 14;

    private final int width;
    /** The steps from each pixel to the nearest one found so far. */
    private final int[] stepsX;
    private final int[] stepsY;

    /**
     * Creates the measurement.
     *
     * @param width the width and height of the block in pixels
     */
    private Coast(int width) {
        this.width = width;
        stepsX = new int[width * width];
        stepsY = new int[width * width];
    }

    /**
     * Returns the distance to the nearest pixel of the sea or the land.
     *
     * @param sea how much each pixel belongs to the sea, more than 0.5 being sea
     * @param toSea whether the distance to the sea is asked for, or else to the land
     * @param width the width and height of the block in pixels
     * @param scale the pixels per unit
     * @param grids lends the array
     * @return the distances in units
     */
    static float[] distances(float[] sea, boolean toSea, int width, double scale, Grids grids) {
        Coast coast = new Coast(width);
        for (int i = 0; i < sea.length; i++) {
            int start = (sea[i] > 0.5f) == toSea ? 0 : UNKNOWN;
            coast.stepsX[i] = start;
            coast.stepsY[i] = start;
        }
        coast.sweepDown();
        coast.sweepUp();
        float[] result = grids.any(sea.length);
        float inverse = (float) (1 / scale);
        for (int i = 0; i < sea.length; i++) {
            int x = coast.stepsX[i];
            int y = coast.stepsY[i];
            result[i] = x >= UNKNOWN / 2 || y >= UNKNOWN / 2 ? NONE : (float) Math.sqrt(x * x + y * y) * inverse;
        }
        return result;
    }

    /** Passes the nearest pixels on from the top to the bottom. */
    private void sweepDown() {
        for (int y = 0; y < width; y++) {
            int row = y * width;
            for (int x = 0; x < width; x++) {
                int i = row + x;
                if (stepsX[i] == 0 && stepsY[i] == 0) {
                    continue;
                }
                if (x > 0) {
                    compare(i, i - 1, 1, 0);
                }
                if (y > 0) {
                    compare(i, i - width, 0, 1);
                    if (x > 0) {
                        compare(i, i - width - 1, 1, 1);
                    }
                    if (x < width - 1) {
                        compare(i, i - width + 1, -1, 1);
                    }
                }
            }
            for (int x = width - 2; x >= 0; x--) {
                compare(row + x, row + x + 1, -1, 0);
            }
        }
    }

    /** Passes the nearest pixels on from the bottom to the top. */
    private void sweepUp() {
        for (int y = width - 1; y >= 0; y--) {
            int row = y * width;
            for (int x = width - 1; x >= 0; x--) {
                int i = row + x;
                if (stepsX[i] == 0 && stepsY[i] == 0) {
                    continue;
                }
                if (x < width - 1) {
                    compare(i, i + 1, -1, 0);
                }
                if (y < width - 1) {
                    compare(i, i + width, 0, -1);
                    if (x > 0) {
                        compare(i, i + width - 1, 1, -1);
                    }
                    if (x < width - 1) {
                        compare(i, i + width + 1, -1, -1);
                    }
                }
            }
            for (int x = 1; x < width; x++) {
                compare(row + x, row + x - 1, 1, 0);
            }
        }
    }

    /**
     * Takes over the nearest pixel of a neighbor if it is nearer than the one known.
     *
     * @param pixel the pixel
     * @param neighbor the neighbor
     * @param stepX the horizontal step from the neighbor
     * @param stepY the vertical step from the neighbor
     */
    private void compare(int pixel, int neighbor, int stepX, int stepY) {
        int x = stepsX[neighbor] + stepX;
        int y = stepsY[neighbor] + stepY;
        if (x * x + y * y < stepsX[pixel] * stepsX[pixel] + stepsY[pixel] * stepsY[pixel]) {
            stepsX[pixel] = x;
            stepsY[pixel] = y;
        }
    }
}
