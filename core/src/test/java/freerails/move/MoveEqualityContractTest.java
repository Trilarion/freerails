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

import freerails.model.cargo.CargoBatch;
import freerails.model.cargo.CargoBatchBundle;
import freerails.model.economy.Money;
import freerails.model.economy.transaction.Transaction;
import freerails.model.economy.transaction.TransactionCategory;
import freerails.model.simulation.Speed;
import freerails.model.simulation.Time;
import freerails.model.player.Player;
import freerails.model.station.Station;
import freerails.model.station.StationDemand;
import freerails.model.station.StationSupply;
import freerails.model.world.TerrainTile;
import freerails.model.track.TrackConfiguration;
import freerails.model.track.TrackPiece;
import freerails.model.track.TrackType;
import freerails.model.train.Train;
import freerails.model.train.TrainTemplate;
import freerails.model.train.motion.TrainMotion;
import freerails.model.train.schedule.ScheduleState;
import freerails.model.train.schedule.TrainOrder;
import freerails.model.world.TestTrainMotion;
import freerails.move.map.ChangeTileMove;
import freerails.move.map.ChangeTrackPieceMove;
import freerails.move.map.DemolishStationMove;
import freerails.util.geometry.IntPoint2D;
import freerails.model.WorldGenerator;
import freerails.move.game.AddPlayerMove;
import freerails.move.station.AddStationMove;
import freerails.move.train.AddTrainMotionMove;
import freerails.move.train.AddTrainMove;
import freerails.move.finance.AddTransactionMove;
import freerails.move.game.AdvanceClockMove;
import freerails.move.station.ChangeStationCargoMove;
import freerails.move.game.ChangeGameSpeedMove;
import freerails.move.game.RenameRailroadMove;
import freerails.move.station.ChangeEngineShopProductionMove;
import freerails.move.station.RemoveStationMove;
import freerails.move.finance.RequireFundsMove;
import freerails.move.map.RequireTrackConnectionMove;
import freerails.move.station.UpdateStationCargoPolicyMove;
import freerails.move.train.UpdateTrainMove;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;

/**
 * Tests move equality contract behavior.
 */
public class MoveEqualityContractTest {

    private static final Player PLAYER = new Player(1, "One");
    private static final Player OTHER_PLAYER = new Player(2, "Two");
    private static final Time TIME = new Time(42);
    private static final TrackType TRACK_TYPE = WorldGenerator.testTrackTypes().first();
    private static final TrackType OTHER_TRACK_TYPE = WorldGenerator.testTrackTypes().last();
    private static final TrackPiece TRACK_A = new TrackPiece(
            TrackConfiguration.getFlatInstance("00000001"), TRACK_TYPE, PLAYER.getId());
    private static final TrackPiece TRACK_OTHER_OWNER = new TrackPiece(
            TrackConfiguration.getFlatInstance("00000001"), TRACK_TYPE, OTHER_PLAYER.getId());

