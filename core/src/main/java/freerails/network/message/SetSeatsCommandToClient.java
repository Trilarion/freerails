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
 * Tells a client the seats it can see: who will play the next new game, the seats of the saved game
 * the host prepared, or the seats of the running game, and who holds them.
 *
 * @param phase which seats these are
 * @param savedGame the name of the prepared saved game, or {@code null} for the other phases
 * @param seats the seats; of the roster, the users who joined, in the order they joined; otherwise
 *              ordered by player id
 */
public record SetSeatsCommandToClient(Phase phase, String savedGame, List<Seat> seats) implements CommandToClient {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates a command with an unmodifiable copy of the seats.
     *
     * @param phase which seats these are
     * @param savedGame the name of the prepared saved game, or {@code null}
     * @param seats the seats
     * @throws NullPointerException if the phase or the list or one of its seats is null
     */
    public SetSeatsCommandToClient {
        Objects.requireNonNull(phase, "phase");
        seats = List.copyOf(seats);
    }

    /** Which seats a {@link SetSeatsCommandToClient} lists. */
    public enum Phase {
        /** No game is prepared or running: the users who want to play the next new game. */
        ROSTER,
        /** The host prepared a saved game, whose seats the users take before it is loaded. */
        PREPARED,
        /** The game in progress. */
        RUNNING
    }

    /** Who has a seat. */
    public enum State {
        /** Nobody has the seat; a user may take it. */
        OPEN,
        /** A connected user holds the seat. */
        HELD,
        /** A user who is not connected has reserved the seat, which only that user or the host
         * can free. */
        RESERVED,
        /** The computer controls the player; no user can take the seat. */
        COMPUTER
    }

    /**
     * A seat: a player of the game and who holds it.
     *
     * @param playerName the name of the player in the game
     * @param holder the name of the user who holds or has reserved the seat, or {@code null} if it
     *               is open or the computer's, or the server does not know the name
     * @param state who has the seat
     */
    public record Seat(String playerName, String holder, State state) implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        /**
         * Creates a seat.
         *
         * @param playerName the name of the player in the game
         * @param holder the name of the user who holds or has reserved the seat, or {@code null}
         * @param state who has the seat
         * @throws NullPointerException if the player name or the state is null
         */
        public Seat {
            Objects.requireNonNull(playerName, "playerName");
            Objects.requireNonNull(state, "state");
        }

        /**
         * Returns whether a user may take the seat.
         *
         * @return whether it is open
         */
        public boolean isOpen() {
            return state == State.OPEN;
        }
    }
}
