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

package freerails.model.map;

/**
 * Dimensions of the tile grid: model distance units per tile and the limits on map size.
 */
public final class MapConstants {

    /** Fixed-point model distance units per map tile. */
    public static final int MODEL_UNITS_PER_TILE = 100;
    /** Length of a diagonal step between two tile centers, in model distance units. */
    public static final double MODEL_DIAGONAL_TILE_LENGTH =
            StrictMath.hypot(MODEL_UNITS_PER_TILE, MODEL_UNITS_PER_TILE);
    /** Largest allowed map width or height, in tiles. */
    public static final int MAX_MAP_DIMENSION = 10_000;
    /** Largest allowed number of tiles on a map. */
    public static final long MAX_MAP_TILE_COUNT = 1_000_000L;

    /** Prevents instantiation of this constants class. */
    private MapConstants() {
    }
}
