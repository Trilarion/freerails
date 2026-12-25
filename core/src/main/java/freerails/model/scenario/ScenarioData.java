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

package freerails.model.scenario;

import freerails.model.cargo.Cargo;
import freerails.model.simulation.Clock;
import freerails.model.game.Rules;
import freerails.model.economy.Sentiment;
import freerails.model.simulation.Time;
import freerails.model.terrain.Terrain;
import freerails.model.world.TerrainTile;
import freerails.model.city.City;
import freerails.model.track.TrackType;
import freerails.model.train.Engine;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.util.geometry.IntArray2D;
import freerails.util.geometry.IntPoint2D;

import java.util.*;

/**
 * Scenario configuration, separate from the mutable game world. The map
 * contains terrain type IDs; generated track and player state are not part of
 * scenario configuration.
 *
 * @param engines            the engines
 * @param cities             the cities
 * @param cargos             the cargos
 * @param terrainTypes       the terrain types
 * @param trackTypes         the track types
 * @param sentiments         the sentiments
 * @param rules              the rules
 * @param terrainMap         the terrain map
 * @param clock              the clock
 * @param currentSentimentId the identifier of the current sentiment
 * @param cityGrowthEnabled  whether cities grow during the game
 * @param railroadNames      the names a railroad can get at the start of a game
 */
