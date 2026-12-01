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

package freerails.io;

import freerails.util.json.ExclusionStrategy;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import freerails.util.json.ColorAdapter;
import freerails.util.json.JsonFiles;
import freerails.io.adapter.MoneyAdapter;
import freerails.util.Identifiable;
import freerails.model.operations.cargo.Cargo;
import freerails.model.economy.Money;
import freerails.model.economy.Sentiment;
import freerails.model.terrain.city.City;
import freerails.model.terrain.Terrain;
import freerails.model.track.TrackType;
import freerails.model.operations.train.Engine;
import freerails.util.color.ARGBColor;
import freerails.util.geometry.IntArray2D;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Type;
import java.util.*;

/**
 * Loads and saves game data using the application's Gson configuration.
 */
public final class GsonManager {

    private static Gson gson;
    static
    {
        GsonBuilder builder = new GsonBuilder().serializeNulls().setPrettyPrinting();
        builder.registerTypeAdapter(Money.class, new MoneyAdapter());
        builder.registerTypeAdapter(ARGBColor.class, new ColorAdapter());
        builder.setExclusionStrategies(new ExclusionStrategy());
        gson = builder.create();
    }
    private static Gson compact_gson;
    static
    {
        GsonBuilder builder = new GsonBuilder();
        compact_gson = builder.create();
    }

    private static final Type enginesListType = new TypeToken<List<Engine>>(){}.getType();
    private static final Type citiesListType = new TypeToken<List<City>>(){}.getType();
    private static final Type cargoTypesListType = new TypeToken<List<Cargo>>(){}.getType();
    private static final Type terrainTypesListType = new TypeToken<List<Terrain>>(){}.getType();
    private static final Type terrainColorsMapType = new TypeToken<Map<String, ARGBColor>>(){}.getType();
    private static final Type trackTypeListType = new TypeToken<List<TrackType>>(){}.getType();
    private static final Type sentimentListType = new TypeToken<List<Sentiment>>(){}.getType();

    private static final TypeToken<IntArray2D> typeTokenArray2D = new TypeToken<>() {
    };

    /**
     * Prevents instantiation of this utility class.
     */
    private GsonManager() {}

    /**
     * Loads engine definitions from a JSON file.
     *
     * @param file source file
     * @return engines ordered by identifier
     * @throws IOException if the file cannot be read
     */
    public static SortedSet<Engine> loadEngines(File file) throws IOException {
        return fromFile(file, GsonManager::loadEngines);
    }

    /**
     * Loads engine definitions from a JSON stream. The stream is not closed.
     *
     * @param in source of the JSON
     * @return engines ordered by identifier
     * @throws IOException if the stream cannot be read
     */
    public static SortedSet<Engine> loadEngines(InputStream in) throws IOException {
        return loadAsSortedSet(in, enginesListType);
    }

    /**
     * Loads city definitions from a JSON file.
     *
     * @param file source file
     * @return cities ordered by identifier
     * @throws IOException if the file cannot be read
     */
    public static SortedSet<City> loadCities(File file) throws IOException {
        return fromFile(file, GsonManager::loadCities);
    }

    /**
     * Loads city definitions from a JSON stream. The stream is not closed.
     *
     * @param in source of the JSON
     * @return cities ordered by identifier
     * @throws IOException if the stream cannot be read
     */
    public static SortedSet<City> loadCities(InputStream in) throws IOException {
        return loadAsSortedSet(in, citiesListType);
    }

    /**
     * Loads cargo definitions from a JSON file.
     *
     * @param file source file
     * @return cargo types ordered by identifier
     * @throws IOException if the file cannot be read
     */
    public static SortedSet<Cargo> loadCargoTypes(File file) throws IOException {
        return fromFile(file, GsonManager::loadCargoTypes);
    }

    /**
     * Loads cargo definitions from a JSON stream. The stream is not closed.
     *
     * @param in source of the JSON
     * @return cargo types ordered by identifier
     * @throws IOException if the stream cannot be read
     */
    public static SortedSet<Cargo> loadCargoTypes(InputStream in) throws IOException {
        return loadAsSortedSet(in, cargoTypesListType);
    }

    /**
     * Loads terrain definitions from a JSON file.
     *
     * @param file source file
     * @return terrain types ordered by identifier
     * @throws IOException if the file cannot be read
     */
    public static SortedSet<Terrain> loadTerrainTypes(File file) throws IOException {
        return fromFile(file, GsonManager::loadTerrainTypes);
    }

    /**
     * Loads terrain definitions from a JSON stream. The stream is not closed.
     *
     * @param in source of the JSON
     * @return terrain types ordered by identifier
     * @throws IOException if the stream cannot be read
     */
    public static SortedSet<Terrain> loadTerrainTypes(InputStream in) throws IOException {
        return loadAsSortedSet(in, terrainTypesListType);
    }

