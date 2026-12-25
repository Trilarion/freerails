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

import freerails.model.cargo.UnmodifiableCargoBatchBundle;
import freerails.model.cargo.WagonLoad;
import freerails.model.player.Player;
import freerails.model.train.Train;
import freerails.model.train.schedule.TrainOrder;
import freerails.model.train.schedule.UnmodifiableSchedule;
import freerails.model.world.UnmodifiableWorld;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Loading rules for trains: free cargo space, whether a train is full, and waiting for a full load. */
public final class TrainLoading {

    /** Prevents construction of this utility class. */
    private TrainLoading() {
    }

    /**
     * @param world world providing cargo definitions and wagon capacities
     * @param cargoBatchBundle cargo already carried
     * @param consist wagon type identifiers
     * @return available capacity for each cargo type, indexed by world cargo index
     */
    public static List<Integer> spaceAvailable(UnmodifiableWorld world, UnmodifiableCargoBatchBundle cargoBatchBundle, List<Integer> consist) {
        // This array will store the amount of space available on the train for each cargo type.
        final int NUM_CARGO_TYPES = world.getCargos().size();
        Integer[] spaceAvailable = new Integer[NUM_CARGO_TYPES];
        Arrays.fill(spaceAvailable, 0);

        // First calculate the train's total capacity.
        for (Integer aConsist : consist) {
            int cargoIndex = world.getCargoIndex(aConsist);
            spaceAvailable[cargoIndex] += WagonLoad.UNITS_OF_CARGO_PER_WAGON;
        }

        for (int cargoIndex = 0; cargoIndex < NUM_CARGO_TYPES; cargoIndex++) {
            int cargoId = world.getCargoAtIndex(cargoIndex).getId();
            spaceAvailable[cargoIndex] -= cargoBatchBundle.getAmountOfType(cargoId);
        }
        return new ArrayList<>(Arrays.asList(spaceAvailable));
    }

    /**
     * Returns how much cargo each wagon carries. A train knows its cargo only by type, so the
     * wagons of a type are filled one after the other, from the engine backwards.
     *
     * @param cargoBatchBundle cargo carried
     * @param consist wagon type identifiers, from the engine backwards
     * @return the cargo units in each wagon, in the order of the consist
     */
    public static List<Integer> wagonLoads(UnmodifiableCargoBatchBundle cargoBatchBundle, List<Integer> consist) {
        Map<Integer, Integer> remaining = new HashMap<>();
        List<Integer> loads = new ArrayList<>();
        for (int cargoId : consist) {
            int left = remaining.computeIfAbsent(cargoId, cargoBatchBundle::getAmountOfType);
            int load = Math.min(left, WagonLoad.UNITS_OF_CARGO_PER_WAGON);
            loads.add(load);
            remaining.put(cargoId, left - load);
        }
        return loads;
    }

    /**
     * Returns whether all wagon capacity is occupied.
     *
     * @param world world containing cargo and train data
     * @param player train owner
     * @param trainId train identifier
     * @return {@code true} if no cargo type has remaining capacity
     */
    public static boolean isTrainFull(UnmodifiableWorld world, Player player, int trainId) {
        Train train = world.getTrain(player, trainId);
        return isTrainFull(world, train.getCargoBatchBundle(), train.getConsist());
    }

    /**
     * Returns whether the supplied train state has no remaining cargo capacity.
     *
     * @param world world providing cargo definitions
     * @param cargoBatchBundle cargo already carried
     * @param consist wagon type identifiers in the prospective consist
     * @return {@code true} if no cargo type has remaining capacity
     */
    public static boolean isTrainFull(UnmodifiableWorld world,
                                      UnmodifiableCargoBatchBundle cargoBatchBundle,
                                      List<Integer> consist) {
        List<Integer> spaceAvailable = spaceAvailable(world, cargoBatchBundle, consist);
        return spaceAvailable.stream().noneMatch(space -> space > 0);
    }

    /**
     * Returns whether the train is not full and its current order requests waiting for a full load.
     *
     * @param world world containing the train
     * @param player train owner
     * @param trainId train identifier
     * @return {@code true} when the train is waiting for full loading
     */
    public static boolean isWaitingForFullLoad(UnmodifiableWorld world, Player player, int trainId) {
        Train train = world.getTrain(player, trainId);
        return isWaitingForFullLoad(world, train.getSchedule(), train.getCargoBatchBundle(), train.getConsist());
    }

    /**
     * Returns whether the supplied prospective train state requests a full load
     * and still has unused capacity.
     *
     * @param world world providing cargo definitions
     * @param schedule train schedule
     * @param cargoBatchBundle cargo already carried
     * @param consist wagon type identifiers in the prospective consist
     * @return {@code true} when the current order requests waiting for full loading
     */
    public static boolean isWaitingForFullLoad(UnmodifiableWorld world, UnmodifiableSchedule schedule,
                                               UnmodifiableCargoBatchBundle cargoBatchBundle,
                                               List<Integer> consist) {
        int orderToGoto = schedule.getCurrentOrderIndex();
        if (orderToGoto < 0) {
            return false;
        }
        TrainOrder order = schedule.getOrder(orderToGoto);
        return !isTrainFull(world, cargoBatchBundle, consist) && order.isWaitUntilFull();
    }
}
