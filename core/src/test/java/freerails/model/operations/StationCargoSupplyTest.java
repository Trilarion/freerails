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

package freerails.model.operations;

import freerails.model.cargo.CargoBatch;
import freerails.model.cargo.CargoBatchBundle;
import freerails.model.simulation.Time;
import freerails.model.world.TerrainTile;
import freerails.model.world.World;
import freerails.util.geometry.IntPoint2D;
import freerails.model.WorldGenerator;
import freerails.model.station.Station;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the monthly cargo calculations in {@link StationCargoSupply}.
 */
public class StationCargoSupplyTest {

    /**
     * Tests calculate amount to add behavior.
     */
    @Test
    public void testCalculateAmountToAdd() {
        int amount = StationCargoSupply.calculateAmountToAddPerMonth(12, 1);
        assertEquals(1, amount);

        assertCorrectTotalAddedOverYear(0);
        assertCorrectTotalAddedOverYear(12);
        assertCorrectTotalAddedOverYear(14);
        assertCorrectTotalAddedOverYear(140);
        assertCorrectTotalAddedOverYear(3);
    }

    /**
     * Tests that waiting cargo decays by 1/24 per month and that the station itself is left unchanged.
     */
    @Test
    public void testCargoAtStationAfterMonthDecaysWithoutChangingStation() {
        World world = WorldGenerator.defaultWorld();
        int cargoTypeId = world.getCargos().iterator().next().getId();
        IntPoint2D location = new IntPoint2D(4, 5);
        CargoBatch batch = new CargoBatch(cargoTypeId, location, Time.ZERO, 1);
        CargoBatchBundle before = new CargoBatchBundle();
        before.setAmount(batch, 48);
        Station station = new Station(1, location, "Station", before);

        CargoBatchBundle after = StationCargoSupply.calculateCargoAtStationAfterMonth(world, station);

        assertEquals(46, after.getAmount(batch));
        assertEquals(48, station.getCargoBatchBundle().getAmount(batch));
    }

    /**
     * Tests that a station demands passengers once its radius covers two city tiles, four
     * village tiles, or an equivalent mix, as the terrain types' prerequisites say.
     */
    @Test
    public void testDemandNeedsTheTerrainTypesPrerequisiteNumberOfTiles() {
        assertFalse(demandsPassengers(1, 0));
        assertTrue(demandsPassengers(2, 0));
        assertFalse(demandsPassengers(0, 3));
        assertTrue(demandsPassengers(0, 4));
        assertFalse(demandsPassengers(1, 1));
        assertTrue(demandsPassengers(1, 2));
    }

    /**
     * Tests that a single industry tile that converts a cargo makes a station demand it.
     */
    @Test
    public void testOneConvertingTileIsEnoughForDemand() {
        World world = worldWithClearArea();
        world.setTile(new IntPoint2D(9, 9), new TerrainTile(terrainId(world, "Factory")));

        Station station = calculateDepotAt(world);

        assertTrue(station.getDemandForCargo().isCargoDemanded(cargoId(world, "Coffee")));
        assertFalse(station.getDemandForCargo().isCargoDemanded(cargoId(world, "Passengers")));
    }

    /**
     * Places city and village tiles next to a depot and returns whether it demands passengers.
     */
    private static boolean demandsPassengers(int cityTiles, int villageTiles) {
        World world = worldWithClearArea();
        int city = terrainId(world, "City");
        int village = terrainId(world, "Village");
        int placed = 0;
        for (int x = 9; x <= 11; x++) {
            for (int y = 9; y <= 11; y++) {
                if (placed < cityTiles) {
                    world.setTile(new IntPoint2D(x, y), new TerrainTile(city));
                } else if (placed < cityTiles + villageTiles) {
                    world.setTile(new IntPoint2D(x, y), new TerrainTile(village));
                }
                placed++;
            }
        }
        Station station = calculateDepotAt(world);
        return station.getDemandForCargo().isCargoDemanded(cargoId(world, "Passengers"));
    }

    /**
     * Returns the default world with clear terrain around the tile (10, 10).
     */
    private static World worldWithClearArea() {
        World world = WorldGenerator.defaultWorld();
        int clear = terrainId(world, "Clear");
        for (int x = 5; x <= 15; x++) {
            for (int y = 5; y <= 15; y++) {
                world.setTile(new IntPoint2D(x, y), new TerrainTile(clear));
            }
        }
        return world;
    }

    /**
     * Calculates the supply and demand of a depot, which covers a 3x3 area, at (10, 10).
     */
    private static Station calculateDepotAt(World world) {
        int depot = world.getTrackTypes().stream().filter(type -> type.getName().equals("depot"))
                .findFirst().orElseThrow().getId();
        Station station = new Station(1, new IntPoint2D(10, 10), "Station", new CargoBatchBundle());
        return StationCargoSupply.calculateCargoSupplyRateAtStation(world, depot, station);
    }

    private static int terrainId(World world, String name) {
        return world.getTerrains().stream().filter(terrain -> terrain.getName().equals(name))
                .findFirst().orElseThrow().getId();
    }

    private static int cargoId(World world, String name) {
        return world.getCargos().stream().filter(cargo -> cargo.getName().equals(name))
                .findFirst().orElseThrow().getId();
    }

    /**
     * If, say, 14 units get added each year, some month we should add 1 and
     * others we should add 2 such that over the year exactly 14 units get
     * added.
     */
    private static void assertCorrectTotalAddedOverYear(final int unitPerYear) {
        int amountAddedThisSoFar = 0;

        for (int i = 0; i < 12; i++) {
            amountAddedThisSoFar += StationCargoSupply.calculateAmountToAddPerMonth(unitPerYear, i);
        }

        assertEquals(unitPerYear, amountAddedThisSoFar);
    }
}
