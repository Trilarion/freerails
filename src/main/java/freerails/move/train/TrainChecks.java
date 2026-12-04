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


package freerails.move.train;

import freerails.model.player.Player;
import freerails.model.station.Station;
import freerails.model.train.TrainConfiguration;
import freerails.model.train.motion.TrainConstants;
import freerails.model.train.schedule.UnmodifiableSchedule;
import freerails.model.world.UnmodifiableWorld;
import freerails.move.MoveStatus;
import freerails.util.IdentifiableUtils;

import java.util.List;

/**
 * The checks the train moves share: what wagons a train may have and where it may stop.
 */
final class TrainChecks {

    private TrainChecks() {
    }

    /**
     * Checks that the wagons are known wagon types and not more than a train may have.
     *
     * @param world the world whose wagon types are known
     * @param wagonTypes the wagon type identifiers, one per wagon
     * @return the status of the check
     */
    static MoveStatus checkWagons(UnmodifiableWorld world, List<Integer> wagonTypes) {
        if (!TrainConfiguration.hasAllowedNumberOfWagons(wagonTypes)) {
            return MoveStatus.fail("A train has at most " + TrainConstants.MAX_NUMBER_OF_WAGONS + " wagons.");
        }
        for (int wagonTypeId : wagonTypes) {
            if (!IdentifiableUtils.containsId(wagonTypeId, world.getCargos())) {
                return MoveStatus.fail("Unknown wagon type ID " + wagonTypeId);
            }
        }
        return MoveStatus.OK;
    }

    /**
     * Checks that a schedule only stops at stations of the player.
     *
     * @param world the world whose stations are known
     * @param player the owner of the train
     * @param schedule the schedule
     * @return the status of the check
     */
    static MoveStatus checkSchedule(UnmodifiableWorld world, Player player, UnmodifiableSchedule schedule) {
        for (int i = 0; i < schedule.getNumberOfOrders(); i++) {
            int stationId = schedule.getOrder(i).getStationId();
            if (world.getStations(player).stream().map(Station::getId).noneMatch(id -> id == stationId)) {
                return MoveStatus.fail("A train may only stop at its owner's stations.");
            }
        }
        return MoveStatus.OK;
    }
}
