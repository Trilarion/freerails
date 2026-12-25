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

package freerails.server.storage;

import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * A seat of a game as a saved game keeps it: the name of the player, whether the computer controls
 * it, and, if a user holds the seat, the hash of that user's token. The user who presents the token at log-on holds the seat again
 * when the game is loaded. Saved games of earlier versions kept a password here; it is ignored
 * and the seat is open.
 *
 * @param username the player's name, as in the world
 * @param tokenHash the hash of the token of the user who holds the seat, or {@code null} if it is open
 *                  or the computer's
 * @param computer whether the computer controls the player, so that no user can take the seat
 */
public record PlayerAccount(String username, String tokenHash, boolean computer) {

    /**
     * Creates the seat of a player.
     *
     * @param username the player's name
     * @param tokenHash the hash of the token of the user who holds the seat, or {@code null}
     * @param computer whether the computer controls the player
     * @throws NullPointerException if the username is null
     * @throws IllegalArgumentException if both a user and the computer have the seat
     */
    public PlayerAccount {
        Objects.requireNonNull(username, "username");
        if (computer && tokenHash != null) {
            throw new IllegalArgumentException("A user cannot hold the seat of the computer player " + username + '.');
        }
    }

    /**
     * Creates the seat of a player whom the computer does not control.
     *
     * @param username the player's name
     * @param tokenHash the hash of the token of the user who holds the seat, or {@code null}
     */
    public PlayerAccount(String username, String tokenHash) {
        this(username, tokenHash, false);
    }

    /**
     * Creates an open seat.
     *
     * @param username the player's name
     */
    public PlayerAccount(String username) {
        this(username, null, false);
    }

    /**
     * Returns the username without including the token hash.
     *
     * @return the username
     */
    @Override
    public @NotNull String toString() {
        return username;
    }
}
