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

import freerails.model.player.Player;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.move.Move;
import freerails.move.MoveStatus;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * Removes the specified station from the world.
 */
public record RemoveStationMove(Player player, int stationId) implements Move {

    /**
     * Creates a remove station move from the supplied values.
     *
     * @param player    the player
     * @param stationId the identifier to use
     */
    public RemoveStationMove(@NotNull Player player, int stationId) {
        this.player = player;
        this.stationId = stationId;
    }

    /**
     * Returns whether this object is equal to the specified object.
     *
     * @param obj the object to compare with this object
     * @return true if this object is equal to the specified object, otherwise false
     */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof RemoveStationMove(Player player1, int id))) {
            return false;
        }
        return stationId == id && Objects.equals(player, player1);
    }

    /**
     * Checks whether this move can be applied to the supplied world.
     *
     * @param world the world whose state is used or updated
     * @return a status indicating whether the move can be applied
     */
    @NotNull
    @Override
    public MoveStatus applicable(@NotNull UnmodifiableWorld world) {
        if (world.getStations(player).stream().noneMatch(station -> station.getId() == stationId)) {
            return MoveStatus.fail("Unknown station");
        }
        return MoveStatus.OK;
    }

    /**
     * @return the owner of the removed station
     */
    @Override
    public Player player() {
        return player;
    }

    /**
     * @return the identifier of the removed station
     */
    @Override
    public int stationId() {
        return stationId;
    }

    /**
     * Applies this move to the supplied world.
     *
     * @param world the world whose state is used or updated
     */
    @Override
    public void apply(@NotNull World world) {
        world.removeStation(player, stationId);
    }
}
