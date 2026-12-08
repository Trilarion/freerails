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

import java.util.Objects;

/**
 * Runs each task at once on the calling thread while holding the session's update lock, so tasks
 * never run at the same time as a tick of the game loop.
 */
final class LockingGameExecutor implements GameExecutor {

    private final Object lock;

    /**
     * Creates the executor.
     *
     * @param lock the update lock
     */
    LockingGameExecutor(Object lock) {
        this.lock = Objects.requireNonNull(lock, "lock");
    }

    /**
     * Runs the task holding the lock.
     *
     * @param task the task
     */
    @Override
    public void execute(Runnable task) {
        synchronized (lock) {
            task.run();
        }
    }
}