    /**
     * Tests player and transaction moves compare every field behavior.
     */
    @Test
    public void testPlayerAndTransactionMovesCompareEveryField() {
        assertEqualMoves(new AddPlayerMove(new Player(1, "One")), new AddPlayerMove(new Player(1, "One")));
        assertDifferentMoves(new AddPlayerMove(PLAYER), new AddPlayerMove(new Player(2, "One")));
        assertDifferentMoves(new AddPlayerMove(PLAYER), new AddPlayerMove(new Player(1, "Different name")));

        Transaction income = transaction(100);
        assertEqualMoves(new AddTransactionMove(PLAYER, income), new AddTransactionMove(PLAYER, transaction(100)));
        assertDifferentMoves(new AddTransactionMove(PLAYER, income), new AddTransactionMove(new Player(2, "One"), income));
        assertDifferentMoves(new AddTransactionMove(PLAYER, income), new AddTransactionMove(PLAYER, transaction(101)));
        assertDifferentMoves(new AddTransactionMove(PLAYER, income),
                new AddTransactionMove(PLAYER, transaction(TransactionCategory.BOND, 100, TIME)));
        assertDifferentMoves(new AddTransactionMove(PLAYER, income),
                new AddTransactionMove(PLAYER, transaction(TransactionCategory.MISC_INCOME, 100, new Time(43))));

        assertEqualMoves(new RequireFundsMove(PLAYER, new Money(100)), new RequireFundsMove(PLAYER, new Money(100)));
        assertDifferentMoves(new RequireFundsMove(PLAYER, new Money(100)), new RequireFundsMove(OTHER_PLAYER, new Money(100)));
        assertDifferentMoves(new RequireFundsMove(PLAYER, new Money(100)), new RequireFundsMove(PLAYER, new Money(101)));

        assertEqualMoves(new AdvanceClockMove(PLAYER), new AdvanceClockMove(new Player(1, "One")));
        assertDifferentMoves(new AdvanceClockMove(PLAYER), new AdvanceClockMove(new Player(2, "One")));
        assertEqualMoves(new RenameRailroadMove(PLAYER, "One"), new RenameRailroadMove(PLAYER, "One"));
        assertDifferentMoves(new RenameRailroadMove(PLAYER, "One"), new RenameRailroadMove(PLAYER, "Two"));
        assertEqualMoves(new ChangeGameSpeedMove(PLAYER, Speed.SLOW), new ChangeGameSpeedMove(PLAYER, Speed.SLOW));
        assertDifferentMoves(new ChangeGameSpeedMove(PLAYER, Speed.SLOW), new ChangeGameSpeedMove(PLAYER, Speed.FAST));
        assertDifferentMoves(new ChangeGameSpeedMove(PLAYER, Speed.SLOW), new ChangeGameSpeedMove(OTHER_PLAYER, Speed.SLOW));
    }

    /**
     * Tests train moves compare every field behavior.
     */
    @Test
    public void testTrainMovesCompareEveryField() {
        Train train = new Train(4, 3);
        train.setConsist(List.of(5, 6));
        Train equalTrain = new Train(4, 3);
        equalTrain.setConsist(List.of(5, 6));
        assertEqualMoves(AddTrainMove.of(PLAYER, train), AddTrainMove.of(new Player(1, "One"), equalTrain));

        Train differentTrain = new Train(4, 7);
        differentTrain.setConsist(List.of(5, 6));
        assertDifferentMoves(AddTrainMove.of(PLAYER, train), AddTrainMove.of(PLAYER, differentTrain));
        assertDifferentMoves(AddTrainMove.of(PLAYER, train), AddTrainMove.of(PLAYER, new Train(5, 3)));
        assertDifferentMoves(AddTrainMove.of(PLAYER, train), AddTrainMove.of(new Player(2, "One"), train));
        Train trainWithActivity = new Train(4, 3);
        trainWithActivity.setConsist(List.of(5, 6));
        trainWithActivity.addActivity(TestTrainMotion.of(10));
        assertDifferentMoves(AddTrainMove.of(PLAYER, train), AddTrainMove.of(PLAYER, trainWithActivity));

        TrainMotion activity = TestTrainMotion.of(10);
        assertEqualMoves(new AddTrainMotionMove(PLAYER, 4, activity),
                new AddTrainMotionMove(new Player(1, "One"), 4, TestTrainMotion.of(10)));
        assertDifferentMoves(new AddTrainMotionMove(PLAYER, 4, activity),
                new AddTrainMotionMove(new Player(2, "One"), 4, activity));
        assertDifferentMoves(new AddTrainMotionMove(PLAYER, 4, activity), new AddTrainMotionMove(PLAYER, 5, activity));
        assertDifferentMoves(new AddTrainMotionMove(PLAYER, 4, activity), new AddTrainMotionMove(PLAYER, 4, TestTrainMotion.of(11)));

        CargoBatchBundle cargo = cargo(4);
        List<Integer> consist = List.of(5, 6);
        ScheduleState schedule = new ScheduleState();
        ScheduleState otherSchedule = new ScheduleState(new TrainOrder[]{
                TrainOrder.specifiedConsist(9, List.of(7), false)
        }, 0);
        UpdateTrainMove update = new UpdateTrainMove(PLAYER, 4, cargo, consist, schedule);
        assertEqualMoves(update, new UpdateTrainMove(new Player(1, "One"), 4, cargo(4),
                List.of(5, 6), new ScheduleState()));
        assertDifferentMoves(update, new UpdateTrainMove(new Player(2, "One"), 4, cargo, consist, schedule));
        assertDifferentMoves(update, new UpdateTrainMove(PLAYER, 5, cargo, consist, schedule));
        assertDifferentMoves(update, new UpdateTrainMove(PLAYER, 4, cargo(5), consist, schedule));
        assertDifferentMoves(update, new UpdateTrainMove(PLAYER, 4, cargo, List.of(6, 5), schedule));
        assertDifferentMoves(update, new UpdateTrainMove(PLAYER, 4, cargo, consist, otherSchedule));
    }

