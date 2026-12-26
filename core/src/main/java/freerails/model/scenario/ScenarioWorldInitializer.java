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

package freerails.model.scenario;

import freerails.model.world.TerrainTile;
import freerails.model.world.World;
import freerails.util.geometry.IntArray2D;
import freerails.util.geometry.IntPoint2D;
import freerails.model.citygrowth.CityInitializer;
import freerails.model.player.Player;

import java.util.List;
import java.util.Random;

/** Builds a game world from scenario configuration. */
public final class ScenarioWorldInitializer {

    private ScenarioWorldInitializer() {
    }

    /**
     * Creates the world of a new game from a scenario, with a player for each name. The players
     * get the ids 0, 1, ... in the order of the names, random railroad names of the scenario, and the
     * starting finances of new players.
     *
     * @param scenario the scenario configuration
     * @param playerNames the names of the players, in the order of their ids
     * @return the initialized world
     * @throws IllegalArgumentException if two names differ at most in case
     */
    public static World createWorld(ScenarioData scenario, List<String> playerNames) {
        World world = createWorld(scenario);
        Random random = new Random();
        for (int id = 0; id < playerNames.size(); id++) {
            String name = playerNames.get(id);
            if (PlayerSetup.hasSimilarPlayer(world, name)) {
                throw new IllegalArgumentException("There is already a player named like " + name + ".");
            }
            PlayerSetup.addPlayer(world, new Player(id, name), random);
        }
        return world;
    }

    /**
     * Creates and initializes a world from scenario definitions and terrain. The terrain stays as the
     * scenario has it; only the towns, industries, and resources around the cities are random.
     *
     * @param scenario the scenario configuration
     * @return the initialized world
     */
    public static World createWorld(ScenarioData scenario) {
        IntArray2D map = scenario.terrainMap();
        World world = scenario.toWorldBuilder().build();

        for (int x = 0; x < map.getWidth(); x++) {
            for (int y = 0; y < map.getHeight(); y++) {
                world.setTile(new IntPoint2D(x, y), new TerrainTile(map.get(x, y)));
            }
        }

        new CityInitializer(world).initializeCities();
        chooseVariants(world, new Random());
        return world;
    }

    /**
     * Gives every tile a random variant of its terrain type, each with the same probability.
     *
     * @param world the world whose tiles are changed
     * @param random the source of the random choices
     */
    static void chooseVariants(World world, Random random) {
        IntPoint2D size = world.getMapSize();
        for (int x = 0; x < size.x(); x++) {
            for (int y = 0; y < size.y(); y++) {
                IntPoint2D location = new IntPoint2D(x, y);
                TerrainTile tile = world.getTile(location);
                int variant = world.getTerrain(tile.terrainTypeId()).chooseVariant(random);
                if (variant != tile.variant()) {
                    world.setTile(location, tile.withVariant(variant));
                }
            }
        }
    }
}
