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

package freerails.client.render.asset;

import freerails.util.geometry.IntPoint2D;
import freerails.model.map.MapConstants;

/**
 * Converts integer map/model coordinates to the pixels of the detailed map at one
 * {@link ZoomLevel}.
 *
 * @param tileSize the width and height of a map tile in pixels
 */
public record TileGeometry(int tileSize) {

    /**
     * Checks the size.
     *
     * @throws IllegalArgumentException if the size is not positive
     */
    public TileGeometry {
        if (tileSize <= 0) {
            throw new IllegalArgumentException("tileSize must be positive: " + tileSize);
        }
    }

    /**
     * Returns the pixel origin of a map tile.
     *
     * @param tileLocation the tile
     * @return the pixel position of its top left corner
     */
    public IntPoint2D tileOrigin(IntPoint2D tileLocation) {
        return IntPoint2D.multiply(tileLocation, tileSize);
    }

    /**
     * Converts a fixed-point model position to pixels relative to the map origin.
     *
     * @param modelPosition the model position
     * @return the pixel position
     */
    public IntPoint2D modelToPixel(IntPoint2D modelPosition) {
        return new IntPoint2D(modelDistanceToPixel(modelPosition.x()), modelDistanceToPixel(modelPosition.y()));
    }

    /**
     * Converts a fixed-point model distance to pixels.
     *
     * @param modelDistance the model distance
     * @return the distance in pixels
     */
    public int modelDistanceToPixel(double modelDistance) {
        return (int) Math.round(modelDistance * tileSize / MapConstants.MODEL_UNITS_PER_TILE);
    }
}