public record ScenarioData(SortedSet<Engine> engines, SortedSet<City> cities, SortedSet<Cargo> cargos, SortedSet<Terrain> terrainTypes,
                           SortedSet<TrackType> trackTypes, SortedSet<Sentiment> sentiments, Rules rules, IntArray2D terrainMap, Clock clock,
                           int currentSentimentId, boolean cityGrowthEnabled, List<String> railroadNames) {

    /** Calendar year at the start of a scenario that does not set one. */
    public static final int DEFAULT_START_YEAR = 1840;
    /** Clock ticks per year of a scenario that does not set them. */
    public static final int DEFAULT_TICKS_PER_YEAR = 1200;
    /** Initial sentiment of a scenario that does not set one. */
    public static final int DEFAULT_SENTIMENT_ID = 2;
    /** Whether cities grow in a scenario that does not say. */
    public static final boolean DEFAULT_CITY_GROWTH_ENABLED = true;

    /**
     * Creates the clock of a scenario that does not set one, at the start of
     * {@link #DEFAULT_START_YEAR}.
     *
     * @return a new default clock
     */
    public static Clock defaultClock() {
        return new Clock(DEFAULT_START_YEAR, DEFAULT_TICKS_PER_YEAR, new Time(0));
    }

    /**
     * Creates a scenario data from the supplied values.
     *
     * @param engines            the engines
     * @param cities             the cities
     * @param cargos             the cargos
     * @param terrainTypes       the terrain types
     * @param trackTypes         the track types
     * @param sentiments         the sentiments
     * @param rules              the rules
     * @param terrainMap         the terrain map
     * @param clock              the clock
     * @param currentSentimentId the identifier to use
     */
    public ScenarioData(SortedSet<Engine> engines, SortedSet<City> cities, SortedSet<Cargo> cargos,
                        SortedSet<Terrain> terrainTypes, SortedSet<TrackType> trackTypes,
                        SortedSet<Sentiment> sentiments, Rules rules, IntArray2D terrainMap,
                        Clock clock, int currentSentimentId) {
        this(engines, cities, cargos, terrainTypes, trackTypes, sentiments, rules, terrainMap,
                clock, currentSentimentId, DEFAULT_CITY_GROWTH_ENABLED, List.of());
    }

    /**
     * Creates a scenario data from the supplied values.
     *
     * @param engines            the engines
     * @param cities             the cities
     * @param cargos             the cargos
     * @param terrainTypes       the terrain types
     * @param trackTypes         the track types
     * @param sentiments         the sentiments
     * @param rules              the rules
     * @param terrainMap         the terrain map
     * @param clock              the clock
     * @param currentSentimentId the identifier to use
     * @param cityGrowthEnabled  the city growth enabled
     * @param railroadNames      the names a railroad can get at the start of a game
     */
    public ScenarioData(SortedSet<Engine> engines, SortedSet<City> cities, SortedSet<Cargo> cargos,
                        SortedSet<Terrain> terrainTypes, SortedSet<TrackType> trackTypes,
                        SortedSet<Sentiment> sentiments, Rules rules, IntArray2D terrainMap,
                        Clock clock, int currentSentimentId, boolean cityGrowthEnabled,
                        List<String> railroadNames) {
        this.engines = copySet(engines);
        this.cities = copySet(cities);
        this.cargos = copySet(cargos);
        this.terrainTypes = copySet(terrainTypes);
        this.trackTypes = copySet(trackTypes);
        this.sentiments = copySet(sentiments);
        this.rules = Objects.requireNonNull(rules, "rules");
        this.terrainMap = copyArray(terrainMap);
        this.clock = copyClock(clock);
        this.currentSentimentId = currentSentimentId;
        this.cityGrowthEnabled = cityGrowthEnabled;
        this.railroadNames = List.copyOf(railroadNames);
        validate();
    }

    /**
     * Creates the world builder for this scenario's definitions and settings.
     * Terrain tiles are applied after building so scenario map randomization
     * remains the responsibility of the scenario initializer.
     */
    public World.Builder toWorldBuilder() {
        return new World.Builder()
                .setEngines(engines())
                .setCities(cities())
                .setCargos(cargos())
                .setTerrainTypes(terrainTypes())
                .setTrackTypes(trackTypes())
                .setSentiments(sentiments())
                .setRules(rules)
                .setMapSize(terrainMap.getSize())
                .setClock(clock)
                .setCurrentSentimentId(currentSentimentId)
                .setCityGrowthEnabled(cityGrowthEnabled)
                .setRailroadNames(railroadNames);
    }

    /**
     * Captures scenario configuration and terrain IDs from an existing world.
     */
    public static ScenarioData fromWorld(UnmodifiableWorld world) {
        Objects.requireNonNull(world, "world");
        IntPoint2D size = world.getMapSize();
        IntArray2D map = new IntArray2D(size.x(), size.y());
        for (int x = 0; x < size.x(); x++) {
            for (int y = 0; y < size.y(); y++) {
                TerrainTile tile = world.getTile(new IntPoint2D(x, y));
                map.set(x, y, tile.terrainTypeId());
            }
        }
        return new ScenarioData(
                new TreeSet<>(world.getEngines()),
                new TreeSet<>(world.getCities()),
                new TreeSet<>(world.getCargos()),
                new TreeSet<>(world.getTerrains()),
                new TreeSet<>(world.getTrackTypes()),
                new TreeSet<>(world.getSentiments()),
                world.getRules(),
                map,
                world.getClock(),
                world.getSentiment().getId(),
                world.isCityGrowthEnabled(),
                world.getRailroadNames());
    }

    /**
     * Validates the current state and reports invalid values.
     */
    private void validate() {
        if (terrainMap.getWidth() <= 0 || terrainMap.getHeight() <= 0) {
            throw new IllegalArgumentException("Scenario map dimensions must be positive.");
        }
        Set<Integer> terrainIds = new HashSet<>();
        for (Terrain terrain : terrainTypes) {
            terrainIds.add(terrain.getId());
        }
        if (!terrainIds.contains(0)) {
            throw new IllegalArgumentException("Scenario terrain definitions must include terrain ID 0.");
        }
        for (int y = 0; y < terrainMap.getHeight(); y++) {
            for (int x = 0; x < terrainMap.getWidth(); x++) {
                if (!terrainIds.contains(terrainMap.get(x, y))) {
                    throw new IllegalArgumentException(
                            "Scenario map references unknown terrain ID: " + terrainMap.get(x, y));
                }
            }
        }
        boolean sentimentExists = sentiments.stream()
                .anyMatch(sentiment -> sentiment.getId() == currentSentimentId);
        if (!sentimentExists) {
            throw new IllegalArgumentException("Scenario references unknown sentiment ID: " + currentSentimentId);
        }
        Set<String> distinctNames = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (String name : railroadNames) {
            RailroadNames.formProblem(name).ifPresent(problem -> {
                throw new IllegalArgumentException("Scenario railroad name \"" + name + "\": " + problem);
            });
            if (!distinctNames.add(name)) {
                throw new IllegalArgumentException("Scenario has the railroad name " + name + " twice.");
            }
        }
    }

    /**
     * Returns the set.
     *
     * @param <T>    the type parameter
     * @param values the values to use
     * @return the set
     */
    private static <T> SortedSet<T> copySet(SortedSet<T> values) {
        return Collections.unmodifiableSortedSet(new TreeSet<>(Objects.requireNonNull(values)));
    }

    /**
     * Returns the array.
     *
     * @param source the source value to copy
     * @return the array
     */
    private static IntArray2D copyArray(IntArray2D source) {
        Objects.requireNonNull(source, "terrainMap");
        IntArray2D copy = new IntArray2D(source.getWidth(), source.getHeight());
        for (int y = 0; y < source.getHeight(); y++) {
            for (int x = 0; x < source.getWidth(); x++) {
                copy.set(x, y, source.get(x, y));
            }
        }
        return copy;
    }

    /**
     * Returns the clock.
     *
     * @param source the source value to copy
     * @return the clock
     */
    private static Clock copyClock(Clock source) {
        Objects.requireNonNull(source, "clock");
        return new Clock(source.getStartYear(), source.getTicksPerYear(), source.getCurrentTime());
    }

    /**
     * Returns the engines.
     *
     * @return the engines
     */
    @Override
    public SortedSet<Engine> engines() {
        return copySet(engines);
    }

    /**
     * Returns the cities.
     *
     * @return the cities
     */
    @Override
    public SortedSet<City> cities() {
        return copySet(cities);
    }

    /**
     * Returns the cargos.
     *
     * @return the cargos
     */
    @Override
    public SortedSet<Cargo> cargos() {
        return copySet(cargos);
    }

    /**
     * Returns the terrain types.
     *
     * @return the terrain types
     */
    @Override
    public SortedSet<Terrain> terrainTypes() {
        return copySet(terrainTypes);
    }

    /**
     * Returns the track types.
     *
     * @return the track types
     */
    @Override
    public SortedSet<TrackType> trackTypes() {
        return copySet(trackTypes);
    }

    /**
     * Returns the sentiments.
     *
     * @return the sentiments
     */
    @Override
    public SortedSet<Sentiment> sentiments() {
        return copySet(sentiments);
    }

    /**
     * Returns the rules.
     *
     * @return the rules
     */
    @Override
    public Rules rules() {
        return rules;
    }

    /**
     * Returns the terrain map.
     *
     * @return the terrain map
     */
    @Override
    public IntArray2D terrainMap() {
        return copyArray(terrainMap);
    }

    /**
     * Returns the clock.
     *
     * @return the clock
     */
    @Override
    public Clock clock() {
        return copyClock(clock);
    }

    /**
     * Returns the current sentiment id.
     *
     * @return the current sentiment id
     */
    @Override
    public int currentSentimentId() {
        return currentSentimentId;
    }

    /**
     * Returns whether cities expand at the end of each year in this scenario.
     */
    @Override
    public boolean cityGrowthEnabled() {
        return cityGrowthEnabled;
    }

    /**
     * Returns whether this object is equal to the specified object.
     *
     * @param obj the object to compare with this object
     * @return true if this object is equal to the specified object, otherwise false
     */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof ScenarioData other)) {
            return false;
        }
        return currentSentimentId == other.currentSentimentId
                && cityGrowthEnabled == other.cityGrowthEnabled
                && railroadNames.equals(other.railroadNames)
                && engines.equals(other.engines)
                && cities.equals(other.cities)
                && cargos.equals(other.cargos)
                && terrainTypes.equals(other.terrainTypes)
                && trackTypes.equals(other.trackTypes)
                && sentiments.equals(other.sentiments)
                && rules.equals(other.rules)
                && terrainMap.equals(other.terrainMap)
                && clock.equals(other.clock);
    }

}
