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
import freerails.model.operations.OccupiedTracks;
import freerails.model.operations.TrainMovement;
import freerails.model.train.motion.TrainMotion;
import freerails.model.train.schedule.UnmodifiableSchedule;
import freerails.model.train.schedule.TrainOrder;
import freerails.client.MoveExecutor;
import freerails.client.SimpleMoveExecutor;
import freerails.model.MapFixtureFactory2;

import freerails.util.geometry.IntPoint2D;
import freerails.model.map.TileTransition;
import freerails.model.player.Player;
import freerails.model.train.*;
import freerails.model.train.motion.Motion;
import freerails.model.train.schedule.ScheduleState;
import freerails.model.map.TilePosition;
import freerails.model.map.PathOnTiles;
import freerails.model.map.MapConstants;
import freerails.model.routing.TrackRouting;
import freerails.move.AbstractMoveTestCase;
import freerails.move.Move;
import freerails.move.MoveStatus;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Test for AdvanceTrainMoveGenerator, tests moving round a loop of track.
 */
public class AdvanceTrainMoveGenerator1StTest extends AbstractMoveTestCase {

    private Player player;
    private int validEngineId;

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
        IntPoint2D stationA = new IntPoint2D(10, 10);
        MoveStatus ms0 = trackBuilder.buildTrack(stationA, track);
        assertTrue(ms0.isSuccess());

        // Build 2 stations.
        MoveStatus ms1 = stationBuilder.buildStation(stationA);
        assertTrue(ms1.isSuccess());
        IntPoint2D stationB = new IntPoint2D(19, 10);
        MoveStatus ms2 = stationBuilder.buildStation(stationB);
        assertTrue(ms2.isSuccess());

        TrainOrder order0 = TrainOrder.keepConsist(1);
        TrainOrder order1 = TrainOrder.keepConsist(0);
        ScheduleState schedule = new ScheduleState();
        schedule = schedule.addOrder(order0);
        schedule = schedule.addOrder(order1);

