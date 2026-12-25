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

import freerails.model.terrain.Terrain;
import freerails.model.terrain.TerrainAtLocation;
import freerails.model.terrain.TerrainCategory;
import freerails.model.world.TerrainTile;
import freerails.model.world.World;
import freerails.util.geometry.IntArray2D;
import freerails.util.geometry.IntPoint2D;
import freerails.model.citygrowth.CityInitializer;
import freerails.model.player.Player;

import java.util.ArrayList;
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
     * Creates and initializes a world from scenario definitions and terrain.
     *
     * @param scenario the scenario configuration
     * @return the initialized world
     */
    public static World createWorld(ScenarioData scenario) {
        IntArray2D map = scenario.terrainMap();
        World world = scenario.toWorldBuilder().build();

        List<Integer> countryTypes = new ArrayList<>();
        List<Integer> nonCountryTypes = new ArrayList<>();
        for (Terrain terrainType : world.getTerrains()) {
            if (terrainType.getCategory() == TerrainCategory.COUNTRY
                    && !terrainType.getName().equals("Clear")) {
                countryTypes.add(terrainType.getId());
            }
            if (terrainType.getCategory() == TerrainCategory.OCEAN
                    || terrainType.getCategory() == TerrainCategory.RIVER
                    || terrainType.getCategory() == TerrainCategory.HILL) {
                nonCountryTypes.add(terrainType.getId());
            }
        }

        List<TerrainAtLocation> locations = new ArrayList<>();
        for (int x = 0; x < map.getWidth(); x++) {
            for (int y = 0; y < map.getHeight(); y++) {
                int type = map.get(x, y);
                TerrainTile tile = new TerrainTile(
                        randomizeTerrain(type, countryTypes, nonCountryTypes));
                IntPoint2D location = new IntPoint2D(x, y);
                if (countryTypes.contains(tile.terrainTypeId())) {
                    locations.add(new TerrainAtLocation(location, tile.terrainTypeId()));
                }
                world.setTile(location, tile);
            }
        }

        for (TerrainAtLocation terrainAtLocation : locations) {
            TerrainTile tile = new TerrainTile(terrainAtLocation.terrainType());
            IntPoint2D location = terrainAtLocation.location();
            int radius = 3;
            IntPoint2D offset = new IntPoint2D(radius, radius);
            if (world.boundsContain(IntPoint2D.subtract(location, offset))
                    && world.boundsContain(IntPoint2D.add(location, offset))) {
                for (int x = location.x() - radius; x < location.x() + radius; x++) {
                    for (int y = location.y() - radius; y < location.y() + radius; y++) {
                        if (Math.random() > 0.75) {
                            IntPoint2D point = new IntPoint2D(x, y);
                            if (!nonCountryTypes.contains(world.getTile(point).terrainTypeId())) {
                                world.setTile(point, tile);
                            }
                        }
                    }
                }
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

    /**
     * Randomly select a terrain type for a terrain tile.
     * <p>
     * Terrain Types are: 0) City (Urban) 1) Refinery (Industry) 2) Village
     * (Urban) 3) Factory (Industry) 4) Clear (Country) 5) Farm (Country) 6)
     * Desert (Country) 7) Ocean (Ocean) 8) Harbour (Ocean) 9) Stock-Yard
     * (Industry) 10) Food_Proc._Plant (Industry) 11) Cattle_Ranch
     * (Resource) 12) Grain_Elevator (Resource) 13) Oil_Well (Resource) 14)
     * Lumber_Mill (Resource) 15) Sugar_Plant. (Resource) 16) River (River)
     * 17) Landing (River) 18) Terminal (Special) 19) Jungle (Country) 20)
     * Hills (Hill) 21) Foothills (Hill) 22) Mountain (Hill)
     *
     * @param type current terrain type identifier
     * @param terrainTypes candidate terrain identifiers to choose from
     * @param non_terrainTypes identifiers that must not be overwritten
     * @return the original type when protected; otherwise usually clear terrain
     *         (identifier {@code 4}), or a randomly selected candidate
     */
    static int randomizeTerrain(int type, List<Integer> terrainTypes, List<Integer> non_terrainTypes) {
        double value;
        double divide = 1.0 / terrainTypes.size();

        // allow any terrain type to be drawn over except those listed in non_terrainTypes
        if (!non_terrainTypes.contains(type)) {
            double CLEAR_PERCENTAGE = 0.98;
            if (Math.random() < CLEAR_PERCENTAGE) {
                // make the tile Clear
                return 4;
            }
            value = Math.random();

            /*
             * at the moment, this logic produces a balanced and even
             * distribution of the different country tiles (currently 3).
             * somehow it would be better to have the actual proportions of
             * Farms, Jungle and Desert etc vary. dunno how.
             */
            for (int i = 0; i < terrainTypes.size(); i++) {
                if (value > i * divide && value <= (i + 1) * divide) {
                    return terrainTypes.get(i);
                }
            }
        }

        return type;
    }
}
