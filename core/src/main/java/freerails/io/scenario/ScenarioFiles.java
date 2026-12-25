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

import freerails.model.cargo.Cargo;
import freerails.model.city.City;
import freerails.model.economy.Sentiment;
import freerails.model.game.Rules;
import freerails.model.scenario.ScenarioData;
import freerails.model.simulation.Clock;
import freerails.model.terrain.Terrain;
import freerails.model.track.TrackType;
import freerails.model.train.Engine;
import freerails.util.geometry.IntArray2D;
import freerails.util.json.JsonFiles;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.List;
import java.util.SortedSet;

/**
 * Reads and writes a scenario as its established collection of JSON files: one file per kind
 * of definition, the cities and terrain map of a named map, and optional settings.
 */
public final class ScenarioFiles {

    static final String CITIES_FILE = "cities.json";
    static final String MAP_FILE = "map.json";
    static final String ENGINES_FILE = "engines.json";
    static final String CARGO_TYPES_FILE = "cargo_types.json";
    static final String TERRAIN_TYPES_FILE = "terrain_types.json";
    static final String TRACK_TYPES_FILE = "track_types.json";
    static final String RULES_FILE = "rules.json";
    static final String SENTIMENTS_FILE = "sentiments.json";
    static final String RAILROAD_NAMES_FILE = "railroad_names.json";
    static final String SETTINGS_FILE = "scenario_settings.json";

    /** Prevents instantiation of this utility class. */
    private ScenarioFiles() {}

    /**
     * Loads a scenario from files opened by name. This also works for resources inside a JAR,
     * which cannot be read as files.
     *
     * @param opener opens a scenario file by name
     * @return the loaded scenario
     * @throws IOException if a required file is missing, or a file cannot be read or is invalid
     */
    public static ScenarioData load(ScenarioFileOpener opener) throws IOException {
        SortedSet<Engine> engines = loadRequired(opener, ENGINES_FILE, in -> ScenarioJson.loadSet(in, Engine.class));
        SortedSet<City> cities = loadRequired(opener, CITIES_FILE, in -> ScenarioJson.loadSet(in, City.class));
        SortedSet<Cargo> cargos = loadRequired(opener, CARGO_TYPES_FILE, in -> ScenarioJson.loadSet(in, Cargo.class));
        SortedSet<Terrain> terrainTypes = loadRequired(opener, TERRAIN_TYPES_FILE,
                in -> ScenarioJson.loadSet(in, Terrain.class));
        SortedSet<TrackType> trackTypes = loadRequired(opener, TRACK_TYPES_FILE,
                in -> ScenarioJson.loadSet(in, TrackType.class));
        Rules rules = loadRequired(opener, RULES_FILE, in -> ScenarioJson.load(in, Rules.class));
        SortedSet<Sentiment> sentiments = loadRequired(opener, SENTIMENTS_FILE,
                in -> ScenarioJson.loadSet(in, Sentiment.class));
        IntArray2D map = loadRequired(opener, MAP_FILE, in -> ScenarioJson.load(in, IntArray2D.class));
        List<String> railroadNames = loadRequired(opener, RAILROAD_NAMES_FILE, ScenarioFiles::loadNames);
        ScenarioSettings settings = loadSettings(opener);

        return new ScenarioData(engines, cities, cargos, terrainTypes, trackTypes, sentiments, rules, map,
                settings.clock(), settings.currentSentimentId(), settings.cityGrowthEnabled(),
                railroadNames);
    }

    /**
     * Writes a scenario as files created by name. The settings file preserves the clock,
     * sentiment, and city-growth selections across a write/load cycle.
     *
     * @param creator creates a scenario file by name
     * @param scenario the scenario to write
     * @throws IOException if a file cannot be written
     */
    public static void save(ScenarioFileCreator creator, ScenarioData scenario) throws IOException {
        save(creator, ENGINES_FILE, scenario.engines());
        save(creator, CITIES_FILE, scenario.cities());
        save(creator, CARGO_TYPES_FILE, scenario.cargos());
        save(creator, TERRAIN_TYPES_FILE, scenario.terrainTypes());
        save(creator, TRACK_TYPES_FILE, scenario.trackTypes());
        save(creator, RULES_FILE, scenario.rules());
        save(creator, SENTIMENTS_FILE, scenario.sentiments());
        save(creator, RAILROAD_NAMES_FILE, scenario.railroadNames().toArray(String[]::new));
        save(creator, SETTINGS_FILE, new ScenarioSettings(scenario.clock(), scenario.currentSentimentId(),
                scenario.cityGrowthEnabled()));
        try (OutputStream out = creator.create(MAP_FILE)) {
            ScenarioJson.saveCompact(out, scenario.terrainMap());
        }
    }