    /**
     * Loads terrain colors keyed by terrain name from a stream, so that it
     * also works for resources inside a JAR. The stream is not closed.
     *
     * @param in source of the JSON object
     * @return map of terrain names to colors
     * @throws IOException if the stream cannot be read or holds no JSON object
     */
    public static Map<String, ARGBColor> loadTerrainColors(InputStream in) throws IOException {
        Map<String, ARGBColor> colors;
        try {
            colors = JsonFiles.load(gson, in, terrainColorsMapType);
        } catch (JsonParseException e) {
            throw new IOException("Invalid terrain colors.", e);
        }
        if (colors == null) {
            throw new IOException("Terrain colors are empty.");
        }
        return colors;
    }

    /**
     * Loads a two-dimensional integer array from JSON.
     *
     * @param file source file
     * @return loaded array
     * @throws IOException if the file cannot be read
     */
    public static IntArray2D loadArray2D(File file) throws  IOException {
        return fromFile(file, GsonManager::loadArray2D);
    }

    /**
     * Loads a two-dimensional integer array from a JSON stream. The stream is
     * not closed.
     *
     * @param in source of the JSON
     * @return loaded array
     * @throws IOException if the stream cannot be read
     */
    public static IntArray2D loadArray2D(InputStream in) throws IOException {
        return load(in, typeTokenArray2D.getType());
    }

    /**
     * Loads track definitions and prepares each definition for use.
     *
     * @param file source file
     * @return track types ordered by identifier
     * @throws IOException if the file cannot be read
     */
    public static SortedSet<TrackType> loadTrackTypes(File file) throws IOException {
        return fromFile(file, GsonManager::loadTrackTypes);
    }

    /**
     * Loads track definitions from a JSON stream and prepares each definition
     * for use. The stream is not closed.
     *
     * @param in source of the JSON
     * @return track types ordered by identifier
     * @throws IOException if the stream cannot be read
     */
    public static SortedSet<TrackType> loadTrackTypes(InputStream in) throws IOException {
        SortedSet<TrackType> trackTypes = loadAsSortedSet(in, trackTypeListType);
        // prepare
        for (TrackType trackType: trackTypes) {
            trackType.prepare();
        }
        return trackTypes;
    }

    /**
     * Loads sentiment definitions from a JSON file.
     *
     * @param file source file
     * @return sentiments ordered by identifier
     * @throws IOException if the file cannot be read
     */
    public static SortedSet<Sentiment> loadSentiments(File file) throws IOException {
        return fromFile(file, GsonManager::loadSentiments);
    }

    /**
     * Loads sentiment definitions from a JSON stream. The stream is not closed.
     *
     * @param in source of the JSON
     * @return sentiments ordered by identifier
     * @throws IOException if the stream cannot be read
     */
    public static SortedSet<Sentiment> loadSentiments(InputStream in) throws IOException {
        return loadAsSortedSet(in, sentimentListType);
    }

    /**
     * Deserializes a JSON file into the specified reflective type.
     *
     * @param file source file
     * @param type type represented by the JSON
     * @param <E> result type
     * @return deserialized value
     * @throws IOException if the file cannot be read
     */
    public static <E> E load(File file, Type type) throws IOException {
        return JsonFiles.load(gson, file, type);
    }

    /**
     * Deserializes a JSON stream into the specified reflective type. The
     * stream is not closed.
     *
     * @param in source of the JSON
     * @param type type represented by the JSON
     * @param <E> result type
     * @return deserialized value
     * @throws IOException if the stream cannot be read
     */
    public static <E> E load(InputStream in, Type type) throws IOException {
        return JsonFiles.load(gson, in, type);
    }

    /**
     * Opens a file, loads it with the specified stream loader and closes it.
     *
     * @param file source file
     * @param loader loads the value from the opened stream
     * @param <E> result type
     * @return loaded value
     * @throws IOException if the file cannot be read
     */
    private static <E> E fromFile(File file, JsonFiles.StreamLoader<E> loader) throws IOException {
        return JsonFiles.fromFile(file, loader);
    }

    /**
     * Loads identifiable values into a sorted set and checks identifier uniqueness.
     *
     * @param in source of the JSON
     * @param type reflective collection type
     * @param <T> identifiable element type
     * @return values ordered by identifier
     * @throws IOException if the stream cannot be read
     * @throws IllegalArgumentException if identifiers are duplicated
     */
    private static <T extends Identifiable> SortedSet<T> loadAsSortedSet(InputStream in, Type type) throws IOException {
        return JsonFiles.loadSortedSetWithUniqueIds(gson, in, type);
    }

    /**
     * Serializes an object as formatted JSON and writes it to a file, creating
     * missing parent directories.
     *
     * @param file destination file
     * @param object object to serialize
     * @throws IOException if the file cannot be written
     */
    public static void save(File file, Object object) throws IOException {
        JsonFiles.save(gson, file, object);
    }

    /**
     * Serializes an object as compact JSON and writes it to a file, creating
     * missing parent directories.
     *
     * @param file destination file
     * @param object object to serialize
     * @throws IOException if the file cannot be written
     */
    public static void saveCompact(File file, Object object) throws IOException {
        JsonFiles.save(compact_gson, file, object);
    }
}
