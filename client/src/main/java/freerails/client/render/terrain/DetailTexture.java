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

import freerails.client.render.asset.ZoomLevel;

/**
 * Fine structures of the ground at a zoom level. They repeat every {@value #SIZE} pixels, which
 * nobody sees because the ground below them does not.
 *
 * @param ground the structure of the land, around 0.5
 * @param sea the structure of the water, around 0
 */
record DetailTexture(float[] ground, float[] sea) {

    /** The width and height in pixels, a power of two. */
    static final int SIZE = 1024;

    /**
     * Calculates the texture of a zoom level.
     *
     * @param zoom the zoom level
     * @return the texture
     */
    static DetailTexture of(ZoomLevel zoom) {
        float[] ground = new float[SIZE * SIZE];
        float[] sea = new float[SIZE * SIZE];
        double tiles = SIZE / (double) zoom.tileSize();
        double strength = Math.sqrt(zoom.tileSize() / (double) BlockFrame.TILE);
        int groundCells = (int) Math.round(tiles * 7);
        int bends = (int) Math.max(1, Math.round(tiles));
        int seaColumns = (int) Math.round(tiles * 5);
        int seaRows = (int) Math.round(tiles * 9);
        for (int y = 0; y < SIZE; y++) {
            double v = y / (double) SIZE;
            for (int x = 0; x < SIZE; x++) {
                double u = x / (double) SIZE;
                ground[y * SIZE + x] = (float) (0.5 + strength
                        * (Noise.repeating(u * groundCells, v * groundCells, 2, 3, groundCells, groundCells) - 0.5));
                double bend = Noise.repeating(u * bends, v * bends, 9, 2, bends, bends) * 3;
                sea[y * SIZE + x] = (float) (0.15
                        * (Noise.repeating(u * seaColumns + bend, v * seaRows, 6, 3, seaColumns, seaRows) - 0.5));
            }
        }
        return new DetailTexture(ground, sea);
    }
}
