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

import org.jetbrains.annotations.NotNull;

import java.io.*;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;

/**
 * General-purpose collection, serialization, validation, and comparison
 * helpers.
 */
public final class Utils {

    /**
     * Prevents instantiation of this utility class.
     */
    private Utils() {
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
     * Compares two serializable objects by comparing their serialized byte
     * representations.
     *
     * @param a first object to serialize
     * @param b second object to serialize
     * @return {@code true} if the serialized byte arrays are identical
     * @throws IllegalStateException if either object cannot be serialized
     */
    public static boolean equalsBySerialization(Serializable a, Serializable b) {

        byte[] bytesA = writeToByteArray(a);
        byte[] bytesB = writeToByteArray(b);
        if (bytesA.length != bytesB.length) return false;

        for (int i = 0; i < bytesA.length; i++) {
            if (bytesA[i] != bytesB[i]) return false;
        }

        return true;
    }

    /**
     * Creates a deep copy of an object by serializing and deserializing it.
     *
     * @param serializable object to copy
     * @return the deserialized copy
     * @throws IllegalStateException if serialization or deserialization fails
     */
    public static Serializable cloneBySerialisation(Serializable serializable) {
        byte[] bytes = writeToByteArray(serializable);
        try {
            return deserialize(bytes, null);
        } catch (IOException | ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Serializes an object into a byte array with its own object stream.
     *
     * @param serializable object to serialize
     * @return its serialized representation
     * @throws IOException if the object cannot be serialized
     */
    public static byte[] serialize(Serializable serializable) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream objectOutput = new ObjectOutputStream(bytes)) {
            objectOutput.writeObject(serializable);
        }
        return bytes.toByteArray();
    }

    /**
     * Deserializes one object from a byte array with its own object stream, so that the
     * limits of a filter apply to this object alone.
     *
     * @param bytes serialized object data
     * @param filter filter applied to the object stream, or {@code null} for none
     * @return the deserialized object
     * @throws IOException if the data cannot be read, the filter rejects it, or the object
     * is not serializable
     * @throws ClassNotFoundException if a class of the object cannot be found
     */
    public static Serializable deserialize(byte[] bytes, ObjectInputFilter filter)
            throws IOException, ClassNotFoundException {
        try (ObjectInputStream objectInput = new ObjectInputStream(new ByteArrayInputStream(bytes))) {
            if (filter != null) {
                objectInput.setObjectInputFilter(filter);
            }
            Object object = objectInput.readObject();
            if (!(object instanceof Serializable serializable)) {
                throw new InvalidClassException("Deserialized object is not serializable.");
            }
            return serializable;
        }
    }

    /**
     * Serializes an object into a byte array.
     *
     * @param serializable object to serialize
     * @return its serialized representation
     * @throws IllegalStateException if the object cannot be serialized
     */
    private static byte[] writeToByteArray(Serializable serializable) {
        try {
            return serialize(serializable);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Moves a file over a target file, atomically if the file system supports it and
     * otherwise as a plain replacing move.
     *
     * @param source file to move
     * @param target file to replace
     * @throws IOException if the file cannot be moved
     */
    public static void moveReplacing(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /**
     * Compares two objects, treating two {@code null} references as equal.
     *
     * @param a first object
     * @param b second object
     * @return {@code true} if both are null or {@link Object#equals(Object)}
     * reports them equal
     */
    public static boolean equal(Object a, Object b) {
        if (null == a || null == b) {
            return null == a && null == b;
        }
        return a.equals(b);
    }

    /**
     * Ensures that an object reference passed as a parameter to the calling method is not null.
     *
     * @param reference an object reference
     * @param message message to include in the exception if the reference is null
     * @param <T> referenced value type
     * @return the non-null reference that was checked
     * @throws NullPointerException if {@code reference} is null
     */
    public static <T> T verifyNotNull(T reference, String message) throws NullPointerException {
        if (null == reference) {
            throw new NullPointerException(message);
        }
        return reference;
    }

    /**
     * Checks that an object reference is not null.
     *
     * @param reference an object reference
     * @param <T> referenced value type
     * @return the non-null reference that was checked
     * @throws NullPointerException if {@code reference} is null
     */
    public static <T> T verifyNotNull(T reference) throws NullPointerException {
        return verifyNotNull(reference, null);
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
        verifyNotNull(iterable);
        for (E e: iterable) {
            verifyNotNull(e);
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
        verifyNotNull(keys);
        Map<K, V> map = new HashMap<>();
        for (K key: keys) {
            map.put(key, value);
        }
        return map;
    }

    /**
     * Tests whether a collection contains an object with the given identifier.
     *
     * @param id identifier to find
     * @param c collection to search
     * @param <E> identifiable element type
     * @return {@code true} if an element has the specified identifier
     * @throws NullPointerException if the collection is null
     */
    public static <E extends Identifiable> boolean containsId(final int id, @NotNull final Collection<E> c) {
        for (E e: c) {
            if (e.getId() == id) {
                return true;
            }
        }
        return false;
    }

    /**
     * Creates a map from identifier to object.
     *
     * @param values identifiable objects to index
     * @param <E> identifiable element type
     * @return a mutable map from identifier to object
     * @throws IllegalArgumentException if identifiers are duplicated
     */
    public static <E extends Identifiable> Map<Integer, E> mapById(@NotNull Collection<E> values) {
        Map<Integer, E> valueById = new HashMap<>(values.size());
        for (E value : values) {
            if (valueById.put(value.getId(), value) != null) {
                throw new IllegalArgumentException("Duplicate ID: " + value.getId());
            }
        }
        return valueById;
    }

    /**
     * Creates a map from identifier to position in a list.
     *
     * @param values ordered identifiable objects to index
     * @param <E> identifiable element type
     * @return a mutable map from identifier to zero-based list position
     * @throws IllegalArgumentException if identifiers are duplicated
     */
    public static <E extends Identifiable> Map<Integer, Integer> mapIdToIndex(@NotNull List<E> values) {
        Map<Integer, Integer> indexById = new HashMap<>(values.size());
        for (int index = 0; index < values.size(); index++) {
            int id = values.get(index).getId();
            if (indexById.put(id, index) != null) {
                throw new IllegalArgumentException("Duplicate ID: " + id);
            }
        }
        return indexById;
    }

    /**
     * Verifies that no two objects of a collection share an identifier.
     *
     * @param values identifiable objects to inspect
     * @param <E> identifiable element type
     * @throws IllegalArgumentException if identifiers are duplicated
     * @throws NullPointerException if the collection or one of its elements is null
     */
    public static <E extends Identifiable> void verifyUniqueIds(@NotNull Collection<E> values) {
        mapById(values);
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