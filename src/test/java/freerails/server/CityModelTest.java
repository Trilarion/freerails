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

import freerails.model.terrain.TerrainTile;
import freerails.model.terrain.city.City;
import freerails.model.terrain.city.CityGrowth;
import freerails.model.terrain.city.CityInitializer;
import freerails.model.terrain.city.CityModel;
import freerails.model.economy.Money;
import freerails.model.terrain.TerrainCategory;
import freerails.model.track.TrackCategory;
import freerails.model.track.TrackConfiguration;
import freerails.model.track.TrackPiece;
import freerails.model.track.TrackProperty;
import freerails.model.track.TrackType;
import freerails.move.GrowCitiesMove;
import freerails.util.geometry.IntPoint2D;
import freerails.model.world.World;
import freerails.model.WorldGenerator;
import junit.framework.TestCase;

import java.io.IOException;
import java.util.EnumSet;
import java.util.Set;
import java.util.TreeSet;

/**
 * Tests city tile loading and lifecycle operations.
 */
public class CityModelTest extends TestCase {

    /**
     * Tests generating a populated CityModel from cities on the map.
     */
    public void testLoadFromMap() throws IOException {
        World world = worldWithClearCity();
        CityModel cityModel = new CityModel();
        cityModel.loadFromMap(world, 1);
        assertEquals(0, cityModel.getIndustryCityTiles().size());
        assertEquals(0, cityModel.getUrbanCityTiles().size());
        assertEquals("A city is a 7*7 area", 49, cityModel.getClearTiles().size());
    }

    /**
     * Tests initialize cities adds initial urban tiles behavior.
     * @throws IOException if the test initialize cities adds initial urban tiles operation fails.
     */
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
    public void testInitialFootprintsAreInitializedWhenGrowthIsDisabled() throws IOException {
        World world = worldWithClearCity(false);

        new CityInitializer(world).initializeCities();

        CityModel cityModel = new CityModel();
        cityModel.loadFromMap(world, 1);
        assertTrue(cityModel.getUrbanCityTiles().size() >= 2);
        assertTrue(cityModel.getUrbanCityTiles().size() <= 4);
    }

    /**
     * Tests growth does not add tiles without station behavior.
     * @throws IOException if the test growth does not add tiles without station operation fails.
     */
    public void testGrowthDoesNotAddTilesWithoutStation() throws IOException {
        World world = worldWithClearCity();

        new CityGrowth(world).growCities();

        CityModel cityModel = new CityModel();
        cityModel.loadFromMap(world, 1);
        assertEquals(0, cityModel.getUrbanCityTiles().size());
        assertEquals(0, cityModel.getIndustryCityTiles().size());
        assertEquals(0, cityModel.getResourceCityTiles().size());
    }

    /**
     * Tests grow cities move does not grow when disabled behavior.
     * @throws IOException if the test grow cities move does not grow when disabled operation fails.
     */
    public void testGrowCitiesMoveDoesNotGrowWhenDisabled() throws IOException {
        World world = worldWithClearCity(false);
        IntPoint2D cityCenter = world.getCity(1).getLocation();
        TrackType stationType = new TrackType(100, "station", TrackCategory.STATION,
                EnumSet.of(TrackProperty.SINGLE), Money.ZERO, Money.ZERO, Money.ZERO,
                EnumSet.allOf(TerrainCategory.class), Set.of("00000001"));
        world.setTile(cityCenter, new TerrainTile(0,
                new TrackPiece(TrackConfiguration.getFlatInstance("00000001"), stationType, 0)));

        CityModel cityModel = new CityModel();
        cityModel.loadFromMap(world, 1);
        assertEquals(1, cityModel.getStations());

        new GrowCitiesMove().apply(world);

        cityModel.loadFromMap(world, 1);
        assertEquals(0, cityModel.getUrbanCityTiles().size());
        assertEquals(0, cityModel.getIndustryCityTiles().size());
        assertEquals(0, cityModel.getResourceCityTiles().size());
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
        City city = new City(1,"New York", new IntPoint2D(5, 5));
        TreeSet<City> cities = new TreeSet<>();
        cities.add(city);
        World template = WorldGenerator.testWorld(true, cities);
        World world = new World.Builder()
                .setRules(template.getRules())
                .setTrackTypes(new TreeSet<>(template.getTrackTypes()))
                .setTerrainTypes(new TreeSet<>(template.getTerrains()))
                .setCargos(new TreeSet<>(template.getCargos()))
                .setCities(cities)
                .setMapSize(template.getMapSize())
                .setCityGrowthEnabled(cityGrowthEnabled)
                .build();
        IntPoint2D mapSize = world.getMapSize();

        TerrainTile tile = new TerrainTile(0);
        for (int x = 0; x < mapSize.x(); x++) {
            for (int y = 0; y < mapSize.y(); y++) {
                world.setTile(new IntPoint2D(x, y), tile);
            }
        }
        return world;
    }

}