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
import freerails.model.scenario.RailroadNames;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.move.ClientMove;
import freerails.move.MoveStatus;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;

/**
 * Gives the railroad of a player another name. A player can rename only their own railroad.
 *
 * @param player the player whose railroad is renamed
 * @param name the new name, without white space around it
 */
public record RenameRailroadMove(@NotNull Player player, @NotNull String name) implements ClientMove {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates the move.
     *
     * @param player the player whose railroad is renamed
     * @param name the new name; white space around it is removed
     */
    public RenameRailroadMove {
        name = name.strip();
    }

    /**
     * @param player the player the move acts for
     * @return this move made by the supplied player
     */
    @Override
    public @NotNull RenameRailroadMove withPlayer(@NotNull Player player) {
        return new RenameRailroadMove(player, name);
    }

    /**
     * Checks the name with {@link RailroadNames#problem}.
     *
     * @param world the world whose state is used or updated
     * @return a status indicating whether the move can be applied
     */
    @NotNull
    @Override
    public MoveStatus applicable(@NotNull UnmodifiableWorld world) {
        return RailroadNames.problem(world, player, name).map(MoveStatus::fail).orElse(MoveStatus.OK);
    }

    /**
     * Applies this move to the supplied world.
     *
     * @param world the world whose state is used or updated
     */
    @Override
    public void apply(@NotNull World world) {
        world.setRailroadName(player, name);
    }
}
