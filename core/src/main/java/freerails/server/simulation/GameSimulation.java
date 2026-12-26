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

package freerails.server.simulation;

import freerails.model.world.UnmodifiableWorld;
import freerails.move.MoveReceiver;

/**
 * Advances a running game: decides which moves the server makes and when. A simulation never
 * changes the world itself; the server owns the world and applies the moves the simulation
 * proposes.
 */
public interface GameSimulation {

    /**
     * Advances the game by the ticks that are due. The move receiver checks and applies each move
     * before it returns, so the simulation sees the effect of a move in the world right away.
     *
     * @param world the world of the running game
     * @param moveReceiver checks and applies the moves the simulation makes
     * @param messageReceiver receives messages for single players
     */
    void update(UnmodifiableWorld world, MoveReceiver moveReceiver, PlayerMessageReceiver messageReceiver);

    /**
     * Starts the timing afresh, for a new or loaded game, so that the time before it does not
     * count as ticks that are due.
     */
    void restart();

    /**
     * Returns how far the game was behind its schedule when the last update began. Up to the
     * interval between two updates is normal; more means that the server cannot keep up.
     *
     * @return the time in milliseconds, 0 for a paused game or a simulation without a schedule
     */
    default long behindMillis() {
        return 0;
    }

}