    /**
     * Tests station moves compare every field used by the move behavior.
     */
    @Test
    public void testStationMovesCompareEveryFieldUsedByTheMove() {
        Station station = station(10, new IntPoint2D(3, 4), "Central");
        assertEqualMoves(AddStationMove.of(PLAYER, station),
                AddStationMove.of(new Player(1, "One"), station(10, new IntPoint2D(3, 4), "Central")));
        assertDifferentMoves(AddStationMove.of(PLAYER, station),
                AddStationMove.of(new Player(2, "One"), station));
        assertDifferentMoves(AddStationMove.of(PLAYER, station), AddStationMove.of(PLAYER, station(11, new IntPoint2D(3, 4), "Central")));
        assertDifferentMoves(AddStationMove.of(PLAYER, station),
                AddStationMove.of(PLAYER, station(10, new IntPoint2D(4, 4), "Central")));
        assertDifferentMoves(AddStationMove.of(PLAYER, station),
                AddStationMove.of(PLAYER, station(10, new IntPoint2D(3, 4), "Different name")));

        Station stationWithCargo = station(10, new IntPoint2D(3, 4), "Central");
        stationWithCargo.setCargoBatchBundle(cargo(2));
        assertDifferentMoves(AddStationMove.of(PLAYER, station),
                AddStationMove.of(PLAYER, stationWithCargo));
        Station stationWithSupply = station(10, new IntPoint2D(3, 4), "Central");
        stationWithSupply.setSupply(new StationSupply(Map.of(1, 1)));
        assertDifferentMoves(AddStationMove.of(PLAYER, station),
                AddStationMove.of(PLAYER, stationWithSupply));
        Station stationWithDemand = station(10, new IntPoint2D(3, 4), "Central");
        stationWithDemand.setDemandForCargo(new StationDemand(Set.of(1)));
        assertDifferentMoves(AddStationMove.of(PLAYER, station),
                AddStationMove.of(PLAYER, stationWithDemand));
        assertEqualMoves(new RemoveStationMove(PLAYER, 10), new RemoveStationMove(new Player(1, "One"), 10));
        assertDifferentMoves(new RemoveStationMove(PLAYER, 10), new RemoveStationMove(new Player(2, "One"), 10));
        assertDifferentMoves(new RemoveStationMove(PLAYER, 10), new RemoveStationMove(PLAYER, 11));

        CargoBatchBundle waiting = cargo(4);
        ChangeStationCargoMove changeCargo = new ChangeStationCargoMove(PLAYER, 10, waiting);
        assertEqualMoves(changeCargo, new ChangeStationCargoMove(new Player(1, "One"), 10, cargo(4)));
        assertDifferentMoves(changeCargo,
                new ChangeStationCargoMove(new Player(2, "One"), 10, waiting));
        assertDifferentMoves(changeCargo, new ChangeStationCargoMove(PLAYER, 11, waiting));
        assertDifferentMoves(changeCargo, new ChangeStationCargoMove(PLAYER, 10, cargo(5)));

        List<TrainTemplate> production = List.of(new TrainTemplate(3, List.of(5)));
        ChangeEngineShopProductionMove productionMove =
                new ChangeEngineShopProductionMove(PLAYER, 10, production);
        assertEqualMoves(productionMove, new ChangeEngineShopProductionMove(
                new Player(1, "One"), 10, List.of(new TrainTemplate(3, List.of(5)))));
        assertDifferentMoves(productionMove,
                new ChangeEngineShopProductionMove(new Player(2, "One"), 10, production));
        assertDifferentMoves(productionMove, new ChangeEngineShopProductionMove(PLAYER, 11, production));
        assertDifferentMoves(productionMove, new ChangeEngineShopProductionMove(
                PLAYER, 10, List.of(new TrainTemplate(4, List.of(5)))));
        assertDifferentMoves(productionMove, new ChangeEngineShopProductionMove(
                PLAYER, 10, List.of(new TrainTemplate(3, List.of(6)))));

        Station cargoSettings = station(10, IntPoint2D.ZERO, "Settings");
        Station sameSettings = station(10, IntPoint2D.ZERO, "Different ignored name");
        UpdateStationCargoPolicyMove settingsMove =
                UpdateStationCargoPolicyMove.of(PLAYER, cargoSettings);
        assertEqualMoves(settingsMove,
                UpdateStationCargoPolicyMove.of(new Player(1, "One"), sameSettings));
        assertDifferentMoves(settingsMove,
                UpdateStationCargoPolicyMove.of(new Player(2, "One"), cargoSettings));
        assertDifferentMoves(settingsMove,
                UpdateStationCargoPolicyMove.of(PLAYER, station(11, IntPoint2D.ZERO, "Settings")));

        Station differentSupply = station(10, IntPoint2D.ZERO, "Settings");
        differentSupply.setSupply(new StationSupply(Map.of(1, 1)));
        assertDifferentMoves(settingsMove, UpdateStationCargoPolicyMove.of(PLAYER, differentSupply));

        Station differentDemand = station(10, IntPoint2D.ZERO, "Settings");
        differentDemand.setDemandForCargo(new StationDemand(Set.of(1)));
        assertDifferentMoves(settingsMove, UpdateStationCargoPolicyMove.of(PLAYER, differentDemand));
    }

