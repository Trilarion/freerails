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

package freerails.model.train.schedule;

import org.junit.jupiter.api.Test;


import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.List;

import static freerails.util.TestUtils.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests {@link ScheduleState}.
 */
public class ScheduleStateTest {

    /**
     * Tests empty and cyclic schedule behavior.
     */
    @Test
    public void testEmptyAndCyclicSchedule() {
        ScheduleState schedule = new ScheduleState();
        assertEquals(0, schedule.getNumberOfOrders());
        assertEquals(-1, schedule.getCurrentOrderIndex());
        assertEquals(-1, schedule.getNextStationId());

        schedule = schedule.addOrder(order(10)).addOrder(order(20)).addOrder(order(30));
        assertSelected(schedule, 0, 10);
        schedule = schedule.gotoNextStation();
        assertSelected(schedule, 1, 20);
        schedule = schedule.gotoNextStation();
        assertSelected(schedule, 2, 30);
        schedule = schedule.gotoNextStation();
        assertSelected(schedule, 0, 10);
    }

    /**
     * Tests schedule operations return independent snapshots behavior.
     */
    @Test
    public void testScheduleOperationsReturnIndependentSnapshots() {
        ScheduleState initial = scheduleWithOrders(10, 20);
        ScheduleState selected = initial.setOrderToGoto(1);
        ScheduleState updated = selected.setOrder(1, order(25));
        ScheduleState advanced = selected.gotoNextStation();

        assertSelected(initial, 0, 10);
        assertSelected(selected, 1, 20);
        assertSelected(updated, 1, 25);
        assertSelected(advanced, 0, 10);
        assertNotSame(initial, selected);
    }

    /**
     * Tests schedule defensively copies constructor array and hash includes orders behavior.
     */
    @Test
    public void testScheduleDefensivelyCopiesConstructorArrayAndHashIncludesOrders() {
        TrainOrder[] orders = {order(10), order(20)};
        ScheduleState schedule = new ScheduleState(orders, 0);
        orders[0] = order(99);

        assertEquals(10, schedule.getNextStationId());
        assertEquals(schedule, scheduleWithOrders(10, 20));
        assertEquals(schedule.hashCode(), scheduleWithOrders(10, 20).hashCode());
        assertNotEquals(schedule, scheduleWithOrders(10, 30));
        assertFalse(schedule.hashCode() == scheduleWithOrders(10, 30).hashCode());
    }

    /**
     * Tests schedule serialization restores immutable snapshot behavior.
     * @throws Exception if the test schedule serialization restores immutable snapshot operation fails.
     */
    @Test
    public void testScheduleSerializationRestoresImmutableSnapshot() throws Exception {
        ScheduleState original = scheduleWithOrders(10, 20).setOrderToGoto(1);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream output = new ObjectOutputStream(bytes)) {
            output.writeObject(original);
        }

        ScheduleState restored;
        try (ObjectInputStream input = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            restored = (ScheduleState) input.readObject();
        }

