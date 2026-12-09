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

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.SortedSet;

/**
 * Reads and writes a scenario as its established collection of JSON files: one file per kind
 * of definition, the cities and terrain map of a named map, and optional settings.
 */
final class ScenarioFiles {

    static final String ENGINES_FILE = "engines.json";
    static final String CARGO_TYPES_FILE = "cargo_types.json";
    static final String TERRAIN_TYPES_FILE = "terrain_types.json";
    static final String TRACK_TYPES_FILE = "track_types.json";
    static final String RULES_FILE = "rules.json";
    static final String SENTIMENTS_FILE = "sentiments.json";
    static final String SETTINGS_FILE = "scenario_settings.json";

    /** Prevents instantiation of this utility class. */
    private ScenarioFiles() {}

    /**
     * Returns the name of the file holding the cities of a map.
     *
     * @param mapName normalized map name
     * @return the file name
     */
    static String citiesFile(String mapName) {
        return mapName + "_cities.json";
    }

    /**
     * Returns the name of the file holding the terrain map of a map.
     *
     * @param mapName normalized map name
     * @return the file name
     */
    static String mapFile(String mapName) {
        return mapName + "_map.json";
    }

    /**
     * Loads a scenario from files opened by name. This also works for resources inside a JAR,
     * which cannot be read as files.
     *
     * @param opener opens a scenario file by name
     * @param mapName normalized map name, for example {@code south_america}
     * @return the loaded scenario
     * @throws IOException if a required file is missing, or a file cannot be read or is invalid
     */
    static ScenarioData load(ScenarioFileOpener opener, String mapName) throws IOException {
        SortedSet<Engine> engines = loadRequired(opener, ENGINES_FILE, in -> ScenarioJson.loadSet(in, Engine.class));
        SortedSet<City> cities = loadRequired(opener, citiesFile(mapName), in -> ScenarioJson.loadSet(in, City.class));
        SortedSet<Cargo> cargos = loadRequired(opener, CARGO_TYPES_FILE, in -> ScenarioJson.loadSet(in, Cargo.class));
        SortedSet<Terrain> terrainTypes = loadRequired(opener, TERRAIN_TYPES_FILE,
                in -> ScenarioJson.loadSet(in, Terrain.class));
        SortedSet<TrackType> trackTypes = loadRequired(opener, TRACK_TYPES_FILE,
                in -> ScenarioJson.loadSet(in, TrackType.class));
        Rules rules = loadRequired(opener, RULES_FILE, in -> ScenarioJson.load(in, Rules.class));
        SortedSet<Sentiment> sentiments = loadRequired(opener, SENTIMENTS_FILE,
                in -> ScenarioJson.loadSet(in, Sentiment.class));
        IntArray2D map = loadRequired(opener, mapFile(mapName), in -> ScenarioJson.load(in, IntArray2D.class));
        ScenarioSettings settings = loadSettings(opener);

        return new ScenarioData(engines, cities, cargos, terrainTypes, trackTypes, sentiments, rules, map,
                settings.clock(), settings.currentSentimentId(), settings.cityGrowthEnabled());
    }

    /**
     * Writes a scenario as files in a directory. The settings file preserves the clock,
     * sentiment, and city-growth selections across a write/load cycle.
     *
     * @param directory scenario data directory, created if missing
     * @param mapName normalized map name, for example {@code south_america}
     * @param scenario the scenario to write
     * @throws IOException if a file cannot be written
     */
    static void save(File directory, String mapName, ScenarioData scenario) throws IOException {
        if (!directory.isDirectory() && !directory.mkdirs()) {
            throw new IOException("Could not create scenario directory: " + directory);
        }
        ScenarioJson.save(new File(directory, ENGINES_FILE), scenario.engines());
        ScenarioJson.save(new File(directory, citiesFile(mapName)), scenario.cities());
        ScenarioJson.save(new File(directory, CARGO_TYPES_FILE), scenario.cargos());
        ScenarioJson.save(new File(directory, TERRAIN_TYPES_FILE), scenario.terrainTypes());
        ScenarioJson.save(new File(directory, TRACK_TYPES_FILE), scenario.trackTypes());
        ScenarioJson.save(new File(directory, RULES_FILE), scenario.rules());
        ScenarioJson.save(new File(directory, SENTIMENTS_FILE), scenario.sentiments());
        ScenarioJson.saveCompact(new File(directory, mapFile(mapName)), scenario.terrainMap());
        ScenarioJson.save(new File(directory, SETTINGS_FILE),
                new ScenarioSettings(scenario.clock(), scenario.currentSentimentId(),
                        scenario.cityGrowthEnabled()));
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
    interface ScenarioFileOpener {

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