    /**
     * Tests map and composite moves compare every field behavior.
     */
    @Test
    public void testMapAndCompositeMovesCompareEveryField() {
        TerrainTile tile = new TerrainTile(4);
        assertEqualMoves(new ChangeTileMove(new IntPoint2D(2, 3), new TerrainTile(4)),
                new ChangeTileMove(new IntPoint2D(2, 3), new TerrainTile(4)));
        assertDifferentMoves(new ChangeTileMove(new IntPoint2D(2, 3), tile),
                new ChangeTileMove(new IntPoint2D(3, 3), tile));
        assertDifferentMoves(new ChangeTileMove(new IntPoint2D(2, 3), tile),
                new ChangeTileMove(new IntPoint2D(2, 3), new TerrainTile(5)));
        assertDifferentMoves(new ChangeTileMove(new IntPoint2D(2, 3), tile),
                new ChangeTileMove(new IntPoint2D(2, 3), new TerrainTile(4, TRACK_A)));

        ChangeTrackPieceMove trackMove = new ChangeTrackPieceMove(PLAYER, null, TRACK_A, new IntPoint2D(2, 3));
        assertEqualMoves(trackMove, new ChangeTrackPieceMove(PLAYER, null, TRACK_A, new IntPoint2D(2, 3)));
        assertDifferentMoves(trackMove, new ChangeTrackPieceMove(PLAYER, null, TRACK_OTHER_OWNER, new IntPoint2D(2, 3)));
        assertDifferentMoves(trackMove, new ChangeTrackPieceMove(OTHER_PLAYER, null, TRACK_A, new IntPoint2D(2, 3)));
        assertDifferentMoves(trackMove, new ChangeTrackPieceMove(PLAYER, null,
                new TrackPiece(TRACK_A.trackConfiguration(), OTHER_TRACK_TYPE, PLAYER.getId()), new IntPoint2D(2, 3)));
        assertDifferentMoves(trackMove, new ChangeTrackPieceMove(PLAYER, null,
                new TrackPiece(TrackConfiguration.getFlatInstance("00000100"), TRACK_TYPE, PLAYER.getId()),
                new IntPoint2D(2, 3)));
        assertDifferentMoves(trackMove, new ChangeTrackPieceMove(PLAYER, null, TRACK_A, new IntPoint2D(3, 3)));
        assertDifferentMoves(new ChangeTrackPieceMove(PLAYER, TRACK_A, TRACK_A, new IntPoint2D(2, 3)), trackMove);
        ChangeTrackPieceMove removal = new ChangeTrackPieceMove(PLAYER, TRACK_A, null, new IntPoint2D(2, 3));
        assertEqualMoves(removal, new ChangeTrackPieceMove(PLAYER, TRACK_A, null, new IntPoint2D(2, 3)));

        Move speedSlow = new ChangeGameSpeedMove(PLAYER, Speed.SLOW);
        Move speedFast = new ChangeGameSpeedMove(PLAYER, Speed.FAST);
        assertEqualMoves(new CompositeMove(List.of(speedSlow, new AdvanceClockMove(PLAYER))),
                new CompositeMove(List.of(new ChangeGameSpeedMove(PLAYER, Speed.SLOW), new AdvanceClockMove(PLAYER))));
        assertDifferentMoves(new CompositeMove(List.of(speedSlow, new AdvanceClockMove(PLAYER))),
                new CompositeMove(List.of(speedFast, new AdvanceClockMove(PLAYER))));

        IntPoint2D from = new IntPoint2D(2, 3);
        IntPoint2D to = new IntPoint2D(3, 3);
        assertEqualMoves(new RequireTrackConnectionMove(PLAYER, from, to),
                new RequireTrackConnectionMove(new Player(1, "One"), new IntPoint2D(2, 3), new IntPoint2D(3, 3)));
        assertDifferentMoves(new RequireTrackConnectionMove(PLAYER, from, to),
                new RequireTrackConnectionMove(OTHER_PLAYER, from, to));
        assertDifferentMoves(new RequireTrackConnectionMove(PLAYER, from, to),
                new RequireTrackConnectionMove(PLAYER, from, new IntPoint2D(3, 4)));

        DemolishStationMove removeComposite =
                new DemolishStationMove(trackMove, new RemoveStationMove(PLAYER, 10), List.of());
        DemolishStationMove differentRemoveComposite =
                new DemolishStationMove(trackMove, new RemoveStationMove(PLAYER, 11), List.of());
        assertDifferentMoves(removeComposite, differentRemoveComposite);
        assertEqualMoves(removeComposite, new DemolishStationMove(
                new ChangeTrackPieceMove(PLAYER, null, TRACK_A, new IntPoint2D(2, 3)), new RemoveStationMove(PLAYER, 10),
                List.of()));
    }

