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

import java.util.List;
import java.util.Objects;

/**
 * What the train list shows of a train.
 *
 * @param consist the engine and wagons
 * @param wagons the load of each wagon, in the order of the consist
 * @param destination the name of the station the train heads for, or {@code null} without orders
 * @param status whether the train runs
 * @param priority whether the train goes first on contested track
 * @param relativeSpeed the speed as a share of the top speed of a train of this length, from 0 to 1
 */
public record TrainSummary(TrainConsist consist, List<Wagon> wagons, String destination, Status status,
                           boolean priority, double relativeSpeed) {

    /** Whether a train runs. */
    public enum Status {
        /** The train runs. */
        MOVING,
        /** The train stands, for example at a station or without a route. */
        STOPPED,
        /** The train stands at a station until its wagons are full. */
        WAITING_FOR_FULL_LOAD
    }

    /**
     * A wagon.
     *
     * @param cargoName the name of the cargo type the wagon is for
     * @param load the cargo units in the wagon
     */
    public record Wagon(String cargoName, int load) {
    }

    /**
     * Copies the wagons.
     *
     * @param consist the engine and wagons
     * @param wagons the load of each wagon
     * @param destination the destination, or {@code null}
     * @param status whether the train runs
     * @param priority whether the train has priority
     * @param relativeSpeed the share of the top speed
     */
    public TrainSummary {
        Objects.requireNonNull(consist, "consist");
        Objects.requireNonNull(status, "status");
        wagons = List.copyOf(wagons);
    }
}
