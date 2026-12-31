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

import freerails.util.serialization.SerializationUtils;
import freerails.model.cargo.CargoBatch;
import freerails.model.cargo.CargoBatchBundle;
import freerails.model.economy.Money;
import freerails.model.economy.transaction.Transaction;
import freerails.model.economy.transaction.TransactionCategory;
import freerails.model.simulation.Time;
import freerails.model.player.Player;
import freerails.model.station.Station;
import freerails.model.world.TerrainTile;
import freerails.model.track.TrackConfiguration;
import freerails.model.track.TrackPiece;
import freerails.model.train.Train;
import freerails.model.train.TrainConfiguration;
import freerails.model.train.schedule.ScheduleState;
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
import freerails.move.station.ChangeStationCargoMove;
import freerails.move.station.RemoveStationMove;
import freerails.move.finance.RequireFundsMove;
import freerails.move.train.UpdateTrainMove;
import org.junit.jupiter.api.Test;


import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;

/**
 * Tests representative move serialization behavior.
 */
public class RepresentativeMoveSerializationTest {

    /**
     * Tests representative moves survive serialization behavior.
     */
    @Test
    public void testRepresentativeMovesSurviveSerialization() {
        Player player = new Player(3, "Test player");
        Transaction transaction = new Transaction(
                TransactionCategory.MISC_INCOME, new Money(125), new Time(42));
        TrackPiece trackPiece = new TrackPiece(
                TrackConfiguration.getFlatInstance("00000001"),
                WorldGenerator.testTrackTypes().first(),
                player.getId());
        CargoBatchBundle cargo = new CargoBatchBundle();
        cargo.addCargo(new CargoBatch(1, new IntPoint2D(8, 9), new Time(42), 9), 4);
        ChangeStationCargoMove cargoMove = new ChangeStationCargoMove(player, 9, cargo);

        Train configuredTrain = new Train(7, new TrainConfiguration(2, List.of(4, 5)));
        configuredTrain.setSchedule(new ScheduleState());
        configuredTrain.setCargoBatchBundle(cargo);
        configuredTrain.addActivity(TestTrainMotion.of(60));

        Move[] moves = {
                new AddPlayerMove(player),
                new ChangeTileMove(new IntPoint2D(2, 3), new TerrainTile(1)),
                new ChangeTrackPieceMove(player, null, trackPiece, new IntPoint2D(2, 3)),
                AddTrainMove.of(player, configuredTrain),
                new AddTrainMotionMove(player, 7, TestTrainMotion.of(60)),
                AddStationMove.of(player,
                        new Station(9, new IntPoint2D(4, 5), "Station", CargoBatchBundle.EMPTY)),
                cargoMove,
                new DemolishStationMove(
                        new ChangeTrackPieceMove(player, trackPiece, null, new IntPoint2D(2, 3)),
                        new RemoveStationMove(player, 9),
                        List.of(new UpdateTrainMove(player, 7, null, null, new ScheduleState()))),
                new RequireFundsMove(player, new Money(125)),
                CompositeMove.of(new AddTransactionMove(player, transaction), new RequireFundsMove(player, new Money(125))),
                new AddTransactionMove(player, transaction)
        };

        for (Move move : moves) {
            assertSurvivesSerialization(move);
        }

        assertNotEquals(cargoMove, new ChangeStationCargoMove(player, 10, cargo));

        CargoBatchBundle differentCargo = new CargoBatchBundle();
        differentCargo.addCargo(new CargoBatch(1, new IntPoint2D(8, 9), new Time(42), 9), 5);
        assertNotEquals(cargoMove, new ChangeStationCargoMove(player, 9, differentCargo));
    }

    /**
     * Asserts survives serialization.
     * @param move the move under test.
     */
    private void assertSurvivesSerialization(Move move) {
        Move copy = (Move) SerializationUtils.cloneBySerialisation(move);

        assertNotSame(move, copy);
        assertEquals(move, copy);
        assertEquals(move.hashCode(), copy.hashCode());
    }
}
