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
import freerails.util.geometry.IntPoint2D;

import java.util.List;
import java.util.Objects;

/**
 * A simplified map of the player's railroad: its stations and its track.
 *
 * @param stations the stations, in the world's order
 * @param track the track, as lines between neighboring tiles
 */
public record StationMap(List<Station> stations, List<Line> track) {

    /**
     * Copies the lists.
     *
     * @param stations the stations
     * @param track the track
     */
    public StationMap {
        stations = List.copyOf(stations);
        track = List.copyOf(track);
    }

    /**
     * A station.
     *
     * @param choice the station's id, name, and tile
     * @param cargos its demand, supply, and waiting cargo
     */
    public record Station(StationChoice choice, List<StationCargoSummary.CargoLine> cargos) {

        /**
         * Copies the cargo lines.
         *
         * @param choice the station
         * @param cargos the cargo lines
         */
        public Station {
            Objects.requireNonNull(choice, "choice");
            cargos = List.copyOf(cargos);
        }
    }

    /**
     * A straight line between two tiles.
     *
     * @param from the one tile
     * @param to the other tile
     */
    public record Line(IntPoint2D from, IntPoint2D to) {
    }
}
