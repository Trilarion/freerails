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

import freerails.client.ClientProperties;
import freerails.client.controller.StationBuilder;
import freerails.client.controller.TrackMoveProducer;
import freerails.model.station.EngineShop;
import freerails.model.train.TrainTemplate;
import freerails.client.MoveExecutor;
import freerails.client.SimpleMoveExecutor;
import freerails.util.serialization.SerializationUtils;
import freerails.model.economy.Money;
import freerails.model.finance.Broker;
import freerails.model.economy.transaction.TransactionCategory;
import freerails.model.MapFixtureFactory2;
import freerails.model.economy.transaction.Transaction;
import freerails.model.map.TileTransition;
import freerails.move.generator.BuildStationMoveGenerator;
import freerails.move.generator.BuildTrackMoveGenerator;
import freerails.move.generator.RemoveTrackMoveGenerator;
import freerails.model.cargo.CargoBatch;
import freerails.model.cargo.CargoBatchBundle;
import freerails.model.station.Station;
import freerails.model.station.StationSupply;
import freerails.model.player.Player;
import freerails.model.simulation.Time;
import freerails.model.world.TerrainTile;
import freerails.model.track.TrackConfiguration;
import freerails.model.track.TrackPiece;
import freerails.model.track.TrackType;
import freerails.model.world.World;
import freerails.move.Move;
import freerails.move.station.UpdateStationCargoPolicyMove;
import freerails.util.geometry.IntPoint2D;
import freerails.model.WorldGenerator;
import freerails.model.economy.EconomyConstants;
import freerails.model.economy.transaction.BondItemTransaction;
import junit.framework.TestCase;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Tests the server model lifecycle and its monthly cargo-at-stations update.
 */
public class FullServerGameModelTest extends TestCase {

    /**
     * Tests that yearly maintenance follows station track: while a station exists
     * it is charged as station track, and after it is removed nothing is charged
     * for it and nothing is paid out.
     */
    public void testMaintenanceFollowsStationTrack() {
        World world = MapFixtureFactory2.getCopy();
        Player player = world.getPlayer(0);
        world.addTransaction(player, new Transaction(TransactionCategory.MISC_INCOME, new Money(1_000_000_000L),
                world.getClock().getCurrentTime()));
        TrackType terminal = world.getTrackTypes().stream()
                .filter(type -> type.getName().equals("terminal")).findFirst().orElseThrow();
        IntPoint2D start = new IntPoint2D(10, 10);
        for (int i = 0; i < 3; i++) {
            applyAll(world, new BuildTrackMoveGenerator(new IntPoint2D(10 + i, 10), TileTransition.EAST, 0, 0, player)
                    .generate(world));
        }
        Money trackOnly = yearlyMaintenance(world, player);

        applyAll(world, new BuildStationMoveGenerator(start, terminal.getId(), player).generate(world));
        assertTrue(yearlyMaintenance(world, player).amount() < 0);

        applyAll(world, new RemoveTrackMoveGenerator(start, TileTransition.EAST, player).generate(world));
        Money afterRemoval = yearlyMaintenance(world, player);
        assertTrue("Maintenance must never pay out.", afterRemoval.amount() <= 0);
        assertTrue("The removed track no longer costs maintenance.", afterRemoval.amount() > trackOnly.amount());
    }

    private static Money yearlyMaintenance(World world, Player player) {
        World copy = (World) SerializationUtils.cloneBySerialisation(world);
        // Maintenance counts track built before the current time.
        copy.getClock().advanceTime();
        Money before = copy.getCurrentBalance(player);
        List<Move> moves = new ArrayList<>();
        FullServerGameModel.applyTrackMaintenanceMoves(copy, moves::add);
        moves.forEach(move -> move.apply(copy));
        return Money.subtract(copy.getCurrentBalance(player), before);
    }

    private static void applyAll(World world, Move move) {
        assertTrue(move.applicable(world).getMessage(), move.applicable(world).isSuccess());
        move.apply(world);
    }

    /**
     * Tests that the year-end interest charge uses each outstanding bond's own
     * interest rate and leaves out repaid bonds.
     */
    public void testBondInterestUsesEachBondsRate() {
        World world = WorldGenerator.defaultWorld();
        Player player = WorldGenerator.TEST_PLAYER;
        world.addPlayer(player);
        Time now = world.getClock().getCurrentTime();
        for (double rate : Broker.outstandingBondRates(world, player)) {
            world.addTransaction(player, BondItemTransaction.repayBond(rate, now));
        }
        world.addTransaction(player, BondItemTransaction.issueBond(4, now));
        world.addTransaction(player, BondItemTransaction.issueBond(6, now));
        world.addTransaction(player, BondItemTransaction.repayBond(6, now));
        world.addTransaction(player, BondItemTransaction.issueBond(7, now));

        List<Move> moves = new ArrayList<>();
        FullServerGameModel.applyBondInterestMoves(world, moves::add);

        assertEquals(1, moves.size());
        Money before = world.getCurrentBalance(player);
        moves.getFirst().apply(world);
        // 4% and 7% of the bond value; the repaid 6% bond pays nothing.
        assertEquals(Money.subtract(before, Money.divide(Money.multiply(EconomyConstants.BOND_VALUE_ISSUE, 11), 100)),
                world.getCurrentBalance(player));
        assertEquals(TransactionCategory.INTEREST_CHARGE,
                world.getTransaction(player, world.getTransactions(player).size() - 1).getCategory());
    }

