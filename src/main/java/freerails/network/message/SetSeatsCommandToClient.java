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
import java.util.List;
import java.util.Objects;

/**
 * Tells a client the seats of the saved game the host prepared and who claimed them, or that no
 * saved game is prepared.
 *
 * @param savedGame the name of the prepared saved game, or {@code null} if none is prepared
 * @param seats the seats, ordered by player id; empty if no saved game is prepared
 */
public record SetSeatsCommandToClient(String savedGame, List<Seat> seats) implements CommandToClient {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates a command with an unmodifiable copy of the seats.
     *
     * @param savedGame the name of the prepared saved game, or {@code null} if none is prepared
     * @param seats the seats, ordered by player id
     * @throws NullPointerException if the list or one of its seats is null
     */
    public SetSeatsCommandToClient {
        seats = List.copyOf(seats);
    }

    /**
     * Returns a command that says that no saved game is prepared.
     *
     * @return the command
     */
    public static SetSeatsCommandToClient none() {
        return new SetSeatsCommandToClient(null, List.of());
    }

    /**
     * A seat: a player of the saved game and the user who claimed it.
     *
     * @param playerName the name of the player in the saved game
     * @param holder the name of the user who claimed the seat, or {@code null} if it is free
     */
    public record Seat(String playerName, String holder) implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        /**
         * Creates a seat.
         *
         * @param playerName the name of the player in the saved game
         * @param holder the name of the user who claimed the seat, or {@code null} if it is free
         * @throws NullPointerException if the player name is null
         */
        public Seat {
            Objects.requireNonNull(playerName, "playerName");
        }
    }
}
