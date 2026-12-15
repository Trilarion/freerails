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
import freerails.model.world.TerrainTile;
import freerails.model.world.World;
import freerails.util.geometry.IntPoint2D;
import junit.framework.TestCase;

import java.io.IOException;
import java.util.List;
import java.util.Random;

/**
 * Tests the terrain randomization and the terrain variants of {@link ScenarioWorldInitializer}.
 */
public class ScenarioWorldInitializerTest extends TestCase {

    /**
     * Tests protected terrain is never replaced behavior.
     */
    public void testProtectedTerrainIsNeverReplaced() {
        assertEquals(8, ScenarioWorldInitializer.randomizeTerrain(8, List.of(4, 7), List.of(8, 9)));
    }

    /**
     * Tests unprotected terrain uses clear or one of the candidates behavior.
     */
    public void testUnprotectedTerrainUsesClearOrOneOfTheCandidates() {
        List<Integer> candidates = List.of(7, 8, 9);

        for (int i = 0; i < 100; i++) {
            int result = ScenarioWorldInitializer.randomizeTerrain(6, candidates, List.of(10));
            assertTrue(result == 4 || candidates.contains(result));
        }
    }

    /**
     * Tests that a tile gets every variant of its terrain type about equally often and keeps its
     * terrain type, and that cities, villages, and farms have variants.
     * @throws IOException if the scenario cannot be loaded
     */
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
