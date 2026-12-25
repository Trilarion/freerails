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

import freerails.model.train.schedule.TrainOrder;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * What the train report shows of a train: its consist, the cargo on board, and its schedule.
 *
 * @param consist the engine and wagons
 * @param cargoOnBoard the amount of each cargo on board by cargo name, only cargo that is on
 *                     board, in name order
 * @param orders the orders of the schedule
 * @param currentIndex the index of the order the train heads for, or -1
 * @param priority whether the train goes first on contested track
 * @param stationNames the names of the player's stations by id
 * @param cargoNames the names of the cargo types by id, for the wagons of the orders
 */
public record TrainReportSnapshot(TrainConsist consist, Map<String, Integer> cargoOnBoard, List<TrainOrder> orders,
                                  int currentIndex, boolean priority, Map<Integer, String> stationNames,
                                  Map<Integer, String> cargoNames) {
    /**
     * Copies the collections; the cargo keeps its order.
     *
     * @param consist the engine and wagons
     * @param cargoOnBoard the cargo on board
     * @param orders the orders
     * @param currentIndex the index of the current order
     * @param priority whether the train has priority
     * @param stationNames the station names
     * @param cargoNames the cargo names
     */
    public TrainReportSnapshot {
        Objects.requireNonNull(consist, "consist");
        cargoOnBoard = java.util.Collections.unmodifiableMap(new LinkedHashMap<>(cargoOnBoard));
        orders = List.copyOf(orders);
        stationNames = Map.copyOf(stationNames);
        cargoNames = Map.copyOf(cargoNames);
    }
}
