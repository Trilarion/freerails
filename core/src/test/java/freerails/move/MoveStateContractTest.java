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

package freerails.move;

import java.util.List;
import freerails.move.train.AddTrainMove;
import freerails.model.train.schedule.UnmodifiableSchedule;
import freerails.model.train.schedule.TrainOrder;
import freerails.util.serialization.SerializationUtils;
import freerails.model.cargo.CargoBatch;
import freerails.model.cargo.CargoBatchBundle;
import freerails.model.cargo.ImmutableCargoBatchBundle;
import freerails.model.economy.Money;
import freerails.model.economy.transaction.Transaction;
import freerails.model.economy.transaction.TransactionCategory;
import freerails.model.game.Rules;
import freerails.model.simulation.Time;
import freerails.model.MapFixtureFactory2;
import freerails.model.player.Player;
import freerails.model.station.Station;
import freerails.model.station.StationDemand;
import freerails.model.station.StationSupply;
import freerails.model.world.TerrainTile;
import freerails.model.track.TrackConfiguration;
import freerails.model.track.TrackPiece;
import freerails.model.train.Train;
import freerails.model.train.TrainConfiguration;
import freerails.model.train.schedule.ScheduleState;
import freerails.model.world.World;
import freerails.move.map.ChangeTileMove;
import freerails.move.map.ChangeTrackPieceMove;
import freerails.util.geometry.IntPoint2D;
import freerails.move.station.AddStationMove;
import freerails.move.finance.AddTransactionMove;
import freerails.move.station.ChangeStationCargoMove;
import freerails.move.station.UpdateStationCargoPolicyMove;
import freerails.move.train.UpdateTrainMove;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests move state contract behavior.
 */
public class MoveStateContractTest {

    private static final IntPoint2D TILE_TO_CHANGE = new IntPoint2D(10, 10);
    private static final IntPoint2D UNRELATED_TILE = new IntPoint2D(11, 10);
    private Player player;
    private Player otherPlayer;
    private World world;

    /**
     * Sets up.
     */
    @BeforeEach
    protected void setUp() {
        initializeWorld(null);
    }

    /**
     * Initializes the fixture with the supplied rules.
     *
     * @param rules game rules, or {@code null} to use the fixture defaults
     */
    private void initializeWorld(Rules rules) {
        world = rules == null ? MapFixtureFactory2.getCopy() : MapFixtureFactory2.getCopy(rules);
        player = world.getPlayer(0);
        otherPlayer = world.getPlayer(1);
        int engineId = world.getEngines().iterator().next().getId();
        world.addTrain(player, new Train(4, engineId));
        world.addTrain(otherPlayer, new Train(8, engineId));
        world.addStation(player, station(10, 2));
        world.addStation(player, station(11, 3));
        world.addStation(otherPlayer, station(10, 4));
        world.addTransaction(otherPlayer, new Transaction(
                TransactionCategory.MISC_INCOME, new Money(50), world.getClock().getCurrentTime()));
        world.getClock().advanceTimeTo(new Time(42));
    }

    /**
     * Tests applicable is pure for accepted and rejected moves behavior.
     */
    @Test
    public void testApplicableIsPureForAcceptedAndRejectedMoves() {
        CargoBatchBundle cargo = cargo(3);
        ChangeTrackPieceMove outsideMap = new ChangeTrackPieceMove(player, null, null, new IntPoint2D(-1, 0));
        initializeWorld(new Rules(false, false));
        TrackPiece before = new TrackPiece(
                TrackConfiguration.getFlatInstance("00000001"), world.getTrackType(0), player.getId());
        TrackPiece after = new TrackPiece(
                TrackConfiguration.getFlatInstance("00000001"), world.getTrackType(0), otherPlayer.getId());
        TerrainTile tile = world.getTile(TILE_TO_CHANGE);
        world.setTile(TILE_TO_CHANGE, new TerrainTile(tile.terrainTypeId(), before));
        ChangeTrackPieceMove disallowedTrack = new ChangeTrackPieceMove(player, before, after, TILE_TO_CHANGE);

        assertApplicableWithoutMutation(new AddTransactionMove(player, transaction(20)), true);
        assertApplicableWithoutMutation(new ChangeStationCargoMove(player, 10, cargo), true);
        assertApplicableWithoutMutation(new ChangeStationCargoMove(player, 999, cargo), false);
        assertApplicableWithoutMutation(new UpdateTrainMove(player, 999, null, java.util.List.of(), null), false);
        assertApplicableWithoutMutation(
                AddTransactionMove.affordable(player, transaction(-1_000_000_000_000L)), false);
        assertApplicableWithoutMutation(outsideMap, false);
        assertApplicableWithoutMutation(disallowedTrack, false);
    }

