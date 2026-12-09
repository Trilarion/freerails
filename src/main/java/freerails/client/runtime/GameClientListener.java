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

package freerails.client.runtime;

/**
 * Learns what happens to a {@link GameClient}. The methods are called on the game thread.
 */
public interface GameClientListener {

    /**
     * The client logged on to a server.
     *
     * @param host whether the local player is the host
     */
    void loggedOn(boolean host);

    /**
     * A new game began.
     *
     * @param game what the user interface needs of the game
     */
    void gameStarted(StartedGame game);

    /** It is time to read the changing facts of the game again. */
    void gameRefreshed();

    /** Tiles of the map changed. */
    void mapChanged();

    /**
     * The message at the map cursor changed.
     *
     * @param message the message, or {@code null} for none
     */
    void cursorMessage(String message);

    /**
     * The game ended for the player, who has no seat in the server's game.
     *
     * @param reason why
     */
    void gameClosed(String reason);

    /**
     * A game could not be shown, or its updates stopped.
     *
     * @param message what went wrong
     */
    void failed(String message);
}
