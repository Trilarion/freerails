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

import java.io.ObjectInputFilter;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.List;
import java.util.Map;

/**
 * Deserialization filter that applies size and complexity limits and allows only the classes of
 * the given packages plus standard value and container classes.
 *
 * <p>The JDK counts references and bytes over the whole life of the object stream being filtered,
 * also across {@code reset()}, so these limits apply to everything that stream reads. A caller that
 * wants them to apply to each message must read each message with its own stream, for example
 * with {@link SerializationUtils#deserialize(byte[], ObjectInputFilter)}.
 *
 * @param maxDepth maximum object graph depth
 * @param maxReferences maximum number of object references read by the stream
 * @param maxStreamBytes maximum number of bytes read from the stream
 * @param maxArrayLength maximum length of any single array
 * @param allowedPackagePrefixes prefixes of the class names that are allowed in addition to the
 *                               standard classes, such as {@code "com.example."}
 */
public record SerializationFilter(long maxDepth, long maxReferences, long maxStreamBytes, long maxArrayLength,
                                  List<String> allowedPackagePrefixes)
        implements ObjectInputFilter {

    /**
     * Copies the allowed package prefixes.
     *
     * @throws NullPointerException if the prefixes or one of them is null
     */
    public SerializationFilter {
        allowedPackagePrefixes = List.copyOf(allowedPackagePrefixes);
    }

    @Override
    public Status checkInput(FilterInfo info) {
        if (info.depth() > maxDepth || info.references() > maxReferences
                || info.streamBytes() > maxStreamBytes
                || info.arrayLength() > maxArrayLength) {
            return Status.REJECTED;
        }

        Class<?> type = info.serialClass();
        if (type == null) {
            return Status.UNDECIDED;
        }
        return isAllowedClass(type) ? Status.ALLOWED : Status.REJECTED;
    }

    /**
     * Determines whether a serialized class belongs to the supported type set.
     *
     * @param type class being checked
     * @return {@code true} if the class is permitted by the filter
     */
    public boolean isAllowedClass(Class<?> type) {
        if (type.isArray()) {
            Class<?> component = type.getComponentType();
            return component == Object.class || component == Map.Entry.class || component.isPrimitive()
                    || isAllowedClass(component);
        }
        if (Proxy.isProxyClass(type)) {
            return false;
        }
        String name = type.getName();
        for (String prefix : allowedPackagePrefixes) {
            if (name.startsWith(prefix)) {
                return true;
            }
        }
        if (type == String.class || type == Boolean.class || type == Byte.class
                || type == Short.class || type == Integer.class || type == Long.class
                || type == Float.class || type == Double.class || type == Character.class
                || type == Enum.class || type == Number.class
                || type == BigInteger.class
                || type == BigDecimal.class) {
            return true;
        }
        if (type == java.util.ArrayList.class || type == java.util.LinkedList.class
                || type == java.util.HashMap.class || type == java.util.LinkedHashMap.class
                || type == java.util.TreeMap.class || type == java.util.HashSet.class
                || type == java.util.LinkedHashSet.class || type == java.util.TreeSet.class
                || type == java.util.Vector.class || type == java.util.Hashtable.class
                || name.equals("java.util.Arrays$ArrayList")) {
            return true;
        }
        return name.startsWith("java.util.Collections$")
                || name.startsWith("java.util.ImmutableCollections$")
                || name.equals("java.util.CollSer")
                || name.equals("java.util.HashMap$Node")
                || name.equals("java.util.LinkedHashMap$Entry")
                || name.equals("java.util.TreeMap$Entry");
    }
}
