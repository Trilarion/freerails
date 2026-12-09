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
 * Changes the name of a player. Only the server makes this move, when the user who holds the
 * player's seat changes their name; a client may not send it.
 *
 * @param playerId the id of the player
 * @param name the new name
 */
public record RenamePlayerMove(int playerId, @NotNull String name) implements Move {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates the move.
     *
     * @param playerId the id of the player
     * @param name the new name
     * @throws NullPointerException if the name is null
     */
    public RenamePlayerMove {
        Objects.requireNonNull(name, "name");
    }

    /**
     * Checks that the player exists and that no other player has a name that differs from the new
     * one at most in case.
     *
     * @param world the world whose state is used or updated
     * @return a status indicating whether the move can be applied
     */
    @NotNull
    @Override
    public MoveStatus applicable(@NotNull UnmodifiableWorld world) {
        if (name.isBlank()) {
            return MoveStatus.fail("A player needs a name.");
        }
        boolean exists = false;
        for (Player player : world.getPlayers()) {
            if (player.getId() == playerId) {
                exists = true;
            } else if (player.getName().equalsIgnoreCase(name)) {
                return MoveStatus.fail("There is already a player with the same name.");
            }
        }
        return exists ? MoveStatus.OK : MoveStatus.fail("There is no player " + playerId + '.');
    }

    /**
     * Applies this move to the supplied world.
     *
     * @param world the world whose state is used or updated
     */
    @Override
    public void apply(@NotNull World world) {
        world.renamePlayer(playerId, name);
    }

    /**
     * Returns a string representation of this object.
     *
     * @return the string
     */
    @Override
    public @NotNull String toString() {
        return "RenamePlayerMove: " + playerId + " => " + name;
    }
}
