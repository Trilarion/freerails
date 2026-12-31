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

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Tests pair behavior.
 */
public class PairTest {

    /**
     * Tests equals handles null values and is reflexive behavior.
     */
    @Test
    public void testEqualsHandlesNullValuesAndIsReflexive() {
        Pair<String, Integer> bothNull = new Pair<>(null, null);
        Pair<String, Integer> sameValues = new Pair<>(null, null);

        assertEquals(bothNull, bothNull);
        assertEquals(bothNull, sameValues);
        assertEquals(sameValues, bothNull);
        assertEquals(bothNull.hashCode(), sameValues.hashCode());
        assertFalse(bothNull.equals(new Pair<>("value", null)));
    }

    /**
     * Tests accessors string representation and type sensitive equality behavior.
     */
    @Test
    public void testAccessorsStringRepresentationAndTypeSensitiveEquality() {
        Pair<String, Integer> pair = new Pair<>("route", 12);

        assertEquals("route", pair.a());
        assertEquals(Integer.valueOf(12), pair.b());
        assertEquals("Pair(route, 12)", pair.toString());
        assertFalse(pair.equals(null));
        assertFalse(pair.equals("Pair(route, 12)"));
        assertFalse(pair.equals(new Pair<>("route", 13)));
        assertFalse(pair.equals(new Pair<>("other", 12)));
    }
}
