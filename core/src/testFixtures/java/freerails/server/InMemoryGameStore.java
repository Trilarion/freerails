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

import freerails.io.scenario.ClasspathScenarioSource;
import freerails.model.world.World;
import freerails.server.storage.GameData;
import freerails.server.storage.GameEntry;
import freerails.server.storage.GameStore;
import freerails.util.serialization.SerializationUtils;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Supplies the bundled scenarios and keeps saved games in memory rather than on disk.
 */
public class InMemoryGameStore implements GameStore {

    private final ClasspathScenarioSource scenarios = new ClasspathScenarioSource();
    private final Map<String, GameData> savedGames = new TreeMap<>();

    /**
     * Returns the names of the saved games.
     * @return the names, in alphabetical order.
     */
    public synchronized List<String> savedNames() {
        return List.copyOf(savedGames.keySet());
    }

    /**
     * Returns the scenarios and saved games.
     * @return the entries.
     */
    @Override
    public synchronized List<GameEntry> list() {
        List<GameEntry> entries = new ArrayList<>();
        scenarios.names().forEach(name -> entries.add(new GameEntry(name, false)));
        savedNames().forEach(name -> entries.add(new GameEntry(name, true)));
        return entries;
    }

    /**
     * Saves a copy of a game, so that later changes to it do not change the saved game.
     * @param name the name of the saved game.
     * @param game the game.
     */
    @Override
    public synchronized void save(String name, GameData game) {
        savedGames.put(name, copy(game));
    }

    /**
     * Loads a scenario or a copy of a saved game.
     * @param name the name of the scenario or saved game.
     * @return the game.
     * @throws IOException if there is no such game.
     */
    @Override
    public synchronized GameData load(String name) throws IOException {
        GameData saved = savedGames.get(name);
        return saved == null ? GameData.ofScenario(scenarios.load(name)) : copy(saved);
    }

    private static GameData copy(GameData game) {
        return GameData.ofGame((World) SerializationUtils.cloneBySerialisation(game.world()), game.accounts());
    }
}
