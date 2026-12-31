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

package freerails.util.serialization;

import freerails.util.geometry.IntPoint2D;
import freerails.util.TestUtils;
import org.junit.jupiter.api.Test;


import java.io.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the shared deserialization filter. */
public class SerializationFilterTest {

    private static final SerializationFilter FILTER =
            new SerializationFilter(100, 1_000_000, 64L * 1024 * 1024, 1_000_000, List.of("freerails."));

    /**
     * Tests that FreeRails, value and standard container classes are allowed.
     */
    @Test
    public void testAllowsSupportedClasses() {
        assertTrue(FILTER.isAllowedClass(IntPoint2D.class));
        assertTrue(FILTER.isAllowedClass(String.class));
        assertTrue(FILTER.isAllowedClass(ArrayList.class));
        assertTrue(FILTER.isAllowedClass(int[].class));
        assertTrue(FILTER.isAllowedClass(IntPoint2D[].class));
        assertTrue(FILTER.isAllowedClass(List.of(1, 2).getClass()));
    }

    /**
     * Tests that unrelated JDK classes are rejected.
     */
    @Test
    public void testRejectsUnsupportedClasses() {
        assertFalse(FILTER.isAllowedClass(File.class));
        assertFalse(FILTER.isAllowedClass(java.util.Date.class));
        assertFalse(FILTER.isAllowedClass(File[].class));
    }

    /**
     * Tests that a stream containing only allowed classes is read.
     *
     * @throws Exception if the round trip fails
     */
    @Test
    public void testReadsAllowedGraph() throws Exception {
        Map<String, List<IntPoint2D>> value = new HashMap<>();
        value.put("points", new ArrayList<>(List.of(new IntPoint2D(1, 2))));
        assertEquals(value, roundTrip(value, FILTER));
    }

    /**
     * Tests that a stream containing a disallowed class is rejected.
     */
    @Test
    public void testRejectsDisallowedGraph() {
        List<Object> value = new ArrayList<>(List.of(new File("x")));
        TestUtils.assertThrows(InvalidClassException.class, () -> roundTrip(value, FILTER));
    }

    /**
     * Tests that the array length limit is enforced.
     */
    @Test
    public void testRejectsOversizedArray() {
        SerializationFilter filter = new SerializationFilter(100, 1_000_000, 64L * 1024 * 1024, 10, List.of("freerails."));
        TestUtils.assertThrows(InvalidClassException.class, () -> roundTrip(new int[11], filter));
    }

    private static Object roundTrip(Object value, ObjectInputFilter filter) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(value);
        }
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            in.setObjectInputFilter(filter);
            return in.readObject();
        }
    }
}
