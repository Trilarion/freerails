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


import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * Tests {@link CollectionUtils}.
 */
public class CollectionUtilsTest {

    /**
     * Tests remove last removes last element rather than size value behavior.
     */
    @Test
    public void testRemoveLastRemovesLastElementRatherThanSizeValue() {
        List<Integer> values = new ArrayList<>(Arrays.asList(4, 2, 3));

        CollectionUtils.removeLast(values);

        assertEquals(Arrays.asList(4, 2), values);
    }

    /**
     * Tests remove last rejects empty collection behavior.
     */
    @Test
    public void testRemoveLastRejectsEmptyCollection() {
        TestUtils.assertThrows(IndexOutOfBoundsException.class, () -> CollectionUtils.removeLast(new ArrayList<>()));
    }

    /**
     * Tests remove last of list returns copy without last element behavior.
     */
    @Test
    public void testRemoveLastOfListReturnsCopyWithoutLastElement() {
        List<String> original = new ArrayList<>(Arrays.asList("a", "b", "c"));

        List<String> result = CollectionUtils.removeLastOfList(original);

        assertEquals(Arrays.asList("a", "b"), result);
        assertEquals(Arrays.asList("a", "b", "c"), original);
    }

    /**
     * Tests verify unmodifiable returns defensive immutable copy behavior.
     */
    @Test
    public void testVerifyUnmodifiableReturnsDefensiveImmutableCopy() {
        List<String> source = new ArrayList<>(Arrays.asList("one", "two"));

        List<String> result = CollectionUtils.verifyUnmodifiable(source);
        source.add("three");

        assertEquals(Arrays.asList("one", "two"), result);
        TestUtils.assertThrows(UnsupportedOperationException.class, () -> result.add("four"));
    }

    /**
     * Tests immutable list overloads return defensive immutable copies behavior.
     */
    @Test
    public void testImmutableListOverloadsReturnDefensiveImmutableCopies() {
        List<String> sourceList = new ArrayList<>(Arrays.asList("one", "two"));
        String[] sourceArray = {"three", "four"};

        List<String> fromList = CollectionUtils.immutableList(sourceList);
        List<String> fromArray = CollectionUtils.immutableList(sourceArray);
        sourceList.add("five");
        sourceArray[0] = "changed";

        assertEquals(Arrays.asList("one", "two"), fromList);
        assertEquals(Arrays.asList("three", "four"), fromArray);
        assertUnmodifiable(fromList);
        assertUnmodifiable(fromArray);
    }

    /**
     * Tests that verify none null returns the iterable and rejects null elements.
     */
    @Test
    public void testVerifyNoneNull() {
        Object value = new Object();
        List<Object> iterable = Collections.singletonList(value);
        assertSame(iterable, CollectionUtils.verifyNoneNull(iterable));
        TestUtils.assertThrows(NullPointerException.class, () -> CollectionUtils.verifyNoneNull(null));
        TestUtils.assertThrows(NullPointerException.class, () -> CollectionUtils.verifyNoneNull(Arrays.asList(value, null)));
    }

    /**
     * Tests integer list sum and list combination behavior.
     */
    @Test
    public void testIntegerListSumAndListCombination() {
        assertEquals(Arrays.asList(1, 0, 1), CollectionUtils.integerListFromBoolean(true, false, true));
        assertEquals(Collections.emptyList(), CollectionUtils.integerListFromBoolean());
        assertEquals(6, CollectionUtils.sumOfIntegerList(Arrays.asList(1, 2, 3)));
        assertEquals(0, CollectionUtils.sumOfIntegerList(Collections.emptyList()));
        assertEquals(Arrays.asList("a", "b", "c"),
                CollectionUtils.combineTwoLists(Arrays.asList("a", "b"), Collections.singletonList("c")));
    }

    /**
     * Tests initialized map behavior.
     */
    @Test
    public void testInitializedMap() {
        Map<String, Integer> initialized = CollectionUtils.initializedMap(Arrays.asList("a", "b"), 5);

        assertEquals(2, initialized.size());
        assertEquals(Integer.valueOf(5), initialized.get("a"));
        assertEquals(Integer.valueOf(5), initialized.get("b"));
        assertEquals(new HashMap<>(), CollectionUtils.initializedMap(Collections.emptyList(), 5));
    }

    /**
     * Tests that get existing returns the value and rejects a missing key.
     */
    @Test
    public void testGetExisting() {
        Map<Integer, String> map = Map.of(1, "one");
        assertEquals("one", CollectionUtils.getExisting(map, 1, "number"));
        IllegalArgumentException exception = TestUtils.assertThrows(IllegalArgumentException.class,
                () -> CollectionUtils.getExisting(map, 2, "number"));
        assertEquals("Unknown number: 2", exception.getMessage());
    }

    /**
     * Asserts unmodifiable.
     * @param list the list to use in the test.
     */
    private static void assertUnmodifiable(List<?> list) {
        TestUtils.assertThrows(UnsupportedOperationException.class, list::clear);
    }

}
