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

package freerails.move.station;

import freerails.model.cargo.Cargo;
import freerails.model.player.Player;
import freerails.model.station.Station;
import freerails.model.station.StationDemand;
import freerails.model.station.StationSupply;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.move.Move;
import freerails.move.MoveStatus;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Updates the cargo policy of a station: the cargo it supplies and the cargo it demands.
 *
 * @param player the owner of the station
 * @param stationId the identifier of the station
 * @param supply the cargo the station supplies from now on
 * @param demand the cargo the station demands from now on
 */
public record UpdateStationCargoPolicyMove(@NotNull Player player, int stationId, @NotNull StationSupply supply,
                                           @NotNull StationDemand demand) implements Move {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates a move that updates the cargo policy of a station.
     *
     * @param player the owner of the station
     * @param stationId the identifier of the station
     * @param supply the cargo the station supplies from now on
     * @param demand the cargo the station demands from now on
     */
    public UpdateStationCargoPolicyMove {
        Objects.requireNonNull(player);
        Objects.requireNonNull(supply);
        Objects.requireNonNull(demand);
    }

    /**
     * Creates a move that gives a station the cargo policy of the supplied station.
     *
     * @param player the owner of the station
     * @param station a station with the identifier of the station to update and the new policy
     * @return the move
     */
    public static @NotNull UpdateStationCargoPolicyMove of(@NotNull Player player, @NotNull Station station) {
        return new UpdateStationCargoPolicyMove(player, station.getId(), station.getSupply(),
                station.getDemandForCargo());
    }

    /**
     * Checks that the station exists and that the policy names only known cargo types.
     *
     * @param world the world whose state is used
     * @return a status indicating whether the move can be applied
     */
    @Override
    public @NotNull MoveStatus applicable(@NotNull UnmodifiableWorld world) {
        if (world.getStations(player).stream().noneMatch(station -> station.getId() == stationId)) {
            return MoveStatus.fail("Station not existing.");
        }
        Set<Integer> cargoIds = world.getCargos().stream().map(Cargo::getId).collect(Collectors.toSet());
        for (int cargoId : supply.supplyByCargoId().keySet()) {
            if (!cargoIds.contains(cargoId)) {
                return MoveStatus.fail("Unknown cargo type ID " + cargoId);
            }
        }
        for (int cargoId : demand.demandedCargoIds()) {
            if (!cargoIds.contains(cargoId)) {
                return MoveStatus.fail("Unknown cargo type ID " + cargoId);
            }
        }
        return MoveStatus.OK;
    }

    /**
     * Sets the supply and demand of the station.
     *
     * @param world the world whose state is updated
     */
    @Override
    public void apply(@NotNull World world) {
        Station station = world.getStation(player, stationId);
        station.setSupply(supply);
        station.setDemandForCargo(demand);
    }
}
