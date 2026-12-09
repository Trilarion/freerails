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

import java.util.Objects;
import java.util.concurrent.Executor;

/**
 * Runs each task immediately on the calling thread. Use it in tests and where a caller
 * already runs on the right thread.
 */
public enum DirectExecutor implements Executor {

    /** The only instance. */
    INSTANCE;

    /**
     * Runs the task on the calling thread before returning.
     *
     * @param task the task
     * @throws NullPointerException if the task is null
     */
    @Override
    public void execute(Runnable task) {
        Objects.requireNonNull(task, "task").run();
    }
}
