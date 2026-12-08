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

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Supplier;

/**
 * Runs tasks that read or change the game: the client's world, the pre-committed moves, and the
 * construction services. The game thread runs them one after another, between the ticks of the
 * game loop; a task submitted on the game thread itself runs at once.
 */
public interface GameExecutor extends Executor {

    /**
     * Runs a task on this executor and returns its result.
     *
     * @param task the task
     * @param <T> the result type
     * @return the result, completed exceptionally if the task throws
     */
    default <T> CompletableFuture<T> supply(Supplier<T> task) {
        return CompletableFuture.supplyAsync(task, this);
    }

    /**
     * Runs a task on this executor.
     *
     * @param task the task
     * @return completes when the task has run, exceptionally if it throws
     */
    default CompletableFuture<Void> run(Runnable task) {
        return CompletableFuture.runAsync(task, this);
    }
}
