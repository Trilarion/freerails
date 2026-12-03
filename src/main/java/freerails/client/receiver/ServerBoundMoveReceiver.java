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

package freerails.client.receiver;

import freerails.move.MoveGenerator;
import freerails.move.Move;
import freerails.move.MoveReceiver;
import freerails.move.MoveStatus;

/**
 * Takes the moves and move generators a client proposes and passes them on to
 * the server, which has not checked them yet. The client pre-commits them on
 * its own world so the player sees the effect at once. Moves cannot be undone:
 * if the server rejects one, the client replaces its world with the server's.
 */
public interface ServerBoundMoveReceiver extends MoveReceiver {

    /**
     * Checks whether a move is applicable to the client's world, without
     * applying or sending it.
     *
     * @param move the move to check
     * @return whether the move is applicable
     */
    MoveStatus applicable(Move move);

    /**
     * Pre-commits the move that the generator produces from the client's world
     * and sends the generator, not the move, to the server, which runs it
     * against its own world. Use this for player actions whose effects or costs
     * the server must work out.
     *
     * @param moveGenerator the generator of the proposed move
     * @return whether the generated move was applicable to the client's world
     */
    MoveStatus processMoveGenerator(MoveGenerator moveGenerator);
}
