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

import freerails.model.cargo.ImmutableCargoBatchBundle;
import freerails.model.cargo.UnmodifiableCargoBatchBundle;
import freerails.model.construction.PlacementRules;
import freerails.model.player.Player;
import freerails.model.station.Station;
import freerails.model.station.StationDemand;
import freerails.model.station.StationSupply;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.move.Move;
import freerails.move.MoveStatus;
import freerails.util.IdentifiableUtils;
import freerails.util.geometry.IntPoint2D;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.Objects;
import java.util.Optional;

/**
 * Adds a station owned by the specified player to the world.
 * <p>
 * The move holds the data of the station, not a {@link Station}: it builds a new station each
 * time it is applied, so the move never shares a station with a world.
 *
 * @param player    the owner of the station
 * @param stationId the identifier of the station
 * @param location  the tile of the station
 * @param name      the name of the station
 * @param supply    the cargo the station supplies
 * @param demand    the cargo the station demands
 * @param cargo     the cargo waiting at the station
 */
public record AddStationMove(@NotNull Player player, int stationId, @NotNull IntPoint2D location,
                             @NotNull String name, @NotNull StationSupply supply, @NotNull StationDemand demand,
                             @NotNull UnmodifiableCargoBatchBundle cargo) implements Move {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates a move that adds a station with the supplied data.
     *
     * @param player    the owner of the station
     * @param stationId the identifier of the station
     * @param location  the tile of the station
     * @param name      the name of the station
     * @param supply    the cargo the station supplies
     * @param demand    the cargo the station demands
     * @param cargo     the cargo waiting at the station
     */
    public AddStationMove {
        Objects.requireNonNull(player);
        Objects.requireNonNull(location);
        Objects.requireNonNull(name);
        Objects.requireNonNull(supply);
        Objects.requireNonNull(demand);
        cargo = new ImmutableCargoBatchBundle(Objects.requireNonNull(cargo));
    }

    /**
     * Returns the move that adds a station like the supplied one.
     *
     * @param player  the owner of the station
     * @param station the station whose data the move holds
     * @return the move
     */
    public static AddStationMove of(@NotNull Player player, @NotNull Station station) {
        return new AddStationMove(player, station.getId(), station.getLocation(), station.getStationName(),
                station.getSupply(), station.getDemandForCargo(), station.getCargoBatchBundle());
    }

    /**
     * Checks that the station may be placed at its location and that its identifier is not used
     * yet.
     *
     * @param world the world whose state is used or updated
     * @return a status indicating whether the move can be applied
     */
    @NotNull
    @Override
    public MoveStatus applicable(@NotNull UnmodifiableWorld world) {
        Optional<String> refusal = PlacementRules.checkStationPlacement(world, location);
        if (refusal.isPresent()) {
            return MoveStatus.fail(refusal.get());
        }
        if (IdentifiableUtils.containsId(stationId, world.getStations(player))) {
            return MoveStatus.fail("Station with id already existing");
        }
        return MoveStatus.OK;
    }

    /**
     * Applies this move to the supplied world.
     *
     * @param world the world whose state is used or updated
     */
    @Override
    public void apply(@NotNull World world) {
        Station station = new Station(stationId, location, name, cargo);
        station.setSupply(supply);
        station.setDemandForCargo(demand);
        world.addStation(player, station);
    }
}
