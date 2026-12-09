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

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InvalidClassException;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;

/**
 * Helpers that serialize objects to and from byte arrays with Java object serialization.
 */
public final class SerializationUtils {

    /**
     * Prevents instantiation of this utility class.
     */
    private SerializationUtils() {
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
}