    /**
     * Performs transaction.
     * @param amount the amount to use in the test.
     * @return the result of transaction.
     */
    private static Transaction transaction(long amount) {
        return new Transaction(TransactionCategory.MISC_INCOME, new Money(amount), TIME);
    }

    /**
     * Performs transaction.
     * @param category the category to use in the test.
     * @param amount the amount to use in the test.
     * @param time the time to use in the test.
     * @return the result of transaction.
     */
    private static Transaction transaction(TransactionCategory category, long amount, Time time) {
        return new Transaction(category, new Money(amount), time);
    }

    /**
     * Performs cargo.
     * @param amount the amount to use in the test.
     * @return the result of cargo.
     */
    private static CargoBatchBundle cargo(int amount) {
        CargoBatchBundle bundle = new CargoBatchBundle();
        bundle.addCargo(new CargoBatch(1, IntPoint2D.ZERO, new Time(42), 9), amount);
        return bundle;
    }

    /**
     * Performs station.
     * @param id the id to use in the test.
     * @param location the location to use in the test.
     * @param name the name to use in the test.
     * @return the result of station.
     */
    private static Station station(int id, IntPoint2D location, String name) {
        return new Station(id, location, name, CargoBatchBundle.EMPTY);
    }

    /**
     * Asserts equal moves.
     * @param first the first to use in the test.
     * @param independent the independent to use in the test.
     */
    private void assertEqualMoves(Move first, Move independent) {
        assertNotSame(first, independent);
        assertEquals(first, independent);
        assertEquals(independent, first);
        assertEquals(first.hashCode(), independent.hashCode());
    }

    /**
     * Asserts different moves.
     * @param first the first to use in the test.
     * @param different the different to use in the test.
     */
    private void assertDifferentMoves(Move first, Move different) {
        assertFalse(first.equals(different), "Expected unequal moves: " + first + " and " + different);
        assertFalse(different.equals(first), "Move equality must be symmetric");
    }
}
