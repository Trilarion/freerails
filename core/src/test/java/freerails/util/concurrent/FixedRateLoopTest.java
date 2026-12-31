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

import freerails.util.TestUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Tests {@link FixedRateLoop} on a real scheduler.
 */
public class FixedRateLoopTest {

    private static final Duration PERIOD = Duration.ofMillis(1);
    private static final long TIMEOUT_SECONDS = 10;

    private ScheduledExecutorService scheduler;

    @BeforeEach
    protected void setUp() throws Exception {

        scheduler = Executors.newSingleThreadScheduledExecutor();
    }

    @AfterEach
    protected void tearDown() throws Exception {
        scheduler.shutdownNow();

    }

    /**
     * Tests that the task runs repeatedly until the loop is stopped, and that the stop
     * handler runs once.
     */
    @Test
    public void testRunsUntilStopped() throws InterruptedException {
        CountDownLatch threeRuns = new CountDownLatch(3);
        AtomicInteger stops = new AtomicInteger();
        FixedRateLoop loop = new FixedRateLoop(scheduler, PERIOD, threeRuns::countDown,
                e -> fail("unexpected " + e), stops::incrementAndGet);

        loop.start();
        assertTrue(loop.isRunning());
        assertTrue(threeRuns.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
        loop.stop();
        loop.stop();

        assertFalse(loop.isRunning());
        assertEquals(1, stops.get());
    }

    /**
     * Tests that a task that throws stops the loop and reaches the error handler.
     */
    @Test
    public void testExceptionStopsLoop() throws Exception {
        IllegalStateException failure = new IllegalStateException("broken");
        AtomicInteger runs = new AtomicInteger();
        AtomicReference<RuntimeException> reported = new AtomicReference<>();
        CountDownLatch handled = new CountDownLatch(1);
        AtomicInteger stops = new AtomicInteger();
        FixedRateLoop loop = new FixedRateLoop(scheduler, PERIOD, () -> {
            runs.incrementAndGet();
            throw failure;
        }, e -> {
            reported.set(e);
            handled.countDown();
        }, stops::incrementAndGet);

        loop.start();
        assertTrue(handled.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
        // Further runs would come every period; wait for many periods on the scheduler's thread.
        scheduler.schedule(() -> { }, 20, TimeUnit.MILLISECONDS).get(TIMEOUT_SECONDS, TimeUnit.SECONDS);

        assertSame(failure, reported.get());
        assertFalse(loop.isRunning());
        assertEquals(1, stops.get());
        assertEquals(1, runs.get());
    }

    /**
     * Tests that the task can stop its own loop.
     */
    @Test
    public void testTaskMayStopLoop() throws InterruptedException {
        CountDownLatch stopped = new CountDownLatch(1);
        AtomicInteger runs = new AtomicInteger();
        FixedRateLoop[] loop = new FixedRateLoop[1];
        loop[0] = new FixedRateLoop(scheduler, PERIOD, () -> {
            runs.incrementAndGet();
            loop[0].stop();
        }, e -> fail("unexpected " + e), stopped::countDown);

        loop[0].start();
        assertTrue(stopped.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
        assertFalse(loop[0].isRunning());
        assertEquals(1, runs.get());
    }

    /**
     * Tests that a loop starts only once and not after it was stopped.
     */
    @Test
    public void testStartsOnlyOnce() {
        FixedRateLoop loop = new FixedRateLoop(scheduler, PERIOD, () -> { }, e -> { }, () -> { });
        loop.start();
        TestUtils.assertThrows(IllegalStateException.class, loop::start);
        loop.stop();
        TestUtils.assertThrows(IllegalStateException.class, loop::start);

        FixedRateLoop neverStarted = new FixedRateLoop(scheduler, PERIOD, () -> { }, e -> { }, () -> { });
        neverStarted.stop();
        assertFalse(neverStarted.isRunning());
        TestUtils.assertThrows(IllegalStateException.class, neverStarted::start);
    }

    /**
     * Tests that the period must be positive.
     */
    @Test
    public void testRejectsNonPositivePeriod() {
        TestUtils.assertThrows(IllegalArgumentException.class,
                () -> new FixedRateLoop(scheduler, Duration.ZERO, () -> { }, e -> { }, () -> { }));
        TestUtils.assertThrows(IllegalArgumentException.class,
                () -> new FixedRateLoop(scheduler, Duration.ofMillis(-1), () -> { }, e -> { }, () -> { }));
    }
}
