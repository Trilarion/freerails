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

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * General-purpose helpers for lists, maps, and other collections.
 */
public final class CollectionUtils {

    /**
     * Prevents instantiation of this utility class.
     */
    private CollectionUtils() {
    }

    /**
     * Copies a list and returns an unmodifiable view of the copy.
     *
     * @param mutableList list whose elements are copied
     * @param <T> element type
     * @return an unmodifiable list containing the elements in iteration order
     */
    public static <T> List<T> immutableList(List<T> mutableList) {
        List<T> copiedList = new ArrayList<>(mutableList);
        return Collections.unmodifiableList(copiedList);
    }

    /**
     * Copies an array into an unmodifiable list.
     *
     * @param mutableArray array whose elements are copied
     * @param <T> element type
     * @return an unmodifiable list containing the array elements in order
     */
    public static <T> List<T> immutableList(T[] mutableArray) {
        List<T> copiedList = new ArrayList<>(Arrays.asList(mutableArray));
        return Collections.unmodifiableList(copiedList);
    }

    /**
     * Ensures that all elements of an iterable are not null as well as the iterable itself.
     *
     * @param iterable an iterable reference
     * @param <E> the element type of the iterable
     * @param <T> the iterable type
     * @return the iterable that was checked
     * @throws NullPointerException if the iterable or any of its elements is null
     */
    public static <E, T extends Iterable<E>> T verifyNoneNull(T iterable) {
        Objects.requireNonNull(iterable);
        for (E e: iterable) {
            Objects.requireNonNull(e);
        }
        return iterable;
    }

    /**
     * Returns an unmodifiable defensive copy of a list.
     *
     * @param list a list
     * @param <T> element type of the list
     * @return an unmodifiable copy containing the same elements
     */
    public static <T> List<T> verifyUnmodifiable(List<T> list) {
        return List.copyOf(list);
    }

    /**
     * Converts boolean values to integers, using {@code 1} for true and
     * {@code 0} for false.
     *
     * @param values boolean values to convert
     * @return a mutable list containing one integer for each input value
     */
    public static List<Integer> integerListFromBoolean(boolean... values) {
        List<Integer> integers = new ArrayList<>(values.length);
        for (boolean value : values) {
            integers.add(value ? 1 : 0);
        }
        return integers;
    }

    /**
     * Returns the sum of the integers in a list.
     *
     * @param list integers to sum
     * @return the sum of the list's values
     * @throws NullPointerException if the list or one of its elements is null
     */
    public static int sumOfIntegerList(List<Integer> list) {
        int sum = 0;
        for (Integer value : list) {
            sum += value;
        }
        return sum;
    }

    /**
     * Returns a copy of a list with its final element removed.
     *
     * @param list list to copy
     * @param <T> element type
     * @return a new list containing all but the last element
     * @throws IndexOutOfBoundsException if {@code list} is empty
     */
    public static <T> List<T> removeLastOfList(List<T> list) {
        List<T> values = new ArrayList<>(list);
        if (values.isEmpty()) {
            throw new IndexOutOfBoundsException("List is empty");
        }
        values.removeLast();
        return values;
    }

    /**
     * Returns a new list containing the elements of two lists in sequence.
     *
     * @param listA elements to place first
     * @param listB elements to place after {@code listA}
     * @param <T> element type
     * @return a mutable list containing both input lists' elements
     */
    public static <T> List<T> combineTwoLists(List<T> listA, List<T> listB) {
        List<T> values = new ArrayList<>(listA.size() + listB.size());
        values.addAll(listA);
        values.addAll(listB);
        return values;
    }

    /**
     * Removes the last element from a list.
     *
     * @param list list from which to remove the last element
     * @param <T> element type
     * @throws IndexOutOfBoundsException if the list is empty
     * @throws UnsupportedOperationException if the list does not support removal
     */
    public static <T> void removeLast(List<T> list) {
        if (list.isEmpty()) {
            throw new IndexOutOfBoundsException("List is empty");
        }
        list.removeLast();
    }

    /**
     * Creates a mutable map associating each key with the same value.
     *
     * @param keys keys to include in the map
     * @param value value to associate with every key
     * @param <K> key type
     * @param <V> value type
     * @return a new map initialized with the supplied keys
     * @throws NullPointerException if {@code keys} is null
     */
    public static <K, V> Map<K, V> initializedMap(Collection<K> keys, V value) {
        Objects.requireNonNull(keys);
        Map<K, V> map = new HashMap<>();
        for (K key: keys) {
            map.put(key, value);
        }
        return map;
    }

    /**
     * Returns the value stored for a key and fails if there is none.
     *
     * @param map map to look in
     * @param key key to find
     * @param description what the key identifies, used in the error message
     * @param <K> key type
     * @param <V> value type
     * @return the value stored for the key
     * @throws IllegalArgumentException if the map has no value for the key
     */
    public static <K, V> V getExisting(@NotNull Map<K, V> map, K key, String description) {
        V value = map.get(key);
        if (value == null) {
            throw new IllegalArgumentException("Unknown " + description + ": " + key);
        }
        return value;
    }
}
