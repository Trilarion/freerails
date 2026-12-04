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

package freerails.io.scenario;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import freerails.model.economy.Money;
import freerails.model.track.TrackType;
import freerails.util.Identifiable;
import freerails.util.json.JsonFiles;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Type;
import java.util.List;
import java.util.SortedSet;

/**
 * The JSON format of scenario definitions: the Gson configuration for the game's definition
 * types, and reading and writing values with it. {@code ScenarioFiles} uses it for the files of
 * a scenario; tests and tools use it for single definition files.
 */
public final class ScenarioJson {

    private static final Gson PRETTY_GSON = builder().setPrettyPrinting().create();
    private static final Gson COMPACT_GSON = builder().create();

    /**
     * Prevents instantiation of this utility class.
     */
    private ScenarioJson() {}

    /**
     * Creates a Gson builder that knows how to read and write the game's definition types.
     *
     * @return the configured builder
     */
    private static GsonBuilder builder() {
        return new GsonBuilder()
                .serializeNulls()
                .registerTypeAdapter(Money.class, new MoneyAdapter().nullSafe())
                .registerTypeAdapter(TrackType.class, new TrackTypeAdapter());
    }

    /**
     * Deserializes a JSON stream into the specified type. The stream is not closed.
     *
     * @param in source of the JSON
     * @param type type represented by the JSON
     * @param <E> result type
     * @return deserialized value
     * @throws IOException if the stream cannot be read or does not hold a valid value of the type
     */
    public static <E> E load(InputStream in, Type type) throws IOException {
        try {
            return JsonFiles.load(PRETTY_GSON, in, type);
        } catch (JsonParseException e) {
            throw invalid(e);
        }
    }

    /**
     * Deserializes a JSON array of identifiable definitions into a set ordered by identifier.
     * The stream is not closed.
     *
     * @param in source of the JSON array
     * @param elementType type of the definitions
     * @param <T> definition type
     * @return the definitions ordered by identifier
     * @throws IOException if the stream cannot be read, does not hold valid definitions, or
     *                     holds two definitions with the same identifier
     */
    public static <T extends Identifiable> SortedSet<T> loadSet(InputStream in, Class<T> elementType)
            throws IOException {
        Type listType = TypeToken.getParameterized(List.class, elementType).getType();
        try {
            return JsonFiles.loadSortedSetWithUniqueIds(PRETTY_GSON, in, listType);
        } catch (JsonParseException | IllegalArgumentException e) {
            throw invalid(e);
        }
    }

    /**
     * Reports invalid content as an I/O error, as the callers expect for any file they cannot use.
     *
     * @param cause the problem with the content
     * @return the I/O error to throw
     */
    private static IOException invalid(RuntimeException cause) {
        return new IOException("Invalid JSON content: " + cause.getMessage(), cause);
    }

    /**
     * Serializes a value as formatted JSON and writes it to a file, creating missing parent
     * directories.
     *
     * @param file destination file
     * @param object value to serialize
     * @throws IOException if the file cannot be written
     */
    static void save(File file, Object object) throws IOException {
        JsonFiles.save(PRETTY_GSON, file, object);
    }

    /**
     * Serializes a value as compact JSON and writes it to a file, creating missing parent
     * directories. Used for large values such as the terrain map.
     *
     * @param file destination file
     * @param object value to serialize
     * @throws IOException if the file cannot be written
     */
    static void saveCompact(File file, Object object) throws IOException {
        JsonFiles.save(COMPACT_GSON, file, object);
    }
}