    /** Checks that an update before world initialization is harmless. */
    public void testUpdateBeforeWorldIsInitialized() throws InterruptedException {
        FullServerGameModel model = new FullServerGameModel();
        Thread.sleep(2);

        model.update(move -> fail("No moves expected without a world: " + move),
                (player, message) -> fail("No messages expected without a world: " + message));
    }

    /**
     * Tests station production records the current simulation time.
     */
    public void testCargoProductionUsesCurrentSimulationTime() {
        World world = WorldGenerator.defaultWorld();
        Player player = WorldGenerator.TEST_PLAYER;
        world.addPlayer(player);
        int cargoTypeId = world.getCargos().iterator().next().getId();
        Station station = new Station(1, new IntPoint2D(4, 5), "Station", CargoBatchBundle.EMPTY);
        station.setSupply(new StationSupply(Map.of(cargoTypeId, 12)));
        world.addStation(player, station);

        Time creationTime = new Time(42);
        world.getClock().advanceTimeTo(creationTime);
        FullServerGameModel.cargoAtStationsUpdate(world, move -> move.apply(world));

        CargoBatch batch = new CargoBatch(cargoTypeId, station.getLocation(), creationTime, station.getId());
        assertTrue(station.getCargoBatchBundle().contains(batch));
        assertTrue(station.getCargoBatchBundle().getAmount(batch) > 0);
    }

    /**
     * Tests that a changed supply and demand policy is sent as a move instead of changing the world directly, and
     * that no move is sent once the policy is up to date.
     */
    public void testSupplyUpdateSendsMoveWithoutChangingWorldDirectly() {
        World world = WorldGenerator.defaultWorld();
        Player player = WorldGenerator.TEST_PLAYER;
        world.addPlayer(player);
        Station station = new Station(1, new IntPoint2D(4, 5), "Station", CargoBatchBundle.EMPTY);
        world.addStation(player, station);
        TrackType stationTrackType = world.getTrackTypes().stream()
                .filter(TrackType::isStation)
                .findFirst()
                .orElseThrow();
        world.setTile(station.getLocation(), new TerrainTile(0,
                new TrackPiece(TrackConfiguration.from8bitTemplate(1), stationTrackType, player.getId())));
        StationSupply supplyBefore = station.getSupply();

        List<Move> moves = new ArrayList<>();
        FullServerGameModel.supplyAtStationsUpdate(world, moves::add);

        assertEquals(1, moves.size());
        assertTrue(moves.get(0) instanceof UpdateStationCargoPolicyMove);
        assertSame("The world must only change through the move.", supplyBefore, station.getSupply());

        moves.get(0).apply(world);
        assertNotSame(supplyBefore, station.getSupply());

        moves.clear();
        FullServerGameModel.supplyAtStationsUpdate(world, moves::add);
        assertTrue("An unchanged policy must not produce a move.", moves.isEmpty());
    }

    /**
     * Tests that ordered trains are built while the money lasts, that the orders are cleared, and
     * that the player is told about the trains that were not built.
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

        List<String> messages = new ArrayList<>();
        FullServerGameModel.buildTrains(world, move -> move.apply(world), (receiver, message) -> {
            assertEquals(player, receiver);
            messages.add(message);
        });

        assertEquals("Only the affordable train is built.", 1, world.getTrains(player).size());
        assertEquals(Money.ZERO, world.getCurrentBalance(player));
        assertTrue("The orders are cleared.", world.getEngineShop(player, 0).getProduction().isEmpty());
        assertEquals(1, messages.size());
        assertTrue(messages.getFirst(), messages.getFirst().startsWith("2 of 3 trains ordered at "));
        assertTrue(messages.getFirst(), messages.getFirst().endsWith("were not built: You can't afford that!"));
    }

    /**
     * Tests that a fully affordable order is built without a message.
     */
    public void testAffordableOrderIsBuiltWithoutMessage() {
        World world = MapFixtureFactory2.getCopy();
        Player player = world.getPlayer(0);
        IntPoint2D stationLocation = buildStationWithTrack(world, player);
        world.addEngineShop(player, new EngineShop(0, stationLocation));
        int engineId = world.getEngines().iterator().next().getId();
        world.getEngineShop(player, 0).setProduction(List.of(new TrainTemplate(engineId, List.of(0))));
        world.addTransaction(player, new Transaction(TransactionCategory.MISC_INCOME,
                world.getEngine(engineId).getPrice(), world.getClock().getCurrentTime()));

        FullServerGameModel.buildTrains(world, move -> move.apply(world),
                (receiver, message) -> fail("Unexpected message: " + message));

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
    private static IntPoint2D buildStationWithTrack(World world, Player player) {
        MoveExecutor executor = new SimpleMoveExecutor(world, player);
        TrackMoveProducer trackBuilder = new TrackMoveProducer(executor, new ClientProperties());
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
