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

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Helpers for collections of {@link Identifiable} objects: lookups and indexes by identifier.
 */
public final class IdentifiableUtils {

    /**
     * Prevents instantiation of this utility class.
     */
    private IdentifiableUtils() {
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
}
