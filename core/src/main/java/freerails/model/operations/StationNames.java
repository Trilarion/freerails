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

import freerails.model.citygrowth.CityUtils;
import freerails.model.player.Player;
import freerails.model.station.Station;
import freerails.model.world.UnmodifiableWorld;
import freerails.util.geometry.IntPoint2D;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.NoSuchElementException;

/** Chooses unique names for new stations. */
public final class StationNames {

    private static final List<String> STATION_ALTERNATIVES = List.of("Junction", "Siding", "North", "East", "South", "West");

    /** Prevents instantiation of this utility class. */
    private StationNames() {
    }

    /**
     * Chooses the name of a new station: the name of the nearest city, made unique, or
     * "Central Station #id" if the world has no cities.
     *
     * @param world world containing the cities and existing stations
     * @param location location of the new station
     * @param stationId ID of the new station
     * @return the station name
     */
    public static String newStationName(@NotNull UnmodifiableWorld world, @NotNull IntPoint2D location, int stationId) {
        try {
            String cityName = CityUtils.findNearestCity(world, location);
            return createStationName(world, cityName);
        } catch (NoSuchElementException e) {
            return "Central Station #" + stationId;
        }
    }

    /**
     * Checks every player's stations for an exact name match.
     *
     * @param world world containing station names
     * @param name name to search for
     * @return {@code true} if any station already uses the name
     */
    private static boolean existsStationName(@NotNull UnmodifiableWorld world, @NotNull String name) {
        // for all players
        for (Player player: world.getPlayers()) {
            // for all stations of the player
            for (Station station: world.getStations(player)) {
                if (name.equals(station.getStationName())) {
                    // station already exists with that name
                    return true;
                }
            }
        }
        // no stations exist with that name
        return false;
    }

    /**
     * Returns the requested name if unused, or appends a standard alternative
     * or numbered suffix to make it unique.
     *
     * @param world world containing station names
     * @param name preferred base name
     * @return a name not currently used by a station
     */
    private static String createStationName(@NotNull UnmodifiableWorld world, @NotNull String name) {
        boolean found;
        String tempName = null;

        found = existsStationName(world, name);

        if (!found) {
            return name;
        }
        // a station with that name already exists, so we need to find another
        // name
        for (String stationAlternative : STATION_ALTERNATIVES) {
            tempName = name + ' ' + stationAlternative;
            found = existsStationName(world, tempName);
            if (!found) {
                return tempName;
            }
        }

        int j = 7; // for number of names that have already been used

        while (found) {
            j++;
            tempName = name + " Station #" + j;
            found = existsStationName(world, tempName);
        }

        return tempName;
    }
}
