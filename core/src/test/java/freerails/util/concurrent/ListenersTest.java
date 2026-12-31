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

package freerails.util.concurrent;

import org.junit.jupiter.api.Test;


import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests {@link Listeners}.
 */
public class ListenersTest {

    /**
     * Tests that each subscribed listener gets the event.
     */
    @Test
    public void testFireReachesAllListeners() {
        Listeners<List<String>> listeners = new Listeners<>();
        List<String> first = new ArrayList<>();
        List<String> second = new ArrayList<>();
        listeners.subscribe(first, DirectExecutor.INSTANCE);
        listeners.subscribe(second, DirectExecutor.INSTANCE);

        listeners.fire(listener -> listener.add("event"));

        assertEquals(List.of("event"), first);
        assertEquals(List.of("event"), second);
    }

    /**
     * Tests that a listener is called on its own executor and only when that executor runs.
     */
    @Test
    public void testDeliversOnListenerExecutor() {
        Listeners<List<String>> listeners = new Listeners<>();
        List<Runnable> queue = new ArrayList<>();
        Executor queued = queue::add;
        List<String> received = new ArrayList<>();
        listeners.subscribe(received, queued);

        listeners.fire(listener -> listener.add("event"));
        assertTrue(received.isEmpty());
        assertEquals(1, queue.size());

        queue.getFirst().run();
        assertEquals(List.of("event"), received);
    }

    /**
     * Tests that a closed subscription gets no further events, including ones fired before it
     * was closed but not yet delivered.
     */
    @Test
    public void testClosedSubscriptionGetsNothing() {
        Listeners<List<String>> listeners = new Listeners<>();
        List<Runnable> queue = new ArrayList<>();
        List<String> received = new ArrayList<>();
        Subscription subscription = listeners.subscribe(received, queue::add);

        listeners.fire(listener -> listener.add("pending"));
        subscription.close();
        queue.forEach(Runnable::run);
        listeners.fire(listener -> listener.add("later"));

        assertTrue(received.isEmpty());
        assertTrue(listeners.isEmpty());
        subscription.close();
        assertTrue(listeners.isEmpty());
    }

    /**
     * Tests that a listener may unsubscribe itself while it handles an event.
     */
    @Test
    public void testListenerMayUnsubscribeDuringDelivery() {
        Listeners<Runnable> listeners = new Listeners<>();
        Subscription[] subscription = new Subscription[1];
        int[] calls = new int[1];
        subscription[0] = listeners.subscribe(() -> {
            calls[0]++;
            subscription[0].close();
        }, DirectExecutor.INSTANCE);

        listeners.fire(Runnable::run);
        listeners.fire(Runnable::run);

        assertEquals(1, calls[0]);
        assertTrue(listeners.isEmpty());
    }

    /**
     * Tests that null arguments are rejected.
     */
    @Test
    public void testRejectsNull() {
        Listeners<Runnable> listeners = new Listeners<>();
        freerails.util.TestUtils.assertThrows(NullPointerException.class,
                () -> listeners.subscribe(null, DirectExecutor.INSTANCE));
        freerails.util.TestUtils.assertThrows(NullPointerException.class, () -> listeners.subscribe(() -> {
        }, null));
        freerails.util.TestUtils.assertThrows(NullPointerException.class, () -> listeners.fire(null));
    }
}
