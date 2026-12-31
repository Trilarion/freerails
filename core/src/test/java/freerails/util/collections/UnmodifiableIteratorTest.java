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

package freerails.util.collections;

import freerails.util.TestUtils;
import org.junit.jupiter.api.Test;


import java.util.Arrays;
import java.util.Iterator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests unmodifiable iterator behavior.
 */
public class UnmodifiableIteratorTest {

    /**
     * Tests factory provides read only iterator behavior.
     */
    @Test
    public void testFactoryProvidesReadOnlyIterator() {
        Iterator<String> iterator = UnmodifiableIterator.of(Arrays.asList("a", "b").iterator());

        assertTrue(iterator.hasNext());
        assertEquals("a", iterator.next());
        TestUtils.assertThrows(UnsupportedOperationException.class, iterator::remove);
    }
}
