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

package freerails.client.service.game;

import freerails.util.geometry.IntPoint2D;

import java.util.List;

/**
 * The names shown on the map.
 *
 * @param cities the cities
 * @param stations the stations of all players
 */
public record MapLabels(List<Label> cities, List<Label> stations) {

    /**
     * A name at a tile.
     *
     * @param name the name
     * @param location the tile
     */
    public record Label(String name, IntPoint2D location) {}
}
