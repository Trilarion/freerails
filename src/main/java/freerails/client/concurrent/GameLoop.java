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

import freerails.util.concurrent.FixedRateLoop;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Runs the client's game updates every {@link #PERIOD} on the {@link GameThread}: each tick updates
 * the game and then runs the registered tick participants, such as the path search of the
 * track planner and the rendering of the map.
 * <p>
 * The loop stops when the update asks it to, as for a lost connection, when it is stopped, or when a tick
 * throws; then the error handler hears of the exception.
 */
public final class GameLoop {

    /** The time between two ticks. */
    public static final Duration PERIOD = Duration.ofMillis(25);

    private static final TaggedLogger LOGGER = Logger.tag("GameLoop");
    private final BooleanSupplier update;
    private final List<Runnable> participants = new CopyOnWriteArrayList<>();
    private final FixedRateLoop loop;

    /**
     * Creates a loop that updates a game on its game thread.
     *
     * @param gameThread the thread of the game
     * @param update updates the game on the game thread; returns {@code false} when the loop should stop
     * @param errorHandler hears of an exception that stopped the loop, on the game thread
     */
    public GameLoop(GameThread gameThread, BooleanSupplier update, Consumer<RuntimeException> errorHandler) {
        this(gameThread.scheduler(), update, errorHandler);
    }

    /**
     * Creates a loop.
     *
     * @param scheduler runs the ticks on a single thread
     * @param update updates the game; returns {@code false} when the loop should stop
     * @param errorHandler hears of an exception that stopped the loop
     */
    GameLoop(ScheduledExecutorService scheduler, BooleanSupplier update, Consumer<RuntimeException> errorHandler) {
        this.update = Objects.requireNonNull(update, "update");
        Objects.requireNonNull(errorHandler, "errorHandler");
        loop = new FixedRateLoop(scheduler, PERIOD, this::tick, exception -> {
            LOGGER.error(exception, "Unexpected exception in the game update loop.");
            errorHandler.accept(exception);
        }, () -> {});
    }

    /**
     * Adds a participant that runs after the session update of every tick.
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
     * Stops the loop. Called on the game thread, no tick runs after it; called elsewhere, a tick
     * that has started may still be finishing.
     */
    public void stop() {
        loop.stop();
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
     * Runs one tick.
     */
    private void tick() {
        if (!update.getAsBoolean()) {
            loop.stop();
            return;
        }
        for (Runnable participant : participants) {
            participant.run();
        }
    }
}
