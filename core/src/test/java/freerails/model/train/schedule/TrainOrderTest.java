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

import freerails.util.TestUtils;
import org.junit.jupiter.api.Test;


import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests train order behavior.
 */
public class TrainOrderTest {

    /**
     * Tests consist is copied and cannot be mutated through getter behavior.
     */
    @Test
    public void testConsistIsCopiedAndCannotBeMutatedThroughGetter() {
        List<Integer> source = new ArrayList<>(List.of(2, 4));
        TrainOrder order = TrainOrder.specifiedConsist(10, source, true);

        source.set(0, 7);
        source.add(9);

        assertEquals(List.of(2, 4), order.getConsist());
        TestUtils.assertThrows(UnsupportedOperationException.class, () -> order.getConsist().add(11));
    }

    /**
     * Tests wait until full only applies to a nonempty specified consist behavior.
     */
    @Test
    public void testWaitUntilFullOnlyAppliesToANonemptySpecifiedConsist() {
        assertFalse(TrainOrder.keepConsist(10).isWaitUntilFull());
        assertFalse(TrainOrder.specifiedConsist(10, List.of(), true).isWaitUntilFull());
        assertTrue(TrainOrder.specifiedConsist(10, List.of(2), true).isWaitUntilFull());
    }

    /**
     * Tests loading policies are mutually exclusive behavior.
     */
    @Test
    public void testLoadingPoliciesAreMutuallyExclusive() {
        TrainOrder keep = TrainOrder.keepConsist(10);
        TrainOrder specified = TrainOrder.specifiedConsist(10, List.of(2), false);
        TrainOrder automatic = TrainOrder.autoConsist(10);

        assertEquals(TrainOrder.LoadingPolicy.KEEP_CONSIST, keep.getLoadingPolicy());
        assertEquals(TrainOrder.LoadingPolicy.SPECIFIED_CONSIST, specified.getLoadingPolicy());
        assertEquals(TrainOrder.LoadingPolicy.AUTO_CONSIST, automatic.getLoadingPolicy());
        assertFalse(keep.hasSpecifiedConsist());
        assertTrue(specified.hasSpecifiedConsist());
        assertTrue(automatic.isAutoConsist());
        assertFalse(automatic.isWaitUntilFull());

        TestUtils.assertThrows(IllegalArgumentException.class,
                () -> automatic.withPolicy(TrainOrder.LoadingPolicy.AUTO_CONSIST, List.of(), true));
    }

    /**
     * Tests explicitly empty consist is distinct from keeping consist behavior.
     */
    @Test
    public void testExplicitlyEmptyConsistIsDistinctFromKeepingConsist() {
        TrainOrder unchanged = TrainOrder.keepConsist(10);
        TrainOrder explicitlyEmpty = TrainOrder.specifiedConsist(10, List.of(), false);

        assertEquals(List.of(), unchanged.getConsist());
        assertEquals(List.of(), explicitlyEmpty.getConsist());
        assertNotEquals(unchanged, explicitlyEmpty);
        assertFalse(unchanged.orderHasWagons());
        assertFalse(explicitlyEmpty.orderHasWagons());
    }

    /**
     * Tests station and policy updates preserve one shot marker behavior.
     */
    @Test
    public void testStationAndPolicyUpdatesPreserveOneShotMarker() {
        TrainOrder urgent = TrainOrder.specifiedConsist(10, List.of(2), true).asOneShot();

        TrainOrder moved = urgent.withStation(20)
                .withPolicy(TrainOrder.LoadingPolicy.AUTO_CONSIST, List.of(), false);

        assertEquals(20, moved.getStationId());
        assertEquals(TrainOrder.LoadingPolicy.AUTO_CONSIST, moved.getLoadingPolicy());
        assertTrue(moved.isOneShot());
    }

    /**
     * Tests order survives serialization behavior.
     * @throws Exception if the test order survives serialization operation fails.
     */
    @Test
    public void testOrderSurvivesSerialization() throws Exception {
        TrainOrder order = TrainOrder.autoConsist(10).asOneShot();
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        try (java.io.ObjectOutputStream output = new java.io.ObjectOutputStream(bytes)) {
            output.writeObject(order);
        }

        TrainOrder restored;
        try (java.io.ObjectInputStream input = new java.io.ObjectInputStream(
                new java.io.ByteArrayInputStream(bytes.toByteArray()))) {
            restored = (TrainOrder) input.readObject();
        }

        assertEquals(order, restored);
        assertTrue(restored.isOneShot());
    }

    /** Tests adding and removing wagons and waiting until full. */
    @Test
    public void testEditingWagons() {
        TrainOrder order = TrainOrder.keepConsist(1).withWagon(2).withWagon(3).withWaitUntilFullToggled();

        assertEquals(TrainOrder.specifiedConsist(1, List.of(2, 3), true), order);
        assertEquals(TrainOrder.specifiedConsist(1, List.of(2), true), order.withoutLastWagon());
        assertEquals(TrainOrder.specifiedConsist(1, List.of(), false), order.withoutLastWagon().withoutLastWagon());
    }

    /** Tests that a stop takes at most six wagons and needs wagons to wait or to lose one. */
    @Test
    public void testRefusedWagonEdits() {
        TrainOrder full = TrainOrder.specifiedConsist(1, List.of(0, 0, 0, 0, 0, 0), false);

        TestUtils.assertThrows(IllegalStateException.class, () -> full.withWagon(0));
        TestUtils.assertThrows(IllegalStateException.class, () -> TrainOrder.keepConsist(1).withoutLastWagon());
        TestUtils.assertThrows(IllegalStateException.class, () -> TrainOrder.autoConsist(1).withWaitUntilFullToggled());
    }
}
