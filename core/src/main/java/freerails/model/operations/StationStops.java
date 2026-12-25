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
import freerails.model.train.Train;
import freerails.model.train.schedule.TrainOrder;
import freerails.model.train.schedule.UnmodifiableSchedule;
import freerails.model.world.UnmodifiableWorld;

import java.util.ArrayList;
import java.util.List;

/** Finds the scheduled stops of a player's trains at a station. */
public final class StationStops {

    /** Prevents instantiation of this utility class. */
    private StationStops() {
    }

    /**
     * Wagons a train arrives with.
     *
     * @param automatic whether the train selected them by the waiting cargo, so that they are not
     *                  known in advance
     * @param cargoIds the cargo type of each wagon, empty if they were selected automatically
     */
    public record Wagons(boolean automatic, List<Integer> cargoIds) {

        /**
         * Copies the wagons.
         *
         * @param automatic whether the train selected them
         * @param cargoIds the cargo type of each wagon
         */
        public Wagons {
            cargoIds = List.copyOf(cargoIds);
        }
    }

    /**
     * A scheduled stop of a train at the station.
     *
     * @param trainId the train
     * @param orderIndex the position of the stop in the train's schedule
     * @param previousStationId the station of the stop before, or -1 if the train has no other stop
     * @param delivers the wagons the train arrives with
     * @param order what the train does at the stop
     * @param nextStationId the station of the stop after, or -1 if the train has no other stop
     */
    public record Stop(int trainId, int orderIndex, int previousStationId, Wagons delivers, TrainOrder order,
                       int nextStationId) {
    }

    /**
     * Returns every scheduled stop at a station; a train that stops several times has several.
     *
     * @param world world containing the trains
     * @param player owner of the trains
     * @param stationId the station
     * @return the stops, in the world's order of the trains and then in the order of the schedule
     */
    public static List<Stop> of(UnmodifiableWorld world, Player player, int stationId) {
        List<Stop> stops = new ArrayList<>();
        for (Train train : world.getTrains(player)) {
            UnmodifiableSchedule schedule = train.getSchedule();
            int count = schedule.getNumberOfOrders();
            for (int i = 0; i < count; i++) {
                TrainOrder order = schedule.getOrder(i);
                if (order.getStationId() == stationId) {
                    // The schedule is a cycle: the last stop comes before the first one.
                    int previous = count == 1 ? -1 : schedule.getOrder((i + count - 1) % count).getStationId();
                    int next = count == 1 ? -1 : schedule.getOrder((i + 1) % count).getStationId();
                    stops.add(new Stop(train.getId(), i, previous, arrivingWagons(train, i), order, next));
                }
            }
        }
        return stops;
    }

    /**
     * Returns the wagons a train arrives with: those of the closest earlier stop that changes
     * them, or its current ones if no stop does.
     *
     * @param train the train
     * @param index the position of the stop in the schedule
     * @return the wagons
     */
    private static Wagons arrivingWagons(Train train, int index) {
        UnmodifiableSchedule schedule = train.getSchedule();
        int count = schedule.getNumberOfOrders();
        // The last step is the stop itself, one round earlier.
        for (int step = 1; step <= count; step++) {
            TrainOrder earlier = schedule.getOrder((index + count - step) % count);
            if (earlier.isAutoConsist()) {
                return new Wagons(true, List.of());
            }
            if (earlier.hasSpecifiedConsist()) {
                return new Wagons(false, earlier.getConsist());
            }
        }
        return new Wagons(false, train.getConsist());
    }
}
