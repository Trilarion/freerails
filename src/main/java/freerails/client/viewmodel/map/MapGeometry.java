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

package freerails.client.viewmodel.map;

import freerails.util.geometry.IntPoint2D;

import java.util.Objects;

/**
 * The sizes of a map.
 *
 * @param tiles the size of the map in tiles
 * @param pixels the size of the detailed map in pixels
 * @param scale the size of a tile on the detailed map in pixels
 * @param overviewScale the size of a tile on the overview map in pixels
 */
public record MapGeometry(IntPoint2D tiles, IntPoint2D pixels, double scale, double overviewScale) {

    /**
     * Checks the values.
     *
     * @throws NullPointerException if a size is null
     * @throws IllegalArgumentException if a scale is not positive and finite
     */
    public MapGeometry {
        Objects.requireNonNull(tiles, "tiles");
        Objects.requireNonNull(pixels, "pixels");
        if (!(scale > 0) || !Double.isFinite(scale) || !(overviewScale > 0) || !Double.isFinite(overviewScale)) {
            throw new IllegalArgumentException("The scales must be positive and finite.");
        }
    }

    /**
     * Returns the tile at a point of the detailed map.
     *
     * @param x the horizontal position in map pixels
     * @param y the vertical position in map pixels
     * @return the tile
     */
    public IntPoint2D tileAt(double x, double y) {
        return new IntPoint2D((int) (x / scale), (int) (y / scale));
    }

    /**
     * Returns the tile at a point of the overview map.
     *
     * @param x the horizontal position in pixels of the overview
     * @param y the vertical position in pixels of the overview
     * @return the tile
     */
    public IntPoint2D tileOnOverview(double x, double y) {
        return new IntPoint2D((int) (x / overviewScale), (int) (y / overviewScale));
    }
}
