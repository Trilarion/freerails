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

import java.util.List;
import java.util.Map;

/**
 * A train's schedule.
 *
 * @param orders the orders
 * @param currentIndex the index of the current order, or -1
 * @param stationNames the names of the player's stations by id
 */
public record ScheduleSnapshot(List<TrainOrder> orders, int currentIndex, Map<Integer, String> stationNames) {
    /**
     * Copies the orders and names.
     *
     * @param orders the orders
     * @param currentIndex the index of the current order
     * @param stationNames the station names
     */
    public ScheduleSnapshot {
        orders = List.copyOf(orders);
        stationNames = Map.copyOf(stationNames);
    }
}
