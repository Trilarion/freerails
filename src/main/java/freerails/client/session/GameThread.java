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

import freerails.client.concurrent.GameExecutor;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * The thread of a game: it runs the {@link GameLoop} and every task on the client's game, so the
 * session, the world, the pre-committed moves, the construction services, and the renderers are
 * confined to it and need no lock. It is not a daemon thread; {@link #shutdown()} ends it.
 * <p>
 * A task submitted on the game thread itself runs at once, so game code may wait for the result
 * of another task on the game.
 */
public final class GameThread implements GameExecutor {

    /** The name of the thread. */
    public static final String NAME = "FreeRails game";

    private static final TaggedLogger LOGGER = Logger.tag("GameThread");
    private static final long SHUTDOWN_SECONDS = 5;
    private final ScheduledExecutorService scheduler;
    private volatile Thread thread;

    /**
     * Creates the game thread; it starts with the first task.
     */
    public GameThread() {
        scheduler = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread created = new Thread(task, NAME);
            created.setDaemon(false);
            thread = created;
            return created;
        });
    }

    /**
     * Returns the scheduler of the thread, for the game loop.
     *
     * @return the scheduler
     */
    ScheduledExecutorService scheduler() {
        return scheduler;
    }

    /**
     * Returns whether the calling thread is the game thread.
     *
     * @return whether the caller runs on the game thread
     */
    public boolean isGameThread() {
        return Thread.currentThread() == thread;
    }

    /**
     * Runs a task on the game thread: at once if the caller is the game thread, otherwise after
     * the tasks and ticks before it.
     *
     * @param task the task
     * @throws RejectedExecutionException if the thread has been shut down
     */
    @Override
    public void execute(Runnable task) {
        if (isGameThread()) {
            task.run();
        } else {
            scheduler.execute(task);
        }
    }

    /**
     * Ends the thread once the tasks submitted before have run; later tasks are rejected. Called
     * from another thread, it waits a few seconds for the thread to end.
     */
    public void shutdown() {
        scheduler.shutdown();
        if (isGameThread()) {
            return;
        }
        try {
            if (!scheduler.awaitTermination(SHUTDOWN_SECONDS, TimeUnit.SECONDS)) {
                LOGGER.warn("The game thread did not end in time; interrupting it.");
                scheduler.shutdownNow();
            }
        } catch (InterruptedException exception) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Returns whether the thread has been shut down.
     *
     * @return whether no more tasks are accepted
     */
    public boolean isShutdown() {
        return scheduler.isShutdown();
    }
}
