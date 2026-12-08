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

package freerails.client.session;

import junit.framework.TestCase;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Tests {@link GameLoop}: the order of each tick, and how the loop stops.
 */
public class GameLoopTest extends TestCase {

    private static final long TIMEOUT_SECONDS = 10;
    private final Object lock = new Object();

    /**
     * Tests that each tick updates the session first and then runs the participants, holding the
     * lock, until the loop is stopped.
     */
    public void testTickUpdatesThenRunsParticipants() throws InterruptedException {
        AtomicInteger updates = new AtomicInteger();
        AtomicReference<String> failure = new AtomicReference<>();
        CountDownLatch ticks = new CountDownLatch(3);
        AtomicInteger participantRuns = new AtomicInteger();
        GameLoop loop = new GameLoop(lock, () -> {
            updates.incrementAndGet();
            return true;
        }, exception -> failure.set(exception.getMessage()));
        loop.addTickParticipant(() -> {
            if (!Thread.holdsLock(lock)) {
                failure.set("The participant ran without the lock.");
            }
            if (updates.get() != participantRuns.incrementAndGet()) {
                failure.set("The participant ran before the update.");
            }
            ticks.countDown();
        });

        loop.start();
        assertTrue(ticks.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
        loop.stop();
        int afterStop = updates.get();

        assertFalse(loop.isRunning());
        assertNull(failure.get());
        Thread.sleep(100);
        assertEquals("No tick runs after stop returned.", afterStop, updates.get());
    }

    /**
     * Tests that the loop stops when the update says so, without running the participants.
     */
    public void testStopsWhenUpdateFails() throws InterruptedException {
        CountDownLatch updated = new CountDownLatch(1);
        AtomicInteger participantRuns = new AtomicInteger();
        GameLoop loop = new GameLoop(lock, () -> {
            updated.countDown();
            return false;
        }, exception -> fail(exception.getMessage()));
        loop.addTickParticipant(participantRuns::incrementAndGet);

        loop.start();
        assertTrue(updated.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
        waitUntilStopped(loop);

        assertEquals(0, participantRuns.get());
    }

    /**
     * Tests that an exception in a tick stops the loop and goes to the error handler.
     */
    public void testExceptionStopsLoopAndIsReported() throws InterruptedException {
        AtomicReference<RuntimeException> reported = new AtomicReference<>();
        CountDownLatch handled = new CountDownLatch(1);
        GameLoop loop = new GameLoop(lock, () -> true, exception -> {
            reported.set(exception);
            handled.countDown();
        });
        IllegalStateException thrown = new IllegalStateException("broken");
        loop.addTickParticipant(() -> {
            throw thrown;
        });

        loop.start();
        assertTrue(handled.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));

        assertSame(thrown, reported.get());
        assertFalse(loop.isRunning());
    }

    /**
     * Waits until the loop has stopped by itself.
     *
     * @param loop the loop
     */
    private static void waitUntilStopped(GameLoop loop) throws InterruptedException {
        long deadline = System.currentTimeMillis() + TIMEOUT_SECONDS * 1000;
        while (loop.isRunning()) {
            if (System.currentTimeMillis() > deadline) {
                fail("The loop did not stop.");
            }
            Thread.sleep(5);
        }
    }
}
