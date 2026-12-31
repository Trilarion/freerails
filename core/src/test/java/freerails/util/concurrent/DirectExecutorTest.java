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
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * Tests {@link DirectExecutor}.
 */
public class DirectExecutorTest {

    /**
     * Tests that a task runs on the calling thread before execute returns.
     */
    @Test
    public void testRunsOnCallingThread() {
        Thread[] runner = new Thread[1];
        DirectExecutor.INSTANCE.execute(() -> runner[0] = Thread.currentThread());
        assertSame(Thread.currentThread(), runner[0]);
    }

    /**
     * Tests that a null task is rejected.
     */
    @Test
    public void testRejectsNull() {
        TestUtils.assertThrows(NullPointerException.class, () -> DirectExecutor.INSTANCE.execute(null));
    }
}
