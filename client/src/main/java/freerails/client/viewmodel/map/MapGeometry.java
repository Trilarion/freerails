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

import freerails.client.render.asset.ZoomLevel;
import freerails.util.geometry.IntPoint2D;

import java.util.Objects;

/**
 * The sizes of a map at a zoom level.
 *
 * @param tiles the size of the map in tiles
 * @param zoom the zoom level of the detailed map
 * @param overviewScale the size of a tile on the overview map in pixels
 */
public record MapGeometry(IntPoint2D tiles, ZoomLevel zoom, double overviewScale) {

    /**
     * Checks the values.
     *
     * @throws NullPointerException if the size or the zoom level is null
     * @throws IllegalArgumentException if the scale is not positive and finite
     */
    public MapGeometry {
        Objects.requireNonNull(tiles, "tiles");
        Objects.requireNonNull(zoom, "zoom");
        if (!(overviewScale > 0) || !Double.isFinite(overviewScale)) {
            throw new IllegalArgumentException("The scale must be positive and finite.");
        }
    }

    /**
     * Returns the sizes of the same map at another zoom level.
     *
     * @param newZoom the zoom level
     * @return the sizes
     */
    public MapGeometry at(ZoomLevel newZoom) {
        return new MapGeometry(tiles, newZoom, overviewScale);
    }

    /**
     * Returns the size of a tile on the detailed map.
     *
     * @return the size in pixels
     */
    public int scale() {
        return zoom.tileSize();
    }

    /**
     * Returns the size of the detailed map.
     *
     * @return the size in pixels
     */
    public IntPoint2D pixels() {
        return zoom.geometry().tileOrigin(tiles);
    }

    /**
     * Returns the tile at a point of the detailed map.
     *
     * @param x the horizontal position in map pixels
     * @param y the vertical position in map pixels
     * @return the tile
     */
    public IntPoint2D tileAt(double x, double y) {
        return new IntPoint2D((int) (x / scale()), (int) (y / scale()));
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