    /**
     * Tests applying transaction changes only its players balance behavior.
     */
    @Test
    public void testApplyingTransactionChangesOnlyItsPlayersBalance() {
        Money playerBalance = world.getCurrentBalance(player);
        Money otherPlayerBalance = world.getCurrentBalance(otherPlayer);
        TerrainTile unrelatedTile = world.getTile(UNRELATED_TILE);
        Train otherTrain = world.getTrain(otherPlayer, 8);

        new AddTransactionMove(player, transaction(25)).apply(world);

        assertEquals(Money.add(playerBalance, new Money(25)), world.getCurrentBalance(player));
        assertEquals(otherPlayerBalance, world.getCurrentBalance(otherPlayer));
        assertEquals(unrelatedTile, world.getTile(UNRELATED_TILE));
        assertEquals(otherTrain, world.getTrain(otherPlayer, 8));
    }

    /**
     * Tests applying tile move leaves other aggregates unchanged behavior.
     */
    @Test
    public void testApplyingTileMoveLeavesOtherAggregatesUnchanged() {
        TerrainTile tileBefore = world.getTile(TILE_TO_CHANGE);
        TerrainTile unrelatedTile = world.getTile(UNRELATED_TILE);
        Money playerBalance = world.getCurrentBalance(player);
        Money otherPlayerBalance = world.getCurrentBalance(otherPlayer);
        Train playerTrain = world.getTrain(player, 4);
        Train otherTrain = world.getTrain(otherPlayer, 8);
        ChangeTileMove move = new ChangeTileMove(
                TILE_TO_CHANGE, new TerrainTile(5, tileBefore.trackPiece()));

        assertTrue(move.applicable(world).isSuccess());
        move.apply(world);

        assertEquals(5, world.getTile(TILE_TO_CHANGE).terrainTypeId());
        assertEquals(tileBefore.trackPiece(), world.getTile(TILE_TO_CHANGE).trackPiece());
        assertEquals(unrelatedTile, world.getTile(UNRELATED_TILE));
        assertEquals(playerBalance, world.getCurrentBalance(player));
        assertEquals(otherPlayerBalance, world.getCurrentBalance(otherPlayer));
        assertEquals(playerTrain, world.getTrain(player, 4));
        assertEquals(otherTrain, world.getTrain(otherPlayer, 8));
    }

    /**
     * Tests applying cargo move changes only the target station behavior.
     */
    @Test
    public void testApplyingCargoMoveChangesOnlyTheTargetStation() {
        CargoBatchBundle replacement = cargo(7);
        CargoBatchBundle otherStationCargo = cargo(9);
        world.getStation(player, 11).setCargoBatchBundle(otherStationCargo);
        world.getStation(otherPlayer, 10).setCargoBatchBundle(cargo(11));
        Money playerBalance = world.getCurrentBalance(player);
        Money otherPlayerBalance = world.getCurrentBalance(otherPlayer);
        TerrainTile unrelatedTile = world.getTile(UNRELATED_TILE);
        Train otherTrain = world.getTrain(otherPlayer, 8);

        ChangeStationCargoMove move = new ChangeStationCargoMove(player, 10, replacement);
        assertTrue(move.applicable(world).isSuccess());
        move.apply(world);

        assertEquals(replacement, world.getStation(player, 10).getCargoBatchBundle());
        assertEquals(otherStationCargo, world.getStation(player, 11).getCargoBatchBundle());
        assertEquals(cargo(11), world.getStation(otherPlayer, 10).getCargoBatchBundle());
        assertEquals(playerBalance, world.getCurrentBalance(player));
        assertEquals(otherPlayerBalance, world.getCurrentBalance(otherPlayer));
        assertEquals(unrelatedTile, world.getTile(UNRELATED_TILE));
        assertEquals(otherTrain, world.getTrain(otherPlayer, 8));
    }

