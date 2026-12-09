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


package freerails.move.game;

import freerails.model.player.Player;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.move.Move;
import freerails.move.MoveStatus;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.Objects;

/**
 * Advances the time within the world object.
 *
 * @param player the player advancing the clock; only {@link Player#AUTHORITATIVE} may
 */
public record AdvanceClockMove(@NotNull Player player) implements Move {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates a move that advances the clock.
     *
     * @param player the player advancing the clock
     */
    public AdvanceClockMove {
        Objects.requireNonNull(player);
    }

    /**
     * Checks that the authoritative player advances the clock.
     *
     * @param world the world whose state is used or updated
     * @return a status indicating whether the move can be applied
     */
    @NotNull
    @Override
    public MoveStatus applicable(@NotNull UnmodifiableWorld world) {
        if (!player.equals(Player.AUTHORITATIVE)) {
            return MoveStatus.fail("Only authoritative player shall advance the clock.");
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
        world.getClock().advanceTime();
    }
}
