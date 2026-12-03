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

/*
 *
 */
package freerails.move.generator;

import freerails.client.controller.TrackMoveProducer;
import freerails.client.controller.StationBuilder;
import freerails.client.ClientProperties;
import freerails.model.train.motion.TrainMotion;
import freerails.model.train.schedule.UnmodifiableSchedule;
import freerails.model.train.schedule.TrainOrder;
import freerails.client.MoveExecutor;
import freerails.client.SimpleMoveExecutor;
import freerails.model.MapFixtureFactory2;
import freerails.model.economy.Money;
import freerails.model.economy.transaction.Transaction;
import freerails.model.economy.transaction.TransactionCategory;

import freerails.util.geometry.IntPoint2D;
import freerails.util.collections.BidirectionalIterator;
import freerails.model.map.TileTransition;
import freerails.model.player.Player;
import freerails.model.train.*;
import freerails.model.train.schedule.ScheduleState;
import freerails.model.map.TilePosition;
import freerails.model.map.PathOnTiles;
import freerails.model.operations.TrainMovement;
import freerails.move.AbstractMoveTestCase;
import freerails.move.Move;
import freerails.move.MoveStatus;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Test for BuildTrainMoveGenerator.
 */
public class BuildTrainMoveGeneratorTest extends AbstractMoveTestCase {

    private Player player;
    private UnmodifiableSchedule defaultSchedule;
    private IntPoint2D stationA;

    /**
     * Sets up world.
     */
    @Override
    protected void setupWorld() {
        world = MapFixtureFactory2.getCopy();
        validEngineId = world.getEngines().iterator().next().getId();
        MoveExecutor moveExecutor = new SimpleMoveExecutor(world, world.getPlayer(0));
        player = moveExecutor.getPlayer();
        ClientProperties properties = new ClientProperties();
        TrackMoveProducer trackBuilder = new TrackMoveProducer(moveExecutor, properties);
        StationBuilder stationBuilder = new StationBuilder(moveExecutor);

        // Build track.
        stationBuilder.setStationType(stationBuilder.getTrackTypeID("terminal"));
        TileTransition[] track = {TileTransition.EAST, TileTransition.EAST, TileTransition.EAST, TileTransition.EAST, TileTransition.EAST, TileTransition.EAST, TileTransition.EAST, TileTransition.EAST, TileTransition.EAST};
        stationA = new IntPoint2D(10, 10);
        MoveStatus ms0 = trackBuilder.buildTrack(stationA, track);
        assertTrue(ms0.isSuccess());

        // Build 2 stations.
        MoveStatus ms1 = stationBuilder.buildStation(stationA);
        assertTrue(ms1.isSuccess());
        IntPoint2D stationB = new IntPoint2D(19, 10);
        MoveStatus ms2 = stationBuilder.buildStation(stationB);
        assertTrue(ms2.isSuccess());

        TrainOrder order0 = TrainOrder.keepConsist(0);
        TrainOrder order1 = TrainOrder.keepConsist(1);
        ScheduleState schedule = new ScheduleState();
        schedule = schedule.addOrder(order0);
        schedule = schedule.addOrder(order1);
        defaultSchedule = schedule;
    }

    /**
     * Tests move behavior.
     */
    public void testMove() {
        BuildTrainMoveGenerator generator = new BuildTrainMoveGenerator(validEngineId, Arrays.asList(0, 0), stationA, player, defaultSchedule);
        Move move = generator.generate(world);
        assertMoveApplyIsOk(move);
        assertSurvivesSerialisation(move);
    }

    /**
     * Tests that a train cannot be bought without the funds for it, and can be bought with exactly them.
     */
    public void testTrainNeedsFunds() {
        Money price = world.getEngine(validEngineId).getPrice();
        Money missing = Money.subtract(Money.subtract(price, new Money(1)), world.getCurrentBalance(player));
        world.addTransaction(player, new Transaction(TransactionCategory.MISC_INCOME, missing,
                world.getClock().getCurrentTime()));
        BuildTrainMoveGenerator generator =
                new BuildTrainMoveGenerator(validEngineId, Arrays.asList(0, 0), stationA, player, defaultSchedule);

        assertMoveNotApplicable(generator.generate(world));

        world.addTransaction(player, new Transaction(TransactionCategory.MISC_INCOME, new Money(1),
                world.getClock().getCurrentTime()));
        assertMoveApplyIsOk(generator.generate(world));
        assertEquals(Money.ZERO, world.getCurrentBalance(player));
    }

    /**
     * Check that the path on tiles created for the new train is actually on the
     * track.
     */
    public void testPathOnTiles() {
        BuildTrainMoveGenerator generator = new BuildTrainMoveGenerator(validEngineId, Arrays.asList(0, 0), stationA, player, defaultSchedule);
        Move move = generator.generate(world);
        MoveStatus status = move.applicable(world);
        assertTrue(status.isSuccess());
        move.apply(world);

        Train train = world.getTrain(player, 0);
        TrainMotion motion = train.findCurrentMotion(0);
        assertNotNull(motion);
        PathOnTiles path = motion.getTiles(motion.getDuration());
        assertTrackHere(path);
    }

    /**
     * Tests move2 behavior.
     */
    public void testMove2() {
        BuildTrainMoveGenerator generator = new BuildTrainMoveGenerator(validEngineId, Arrays.asList(0, 0), stationA, player, defaultSchedule);
        Move move = generator.generate(world);
        MoveStatus status = move.applicable(world);
        assertTrue(status.isSuccess());
        move.apply(world);
        BidirectionalIterator<TrainMotion> activities = world.getTrain(player, 0).getActivities();
        TrainMotion tm = activities.next();
        assertEquals(0.0d, tm.getDuration());
        assertEquals(0.0d, tm.getSpeedAtEnd());
        assertEquals(0.0d, tm.getDistance(0));
        TilePosition tilePosition = tm.getFinalPosition();
        assertNotNull(tilePosition);
        assertEquals(TileTransition.EAST, tilePosition.getFacingTo());
        assertEquals(13, tilePosition.getLocation().x());
        assertEquals(10, tilePosition.getLocation().y());
    }

    /**
     * Tests get schedule behavior.
     */
    public void testGetSchedule() {
        world = MapFixtureFactory2.getCopy();
        MoveExecutor moveExecutor = new SimpleMoveExecutor(world, world.getPlayer(0));
        player = moveExecutor.getPlayer();
        ClientProperties properties = new ClientProperties();
        TrackMoveProducer producer = new TrackMoveProducer(moveExecutor, properties);
        TileTransition[] trackPath = {TileTransition.EAST, TileTransition.SOUTH_EAST, TileTransition.SOUTH, TileTransition.SOUTH_WEST, TileTransition.WEST,
                TileTransition.NORTH_WEST, TileTransition.NORTH, TileTransition.NORTH_EAST};
        IntPoint2D from = new IntPoint2D(5, 5);
        MoveStatus status = producer.buildTrack(from, trackPath);
        if (!status.isSuccess())
            throw new IllegalStateException(status.getMessage());

        TrainOrder[] orders = {};
        UnmodifiableSchedule schedule = new ScheduleState(orders, orders.length == 0 ? -1 : 0);
        BuildTrainMoveGenerator addTrain = new BuildTrainMoveGenerator(validEngineId, new ArrayList<>(), from, player, schedule);
        Move move = addTrain.generate(world);
        status = move.applicable(world);
        if (!status.isSuccess())
            throw new IllegalStateException(status.getMessage());
        move.apply(world);

        assertNotNull(TrainMovement.getTargetLocation(world, player, 0));
    }
}