    /**
     * Tests cargo move payloads snapshot caller bundles behavior.
     */
    @Test
    public void testCargoMovePayloadsSnapshotCallerBundles() {
        CargoBatchBundle stationCargo = cargo(7);
        ChangeStationCargoMove stationMove = new ChangeStationCargoMove(player, 10, stationCargo);
        stationCargo.addCargo(new CargoBatch(2, IntPoint2D.ZERO, new Time(42), 9), 3);

        assertEquals(new ChangeStationCargoMove(player, 10, cargo(7)), stationMove);
        stationMove.apply(world);
        assertEquals(cargo(7), world.getStation(player, 10).getCargoBatchBundle());

        CargoBatchBundle trainCargo = cargo(8);
        UpdateTrainMove trainMove = new UpdateTrainMove(player, 4, trainCargo, null, null);
        trainCargo.addCargo(new CargoBatch(2, IntPoint2D.ZERO, new Time(42), 9), 3);

        assertEquals(new UpdateTrainMove(player, 4, cargo(8), null, null), trainMove);
        trainMove.apply(world);
        assertEquals(cargo(8), world.getTrain(player, 4).getCargoBatchBundle());
    }

    /**
     * Tests add station move snapshots station cargo behavior.
     */
    @Test
    public void testAddStationMoveSnapshotsStationCargo() {
        Station station = station(12, 5);
        station.setCargoBatchBundle(cargo(6));
        AddStationMove move = AddStationMove.of(player, station);
        station.setCargoBatchBundle(cargo(20));

        move.apply(world);

        assertEquals(cargo(6), world.getStation(player, 12).getCargoBatchBundle());
    }

    /**
     * Tests train and station publish immutable cargo snapshots behavior.
     */
    @Test
    public void testTrainAndStationPublishImmutableCargoSnapshots() {
        CargoBatchBundle replacement = cargo(5);
        Train train = world.getTrain(player, 4);
        Station station = world.getStation(player, 10);

        train.setCargoBatchBundle(replacement);
        station.setCargoBatchBundle(replacement);
        replacement.addCargo(new CargoBatch(2, IntPoint2D.ZERO, new Time(42), 9), 3);

        assertTrue(train.getCargoBatchBundle() instanceof ImmutableCargoBatchBundle);
        assertTrue(station.getCargoBatchBundle() instanceof ImmutableCargoBatchBundle);
        assertEquals(cargo(5), train.getCargoBatchBundle());
        assertEquals(cargo(5), station.getCargoBatchBundle());
    }

    /**
     * Tests updating consist replaces configuration without changing runtime state behavior.
     */
    @Test
    public void testUpdatingConsistReplacesConfigurationWithoutChangingRuntimeState() {
        Train train = world.getTrain(player, 4);
        CargoBatchBundle trainCargo = cargo(6);
        ScheduleState schedule = new ScheduleState();
        train.setCargoBatchBundle(trainCargo);
        train.setSchedule(schedule);

        new UpdateTrainMove(player, 4, null, java.util.List.of(5, 6), null).apply(world);

        assertEquals(new TrainConfiguration(train.getEngine(), java.util.List.of(5, 6)), train.getConfiguration());
        assertEquals(trainCargo, train.getCargoBatchBundle());
        assertEquals(schedule, train.getSchedule());
    }

    /**
     * Tests train updates reject wagon type identifiers absent from the world.
     */
    @Test
    public void testUpdatingConsistRejectsUnknownWagonTypes() {
        UpdateTrainMove move = new UpdateTrainMove(player, 4, null,
                java.util.List.of(Integer.MAX_VALUE), null);

        assertFalse(move.applicable(world).isSuccess());
    }

    /**
     * Tests rejected moves leave the world unchanged behavior.
     */
    @Test
    public void testRejectedMovesLeaveTheWorldUnchanged() {
        initializeWorld(new Rules(false, false));
        TrackPiece before = new TrackPiece(
                TrackConfiguration.getFlatInstance("00000001"), world.getTrackType(0), player.getId());
        TrackPiece otherOwner = new TrackPiece(
                TrackConfiguration.getFlatInstance("00000001"), world.getTrackType(0), otherPlayer.getId());
        TerrainTile tile = world.getTile(TILE_TO_CHANGE);
        world.setTile(TILE_TO_CHANGE, new TerrainTile(tile.terrainTypeId(), before));

        assertRejectedWithoutMutation(new ChangeStationCargoMove(player, 999, cargo(1)));
        assertRejectedWithoutMutation(new UpdateStationCargoPolicyMove(player, 999,
                new StationSupply(java.util.Map.of()), new StationDemand(java.util.Set.of())));
        assertRejectedWithoutMutation(new UpdateTrainMove(player, 999, null, java.util.List.of(), null));
        assertRejectedWithoutMutation(AddTransactionMove.affordable(player, transaction(-1_000_000_000_000L)));
        assertRejectedWithoutMutation(new ChangeTrackPieceMove(player, null, null, new IntPoint2D(-1, 0)));
        assertRejectedWithoutMutation(new ChangeTrackPieceMove(player, before, otherOwner, TILE_TO_CHANGE));

        int engineId = world.getEngines().iterator().next().getId();
        assertRejectedWithoutMutation(addTrain(new TrainConfiguration(9_999, List.of()), ScheduleState.EMPTY));
        assertRejectedWithoutMutation(addTrain(new TrainConfiguration(engineId, List.of(0, 0, 0, 0, 0, 0, 0)),
                ScheduleState.EMPTY));
        assertRejectedWithoutMutation(addTrain(new TrainConfiguration(engineId, List.of()),
                new ScheduleState().addOrder(TrainOrder.autoConsist(999))));
        assertRejectedWithoutMutation(new UpdateTrainMove(player, 4, null, List.of(0, 0, 0, 0, 0, 0, 0), null));
        assertRejectedWithoutMutation(new UpdateTrainMove(player, 4, null, null,
                new ScheduleState().addOrder(TrainOrder.autoConsist(999))));
        // There is no track where this station would be.
        assertRejectedWithoutMutation(AddStationMove.of(player, station(30, 20)));
    }

