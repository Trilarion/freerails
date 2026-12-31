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

package freerails.util;

import org.junit.jupiter.api.Test;


import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests {@link IdentifiableUtils}.
 */
public class IdentifiableUtilsTest {

    private final List<Identifiable> values = Arrays.asList(new Identifiable(3), new Identifiable(7));

    /**
     * Tests contains id behavior.
     */
    @Test
    public void testContainsId() {
        assertTrue(IdentifiableUtils.containsId(7, values));
        assertFalse(IdentifiableUtils.containsId(9, values));
        assertFalse(IdentifiableUtils.containsId(7, Collections.emptyList()));
    }

    /**
     * Tests the maps by identifier and their rejection of duplicate identifiers.
     */
    @Test
    public void testMapsById() {
        Map<Integer, Identifiable> byId = IdentifiableUtils.mapById(values);
        assertSame(values.get(1), byId.get(7));
        assertEquals(Map.of(3, 0, 7, 1), IdentifiableUtils.mapIdToIndex(values));

        List<Identifiable> duplicates = Arrays.asList(new Identifiable(3), new Identifiable(3));
        TestUtils.assertThrows(IllegalArgumentException.class, () -> IdentifiableUtils.mapById(duplicates));
        TestUtils.assertThrows(IllegalArgumentException.class, () -> IdentifiableUtils.mapIdToIndex(duplicates));
        TestUtils.assertThrows(IllegalArgumentException.class, () -> IdentifiableUtils.verifyUniqueIds(duplicates));
    }
}
