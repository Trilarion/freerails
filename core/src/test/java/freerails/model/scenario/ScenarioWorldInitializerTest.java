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

import freerails.io.scenario.ClasspathScenarioSource;
import freerails.model.terrain.Terrain;
import freerails.model.terrain.TerrainCategory;
import freerails.model.world.TerrainTile;
import freerails.model.world.World;
import freerails.util.geometry.IntPoint2D;
import org.junit.jupiter.api.Test;


import java.io.IOException;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the terrain and the terrain variants of the new worlds of {@link ScenarioWorldInitializer}.
 */
public class ScenarioWorldInitializerTest {

    /**
     * Tests that a new world has the terrain of the scenario, except where a city got its tiles.
     * @throws IOException if a scenario cannot be loaded
     */
    @Test
    public void testKeepsTheTerrainOfTheScenario() throws IOException {
        for (String name : List.of("South America", "Small South America")) {
            ScenarioData scenario = new ClasspathScenarioSource().load(name);
            World world = ScenarioWorldInitializer.createWorld(scenario);
            int changed = 0;
            for (int x = 0; x < scenario.terrainMap().getWidth(); x++) {
                for (int y = 0; y < scenario.terrainMap().getHeight(); y++) {
                    IntPoint2D location = new IntPoint2D(x, y);
                    int terrain = world.getTile(location).terrainTypeId();
                    if (terrain == scenario.terrainMap().get(x, y)) {
                        continue;
                    }
                    changed++;
                    assertTrue(scenario.cities().stream().anyMatch(city ->
                            Math.abs(city.getLocation().x() - location.x()) <= 3
                                    && Math.abs(city.getLocation().y() - location.y()) <= 3),
                            location + " belongs to a city");
                    assertTrue(Set.of(TerrainCategory.URBAN, TerrainCategory.INDUSTRY,
                            TerrainCategory.RESOURCE).contains(world.getTerrain(terrain).getCategory()),
                            location + " was built on");
                }
            }
            assertTrue(changed > 0, "The cities got tiles.");
        }
    }

    /**
     * Tests that a tile gets every variant of its terrain type about equally often and keeps its
     * terrain type, and that cities, villages, and farms have variants.
     * @throws IOException if the scenario cannot be loaded
     */
    @Test
    public void testVariantsAreEquallyProbable() throws IOException {
        World world = ScenarioWorldInitializer.createWorld(new ClasspathScenarioSource().load("Small South America"));
        for (String name : List.of("City", "Village", "Farm")) {
            Terrain terrain = world.getTerrains().stream()
                    .filter(candidate -> candidate.getName().equals(name)).findFirst().orElseThrow();
            assertEquals(3, terrain.getVariants());
            IntPoint2D size = world.getMapSize();
            for (int x = 0; x < size.x(); x++) {
                for (int y = 0; y < size.y(); y++) {
                    world.setTile(new IntPoint2D(x, y), new TerrainTile(terrain.getId()));
                }
            }

            ScenarioWorldInitializer.chooseVariants(world, new Random(1));

            int[] counts = new int[3];
            for (int x = 0; x < size.x(); x++) {
                for (int y = 0; y < size.y(); y++) {
                    TerrainTile tile = world.getTile(new IntPoint2D(x, y));
                    assertEquals(terrain.getId(), tile.terrainTypeId());
                    counts[tile.variant()]++;
                }
            }
            double expected = size.x() * size.y() / 3.0;
            for (int count : counts) {
                assertEquals(expected, count, expected * 0.1);
            }
        }
    }

    /**
     * Tests that the tiles of a new world have only variants their terrain type has, and that
     * some have another than the first.
     * @throws IOException if the scenario cannot be loaded
     */
    @Test
    public void testNewWorldUsesVariants() throws IOException {
        World world = ScenarioWorldInitializer.createWorld(new ClasspathScenarioSource().load("Small South America"));
        IntPoint2D size = world.getMapSize();
        boolean used = false;
        for (int x = 0; x < size.x(); x++) {
            for (int y = 0; y < size.y(); y++) {
                TerrainTile tile = world.getTile(new IntPoint2D(x, y));
                assertTrue(tile.variant() < world.getTerrain(tile.terrainTypeId()).getVariants());
                used |= tile.variant() > 0;
            }
        }
        assertTrue(used);
    }
}
