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
import java.io.Serializable;

/**
 * Tells the host the server's statistics, which it asked for with a
 * {@link RequestServerStatsCommandToServer}.
 *
 * @param stats the statistics
 */
public record SetServerStatsCommandToClient(Stats stats) implements CommandToClient {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * The statistics of a server.
     *
     * @param uptimeMillis how long the server has been running, in milliseconds
     * @param users the number of logged-on users
     * @param openConnections the number of open connections
     * @param gameRunning whether a game is in progress
     * @param players the number of seats of the running game
     * @param heldSeats the number of seats held by a connected user
     * @param reservedSeats the number of seats reserved for a user who is not connected
     * @param openSeats the number of open seats
     * @param computerSeats the number of seats whose player the computer controls
     * @param waitingUsers the number of logged-on users who are not in the game
     * @param gameTicks the game clock's ticks, or -1 without a game
     * @param usedMemoryBytes the Java heap in use in the process the server runs in, including garbage
     *                        not collected yet; if the server runs inside the desktop application,
     *                        this includes the client
     * @param maxMemoryBytes the largest size the Java heap of that process may grow to
     */
    public record Stats(long uptimeMillis, int users, int openConnections, boolean gameRunning, int players,
                        int heldSeats, int reservedSeats, int openSeats, int computerSeats, int waitingUsers,
                        long gameTicks, long usedMemoryBytes, long maxMemoryBytes) implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;
    }
}
