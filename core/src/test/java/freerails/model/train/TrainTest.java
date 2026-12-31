/*
 * FreeRails
 * Copyright (C) 2000-2026 The FreeRails Team
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the FreeRails Team, either version 3 of the License, or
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

package freerails.model.train;

import freerails.model.train.schedule.ScheduleState;
import freerails.model.map.TileTransition;
import freerails.util.geometry.IntPoint2D;
import freerails.model.train.motion.TrainMotion;
import freerails.model.world.TestTrainMotion;
import freerails.util.TestUtils;
import freerails.model.map.PathOnTiles;
import freerails.model.train.motion.TrainState;
import freerails.model.train.motion.TrainConstants;
import org.junit.jupiter.api.Test;


import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests train behavior.
 */
public class TrainTest {

    /**
     * Tests configuration copies and protects wagon types behavior.
     */
    @Test
    public void testConfigurationCopiesAndProtectsWagonTypes() {
        List<Integer> wagonTypes = new ArrayList<>(List.of(2, 3));
        TrainConfiguration configuration = new TrainConfiguration(1, wagonTypes);

        wagonTypes.set(0, 9);
        assertEquals(List.of(2, 3), configuration.wagonTypes());
        TestUtils.assertThrows(UnsupportedOperationException.class, () -> configuration.wagonTypes().add(4));
    }

    /**
     * Tests replacing configuration preserves runtime state behavior.
     */
    @Test
    public void testReplacingConfigurationPreservesRuntimeState() {
        Train train = new Train(1, new TrainConfiguration(2, List.of(3)));
        TrainRuntimeState runtimeState = train.getRuntimeState();
        train.setSchedule(ScheduleState.EMPTY);
        TrainConfiguration replacement = new TrainConfiguration(4, List.of(5, 6));

        train.setConfiguration(replacement);

        assertSame(replacement, train.getConfiguration());
        assertSame(runtimeState, train.getRuntimeState());
        assertEquals(ScheduleState.EMPTY, train.getSchedule());
    }

    /**
     * Tests activities start no earlier than previous completion behavior.
     */
    @Test
    public void testActivitiesStartNoEarlierThanPreviousCompletion() {
        Train train = new Train(1, 1);
        TrainMotion first = TestTrainMotion.of(10, 5);
        TrainMotion delayed = TestTrainMotion.of(12, 4);
        TrainMotion later = TestTrainMotion.of(30, 2);
        TrainMotion delayedAfterLater = TestTrainMotion.of(31, 1);

        train.addActivity(first);
        train.addActivity(delayed);
        train.addActivity(later);
        train.addActivity(delayedAfterLater);

        assertEquals(10.0, first.getStartTime(), 0.0);
        assertEquals(12.0, delayed.getStartTime(), 0.0);
        assertEquals(30.0, later.getStartTime(), 0.0);
        assertEquals(31.0, delayedAfterLater.getStartTime(), 0.0);

        var activities = train.getActivities();
        TrainMotion firstActivity = activities.next();
        assertNotSame(first, firstActivity);
        assertEquals(10.0, firstActivity.getStartTime(), 0.0);
        TrainMotion delayedActivity = activities.next();
        assertNotSame(delayed, delayedActivity);
        assertEquals(15.0, delayedActivity.getStartTime(), 0.0);
        TrainMotion laterActivity = activities.next();
        assertNotSame(later, laterActivity);
        assertEquals(30.0, laterActivity.getStartTime(), 0.0);
        TrainMotion delayedAfterLaterActivity = activities.next();
        assertNotSame(delayedAfterLater, delayedAfterLaterActivity);
        assertEquals(32.0, delayedAfterLaterActivity.getStartTime(), 0.0);

        assertEquals(10.0, train.findCurrentMotion(14).getStartTime(), 0.0);
        assertEquals(15.0, train.findCurrentMotion(15).getStartTime(), 0.0);
    }

