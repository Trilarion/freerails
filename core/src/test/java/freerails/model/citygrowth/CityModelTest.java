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

package freerails.model.citygrowth;

import freerails.model.world.TerrainTile;
import freerails.model.city.City;
import freerails.model.economy.Money;
import freerails.model.terrain.Terrain;
import freerails.model.terrain.TerrainCategory;
import freerails.model.track.TrackCategory;
import freerails.model.track.TrackConfiguration;
import freerails.model.track.TrackPiece;
import freerails.model.track.TrackProperty;
import freerails.model.track.TrackType;
import freerails.util.geometry.IntPoint2D;
import freerails.model.world.World;
import org.junit.jupiter.api.Test;


import java.io.IOException;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests city tile loading and lifecycle operations.
 */
public class CityModelTest {

    /**
     * Tests generating a populated CityModel from cities on the map.
     */
    @Test
    public void testLoadFromMap() throws IOException {
        World world = worldWithClearCity();
        CityModel cityModel = new CityModel();
        cityModel.loadFromMap(world, 1);
        assertEquals(0, cityModel.getIndustryCityTiles().size());
        assertEquals(0, cityModel.getUrbanCityTiles().size());
        assertEquals(49, cityModel.getClearTiles().size(), "A city is a 7*7 area");
    }

    /**
     * Tests initialize cities adds initial urban tiles behavior.
     * @throws IOException if the test initialize cities adds initial urban tiles operation fails.
     */
    @Test
    public void testInitializeCitiesAddsInitialUrbanTiles() throws IOException {
        World world = worldWithClearCity();

        new CityInitializer(world).initializeCities();

        CityModel cityModel = new CityModel();
        cityModel.loadFromMap(world, 1);
        assertTrue(cityModel.getUrbanCityTiles().size() >= 2);
        assertTrue(cityModel.getUrbanCityTiles().size() <= 4);
    }

    /**
     * Tests initial footprints are initialized when growth is disabled behavior.
     * @throws IOException if the test initial footprints are initialized when growth is disabled operation fails.
     */
    @Test
    public void testInitialFootprintsAreInitializedWhenGrowthIsDisabled() throws IOException {
        World world = worldWithClearCity(false);

        new CityInitializer(world).initializeCities();

        CityModel cityModel = new CityModel();
        cityModel.loadFromMap(world, 1);
        assertTrue(cityModel.getUrbanCityTiles().size() >= 2);
        assertTrue(cityModel.getUrbanCityTiles().size() <= 4);
    }

    /**
     * Tests that a city without a station does not grow.
     * @throws IOException if the test world cannot be created.
     */
    @Test
    public void testGrowthDoesNotAddTilesWithoutStation() throws IOException {
        World world = worldWithClearCity();

        for (int seed = 0; seed < 20; seed++) {
            assertTrue(new CityGrowth(world, new Random(seed)).plan().isEmpty());
        }
    }

    /**
     * Tests that planning the growth does not change the world and that the same seed gives the
     * same plan.
     * @throws IOException if the test world cannot be created.
     */
    @Test
    public void testPlanIsDeterministicAndDoesNotChangeTheWorld() throws IOException {
        World world = worldWithClearCity();
        CityGrowthTestWorlds.addStation(world, world.getCity(1).getLocation());
        Map<IntPoint2D, TerrainTile> before = tiles(world);

        boolean grown = false;
        for (int seed = 0; seed < 20; seed++) {
            Map<IntPoint2D, Integer> plan = new CityGrowth(world, new Random(seed)).plan();
            assertEquals(plan, new CityGrowth(world, new Random(seed)).plan());
            assertTrue(plan.size() <= 1);
            grown |= !plan.isEmpty();
        }
        assertTrue(grown, "A city with a station grows with some seed");
        assertEquals(before, tiles(world));
    }

    /**
     * Tests that growth only picks clear tiles whose track may stay on the new terrain.
     * @throws IOException if the test world cannot be created.
     */
    @Test
    public void testPlanKeepsTrackOnSuitableTerrain() throws IOException {
        World world = worldWithClearCity();
        IntPoint2D center = world.getCity(1).getLocation();
        coverWithCountryOnlyTrack(world);
        CityGrowthTestWorlds.addStation(world, center);

        for (int seed = 0; seed < 50; seed++) {
            Map<IntPoint2D, Integer> plan = new CityGrowth(world, new Random(seed)).plan();
            assertTrue(plan.isEmpty() || plan.keySet().equals(Set.of(center)));
        }
    }

