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

import java.io.IOException;
import java.util.List;

/**
 * Lists, loads, and saves the games of the server: scenarios and saved games, which differ only in
 * whether they have game state ({@link GameData}). Names are unique among all of them.
 */
public interface GameStore {

    /**
     * Returns the scenarios and saved games available to start or load.
     *
     * @return the entries, in the order they are shown
     */
    List<GameEntry> list();

    /**
     * Loads the scenario or saved game with a name.
     *
     * @param name the name
     * @return the loaded game, which the caller may change
     * @throws IOException if there is no such game or it cannot be read
     */
    GameData load(String name) throws IOException;

    /**
     * Saves a game under a name, replacing a saved game of the same name.
     *
     * @param name the name of the saved game
     * @param game the game to save
     * @throws IOException if the game cannot be written, or the name belongs to a scenario that
     * cannot be replaced
     */
    void save(String name, GameData game) throws IOException;
}
