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

package freerails.server;

import freerails.util.serialization.SerializationUtils;
import freerails.server.storage.SavedGameStore;
import freerails.server.storage.SavedGame;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Keeps saved games in memory rather than on disk.
 */
public class InMemorySavedGameStore implements SavedGameStore {

    private final Map<String, SavedGame> savedGames = new TreeMap<>();

    /**
     * Returns the names of the saved games.
     * @return the names, in alphabetical order.
     */
    @Override
    public synchronized List<String> names() {
        return List.copyOf(savedGames.keySet());
    }

    /**
     * Saves a copy of a game, so that later changes to it do not change the saved game.
     * @param name the name of the saved game.
     * @param savedGame the saved game.
     */
    @Override
    public synchronized void save(String name, SavedGame savedGame) {
        savedGames.put(name, (SavedGame) SerializationUtils.cloneBySerialisation(savedGame));
    }

    /**
     * Loads a copy of a saved game.
     * @param name the name of the saved game.
     * @return the copy.
     */
    @Override
    public synchronized SavedGame load(String name) {
        return (SavedGame) SerializationUtils.cloneBySerialisation(savedGames.get(name));
    }
}
