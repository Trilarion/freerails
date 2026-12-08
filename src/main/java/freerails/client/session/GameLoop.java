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

import freerails.util.concurrent.FixedRateLoop;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Runs the client's game updates every {@link #PERIOD} on a daemon thread: each tick updates the
 * session and then runs the registered tick participants, such as the path search of the track
 * planner, all while holding the update lock.
 * <p>
 * The loop stops when the session loses its connection, when it is stopped, or when a tick
 * throws; then the error handler hears of the exception.
 */
public final class GameLoop {

    /** The time between two ticks. */
    public static final Duration PERIOD = Duration.ofMillis(25);

    private static final TaggedLogger LOGGER = Logger.tag("GameLoop");
    private final Object lock;
    private final BooleanSupplier update;
    private final List<Runnable> participants = new CopyOnWriteArrayList<>();
    private final ScheduledExecutorService scheduler;
    private final FixedRateLoop loop;

    /**
     * Creates a loop that updates a session.
     *
     * @param session the session
     * @param errorHandler hears of an exception that stopped the loop
     */
    public GameLoop(ClientSession session, Consumer<RuntimeException> errorHandler) {
        this(session.updateLock(), session::update, errorHandler);
    }

    /**
     * Creates a loop.
     *
     * @param lock the lock held during each tick
     * @param update updates the game; returns {@code false} when the loop should stop
     * @param errorHandler hears of an exception that stopped the loop
     */
    GameLoop(Object lock, BooleanSupplier update, Consumer<RuntimeException> errorHandler) {
        this.lock = Objects.requireNonNull(lock, "lock");
        this.update = Objects.requireNonNull(update, "update");
        Objects.requireNonNull(errorHandler, "errorHandler");
        scheduler = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "JavaFX game updates");
            thread.setDaemon(true);
            return thread;
        });
        loop = new FixedRateLoop(scheduler, PERIOD, this::tick, exception -> {
            LOGGER.error(exception, "Unexpected exception in the game update loop.");
            errorHandler.accept(exception);
        }, scheduler::shutdown);
    }

    /**
     * Adds a participant that runs after the session update of every tick, holding the lock.
     *
     * @param participant the participant
     */
    public void addTickParticipant(Runnable participant) {
        participants.add(Objects.requireNonNull(participant, "participant"));
    }

    /**
     * Starts the loop.
     *
     * @throws IllegalStateException if the loop was started or stopped before
     */
    public void start() {
        loop.start();
    }

    /**
     * Stops the loop. Once this returns, no tick runs any more: the tick that may be running
     * holds the lock, which this method waits for.
     */
    public void stop() {
        synchronized (lock) {
            loop.stop();
        }
    }

    /**
     * Returns whether the loop runs.
     *
     * @return whether the loop runs
     */
    public boolean isRunning() {
        return loop.isRunning();
    }

    /**
     * Runs one tick, unless the loop was stopped while the tick waited for the lock.
     */
    private void tick() {
        synchronized (lock) {
            if (!loop.isRunning()) {
                return;
            }
            if (!update.getAsBoolean()) {
                loop.stop();
                return;
            }
            for (Runnable participant : participants) {
                participant.run();
            }
        }
    }
}
