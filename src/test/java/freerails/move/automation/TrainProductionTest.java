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

package freerails.move.automation;

import freerails.client.service.construction.BuildSettings;
import freerails.client.session.MoveExecutor;
import freerails.client.session.SimpleMoveExecutor;
import freerails.client.service.construction.StationBuilder;
import freerails.client.service.construction.TrackBuilder;
import freerails.model.MapFixtureFactory2;
import freerails.model.economy.Money;
import freerails.model.economy.transaction.Transaction;
import freerails.model.economy.transaction.TransactionCategory;
import freerails.model.map.TileTransition;
import freerails.model.player.Player;
import freerails.model.station.EngineShop;
import freerails.model.train.TrainTemplate;
import freerails.model.world.World;
import freerails.move.automation.TrainProduction.UnbuiltTrains;
import freerails.util.geometry.IntPoint2D;
import junit.framework.TestCase;

import java.util.List;

/**
 * Tests {@link TrainProduction}.
 */
public class TrainProductionTest extends TestCase {

    /**
     * Tests that ordered trains are built while the money lasts, that the orders are cleared, and
     * that the trains that were not built are reported.
     */
    public void testOrderedTrainsAreBuiltWhileTheMoneyLasts() {
        World world = MapFixtureFactory2.getCopy();
        Player player = world.getPlayer(0);
        IntPoint2D stationLocation = buildStationWithTrack(world, player);
        world.addEngineShop(player, new EngineShop(0, stationLocation));
        int engineId = world.getEngines().iterator().next().getId();
        List<TrainTemplate> order = List.of(new TrainTemplate(engineId, List.of(0)),
                new TrainTemplate(engineId, List.of(0)), new TrainTemplate(engineId, List.of(0)));
        world.getEngineShop(player, 0).setProduction(order);
        Money price = world.getEngine(engineId).getPrice();
        Money missing = Money.subtract(price, world.getCurrentBalance(player));
        world.addTransaction(player, new Transaction(TransactionCategory.MISC_INCOME, missing,
                world.getClock().getCurrentTime()));

        List<UnbuiltTrains> unbuilt = TrainProduction.buildOrderedTrains(world, move -> move.apply(world));

        assertEquals("Only the affordable train is built.", 1, world.getTrains(player).size());
        assertEquals(Money.ZERO, world.getCurrentBalance(player));
        assertTrue("The orders are cleared.", world.getEngineShop(player, 0).getProduction().isEmpty());
        assertEquals(1, unbuilt.size());
        UnbuiltTrains report = unbuilt.getFirst();
        assertEquals(player, report.player());
        assertEquals(stationLocation, report.engineShop().getLocation());
        assertEquals(2, report.notBuilt());
        assertEquals(3, report.ordered());
        assertEquals("You can't afford that!", report.reason());
    }

    /**
     * Tests that a fully affordable order is built and nothing is reported.
     */
    public void testAffordableOrderIsBuilt() {
        World world = MapFixtureFactory2.getCopy();
        Player player = world.getPlayer(0);
        IntPoint2D stationLocation = buildStationWithTrack(world, player);
        world.addEngineShop(player, new EngineShop(0, stationLocation));
        int engineId = world.getEngines().iterator().next().getId();
        world.getEngineShop(player, 0).setProduction(List.of(new TrainTemplate(engineId, List.of(0))));
        world.addTransaction(player, new Transaction(TransactionCategory.MISC_INCOME,
                world.getEngine(engineId).getPrice(), world.getClock().getCurrentTime()));

        assertTrue(TrainProduction.buildOrderedTrains(world, move -> move.apply(world)).isEmpty());

        assertEquals(1, world.getTrains(player).size());
        assertTrue(world.getEngineShop(player, 0).getProduction().isEmpty());
    }

    /**
     * Builds a straight piece of track with a station on it for the player.
     *
     * @param world the world to build in
     * @param player the player who builds
     * @return the location of the station
     */
    static IntPoint2D buildStationWithTrack(World world, Player player) {
        MoveExecutor executor = new SimpleMoveExecutor(world, player);
        TrackBuilder trackBuilder = new TrackBuilder(executor, BuildSettings.forWorld(world));
        StationBuilder stationBuilder = new StationBuilder(executor);
        stationBuilder.setStationType(stationBuilder.getTrackTypeID("terminal"));
        IntPoint2D location = new IntPoint2D(10, 10);
        TileTransition[] track = {TileTransition.EAST, TileTransition.EAST, TileTransition.EAST,
                TileTransition.EAST, TileTransition.EAST};
        assertTrue(trackBuilder.buildTrack(location, track).isSuccess());
        assertTrue(stationBuilder.buildStation(location).isSuccess());
        return location;
    }
}
