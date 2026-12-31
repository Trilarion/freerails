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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;


import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Tests the game thread: service futures run on it, tasks submitted there run at once, and it
 * ends in an orderly way.
 */
public class GameThreadTest {

    private final GameThread gameThread = new GameThread();

    /** Ends the thread. */
    @AfterEach
    protected void tearDown() throws Exception {
        gameThread.shutdown();

    }

    /** Tests that tasks run on the named game thread, which is not a daemon. */
    @Test
    public void testFuturesRunOnTheGameThread() throws Exception {
        Thread thread = gameThread.supply(Thread::currentThread).get(10, TimeUnit.SECONDS);

        assertEquals(GameThread.NAME, thread.getName());
        assertFalse(thread.isDaemon());
        assertFalse(gameThread.isGameThread());
        assertTrue(gameThread.supply(gameThread::isGameThread).get(10, TimeUnit.SECONDS));
    }

    /** Tests that a task submitted on the game thread runs at once, so waiting for it works. */
    @Test
    public void testTaskOnTheGameThreadRunsAtOnce() throws Exception {
        List<String> steps = new CopyOnWriteArrayList<>();
        gameThread.run(() -> {
            steps.add("outer");
            CompletableFuture<Void> inner = gameThread.run(() -> steps.add("inner"));
            inner.join();
            steps.add("after");
        }).get(10, TimeUnit.SECONDS);

        assertEquals(List.of("outer", "inner", "after"), steps);
    }

    /** Tests that the tasks submitted before a shutdown run, and later ones are rejected. */
    @Test
    public void testShutdownRunsEarlierTasksAndRejectsLaterOnes() {
        CompletableFuture<String> earlier = gameThread.supply(() -> "done");

        gameThread.shutdown();

        assertEquals("done", earlier.join());
        assertTrue(gameThread.isShutdown());
        try {
            gameThread.run(() -> {});
            fail("A task after the shutdown must be rejected.");
        } catch (RejectedExecutionException expected) {
            // expected
        }
    }
}
