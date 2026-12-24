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

import freerails.model.scenario.ScenarioData;
import freerails.model.world.World;

import java.util.List;
import java.util.Objects;

/**
 * A scenario or a saved game. Both have the definitions and the terrain of a scenario; a saved game
 * also has the state of the game, which is the whole world, and the accounts of its players.
 *
 * @param scenario the definitions, terrain, and settings
 * @param world the world of a saved game, or {@code null} for a scenario without game state
 * @param accounts the accounts of the players, where the list index is the player id
 */
public record GameData(ScenarioData scenario, World world, List<PlayerAccount> accounts) {

    /**
     * Validates that there is exactly one account per player and that the usernames match the player names.
     */
    public GameData {
        Objects.requireNonNull(scenario, "scenario");
        accounts = List.copyOf(Objects.requireNonNull(accounts, "accounts"));
        int players = world == null ? 0 : world.getPlayers().size();
        if (accounts.size() != players) {
            throw new IllegalArgumentException("Expected " + players + " accounts but got " + accounts.size());
        }
        for (int i = 0; i < accounts.size(); i++) {
            String playerName = world.getPlayer(i).getName();
            String username = accounts.get(i).username();
            if (!playerName.equals(username)) {
                throw new IllegalArgumentException("Account " + i + " is for " + username
                        + " but the player is " + playerName);
            }
        }
    }

    /**
     * Creates the data of a scenario without game state.
     *
     * @param scenario the scenario
     * @return the game data
     */
    public static GameData ofScenario(ScenarioData scenario) {
        return new GameData(scenario, null, List.of());
    }

    /**
     * Creates the data of a game in progress.
     *
     * @param world the world of the game
     * @param accounts the accounts of its players, ordered by player id
     * @return the game data
     */
    public static GameData ofGame(World world, List<PlayerAccount> accounts) {
        return new GameData(ScenarioData.fromWorld(world), world, accounts);
    }

    /**
     * Returns whether this is a saved game, which can be continued, and not only a scenario.
     *
     * @return true if there is game state
     */
    public boolean hasState() {
        return world != null;
    }
}
