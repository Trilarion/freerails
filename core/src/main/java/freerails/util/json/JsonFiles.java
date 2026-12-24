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

package freerails.util.json;

import freerails.util.IdentifiableUtils;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonIOException;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import freerails.util.Identifiable;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 * Reads and writes UTF-8 encoded JSON files and streams with a given {@link Gson} instance.
 */
public final class JsonFiles {

    /**
     * Prevents instantiation of this utility class.
     */
    private JsonFiles() {
    }

    /**
     * Loads a value from an open stream.
     *
     * @param <E> result type
     */
    @FunctionalInterface
    public interface StreamLoader<E> {

        /**
         * Loads the value.
         *
         * @param in stream to read from; it is closed by the caller
         * @return loaded value
         * @throws IOException if the stream cannot be read
         */
        E load(InputStream in) throws IOException;
    }

    /**
     * Opens a file, loads a value from it with a stream loader and closes it.
     *
     * @param file source file
     * @param loader loads the value from the opened stream
     * @param <E> result type
     * @return loaded value
     * @throws IOException if the file cannot be read
     */
    public static <E> E fromFile(File file, StreamLoader<E> loader) throws IOException {
        try (InputStream in = new FileInputStream(file)) {
            return loader.load(in);
        }
    }

    /**
     * Deserializes a JSON stream into the specified reflective type. The stream is not closed.
     *
     * @param gson Gson instance to use
     * @param in source of the JSON
     * @param type type represented by the JSON
     * @param <E> result type
     * @return deserialized value
     * @throws IOException if the stream cannot be read
     */
    public static <E> E load(Gson gson, InputStream in, Type type) throws IOException {
        return gson.fromJson(reader(in), type);
    }

    /**
     * Deserializes a JSON file into the specified reflective type.
     *
     * @param gson Gson instance to use
     * @param file source file
     * @param type type represented by the JSON
     * @param <E> result type
     * @return deserialized value
     * @throws IOException if the file cannot be read
     */
    public static <E> E load(Gson gson, File file, Type type) throws IOException {
        return fromFile(file, in -> load(gson, in, type));
    }

    /**
     * Deserializes a JSON object into a value of the type of some defaults, such as a record,
     * taking each property that the JSON lacks or sets to null from the defaults. Properties
     * of the JSON that the type does not have are ignored. The stream is not closed.
     *
     * @param gson Gson instance to use
     * @param in source of the JSON
     * @param defaults the value whose properties are used where the JSON has none
     * @param <E> result type
     * @return deserialized value
     * @throws IOException if the stream cannot be read
     * @throws JsonParseException if the JSON is not an object or a property has the wrong
     * type
     */
    public static <E> E loadWithDefaults(Gson gson, InputStream in, E defaults) throws IOException {
        JsonElement read;
        try {
            read = JsonParser.parseReader(reader(in));
        } catch (JsonIOException e) {
            throw new IOException(e);
        }
        if (!read.isJsonObject()) {
            throw new JsonParseException("Expected a JSON object.");
        }
        JsonObject merged = gson.toJsonTree(defaults).getAsJsonObject();
        for (Map.Entry<String, JsonElement> property : read.getAsJsonObject().entrySet()) {
            if (!property.getValue().isJsonNull()) {
                merged.add(property.getKey(), property.getValue());
            }
        }
        @SuppressWarnings("unchecked")
        Class<E> type = (Class<E>) defaults.getClass();
        return gson.fromJson(merged, type);
    }

    /**
     * Deserializes a JSON file into a value of the type of some defaults, taking each property
     * that the file lacks or sets to null from the defaults.
     *
     * @param gson Gson instance to use
     * @param file source file
     * @param defaults the value whose properties are used where the file has none
     * @param <E> result type
     * @return deserialized value
     * @throws IOException if the file cannot be read
     * @throws JsonParseException if the JSON is not an object or a property has the wrong
     * type
     * @see #loadWithDefaults(Gson, InputStream, Object)
     */
    public static <E> E loadWithDefaults(Gson gson, File file, E defaults) throws IOException {
        return fromFile(file, in -> loadWithDefaults(gson, in, defaults));
    }

    /**
     * Deserializes a JSON array of identifiable values into a sorted set. The stream is not
     * closed.
     *
     * @param gson Gson instance to use
     * @param in source of the JSON
     * @param listType reflective type of a list of the values
     * @param <T> identifiable element type
     * @return the values in their natural order
     * @throws IOException if the stream cannot be read
     * @throws JsonParseException if the JSON is not an array of values or contains null
     * @throws IllegalArgumentException if identifiers are duplicated
     */
    public static <T extends Identifiable> SortedSet<T> loadSortedSetWithUniqueIds(Gson gson, InputStream in,
                                                                                   Type listType)
            throws IOException {
        List<T> list = load(gson, in, listType);
        if (list == null || list.contains(null)) {
            throw new JsonParseException("Expected a JSON array of values without null elements.");
        }
        IdentifiableUtils.verifyUniqueIds(list);
        return new TreeSet<>(list);
    }

    /**
     * Serializes an object as JSON and writes it to a file, creating missing parent
     * directories.
     *
     * @param gson Gson instance to use
     * @param file destination file
     * @param object object to serialize
     * @throws IOException if the file cannot be written
     */
    public static void save(Gson gson, File file, Object object) throws IOException {
        Path path = file.toPath();
        Path parent = path.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.writeString(path, gson.toJson(object), StandardCharsets.UTF_8);
    }

    /**
     * Serializes an object as JSON and writes it to a stream, which is not closed.
     *
     * @param gson Gson instance to use
     * @param out destination stream
     * @param object object to serialize
     * @throws IOException if the stream cannot be written
     */
    public static void write(Gson gson, OutputStream out, Object object) throws IOException {
        Writer writer = new BufferedWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8));
        try {
            gson.toJson(object, writer);
        } catch (JsonIOException e) {
            throw new IOException(e);
        }
        writer.flush();
    }

    /**
     * Wraps a stream in a buffered UTF-8 reader.
     *
     * @param in source stream
     * @return reader over the stream
     */
    private static Reader reader(InputStream in) {
        return new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
    }
}
