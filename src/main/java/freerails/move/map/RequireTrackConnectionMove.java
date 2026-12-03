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

package freerails.move.map;

import freerails.model.finance.Statistics;
import freerails.model.player.Player;
import freerails.model.world.UnmodifiableWorld;
import freerails.util.geometry.IntPoint2D;
import freerails.move.CheckMove;
import freerails.move.MoveStatus;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.Objects;

/**
 * Checks that a new track section connects to existing track, if the rules require it: once a
 * player has built track, a section the player builds must have track on at least one of its
 * two tiles. A player's first section may be built anywhere.
 *
 * @param player the player who builds the track section
 * @param from the tile the section starts on
 * @param to the neighboring tile the section ends on
 */
public record RequireTrackConnectionMove(@NotNull Player player, @NotNull IntPoint2D from, @NotNull IntPoint2D to)
        implements CheckMove {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates a check that a track section connects to existing track.
     *
     * @param player the player who builds the track section
     * @param from the tile the section starts on
     * @param to the neighboring tile the section ends on
     */
    public RequireTrackConnectionMove {
        Objects.requireNonNull(player);
        Objects.requireNonNull(from);
        Objects.requireNonNull(to);
    }

    /**
     * Checks whether the section connects to existing track, if the rules require it.
     *
     * @param world the world whose state is used
     * @return a status indicating whether the section may be built
     */
    @Override
    public @NotNull MoveStatus applicable(@NotNull UnmodifiableWorld world) {
        if (world.getRules().mustStayConnectedToExistingTrack()
                && Statistics.hasAnyTrackBeenBuilt(world, player)
                && world.getTile(from).trackPiece() == null
                && world.getTile(to).trackPiece() == null) {
            return MoveStatus.fail("Must connect to existing track");
        }
        return MoveStatus.OK;
    }
}
