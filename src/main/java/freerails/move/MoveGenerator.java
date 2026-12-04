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

/*
 *
 */
package freerails.move;

import freerails.model.player.Player;
import freerails.model.world.UnmodifiableWorld;
import org.jetbrains.annotations.NotNull;

import java.io.Serializable;

/**
 * Defines a method that generates a move based on the state of the world
 * object. The state of a move is often a function of the state of the world
 * object and some other input.
 * <p>
 * A client sends move generators to the server. Like a {@link ClientMove}, a generator is
 * rebound to the player of the sending connection before the server generates the move.
 * The server's own moves are created by helpers in {@code freerails.move.generator}, not by
 * move generators.
 */
public interface MoveGenerator extends Serializable {

    /**
     * Returns this generator acting for the supplied player: every player
     * reference is replaced by {@code player}.
     *
     * @param player the player the generated move acts for
     * @return the rebound generator
     */
    @NotNull MoveGenerator withPlayer(@NotNull Player player);

    /**
     * Generates a move using the supplied read-only world state.
     *
     * @param world the game world whose state is used to generate the move
     * @return a move generated from the current world state
     */
    Move generate(UnmodifiableWorld world);
}