    /**
     * Tests that the current motion is the latest one started by the requested time, including
     * times in a gap between motions and before the first motion.
     */
    @Test
    public void testFindCurrentMotionAcrossGapsAndBounds() {
        Train train = new Train(1, 1);
        train.addActivity(TestTrainMotion.of(10, 5));
        train.addActivity(TestTrainMotion.of(20, 5));
        train.addActivity(TestTrainMotion.of(25, 5));

        assertEquals(10.0, train.findCurrentMotion(0).getStartTime(), 0.0);
        assertEquals(10.0, train.findCurrentMotion(10).getStartTime(), 0.0);
        assertEquals(10.0, train.findCurrentMotion(17).getStartTime(), 0.0);
        assertEquals(20.0, train.findCurrentMotion(20).getStartTime(), 0.0);
        assertEquals(25.0, train.findCurrentMotion(25).getStartTime(), 0.0);
        assertEquals(25.0, train.findCurrentMotion(Double.MAX_VALUE).getStartTime(), 0.0);
    }

    /**
     * Tests which latest movements count as departures: after a station stop, after waiting for a
     * full load, and the first movement after the initial placement, ignoring stationary
     * activities recorded after the movement.
     */
    @Test
    public void testLatestMovementLeavesStation() {
        assertFalse(trainWith().latestMovementLeavesStation());
        assertFalse(trainWith(placement()).latestMovementLeavesStation());

        assertTrue(trainWith(movement()).latestMovementLeavesStation());
        assertTrue(trainWith(placement(), movement()).latestMovementLeavesStation());
        assertFalse(trainWith(placement(), movement(), movement()).latestMovementLeavesStation());

        assertTrue(trainWith(placement(), movement(), stationary(TrainState.STOPPED_AT_STATION), movement())
                .latestMovementLeavesStation());
        assertTrue(trainWith(movement(), stationary(TrainState.WAITING_FOR_FULL_LOAD), movement())
                .latestMovementLeavesStation());
        assertTrue(trainWith(movement(), stationary(TrainState.STOPPED_AT_STATION), movement(),
                stationary(TrainState.STOPPED_AT_STATION)).latestMovementLeavesStation());

        // A stationary activity that is not a station stop does not make a later movement a departure.
        assertFalse(trainWith(placement(), movement(), placement(), movement()).latestMovementLeavesStation());
    }

    /**
     * Creates a train with the given activities.
     *
     * @param activities activities in order
     * @return the train
     */
    private static Train trainWith(TrainMotion... activities) {
        Train train = new Train(1, 1);
        for (TrainMotion activity : activities) {
            train.addActivity(activity);
        }
        return train;
    }

    /** Returns a motion that moves the train. */
    private static TrainMotion movement() {
        return TestTrainMotion.of(0, 5);
    }

    /** Returns a stationary motion like the one that places a new train. */
    private static TrainMotion placement() {
        return stationary(TrainState.READY, 0);
    }

    /**
     * Returns a stationary motion with some duration in the given state.
     *
     * @param state the train state
     * @return the motion
     */
    private static TrainMotion stationary(TrainState state) {
        return stationary(state, 3);
    }

    /**
     * Returns a stationary motion.
     *
     * @param state the train state
     * @param duration the duration
     * @return the motion
     */
    private static TrainMotion stationary(TrainState state, double duration) {
        PathOnTiles path = new PathOnTiles(new IntPoint2D(0, 0), List.of(TileTransition.EAST));
        return new TrainMotion(path, TrainConstants.WAGON_LENGTH, duration, state);
    }

    /**
     * Tests that the last motion is the latest activity and that a train without activities has none.
     */
    @Test
    public void testGetLastMotion() {
        Train train = new Train(1, 1);
        TestUtils.assertThrows(IllegalStateException.class, train::getLastMotion);
        TestUtils.assertThrows(IllegalStateException.class, () -> train.findCurrentMotion(0));

        train.addActivity(TestTrainMotion.of(10, 5));
        train.addActivity(TestTrainMotion.of(20, 5));

        assertEquals(20.0, train.getLastMotion().getStartTime(), 0.0);
    }

    /**
     * Tests that times before, between and after motions are clamped to the selected motion
     * instead of failing.
     */
    @Test
    public void testPositionAtClampsToCurrentMotion() {
        Train train = new Train(1, 1);
        train.addActivity(TestTrainMotion.of(10, 5));
        train.addActivity(TestTrainMotion.of(20, 5));
        TrainMotion first = train.findCurrentMotion(10);
        TrainMotion second = train.getLastMotion();

        assertEquals(first.getStateAtTime(0), train.positionAt(0));
        assertEquals(first.getStateAtTime(5), train.positionAt(17));
        assertEquals(second.getStateAtTime(0), train.positionAt(20));
        assertEquals(second.getStateAtTime(5), train.positionAt(100));
    }
}
