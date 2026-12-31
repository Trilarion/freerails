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
import org.junit.jupiter.api.Test;


import java.io.Serializable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests {@link SerializationUtils}.
 */
public class SerializationUtilsTest {

    /**
     * Tests equals by serialization behavior.
     */
    @Test
    public void testEqualsBySerialization() {

        Serializable a = new IntPoint2D(10, 10);
        Serializable b = new IntPoint2D(10, 10);
        Serializable c = new IntPoint2D(30, 10);

        assertTrue(SerializationUtils.equalsBySerialization(a, b));
        assertTrue(SerializationUtils.equalsBySerialization(a, a));
        assertTrue(SerializationUtils.equalsBySerialization(b, b));
        assertTrue(SerializationUtils.equalsBySerialization(c, c));
        assertFalse(SerializationUtils.equalsBySerialization(a, c));
    }

    /**
     * Tests clone by serialisation creates equal independent copy behavior.
     */
    @Test
    public void testCloneBySerialisationCreatesEqualIndependentCopy() {
        IntPoint2D original = new IntPoint2D(4, 9);

        Serializable copy = SerializationUtils.cloneBySerialisation(original);

        assertEquals(original, copy);
        assertNotSame(original, copy);
    }

}