        assertEquals(original, restored);
        assertEquals(original.hashCode(), restored.hashCode());
        assertSelected(restored.gotoNextStation(), 0, 10);
        assertSelected(restored, 1, 20);
    }

    /**
     * Tests adding removing and moving stops preserves selected stop behavior.
     */
    @Test
    public void testAddingRemovingAndMovingStopsPreservesSelectedStop() {
        ScheduleState schedule = scheduleWithOrders(10, 20, 30);
        schedule = schedule.setOrderToGoto(1);

        schedule = schedule.addOrder(1, order(15));
        assertSelected(schedule, 2, 20);
        schedule = schedule.addOrder(2, order(25));
        assertSelected(schedule, 3, 20);
        schedule = schedule.addOrder(order(50));
        assertSelected(schedule, 3, 20);
        schedule = schedule.removeOrder(1);
        assertSelected(schedule, 2, 20);
        schedule = schedule.pullUp(3);
        assertSelected(schedule, 3, 20);
        schedule = schedule.pushDown(2);
        assertSelected(schedule, 2, 20);
        schedule = schedule.removeOrder(2);
        assertSelected(schedule, 2, 30);
    }

    /**
     * Tests urgent stop is inserted before and consumed then route resumes behavior.
     */
    @Test
    public void testUrgentStopIsInsertedBeforeAndConsumedThenRouteResumes() {
        ScheduleState schedule = scheduleWithOrders(10, 20, 30, 40).setOrderToGoto(2);

        schedule = schedule.addUrgentOrder(order(90));
        assertEquals(5, schedule.getNumberOfOrders());
        assertEquals(2, schedule.getCurrentOrderIndex());
        assertEquals(90, schedule.getNextStationId());
        assertTrue(schedule.getOrder(2).isOneShot());
        assertFalse(schedule.canAddUrgentOrder());

        schedule = schedule.gotoNextStation();
        assertEquals(4, schedule.getNumberOfOrders());
        assertSelected(schedule, 2, 30);
        assertFalse(schedule.getOrder(2).isOneShot());
        assertSelected(schedule.gotoNextStation(), 3, 40);
    }

    /**
     * Tests urgent stop can be consumed from an otherwise empty schedule behavior.
     */
    @Test
    public void testUrgentStopCanBeConsumedFromAnOtherwiseEmptySchedule() {
        ScheduleState schedule = new ScheduleState().addUrgentOrder(order(90));
        assertSelected(schedule, 0, 90);

        schedule = schedule.gotoNextStation();
        assertEquals(0, schedule.getNumberOfOrders());
        assertEquals(-1, schedule.getCurrentOrderIndex());
        assertEquals(-1, schedule.getNextStationId());
    }

    /**
     * Tests urgent stop can be edited without losing one shot marker behavior.
     */
    @Test
    public void testUrgentStopCanBeEditedWithoutLosingOneShotMarker() {
        ScheduleState schedule = scheduleWithOrders(10, 20).addUrgentOrder(order(90));
        schedule = schedule.setOrder(0, order(91));
        assertEquals(91, schedule.getNextStationId());
        assertTrue(schedule.getOrder(0).isOneShot());

        schedule = schedule.gotoNextStation();
        assertEquals(10, schedule.getNextStationId());
        assertFalse(schedule.getOrder(schedule.getCurrentOrderIndex()).isOneShot());
    }

    /**
     * Tests invalid movement indexes are rejected behavior.
     */
    @Test
    public void testInvalidMovementIndexesAreRejected() {
        ScheduleState schedule = scheduleWithOrders(10, 20);
        assertFalse(schedule.canPullUp(-1));
        assertFalse(schedule.canPullUp(schedule.getNumberOfOrders()));
        assertFalse(schedule.canPushDown(-1));
        assertFalse(schedule.canPushDown(schedule.getNumberOfOrders()));
    }

    /**
     * Tests removing all stops at station keeps current index valid behavior.
     */
    @Test
    public void testRemovingAllStopsAtStationKeepsCurrentIndexValid() {
        ScheduleState schedule = scheduleWithOrders(20, 10, 30, 10).setOrderToGoto(2);
        schedule = schedule.addUrgentOrder(order(10));

        schedule = schedule.removeAllStopsAtStation(10);

        assertEquals(2, schedule.getNumberOfOrders());
        assertFalse(schedule.stopsAtStation(10));
        assertTrue(schedule.getCurrentOrderIndex() >= 0);
        assertTrue(schedule.getCurrentOrderIndex() < schedule.getNumberOfOrders());

        schedule = new ScheduleState().addUrgentOrder(order(10)).removeAllStopsAtStation(10);
        assertEquals(0, schedule.getNumberOfOrders());
        assertEquals(-1, schedule.getCurrentOrderIndex());
        assertEquals(-1, schedule.getNextStationId());
    }

    /**
     * Tests order limit allows six ordinary stops and one urgent stop behavior.
     */
    @Test
    public void testOrderLimitAllowsSixOrdinaryStopsAndOneUrgentStop() {
        ScheduleState schedule = new ScheduleState();
        for (int i = 0; i < UnmodifiableSchedule.MAXIMUM_NUMBER_OF_STOPS; i++) {
            assertTrue(schedule.canAddOrder());
            schedule = schedule.addOrder(order(i));
        }
        assertFalse(schedule.canAddOrder());
        assertTrue(schedule.canAddUrgentOrder());

        schedule = schedule.addUrgentOrder(order(90));
        assertEquals(UnmodifiableSchedule.MAXIMUM_NUMBER_OF_STOPS + 1, schedule.getNumberOfOrders());
        assertFalse(schedule.canAddOrder());
        assertFalse(schedule.canAddUrgentOrder());

        schedule = schedule.gotoNextStation();
        assertEquals(UnmodifiableSchedule.MAXIMUM_NUMBER_OF_STOPS, schedule.getNumberOfOrders());
        assertFalse(schedule.canAddOrder());
        assertTrue(schedule.canAddUrgentOrder());
    }

    /** A new train visits at most the first five stations, starting with the first. */
    @Test
    public void testInitialSchedule() {
        ScheduleState schedule = ScheduleState.initialSchedule(List.of(7, 6, 5, 4, 3, 2), false);
        assertEquals(scheduleWithOrders(7, 6, 5, 4, 3), schedule);
        assertSelected(schedule, 0, 7);

        assertEquals(TrainOrder.autoConsist(7), ScheduleState.initialSchedule(List.of(7), true).getOrder(0));
        assertEquals(new ScheduleState(), ScheduleState.initialSchedule(List.of(), true));
    }

    /** Whichever stop moves, the train keeps going to the same station. */
    @Test
    public void testMovingAnyStopKeepsTheNextStation() {
        for (int selected = 0; selected < 4; selected++) {
            ScheduleState schedule = scheduleWithOrders(0, 1, 2, 3).setOrderToGoto(selected);
            for (int moved = 0; moved < 3; moved++) {
                ScheduleState down = schedule.pushDown(moved);
                assertEquals(selected, down.getNextStationId());
                assertEquals(moved, down.getOrder(moved + 1).getStationId());
                assertEquals(moved + 1, down.getOrder(moved).getStationId());
                assertEquals(schedule, down.pullUp(moved + 1), "Moving it back restores the schedule.");
            }
        }
    }

    /** Removing the last stop while the train goes there sends it to the first stop. */
    @Test
    public void testRemovingTheLastStopWhileGoingThere() {
        assertSelected(scheduleWithOrders(10, 20, 30).setOrderToGoto(2).removeOrder(2), 0, 10);
    }

    /** Replacing the position after the last stop adds a stop. */
    @Test
    public void testSetOrderAfterTheLastStop() {
        assertEquals(scheduleWithOrders(10, 20), scheduleWithOrders(10).setOrder(1, order(20)));
    }

    /** Changes at positions that do not exist and too many stops are refused. */
    @Test
    public void testRefusesInvalidChanges() {
        ScheduleState schedule = scheduleWithOrders(10, 20);
        for (int index : new int[] {-1, 3}) {
            assertThrows(IllegalArgumentException.class, () -> schedule.addOrder(index, order(30)));
            assertThrows(IllegalArgumentException.class, () -> schedule.setOrder(index, order(30)));
            assertThrows(IllegalArgumentException.class, () -> schedule.setOrderToGoto(index));
        }
        assertThrows(IllegalArgumentException.class, () -> schedule.setOrderToGoto(2));
        assertThrows(IllegalArgumentException.class, () -> schedule.pullUp(0));
        assertThrows(IllegalArgumentException.class, () -> schedule.pushDown(1));
        assertThrows(IllegalArgumentException.class, () -> schedule.addOrder(order(30).asOneShot()));
        assertThrows(IllegalStateException.class,
                () -> schedule.addUrgentOrder(order(30)).addUrgentOrder(order(40)));
        assertSame(schedule, schedule.removeOrder(2), "Removing a stop that does not exist changes nothing.");

        ScheduleState full = scheduleWithOrders(1, 2, 3, 4, 5, 6);
        assertThrows(IllegalStateException.class, () -> full.addOrder(order(7)));
        TrainOrder[] two = {order(10), order(20)};
        assertThrows(IllegalArgumentException.class, () -> new ScheduleState(two, 2));
        assertThrows(IllegalArgumentException.class, () -> new ScheduleState(two, -1));
        assertThrows(IllegalArgumentException.class, () -> new ScheduleState(new TrainOrder[0], 0));
    }

    /** An empty schedule has no next stop. */
    @Test
    public void testEmptyScheduleGoesNowhere() {
        ScheduleState empty = new ScheduleState();
        assertSame(empty, empty.gotoNextStation());
    }

    /**
     * Performs order.
     * @param stationId the station identifier.
     * @return the train order for the specified station.
     */
    private static TrainOrder order(int stationId) {
        return TrainOrder.keepConsist(stationId);
    }

    /**
     * Performs order.
     * @param stationIds the station identifiers.
     * @return the train order for the specified station.
     */
    private static ScheduleState scheduleWithOrders(int... stationIds) {
        ScheduleState schedule = new ScheduleState();
        for (int stationId : stationIds) {
            schedule = schedule.addOrder(order(stationId));
        }
        return schedule;
    }

    /**
     * Asserts selected.
     * @param schedule the train schedule under test.
     * @param index the index of the entry to check.
     * @param stationId the station identifier.
     */
    private static void assertSelected(ScheduleState schedule, int index, int stationId) {
        assertEquals(index, schedule.getCurrentOrderIndex());
        assertEquals(stationId, schedule.getNextStationId());
    }

    /** Tests that a schedule keeps its priority through every change of its stops. */
    @Test
    public void testChangesOfTheStopsKeepThePriority() {
        TrainOrder order = TrainOrder.keepConsist(1);
        ScheduleState schedule = new ScheduleState().withPriority(true).addOrder(order).addOrder(TrainOrder.keepConsist(2));

        List<ScheduleState> changed = List.of(schedule, new ScheduleState(schedule), schedule.addUrgentOrder(order),
                schedule.addUrgentOrder(order).gotoNextStation(), schedule.gotoNextStation(), schedule.removeOrder(0),
                schedule.removeOrder(0).removeOrder(0), schedule.setOrder(0, TrainOrder.keepConsist(3)),
                schedule.setOrderToGoto(1), schedule.pullUp(1), schedule.pushDown(0),
                schedule.removeAllStopsAtStation(1));

        assertTrue(changed.stream().allMatch(ScheduleState::isPriority));
        assertFalse(new ScheduleState().isPriority());
        assertNotEquals(schedule, schedule.withPriority(false));
        assertEquals(schedule, schedule.withPriority(false).withPriority(true));
    }
}
