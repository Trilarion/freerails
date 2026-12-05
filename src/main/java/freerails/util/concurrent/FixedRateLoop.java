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

import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Runs a task repeatedly at a fixed rate on a scheduled executor, such as the regular game
 * updates on the game thread.
 *
 * <p>A loop runs once: after {@link #start()} it runs until {@link #stop()} is called or the
 * task throws. If the task throws, the loop stops and then the error handler gets the
 * exception. Either way the stop handler runs once, on the thread that stops the loop; when
 * that is not the scheduler's thread, a run that has already started may still be finishing.
 * If a run takes longer than the period, the next run starts late; runs never overlap.
 */
public final class FixedRateLoop {

    private enum State { NEW, RUNNING, STOPPED }

    private final ScheduledExecutorService scheduler;
    private final long periodNanos;
    private final Runnable task;
    private final Consumer<? super RuntimeException> errorHandler;
    private final Runnable stopHandler;
    private final Object lock = new Object();
    private State state = State.NEW;
    private ScheduledFuture<?> future;

    /**
     * Creates a loop that has not started yet.
     *
     * @param scheduler the executor that runs the task
     * @param period the time from the start of one run to the start of the next
     * @param task the task
     * @param errorHandler gets an exception thrown by the task, after which the loop has
     *                     stopped
     * @param stopHandler runs once when the loop stops
     * @throws NullPointerException if an argument is null
     * @throws IllegalArgumentException if the period is not positive
     */
    public FixedRateLoop(ScheduledExecutorService scheduler, Duration period, Runnable task,
                         Consumer<? super RuntimeException> errorHandler, Runnable stopHandler) {
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        Objects.requireNonNull(period, "period");
        if (period.isNegative() || period.isZero()) {
            throw new IllegalArgumentException("The period must be positive.");
        }
        this.periodNanos = period.toNanos();
        this.task = Objects.requireNonNull(task, "task");
        this.errorHandler = Objects.requireNonNull(errorHandler, "errorHandler");
        this.stopHandler = Objects.requireNonNull(stopHandler, "stopHandler");
    }

    /**
     * Starts the loop. The first run starts at once.
     *
     * @throws IllegalStateException if the loop has been started or stopped before
     */
    public void start() {
        synchronized (lock) {
            if (state != State.NEW) {
                throw new IllegalStateException("The loop has already been started or stopped.");
            }
            state = State.RUNNING;
            future = scheduler.scheduleAtFixedRate(this::runOnce, 0, periodNanos, TimeUnit.NANOSECONDS);
        }
    }

    /**
     * Stops the loop. A run that has started finishes; no further run starts. Stopping a loop
     * that has not started or has stopped has no effect, except that a loop that has not
     * started can no longer be started.
     */
    public void stop() {
        boolean wasRunning;
        synchronized (lock) {
            wasRunning = state == State.RUNNING;
            state = State.STOPPED;
            if (future != null) {
                future.cancel(false);
            }
        }
        if (wasRunning) {
            stopHandler.run();
        }
    }

    /**
     * Returns whether the loop has started and not stopped.
     *
     * @return {@code true} while the loop runs
     */
    public boolean isRunning() {
        synchronized (lock) {
            return state == State.RUNNING;
        }
    }

    /**
     * Runs the task once, unless the loop has stopped, and stops the loop if the task throws.
     */
    private void runOnce() {
        if (!isRunning()) {
            return;
        }
        try {
            task.run();
        } catch (RuntimeException e) {
            stop();
            errorHandler.accept(e);
        }
    }
}