        IntPoint2D start = new IntPoint2D(10, 10);
        BuildTrainMoveGenerator generator = new BuildTrainMoveGenerator(validEngineId, Arrays.asList(0, 0), start, player, schedule);
        Move move = generator.generate(world);
        MoveStatus status = move.applicable(world);
        assertTrue(status.isSuccess());
        move.apply(world);
    }

    /**
     * Tests next vector behavior.
     */
    public void testNextVector() {
        TileTransition actual = TrainMovement.nextStep(world, player, 0);
        assertNotNull(actual);
        // The train is at station A, so should head east to station B.
        assertEquals(TileTransition.EAST, actual);
    }

    /**
     * Tests next speeds behavior.
     */
    public void testNextSpeeds() {
        Motion speeds = TrainMovement.nextSegmentMotion(world, player, 0, TileTransition.EAST, false);
        assertNotNull(speeds);
        int wagons = world.getTrain(player, 0).getNumberOfWagons();
        double expectedSpeed = MapConstants.MODEL_UNITS_PER_TILE / 3.0d / (wagons + 1);
        assertEquals(expectedSpeed, speeds.calculateSpeedAtTime(0), 0.0d);
        assertEquals(0.0d, speeds.calculateAccelerationAtTime(0), 0.0d);
        assertEquals(TileTransition.EAST.getLength(), speeds.getTotalDistance(), 0.0d);
        double t = speeds.getTotalTime();
        assertTrue(t > 0);
        assertEquals(expectedSpeed, speeds.calculateSpeedAtTime(t), 0.0d);
    }

    /**
     * Tests that detailed acceleration starts the segment from standstill and accelerates.
     */
    public void testDetailedAccelerationRetainsAccelerationProfile() {
        Motion speeds = TrainMovement.nextSegmentMotion(world, player, 0, TileTransition.EAST, true);

        assertEquals(0.0d, speeds.calculateSpeedAtTime(0), 0.0d);
        assertTrue(speeds.calculateAccelerationAtTime(0) > 0.0d);
        assertTrue(speeds.calculateSpeedAtTime(speeds.getTotalTime()) > 0.0d);
    }

    /**
     * Tests move behavior.
     */
    public void testMove() {
        AdvanceTrainMoveGenerator generator = new AdvanceTrainMoveGenerator(0, player, new OccupiedTracks(player, world));
        Move move = generator.generate(world);
        assertNotNull(move);
        assertSurvivesSerialisation(move);
    }

    /**
     * Tests move2 behavior.
     */
    public void testMove2() {
        MoveStatus status;
        Move move;
        setupLoopOfTrack();

        Train train = world.getTrain(player, 0);
        TrainMotion trainMotion = train.findCurrentMotion(3);

        assertEquals(0.0d, trainMotion.getDuration());

        PathOnTiles expected = new PathOnTiles(new IntPoint2D(5, 5), List.of(TileTransition.SOUTH_WEST));
        assertEquals(expected, trainMotion.getPath());
        TilePosition tilePosition = trainMotion.getFinalPosition();
        int x = tilePosition.getLocation().x();
        assertEquals(4, x);
        int y = tilePosition.getLocation().y();
        assertEquals(6, y);
        assertEquals(TileTransition.SOUTH_WEST, tilePosition.getFacingTo());

        AdvanceTrainMoveGenerator moveTrain = new AdvanceTrainMoveGenerator(0, player,  new OccupiedTracks(player, world));

        assertEquals(TileTransition.NORTH_EAST, TrainMovement.nextStep(world, player, 0));

        move = moveTrain.generate(world);
        status = move.applicable(world);
        assertTrue(status.isSuccess());
        move.apply(world);

        TrainMotion tm2 = train.findCurrentMotion(3);
        assertFalse(trainMotion.equals(tm2));

        expected = new PathOnTiles(new IntPoint2D(5, 5), List.of(TileTransition.SOUTH_WEST, TileTransition.NORTH_EAST));
        assertEquals(expected, tm2.getPath());

        assertTrue(tm2.getDuration() > 3.0d);
        // The expected value is 3.481641930846211, found from
        // stepping thu code in debugger.
        assertTrackHere(tm2.getTiles(tm2.getDuration()));

        tilePosition = tm2.getFinalPosition();
        assertEquals(4, x);
        assertEquals(6, y);
        // assertEquals(SOUTH, pot.facing());

        assertTrackHere(x, y);

        assertEquals(TileTransition.EAST, TrainMovement.nextStep(world, player, 0));

        AdvanceTrainMoveGenerator2NdTest.incrementTime(world, player);
        move = moveTrain.generate(world);
        status = move.applicable(world);
        assertTrue(status.isSuccess());
        move.apply(world);

        TrainMotion tm3 = train.findCurrentMotion(100);
        assertFalse(tm3.equals(tm2));
        expected = new PathOnTiles(new IntPoint2D(4, 6), List.of(TileTransition.NORTH_EAST, TileTransition.EAST));
        assertEquals(expected, tm3.getPath());

        assertTrackHere(tm3.getTiles(tm3.getDuration()));
        assertTrackHere(tm3.getTiles(tm3.getDuration() / 2));
        assertTrackHere(tm3.getTiles(0));
        assertTrackHere(tm3.getPath());

        assertEquals(TileTransition.SOUTH_EAST, TrainMovement.nextStep(world, player, 0));

        AdvanceTrainMoveGenerator2NdTest.incrementTime(world, player);
        move = moveTrain.generate(world);

        status = move.applicable(world);
        assertTrue(status.isSuccess());
        move.apply(world);
    }

    /**
     * Sets up loop of track.
     */
    private void setupLoopOfTrack() {
        world = MapFixtureFactory2.getCopy();
        MoveExecutor moveExecutor = new SimpleMoveExecutor(world, world.getPlayer(0));
        player = moveExecutor.getPlayer();
        ClientProperties properties = new ClientProperties();
        TrackMoveProducer producer = new TrackMoveProducer(moveExecutor, properties);
        TileTransition[] trackPath = {TileTransition.EAST, TileTransition.SOUTH_EAST, TileTransition.SOUTH, TileTransition.SOUTH_WEST, TileTransition.WEST,
                TileTransition.NORTH_WEST, TileTransition.NORTH, TileTransition.NORTH_EAST};
        IntPoint2D from = new IntPoint2D(5, 5);
        MoveStatus status = producer.buildTrack(from, trackPath);
        assertTrue(status.isSuccess());

        TrainOrder[] orders = {};
        UnmodifiableSchedule schedule = new ScheduleState(orders, orders.length == 0 ? -1 : 0);
        BuildTrainMoveGenerator addTrain = new BuildTrainMoveGenerator(validEngineId, new ArrayList<>(), from, player, schedule);

        Move move = addTrain.generate(world);
        status = move.applicable(world);
        assertTrue(status.isSuccess());
        move.apply(world);
        Train train = world.getTrain(player, 0);
        TrainMotion motion = train.findCurrentMotion(0);
        assertNotNull(motion);

        PathOnTiles expected = new PathOnTiles(from, List.of(TileTransition.SOUTH_WEST));
        PathOnTiles actual = motion.getTiles(motion.getDuration());
        assertEquals(expected, actual);
    }

    /**
     * Tests moving round loop behavior.
     */
    public void testMovingRoundLoop() {
        setupLoopOfTrack();

        AdvanceTrainMoveGenerator moveTrain = new AdvanceTrainMoveGenerator(0, player, new OccupiedTracks(player, world));
        Move move = moveTrain.generate(world);
        assertTrue(move.applicable(world).isSuccess());
        move.apply(world);
    }

    /**
     * Tests that the generator's motion fidelity selects the speed profile of the motion it adds.
     */
    public void testMotionFidelityChoosesSpeedProfile() {
        assertGeneratedMotionUsesProfile(AdvanceTrainMoveGenerator.MotionFidelity.CONSTANT_SPEED, false);
        assertGeneratedMotionUsesProfile(AdvanceTrainMoveGenerator.MotionFidelity.DETAILED_ACCELERATION, true);
    }

    /**
     * Generates and applies one train move on a fresh loop of track and checks that the added
     * motion continues with the speed profile of the given acceleration mode, and not the other.
     *
     * @param fidelity motion fidelity of the generator
     * @param detailedAcceleration the acceleration mode the fidelity should select
     */
    private void assertGeneratedMotionUsesProfile(AdvanceTrainMoveGenerator.MotionFidelity fidelity,
                                                  boolean detailedAcceleration) {
        setupLoopOfTrack();
        TrainMotion before = world.getTrain(player, 0).getLastMotion();
        TileTransition step = TrainMovement.nextStep(world, player, 0);
        TrainMotion expected = before.continueWith(step,
                TrainMovement.nextSegmentMotion(world, player, 0, step, detailedAcceleration));
        TrainMotion other = before.continueWith(step,
                TrainMovement.nextSegmentMotion(world, player, 0, step, !detailedAcceleration));
        assertFalse("the two speed profiles must differ for this test", expected.equals(other));

        AdvanceTrainMoveGenerator generator = new AdvanceTrainMoveGenerator(0, player, new OccupiedTracks(player, world),
                fidelity);
        Move move = generator.generate(world);
        assertTrue(move.applicable(world).isSuccess());
        move.apply(world);

        assertEquals(expected, world.getTrain(player, 0).getLastMotion());
    }

    /**
     * Tests get tiles behavior.
     */
    public void testGetTiles() {
        setupLoopOfTrack();

        AdvanceTrainMoveGenerator moveTrain = new AdvanceTrainMoveGenerator(0, player, new OccupiedTracks(player, world));
        Move move = moveTrain.generate(world);
        assertTrue(move.applicable(world).isSuccess());
        move.apply(world);

        Train train = world.getTrain(player, 0);
        TrainMotion motion = train.findCurrentMotion(1);
        double duration = motion.getDuration();
        assertTrue(duration > 1);
        int trainLength = motion.getTrainLength();
        for (int i = 0; i < 10; i++) {
            double t = i == 0 ? 0 : duration * i / 10;
            PathOnTiles tiles = motion.getTiles(t);
            assertTrue("t=" + t, tiles.steps() > 0);

            assertTrue("t=" + t, tiles.getTotalDistance() >= trainLength);
        }
    }

    /**
     * Tests find next vector behavior.
     */
    public void testFindNextVector() {
        setupLoopOfTrack();
        TilePosition tilePosition = new TilePosition(new IntPoint2D(4, 6), TileTransition.SOUTH_WEST.getOpposite());

        IntPoint2D target = new IntPoint2D();
        TileTransition expected = TileTransition.NORTH_EAST;
        assertEquals(expected, TrackRouting.findNextStep(world, tilePosition, target));
        tilePosition.move(expected);
        expected = TileTransition.EAST;
        assertEquals(expected, TrackRouting.findNextStep(world, tilePosition, target));
        tilePosition.move(expected);

        expected = TileTransition.SOUTH_EAST;
        assertEquals(expected, TrackRouting.findNextStep(world, tilePosition, target));
        tilePosition.move(expected);

        expected = TileTransition.SOUTH;
        assertEquals(expected, TrackRouting.findNextStep(world, tilePosition, target));
        tilePosition.move(expected);
    }

}
