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

import freerails.util.IdentifiableUtils;
import freerails.model.cargo.ImmutableCargoBatchBundle;
import freerails.model.cargo.UnmodifiableCargoBatchBundle;
import freerails.model.player.Player;
import freerails.model.station.Station;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.move.Move;
import freerails.move.MoveStatus;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.Objects;

/**
 * Replaces the cargo batches stored at one of a player's stations.
 *
 * @param player           the owner of the station
 * @param stationId        the identifier of the station
 * @param cargoBatchBundle the cargo waiting at the station afterwards
 */
public record ChangeStationCargoMove(@NotNull Player player, int stationId,
                                     @NotNull UnmodifiableCargoBatchBundle cargoBatchBundle) implements Move {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates a move that replaces the cargo at a station.
     *
     * @param player           the owner of the station
     * @param stationId        the identifier of the station
     * @param cargoBatchBundle the cargo waiting at the station afterwards
     */
    public ChangeStationCargoMove {
        Objects.requireNonNull(player);
        cargoBatchBundle = new ImmutableCargoBatchBundle(Objects.requireNonNull(cargoBatchBundle));
    }

    /**
     * Checks that the station exists.
     *
     * @param world the world whose state is used or updated
     * @return a status indicating whether the move can be applied
     */
    @NotNull
    @Override
    public MoveStatus applicable(@NotNull UnmodifiableWorld world) {
        if (!IdentifiableUtils.containsId(stationId, world.getStations(player))) {
            return MoveStatus.fail("Station not existing.");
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
        Station station = world.getStation(player, stationId);
        station.setCargoBatchBundle(cargoBatchBundle);
    }
}
