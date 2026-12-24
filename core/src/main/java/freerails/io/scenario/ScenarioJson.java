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
import freerails.io.scenario.DefinitionFiles.CargoTypeEntry;
import freerails.io.scenario.DefinitionFiles.CityEntry;
import freerails.io.scenario.DefinitionFiles.ClockEntry;
import freerails.io.scenario.DefinitionFiles.EngineEntry;
import freerails.io.scenario.DefinitionFiles.MapEntry;
import freerails.io.scenario.DefinitionFiles.RulesEntry;
import freerails.io.scenario.DefinitionFiles.SentimentEntry;
import freerails.io.scenario.DefinitionFiles.TerrainEntry;
import freerails.io.scenario.DefinitionFiles.TrackTypeEntry;
import freerails.model.cargo.Cargo;
import freerails.model.city.City;
import freerails.model.economy.Sentiment;
import freerails.model.game.Rules;
import freerails.model.simulation.Clock;
import freerails.model.terrain.Terrain;
import freerails.model.track.TrackType;
import freerails.model.train.Engine;
import freerails.util.Identifiable;
import freerails.util.geometry.IntArray2D;
import freerails.util.json.JsonFiles;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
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
                .disableJdkUnsafe()
                .registerTypeAdapterFactory(new DefinitionAdapter<>(Engine.class, EngineEntry.class,
                        EngineEntry::of, EngineEntry::toModel, entry -> label("engine", entry.id())))
                .registerTypeAdapterFactory(new DefinitionAdapter<>(City.class, CityEntry.class,
                        CityEntry::of, CityEntry::toModel, entry -> label("city", entry.id())))
                .registerTypeAdapterFactory(new DefinitionAdapter<>(Cargo.class, CargoTypeEntry.class,
                        CargoTypeEntry::of, CargoTypeEntry::toModel, entry -> label("cargo type", entry.id())))
                .registerTypeAdapterFactory(new DefinitionAdapter<>(Terrain.class, TerrainEntry.class,
                        TerrainEntry::of, TerrainEntry::toModel, entry -> label("terrain type", entry.id())))
                .registerTypeAdapterFactory(new DefinitionAdapter<>(TrackType.class, TrackTypeEntry.class,
                        TrackTypeEntry::of, TrackTypeEntry::toModel, entry -> label("track type", entry.id())))
                .registerTypeAdapterFactory(new DefinitionAdapter<>(Sentiment.class, SentimentEntry.class,
                        SentimentEntry::of, SentimentEntry::toModel, entry -> label("sentiment", entry.id())))
                .registerTypeAdapterFactory(new DefinitionAdapter<>(Rules.class, RulesEntry.class,
                        RulesEntry::of, RulesEntry::toModel, entry -> "rules"))
                .registerTypeAdapterFactory(new DefinitionAdapter<>(IntArray2D.class, MapEntry.class,
                        MapEntry::of, MapEntry::toModel, entry -> "map"))
                .registerTypeAdapterFactory(new DefinitionAdapter<>(Clock.class, ClockEntry.class,
                        ClockEntry::of, ClockEntry::toModel, entry -> "clock"));
    }

    /**
     * Names a definition in an error message.
     *
     * @param kind the kind of definition
     * @param id the id, or null if it is missing
     * @return the name, such as {@code engine 5}
     */
    private static String label(String kind, Integer id) {
        return id == null ? kind + " without id" : kind + ' ' + id;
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
     * Serializes a value as formatted JSON and writes it to a stream, which is not closed.
     *
     * @param out destination stream
     * @param object value to serialize
     * @throws IOException if the stream cannot be written
     */
    static void save(OutputStream out, Object object) throws IOException {
        JsonFiles.write(PRETTY_GSON, out, object);
    }

    /**
     * Serializes a value as compact JSON and writes it to a stream, which is not closed. Used for
     * large values such as the terrain map.
     *
     * @param out destination stream
     * @param object value to serialize
     * @throws IOException if the stream cannot be written
     */
    static void saveCompact(OutputStream out, Object object) throws IOException {
        JsonFiles.write(COMPACT_GSON, out, object);
    }
}
