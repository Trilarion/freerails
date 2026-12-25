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

import freerails.model.operations.StationCargoSummary;
import freerails.model.operations.StationStops;
import freerails.util.geometry.IntPoint2D;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * What the station report shows of a station of the player.
 *
 * @param name the station's name
 * @param type the station's type, such as "Depot", "Station", or "Terminal"
 * @param location the station's tile
 * @param cargos the demand, supply, and waiting cargo
 * @param stops the scheduled stops of the player's trains at the station
 * @param engineShop whether the station has an engine shop
 * @param stationNames the names of the player's stations, by id
 * @param cargoNames the names of the cargo types, by id
 */
public record StationReport(String name, String type, IntPoint2D location, List<StationCargoSummary.CargoLine> cargos,
                            List<StationStops.Stop> stops, boolean engineShop, Map<Integer, String> stationNames,
                            Map<Integer, String> cargoNames) {

    /**
     * Copies the lists and maps.
     *
     * @param name the station's name
     * @param type the station's type
     * @param location the station's tile
     * @param cargos the cargo lines
     * @param stops the scheduled stops
     * @param engineShop whether the station has an engine shop
     * @param stationNames the station names
     * @param cargoNames the cargo names
     */
    public StationReport {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(location, "location");
        cargos = List.copyOf(cargos);
        stops = List.copyOf(stops);
        stationNames = Map.copyOf(stationNames);
        cargoNames = Map.copyOf(cargoNames);
    }
}
