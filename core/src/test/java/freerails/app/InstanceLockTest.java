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

package freerails.app;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.file.Path;
import java.util.Optional;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;

/**
 * Tests {@link InstanceLock}.
 */
public class InstanceLockTest {

    /** Holds the lock files of a test. */
    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    /** A held lock cannot be taken again, and can be taken once it is released. */
    @Test
    public void onlyOneHolderAtATime() throws Exception {
        Path file = folder.getRoot().toPath().resolve("server.lock");

        try (InstanceLock first = InstanceLock.tryAcquire(file).orElseThrow()) {
            assertFalse(InstanceLock.tryAcquire(file).isPresent());
        }

        Optional<InstanceLock> again = InstanceLock.tryAcquire(file);
        assertTrue(again.isPresent());
        again.get().close();
    }

    /** Locks on different files do not affect each other. */
    @Test
    public void differentFilesAreIndependent() throws Exception {
        Path root = folder.getRoot().toPath();

        try (InstanceLock first = InstanceLock.tryAcquire(root.resolve("a.lock")).orElseThrow();
             InstanceLock second = InstanceLock.tryAcquire(root.resolve("b.lock")).orElseThrow()) {
            assertNotSame(first, second);
        }
    }
}
