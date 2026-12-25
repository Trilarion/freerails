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

package freerails.client.viewmodel.game;

import freerails.util.geometry.IntPoint2D;

import java.util.List;

/**
 * Places the tiles of the simplified station map in its area, so that all stations are visible.
 *
 * @param scale the pixels per tile
 * @param offsetX the horizontal position of tile (0, 0) in pixels
 * @param offsetY the vertical position of tile (0, 0) in pixels
 */
public record StationMapGeometry(double scale, double offsetX, double offsetY) {

    /** The free space around the stations in pixels, which leaves room for the stop numbers. */
    static final double MARGIN = 64;
    /** The most pixels per tile, for a single station or stations close to each other. */
    static final double MAXIMUM_SCALE = 24;

    /**
     * A position in the area, in pixels.
     *
     * @param x the horizontal position
     * @param y the vertical position
     */
    public record Position(double x, double y) {

        /**
         * Returns the distance to a point.
         *
         * @param otherX the horizontal position of the point
         * @param otherY the vertical position of the point
         * @return the distance in pixels
         */
        double distance(double otherX, double otherY) {
            return Math.hypot(otherX - x, otherY - y);
        }
    }

    /**
     * Fits tiles into an area and centers them there.
     *
     * @param tiles the tiles, at least one
     * @param width the width of the area in pixels
     * @param height the height of the area in pixels
     * @return the geometry
     */
    static StationMapGeometry fit(List<IntPoint2D> tiles, double width, double height) {
        double minX = tiles.stream().mapToInt(IntPoint2D::x).min().orElseThrow();
        double maxX = tiles.stream().mapToInt(IntPoint2D::x).max().orElseThrow();
        double minY = tiles.stream().mapToInt(IntPoint2D::y).min().orElseThrow();
        double maxY = tiles.stream().mapToInt(IntPoint2D::y).max().orElseThrow();
        // Without an extent, the division gives infinity and the largest scale is used.
        double scale = Math.min(MAXIMUM_SCALE,
                Math.min((width - 2 * MARGIN) / (maxX - minX), (height - 2 * MARGIN) / (maxY - minY)));
        return new StationMapGeometry(scale, width / 2 - scale * (minX + maxX) / 2, height / 2 - scale * (minY + maxY) / 2);
    }

    /**
     * Returns where a tile is.
     *
     * @param tile the tile
     * @return the position of its center
     */
    public Position position(IntPoint2D tile) {
        return new Position(offsetX + scale * tile.x(), offsetY + scale * tile.y());
    }
}
