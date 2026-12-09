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


package freerails.model.operations;

import freerails.model.player.Player;
import freerails.model.station.Station;
import freerails.model.track.TrackPiece;
import freerails.model.track.TrackType;
import freerails.model.world.TerrainTile;
import freerails.model.world.UnmodifiableWorld;
import freerails.util.geometry.IntPoint2D;
import org.jetbrains.annotations.NotNull;

/** Finds a player's station at a map location. */
public final class StationLookup {

    /** Prevents instantiation of this utility class. */
    private StationLookup() {
    }

    /**
     * Finds a station owned by the player at the exact map location.
     *
     * @param world world containing stations
     * @param player owner whose stations are searched
     * @param location map coordinates to match
     * @return station identifier, or {@code null} if none is present
     */
    public static Integer getStationId(@NotNull UnmodifiableWorld world, @NotNull Player player, @NotNull IntPoint2D location) {
        // loop through all stations of a player to check if there is a station at the location
        for (Station station: world.getStations(player)) {
            if (location.equals(station.getLocation())) {
                return station.getId();
            }
        }
        return null;
    }

    /**
     * Finds the player's station at a location, provided the tile contains
     * track of a station type owned by that player.
     *
     * @param world world providing map and station data
     * @param player player whose station is sought
     * @param location map coordinates to inspect
     * @return station identifier, or {@code -1} if no matching station exists
     */
    public static int getStationIdAtLocation(UnmodifiableWorld world, Player player, IntPoint2D location) {
        TerrainTile tile = world.getTile(location);
        TrackPiece trackPiece = tile.trackPiece();

        if (trackPiece != null) {
            TrackType trackType = trackPiece.trackType();
            if (trackType.isStation() && trackPiece.playerId() == player.getId()) {

                for (Station station: world.getStations(player)) {
                    if (location.equals(station.getLocation())) {
                        return station.getId();
                    }
                }
            }
        }

        return -1;
        // Don't show terrain...
    }
}