    /**
     * Tests that a train with a known engine, known wagons, and the player's stations may be added.
     */
    @Test
    public void testAddTrainMoveAcceptsAValidTrain() {
        int engineId = world.getEngines().iterator().next().getId();
        AddTrainMove move = addTrain(new TrainConfiguration(engineId, List.of(0, 0)),
                new ScheduleState().addOrder(TrainOrder.autoConsist(10)).addOrder(TrainOrder.autoConsist(11)));
        assertApplicableWithoutMutation(move, true);
        World second = copyWorld();

        move.apply(world);

        Train train = world.getTrain(player, 20);
        assertEquals(move.configuration(), train.getConfiguration());
        assertEquals(move.schedule(), train.getSchedule());

        // The move shares no train with the world: changing the world's train leaves the move as it was.
        train.setSchedule(ScheduleState.EMPTY);
        move.apply(second);
        assertEquals(move.schedule(), second.getTrain(player, 20).getSchedule());
    }

    /**
     * Returns the move that adds a train 20 to the player.
     * @param configuration the engine and wagons of the train.
     * @param schedule the schedule of the train.
     * @return the move.
     */
    private AddTrainMove addTrain(TrainConfiguration configuration, UnmodifiableSchedule schedule) {
        return new AddTrainMove(player, 20, configuration, ImmutableCargoBatchBundle.EMPTY, schedule, List.of());
    }

    /**
     * Asserts applicable without mutation.
     * @param move the move under test.
     * @param expectedSuccess the expected success to use in the test.
     */
    private void assertApplicableWithoutMutation(Move move, boolean expectedSuccess) {
        World before = copyWorld();
        int beforeHashCode = world.hashCode();

        for (int attempt = 0; attempt < 3; attempt++) {
            assertEquals(expectedSuccess, move.applicable(world).isSuccess(),
                    "Unexpected applicability on attempt " + attempt);
            assertEquals(before, world, "applicable changed the world");
            assertEquals(beforeHashCode, world.hashCode(), "applicable changed the world hash code");
        }
    }

    /**
     * Asserts rejected without mutation.
     * @param move the move under test.
     */
    private void assertRejectedWithoutMutation(Move move) {
        assertApplicableWithoutMutation(move, false);
    }

    /**
     * Performs copy world.
     * @return the result of copy world.
     */
    private World copyWorld() {
        return (World) SerializationUtils.cloneBySerialisation(world);
    }

    /**
     * Performs transaction.
     * @param amount the amount to use in the test.
     * @return the result of transaction.
     */
    private static Transaction transaction(long amount) {
        return new Transaction(TransactionCategory.MISC_INCOME, new Money(amount), new Time(42));
    }

    /**
     * Performs cargo.
     * @param amount the amount to use in the test.
     * @return the result of cargo.
     */
    private static CargoBatchBundle cargo(int amount) {
        CargoBatchBundle cargo = new CargoBatchBundle();
        cargo.addCargo(new CargoBatch(1, IntPoint2D.ZERO, new Time(42), 9), amount);
        return cargo;
    }

    /**
     * Performs station.
     * @param id the id to use in the test.
     * @param x the x to use in the test.
     * @return the result of station.
     */
    private static Station station(int id, int x) {
        return new Station(id, new IntPoint2D(x, 4), "Station " + id, CargoBatchBundle.EMPTY);
    }
}
