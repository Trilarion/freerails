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

package freerails.client.concurrent;

import org.junit.jupiter.api.Test;


import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.Callable;
import java.util.concurrent.Delayed;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Tests {@link GameLoop} with a scheduler that runs a tick only when the test says so: the order
 * of each tick, and how the loop stops.
 */
public class GameLoopTest {

    private final ManualScheduler scheduler = new ManualScheduler();

    /** Tests that each tick updates the session first and then runs the participants. */
    @Test
    public void testTickUpdatesThenRunsParticipants() {
        List<String> steps = new ArrayList<>();
        GameLoop loop = new GameLoop(scheduler, () -> steps.add("update"), exception -> fail(exception.getMessage()));
        loop.addTickParticipant(() -> steps.add("participant"));

        loop.start();
        scheduler.tick();
        scheduler.tick();

        assertEquals(List.of("update", "participant", "update", "participant"), steps);
        assertEquals(GameLoop.PERIOD.toNanos(), scheduler.periodNanos);
    }

    /** Tests that no tick runs after the loop was stopped. */
    @Test
    public void testNoTickAfterStop() {
        AtomicInteger updates = new AtomicInteger();
        GameLoop loop = new GameLoop(scheduler, () -> updates.incrementAndGet() > 0,
                exception -> fail(exception.getMessage()));
        loop.start();
        scheduler.tick();

        loop.stop();
        scheduler.tick();

        assertFalse(loop.isRunning());
        assertEquals(1, updates.get());
        assertTrue(scheduler.cancelled);
    }

    /** Tests that the loop stops when the update says so, without running the participants. */
    @Test
    public void testStopsWhenUpdateFails() {
        AtomicInteger participantRuns = new AtomicInteger();
        GameLoop loop = new GameLoop(scheduler, () -> false, exception -> fail(exception.getMessage()));
        loop.addTickParticipant(participantRuns::incrementAndGet);

        loop.start();
        scheduler.tick();

        assertFalse(loop.isRunning());
        assertEquals(0, participantRuns.get());
    }

    /** Tests that an exception in a tick stops the loop and goes to the error handler. */
    @Test
    public void testExceptionStopsLoopAndIsReported() {
        AtomicReference<RuntimeException> reported = new AtomicReference<>();
        GameLoop loop = new GameLoop(scheduler, () -> true, reported::set);
        IllegalStateException thrown = new IllegalStateException("broken");
        loop.addTickParticipant(() -> {
            throw thrown;
        });

        loop.start();
        scheduler.tick();

        assertSame(thrown, reported.get());
        assertFalse(loop.isRunning());
    }

    /**
     * A scheduler for one task at a fixed rate, which runs only when {@link #tick()} is called.
     */
    private static final class ManualScheduler extends AbstractExecutorService implements ScheduledExecutorService {

        private Runnable task;
        private long periodNanos;
        private boolean cancelled;

        /** Runs the task once, unless it was cancelled. */
        void tick() {
            if (task != null && !cancelled) {
                task.run();
            }
        }

        @Override
        public ScheduledFuture<?> scheduleAtFixedRate(Runnable command, long initialDelay, long period, TimeUnit unit) {
            task = command;
            periodNanos = unit.toNanos(period);
            return new ScheduledFuture<>() {
                @Override
                public long getDelay(TimeUnit timeUnit) {
                    return 0;
                }

                @Override
                public int compareTo(Delayed other) {
                    return 0;
                }

                @Override
                public boolean cancel(boolean mayInterruptIfRunning) {
                    cancelled = true;
                    return true;
                }

                @Override
                public boolean isCancelled() {
                    return cancelled;
                }

                @Override
                public boolean isDone() {
                    return cancelled;
                }

                @Override
                public Object get() {
                    throw new UnsupportedOperationException();
                }

                @Override
                public Object get(long timeout, TimeUnit timeUnit) {
                    throw new UnsupportedOperationException();
                }
            };
        }

        @Override
        public ScheduledFuture<?> schedule(Runnable command, long delay, TimeUnit unit) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <V> ScheduledFuture<V> schedule(Callable<V> callable, long delay, TimeUnit unit) {
            throw new UnsupportedOperationException();
        }

        @Override
        public ScheduledFuture<?> scheduleWithFixedDelay(Runnable command, long initialDelay, long delay, TimeUnit unit) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void shutdown() {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<Runnable> shutdownNow() {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean isShutdown() {
            return false;
        }

        @Override
        public boolean isTerminated() {
            return false;
        }

        @Override
        public boolean awaitTermination(long timeout, TimeUnit unit) {
            return false;
        }

        @Override
        public void execute(Runnable command) {
            throw new UnsupportedOperationException();
        }
    }
}
