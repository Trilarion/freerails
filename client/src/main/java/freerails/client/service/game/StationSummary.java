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

import freerails.model.operations.StationRevenue;
import freerails.util.geometry.IntPoint2D;

import java.util.List;
import java.util.Objects;

/**
 * A row of the station list: a station of the player with its type, the cargo waiting there,
 * and its revenue this year.
 *
 * @param id the station's id
 * @param name the station's name
 * @param type the station's type, such as "Depot", "Station", or "Terminal"
 * @param location the station's tile
 * @param waitingCarLoads the full car loads of all cargo waiting at the station
 * @param waiting the waiting cargo by name, for example 3 of mail and 5 of coal; empty for none
 * @param revenue the revenue this year of the cargo delivered to and picked up at the station
 */
public record StationSummary(int id, String name, String type, IntPoint2D location, int waitingCarLoads,
                             List<Waiting> waiting, StationRevenue revenue) {

    /**
     * Cargo that waits at a station.
     *
     * @param cargo the name of the cargo type
     * @param carLoads the full car loads, at least one
     */
    public record Waiting(String cargo, int carLoads) {
    }

    /**
     * Checks the summary.
     *
     * @param id the station's id
     * @param name the station's name
     * @param type the station's type
     * @param location the station's tile
     * @param waitingCarLoads the waiting car loads
     * @param waiting the waiting cargo by name
     * @param revenue the revenue this year
     */
    public StationSummary {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(location, "location");
        waiting = List.copyOf(waiting);
        Objects.requireNonNull(revenue, "revenue");
    }
}
