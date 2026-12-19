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

package freerails.client.runtime;

import freerails.model.player.Player;
import freerails.model.station.Station;
import freerails.model.terrain.TerrainCategory;
import freerails.model.world.UnmodifiableWorld;
import freerails.util.geometry.IntPoint2D;

import java.util.Comparator;

/**
 * Where the map cursor starts in a new or loaded game.
 */
final class StartTile {

    /**
     * Prevents instantiation of this utility class.
     */
    private StartTile() {}

    /**
     * Returns the tile on which the cursor starts: the player's most recently built station, or
     * else the land tile nearest the center of the map.
     * <p>
     * The world records no build order, so the station with the highest id counts as the most
     * recent. That is right until the player removed a station, whose id a later station reuses.
     *
     * @param world the world
     * @param player the local player
     * @return the tile
     */
    static IntPoint2D of(UnmodifiableWorld world, Player player) {
        return world.getStations(player).stream()
                .max(Comparator.comparingInt(Station::getId))
                .map(Station::getLocation)
                .orElseGet(() -> landNearestCenter(world));
    }

    /**
     * Returns the land tile nearest the center of the map, or the center if the map has no land.
     *
     * @param world the world
     * @return the tile
     */
    private static IntPoint2D landNearestCenter(UnmodifiableWorld world) {
        IntPoint2D size = world.getMapSize();
        double centerX = (size.x() - 1) / 2.0;
        double centerY = (size.y() - 1) / 2.0;
        IntPoint2D best = new IntPoint2D(size.x() / 2, size.y() / 2);
        double bestDistance = Double.MAX_VALUE;
        for (int x = 0; x < size.x(); x++) {
            for (int y = 0; y < size.y(); y++) {
                IntPoint2D tile = new IntPoint2D(x, y);
                TerrainCategory category = world.getTerrain(world.getTile(tile).terrainTypeId()).getCategory();
                double distance = Math.hypot(x - centerX, y - centerY);
                if (category != TerrainCategory.OCEAN && category != TerrainCategory.RIVER
                        && distance < bestDistance) {
                    best = tile;
                    bestDistance = distance;
                }
            }
        }
        return best;
    }
}