    /**
     * Writes a value to a new scenario file.
     *
     * @param creator creates a scenario file by name
     * @param name the file name
     * @param value the value to write
     * @throws IOException if the file cannot be written
     */
    private static void save(ScenarioFileCreator creator, String name, Object value) throws IOException {
        try (OutputStream out = creator.create(name)) {
            ScenarioJson.save(out, value);
        }
    }

    /**
     * Loads a list of names.
     *
     * @param in the opened file
     * @return the names
     * @throws IOException if the file cannot be read or does not hold a list of texts
     */
    private static List<String> loadNames(InputStream in) throws IOException {
        String[] names = ScenarioJson.load(in, String[].class);
        if (names == null || Arrays.asList(names).contains(null)) {
            throw new IOException("Expected a list of names.");
        }
        return List.of(names);
    }

    /**
     * Loads the optional settings file. A missing file, or a missing setting in it, means the
     * default.
     *
     * @param opener opens a scenario file by name
     * @return the scenario settings
     * @throws IOException if the settings file cannot be read or is invalid
     */
    private static ScenarioSettings loadSettings(ScenarioFileOpener opener) throws IOException {
        try (InputStream in = opener.open(SETTINGS_FILE)) {
            ScenarioSettings settings = in == null ? null
                    : read(SETTINGS_FILE, in, stream -> ScenarioJson.load(stream, ScenarioSettings.class));
            return settings == null ? new ScenarioSettings(null, null, null) : settings;
        }
    }

    /**
     * Opens a required scenario file, loads it and closes it.
     *
     * @param opener opens a scenario file by name
     * @param name the file name
     * @param loader loads the value from the opened stream
     * @param <E> result type
     * @return the loaded value
     * @throws IOException if the file is missing, cannot be read or is invalid
     */
    private static <E> E loadRequired(ScenarioFileOpener opener, String name, JsonFiles.StreamLoader<E> loader)
            throws IOException {
        try (InputStream in = opener.open(name)) {
            if (in == null) {
                throw new FileNotFoundException("Missing scenario file: " + name);
            }
            return read(name, in, loader);
        }
    }

    /**
     * Loads a value from an opened scenario file and names the file in any error.
     *
     * @param name the file name
     * @param in the opened file
     * @param loader loads the value from the stream
     * @param <E> result type
     * @return the loaded value
     * @throws IOException if the file cannot be read or is invalid
     */
    private static <E> E read(String name, InputStream in, JsonFiles.StreamLoader<E> loader) throws IOException {
        try {
            return loader.load(in);
        } catch (IOException e) {
            throw new IOException("Could not load scenario file " + name + ": " + e.getMessage(), e);
        }
    }

    /**
     * Opens a scenario file by name.
     */
    @FunctionalInterface
    public interface ScenarioFileOpener {

        /**
         * Opens the named scenario file.
         *
         * @param name the file name, for example {@code engines.json}
         * @return a stream over the file, or {@code null} if there is no such file
         * @throws IOException if the file exists but cannot be opened
         */
        InputStream open(String name) throws IOException;
    }

    /**
     * Creates a scenario file by name.
     */
    @FunctionalInterface
    public interface ScenarioFileCreator {
        /**
         * Creates the named scenario file.
         *
         * @param name the file name, for example {@code engines.json}
         * @return a stream that writes the file; closing it completes the file
         * @throws IOException if the file cannot be created
         */
        OutputStream create(String name) throws IOException;
    }

    /**
     * The optional settings of a scenario. A setting the file does not give gets its default;
     * Gson creates records through this constructor, so this also applies to loaded settings.
     *
     * @param clock the simulation clock
     * @param currentSentimentId the identifier of the current public sentiment
     * @param cityGrowthEnabled whether city growth is enabled
     */
    private record ScenarioSettings(Clock clock, Integer currentSentimentId, Boolean cityGrowthEnabled) {

        ScenarioSettings {
            clock = clock == null ? ScenarioData.defaultClock() : clock;
            currentSentimentId = currentSentimentId == null ? ScenarioData.DEFAULT_SENTIMENT_ID : currentSentimentId;
            cityGrowthEnabled = cityGrowthEnabled == null ? ScenarioData.DEFAULT_CITY_GROWTH_ENABLED : cityGrowthEnabled;
        }
    }
}
