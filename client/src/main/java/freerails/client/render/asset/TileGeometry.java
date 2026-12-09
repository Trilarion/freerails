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

/** Converts integer map/model coordinates to the active tile set's pixel space. */
public final class TileGeometry {

    /** Width and height of a map tile, in pixels, as given by the default tile set. */
    public static final int TILE_PIXEL_SIZE = TileSetMetadata.loadDefault().tilePixelSize();

    /** Size of a map tile, in pixels. */
    public static final IntPoint2D TILE_SIZE = new IntPoint2D(TILE_PIXEL_SIZE, TILE_PIXEL_SIZE);

    /**
     * Creates a map coordinate adapter instance.
     */
    private TileGeometry() {
    }

    /** Returns the pixel origin of the specified map tile. */
    public static IntPoint2D tileOrigin(IntPoint2D tileLocation) {
        return IntPoint2D.multiply(tileLocation, TILE_PIXEL_SIZE);
    }

    /** Converts a fixed-point model position to pixels relative to the map origin. */
    public static IntPoint2D modelToPixel(IntPoint2D modelPosition) {
        return new IntPoint2D(
                modelToPixel(modelPosition.x()),
                modelToPixel(modelPosition.y()));
    }

    /** Converts a fixed-point model distance to pixels. */
    public static int modelDistanceToPixel(double modelDistance) {
        return (int) Math.round(modelDistance * TILE_PIXEL_SIZE / MapConstants.MODEL_UNITS_PER_TILE);
    }

    /**
     * Converts a model coordinate to its pixel coordinate.
     * @param modelCoordinate the model coordinate
     * @return the corresponding pixel coordinate
     */
    private static int modelToPixel(int modelCoordinate) {
        return modelDistanceToPixel(modelCoordinate);
    }
}