    /**
     * Tests that cities with overlapping areas never plan the same tile.
     * @throws IOException if the test world cannot be created.
     */
    @Test
    public void testOverlappingCitiesDoNotPlanTheSameTile() throws IOException {
        City first = new City(1, "New York", new IntPoint2D(5, 5));
        City second = new City(2, "Boston", new IntPoint2D(6, 5));
        World world = CityGrowthTestWorlds.worldWithClearCities(true, first, second);
        IntPoint2D shared = first.getLocation();
        coverWithCountryOnlyTrack(world);
        CityGrowthTestWorlds.addStation(world, shared);

        for (int seed = 0; seed < 50; seed++) {
            Map<IntPoint2D, Integer> plan = new CityGrowth(world, new Random(seed)).plan();
            assertTrue(plan.isEmpty() || plan.keySet().equals(Set.of(shared)));
        }
        // The second city sees the tile the first one planned as no longer clear.
        int urbanId = terrainIdOf(world, TerrainCategory.URBAN);
        CityModel cityModel = new CityModel();
        cityModel.loadFromMap(world, 2, Map.of(shared, urbanId));
        assertFalse(cityModel.getClearTiles().contains(shared));
        assertEquals(urbanId, (int) cityModel.getUrbanCityTiles().get(shared));
    }

    /**
     * Returns all tiles of the world by location.
     * @param world the world to read.
     * @return the tiles by location.
     */
    private static Map<IntPoint2D, TerrainTile> tiles(World world) {
        Map<IntPoint2D, TerrainTile> tiles = new HashMap<>();
        IntPoint2D mapSize = world.getMapSize();
        for (int x = 0; x < mapSize.x(); x++) {
            for (int y = 0; y < mapSize.y(); y++) {
                IntPoint2D location = new IntPoint2D(x, y);
                tiles.put(location, world.getTile(location));
            }
        }
        return tiles;
    }

    /**
     * Returns the identifier of a terrain type of the category.
     * @param world the world whose terrain types are searched.
     * @param category the terrain category.
     * @return the identifier of the first terrain type of the category.
     */
    private static int terrainIdOf(World world, TerrainCategory category) {
        for (Terrain terrain : world.getTerrains()) {
            if (terrain.getCategory() == category) {
                return terrain.getId();
            }
        }
        throw new IllegalStateException("No terrain of category " + category);
    }

    /**
     * Puts track that may only lie on country terrain on every tile of the map.
     * @param world the world to change.
     */
    private static void coverWithCountryOnlyTrack(World world) {
        TrackType countryOnly = new TrackType(101, "country track", TrackCategory.TRACK,
                EnumSet.of(TrackProperty.SINGLE), Money.ZERO, Money.ZERO, Money.ZERO,
                EnumSet.of(TerrainCategory.COUNTRY), Set.of("00000001"));
        TrackPiece trackPiece = new TrackPiece(TrackConfiguration.getFlatInstance("00000001"), countryOnly, 0);
        IntPoint2D mapSize = world.getMapSize();
        for (int x = 0; x < mapSize.x(); x++) {
            for (int y = 0; y < mapSize.y(); y++) {
                IntPoint2D location = new IntPoint2D(x, y);
                world.setTile(location, new TerrainTile(world.getTile(location).terrainTypeId(), trackPiece));
            }
        }
    }

    /**
     * Performs world with clear city.
     * @return the result of world with clear city.
     * @throws IOException if the world with clear city operation fails.
     */
    private World worldWithClearCity() throws IOException {
        return worldWithClearCity(true);
    }

    /**
     * Performs world with clear city.
     * @param cityGrowthEnabled the city growth enabled to use in the test.
     * @return the result of world with clear city.
     * @throws IOException if the world with clear city operation fails.
     */
    private World worldWithClearCity(boolean cityGrowthEnabled) throws IOException {
        return CityGrowthTestWorlds.worldWithClearCities(cityGrowthEnabled, new City(1, "New York", new IntPoint2D(5, 5)));
    }


}