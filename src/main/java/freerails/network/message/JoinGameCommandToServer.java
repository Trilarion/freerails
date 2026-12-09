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

package freerails.network.message;

import java.io.Serial;

/**
 * Joins the server's game, the second step after logging on. Before a game starts, it puts the
 * user on the list of players of the next new game. Once a game runs, or while the host has
 * prepared a saved game, it takes an open seat. A user holds at most one seat.
 *
 * @param playerName the name of the seat to take, or {@code null} for the first open seat, or, with
 *                   no game yet, to be a player of the next new game
 */
public record JoinGameCommandToServer(String playerName) implements CommandToServer {

    @Serial
    private static final long serialVersionUID = 1L;
}
