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

import freerails.model.WorldGenerator;
import freerails.model.cargo.CargoBatch;
import freerails.model.economy.Money;
import freerails.model.economy.transaction.CargoDeliveryTransaction;
import freerails.model.simulation.Time;
import freerails.model.world.World;
import freerails.util.geometry.IntPoint2D;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Test for {@link StationRevenue}.
 */
public class StationRevenueTest {

    private World world;

    /**
     * Initializes the fixture before each test.
     *
     * @throws Exception if the set up operation fails
     */
    @BeforeEach
    protected void setUp() throws Exception {
        world = WorldGenerator.defaultWorld();
        world.addPlayer(WorldGenerator.TEST_PLAYER);
    }

    /**
     * Without deliveries no station has revenue.
     */
    @Test
    public void testNoDeliveries() {
        assertTrue(StationRevenue.thisYear(world, WorldGenerator.TEST_PLAYER).isEmpty());
    }

    /**
     * Deliveries of this year are added up at both ends; those of earlier years are left out.
     */
    @Test
    public void testAddsUpThisYearsDeliveriesAtBothEnds() {
        deliver(new Money(100), 1, 0, world.getClock().getCurrentTime());
        int ticksPerYear = world.getClock().getTicksPerYear();
        world.getClock().advanceTimeTo(new Time(world.getClock().getCurrentTime().ticks() + ticksPerYear));
        Time now = world.getClock().getCurrentTime();
        deliver(new Money(30), 1, 0, now);
        deliver(new Money(20), 1, 0, now);
        deliver(new Money(7), 0, 2, now);

        // Station 1 only sends, station 2 only receives, and station 0 does both.
        assertEquals(Map.of(
                0, new StationRevenue(new Money(50), new Money(7)),
                1, new StationRevenue(Money.ZERO, new Money(50)),
                2, new StationRevenue(new Money(7), Money.ZERO)),
                StationRevenue.thisYear(world, WorldGenerator.TEST_PLAYER));
    }

    /**
     * Adds a delivery of the first cargo.
     *
     * @param amount the revenue
     * @param origin the station the cargo comes from
     * @param stationId the receiving station
     * @param time the time of the delivery
     */
    private void deliver(Money amount, int origin, int stationId, Time time) {
        CargoBatch batch = new CargoBatch(world.getCargo(0).getId(), IntPoint2D.ZERO, new Time(0), origin);
        world.addTransaction(WorldGenerator.TEST_PLAYER,
                new CargoDeliveryTransaction(amount, time, 10, stationId, 1, batch));
    }
}
