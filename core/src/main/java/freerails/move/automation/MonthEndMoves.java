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

package freerails.move.automation;

import freerails.model.cargo.CargoBatchBundle;
import freerails.model.operations.StationCargoSupply;
import freerails.model.player.Player;
import freerails.model.station.Station;
import freerails.model.world.UnmodifiableWorld;
import freerails.move.MoveReceiver;
import freerails.move.station.ChangeStationCargoMove;
import freerails.move.station.UpdateStationCargoPolicyMove;

/**
 * Creates the moves made on the last tick of each month: the stations' cargo policies and the
 * cargo waiting at them.
 */
public final class MonthEndMoves {

    private MonthEndMoves() {
    }

    /**
     * Creates all month-end moves, in order: cargo policies, then waiting cargo.
     *
     * @param world the world, which the move receiver updates with each move it applies
     * @param moveReceiver applies the generated moves
     */
    public static void submitAll(UnmodifiableWorld world, MoveReceiver moveReceiver) {
        updateCargoPolicies(world, moveReceiver);
        updateStationCargo(world, moveReceiver);
    }

    /**
     * Recalculates the cargo that each station supplies, demands, and converts, and creates a
     * move for each station whose policy changed.
     *
     * @param world the world containing stations and track
     * @param moveReceiver applies the generated moves
     */
    public static void updateCargoPolicies(UnmodifiableWorld world, MoveReceiver moveReceiver) {
        for (Player player : world.getPlayers()) {
            for (Station station : world.getStations(player)) {
                Station stationAfter = StationCargoSupply.calculateCargoSupplyRateAtStation(world, station);
                if (!stationAfter.hasSameCargoPolicy(station)) {
                    moveReceiver.process(UpdateStationCargoPolicyMove.of(player, stationAfter));
                }
            }
        }
    }

    /**
     * Creates a move for each station that updates the cargo waiting there, as calculated by
     * {@link StationCargoSupply#calculateCargoAtStationAfterMonth}.
     *
     * @param world the world containing the stations and cargo
     * @param moveReceiver applies the generated moves
     */
    public static void updateStationCargo(UnmodifiableWorld world, MoveReceiver moveReceiver) {
        for (Player player : world.getPlayers()) {
            for (Station station : world.getStations(player)) {
                CargoBatchBundle after = StationCargoSupply.calculateCargoAtStationAfterMonth(world, station);
                moveReceiver.process(new ChangeStationCargoMove(player, station.getId(), after));
            }
        }
    }
}
