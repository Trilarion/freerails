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
 * Keeps saved games under a name: lists, saves, and loads them for the server. Names are
 * plain game names chosen by the players; how a store represents them, for example as file
 * names with a suffix, is its own concern.
 */
public interface SavedGameStore {

    /**
     * Returns the names of the saved games available to load.
     *
     * @return the saved-game names
     */
    List<String> names();

    /**
     * Saves a game under a name, replacing a saved game of the same name.
     *
     * @param name the name of the saved game
     * @param savedGame the world and player accounts to save
     * @throws IOException if the operation cannot complete because of an input/output error
     */
    void save(String name, SavedGame savedGame) throws IOException;

    /**
     * Loads the saved game with a name.
     *
     * @param name the name of the saved game
     * @return the loaded world and player accounts
     * @throws IOException if the operation cannot complete because of an input/output error
     */
    SavedGame load(String name) throws IOException;
}
