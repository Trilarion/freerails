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

package freerails.model.terrain;

import freerails.util.geometry.IntPoint2D;

/**
 * Associates a map location with the identifier of its terrain type.

 * @param location the map location of the terrain
 * @param terrainType the identifier of the terrain type at the location
 */
public record TerrainAtLocation(IntPoint2D location, int terrainType) {

    /**
     * @param location    map coordinate
     * @param terrainType terrain type identifier
     */
    public TerrainAtLocation {
    }

}