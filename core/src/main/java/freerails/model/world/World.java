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

package freerails.model.world;

import freerails.util.geometry.IntPoint2D;
import freerails.util.collections.CollectionUtils;
import freerails.model.train.motion.TrainMotion;
import freerails.model.station.EngineShop;
import freerails.model.cargo.Cargo;
import freerails.model.economy.transaction.Transaction;
import freerails.model.game.*;
import freerails.model.simulation.*;
import freerails.model.station.Station;
import freerails.model.city.City;
import freerails.model.terrain.Terrain;
import freerails.model.track.TrackType;
import freerails.model.train.Engine;
import freerails.model.train.Train;
import freerails.model.train.TrainConfiguration;
import freerails.util.*;
import freerails.model.economy.Money;
import freerails.model.player.Player;
import freerails.model.map.MapConstants;
import freerails.model.economy.Sentiment;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.Serial;
import java.util.*;

/**
 * Mutable implementation of {@link UnmodifiableWorld}, backed by Java
 * collections and a flat array of map tiles. It owns world definitions,
 * player-specific trains, stations, and engine shops, player finances, and
 * simulation state.
 */
public class World implements UnmodifiableWorld {

    @Serial
    private static final long serialVersionUID = 1L;
    private Map<Integer, List<Transaction>> transactions = new HashMap<>();
    private Map<Integer, Money> currentBalance = new HashMap<>();

    // single instances
    private final Clock clock;
    private boolean cityGrowthEnabled = true;
    private Speed speed = Speed.MODERATE;
    private final Rules rules;
    private final IntPoint2D mapSize;
    private final TerrainTile[] map;
    private final List<Player> players = new ArrayList<>();
    private final Map<Integer, String> railroadNameByPlayer = new HashMap<>();

    // global lists
    private final SortedSet<Engine> engines;
    private final SortedSet<City> cities;
    private final SortedSet<Cargo> cargos;
    private final SortedSet<Terrain> terrainTypes;
    private final SortedSet<TrackType> trackTypes;
    private final SortedSet<Sentiment> sentiments;
    private final List<String> railroadNames;

    // player specific lists
    private final Map<Integer, List<Train>> trains; // a list of trains by player ID
    private final Map<Integer, SortedSet<Station>> stations; // list of stations by player ID
    private final Map<Integer, SortedSet<EngineShop>> engineShops;

    private transient Map<Integer, Integer> cargoIndexById;
    private transient List<Cargo> cargosByIndex;
    private transient Map<Integer, Integer> trackTypeIndexById;
    private transient List<TrackType> trackTypesByIndex;
    private transient Map<Integer, Integer> playerIndexById;
    private transient Map<Integer, Engine> engineById;
    private transient Map<Integer, City> cityById;
    private transient Map<Integer, Cargo> cargoById;
    private transient Map<Integer, Terrain> terrainById;
    private transient Map<Integer, TrackType> trackTypeById;
    private transient Map<Integer, Sentiment> sentimentById;
    private transient Map<Integer, Map<Integer, Integer>> trainIndexByIdByPlayer;
    private transient Map<Integer, Map<Integer, Station>> stationByIdByPlayer;
    private transient Map<Integer, Map<Integer, EngineShop>> engineShopByIdByPlayer;

    private int currentSentimentId = 2;

    // Player-specific assets are initialized by game setup, not scenario definitions.
    /**
     * Collects the initial world definitions and required settings before
     * constructing a {@link World}. Collection setters make defensive copies
     * immediately, so later changes to a caller's set do not alter this
     * builder's configuration.
     */
    public static class Builder {

        private SortedSet<Engine> engines = new TreeSet<>();
        private SortedSet<City> cities = new TreeSet<>();
        private SortedSet<Cargo> cargos = new TreeSet<>();
        private SortedSet<Terrain> terrainTypes = new TreeSet<>();
        private SortedSet<TrackType> trackTypes = new TreeSet<>();
        private SortedSet<Sentiment> sentiments = new TreeSet<>();
        private Map<Integer, List<Train>> trains = new HashMap<>();
        private Map<Integer, SortedSet<Station>> stations = new HashMap<>();
        private Map<Integer, SortedSet<EngineShop>> engineShops = new HashMap<>();
        private Rules rules = null;
        private IntPoint2D mapSize = null;
        private Clock clock = new Clock(1840, 1200, new Time(0));
        private int currentSentimentId = 2;
        private boolean cityGrowthEnabled = true;
        private List<String> railroadNames = List.of();

        /**
         * Sets the engine definitions used by the world.
         *
         * @param engines sorted engine definitions
         * @return this builder
         */
        public Builder setEngines(@NotNull SortedSet<Engine> engines) {
            this.engines = new TreeSet<>(Objects.requireNonNull(engines));
            return this;
        }

        /**
         * Sets the cities included in the world.
         *
         * @param cities sorted city definitions
         * @return this builder
         */
        public Builder setCities(@NotNull SortedSet<City> cities) {
            this.cities = new TreeSet<>(Objects.requireNonNull(cities));
            return this;
        }

        /**
         * Sets the cargo definitions included in the world.
         *
         * @param cargos sorted cargo definitions
         * @return this builder
         */
        public Builder setCargos(@NotNull SortedSet<Cargo> cargos) {
            this.cargos = new TreeSet<>(Objects.requireNonNull(cargos));
            return this;
        }

        /**
         * Sets the terrain definitions included in the world.
         *
         * @param terrainTypes sorted terrain definitions
         * @return this builder
         */
        public Builder setTerrainTypes(@NotNull SortedSet<Terrain> terrainTypes) {
            this.terrainTypes = new TreeSet<>(Objects.requireNonNull(terrainTypes));
            return this;
        }

        /**
         * Sets the track type definitions included in the world.
         *
         * @param trackTypes sorted track type definitions
         * @return this builder
         */
        public Builder setTrackTypes(@NotNull SortedSet<TrackType> trackTypes) {
            this.trackTypes = new TreeSet<>(Objects.requireNonNull(trackTypes));
            return this;
        }

        /**
         * Sets map width and height in tiles.
         *
         * @param mapSize width and height, each of which must be positive and
         *        within the configured map limits
         * @return this builder
         */
        public Builder setMapSize(@NotNull IntPoint2D mapSize) {
            this.mapSize = new IntPoint2D(Objects.requireNonNull(mapSize));
            return this;
        }

        /**
         * Sets the rules required to build the world.
         *
         * @param rules game rules
         * @return this builder
         */
        public Builder setRules(@NotNull Rules rules) {
            this.rules = Objects.requireNonNull(rules);
            return this;
        }

        /**
         * Sets the economic sentiments available to the world.
         *
         * @param sentiments sorted sentiment definitions
         * @return this builder
         */
        public Builder setSentiments(@NotNull SortedSet<Sentiment> sentiments) {
            this.sentiments = new TreeSet<>(Objects.requireNonNull(sentiments));
            return this;
        }

        /**
         * Sets the clock configuration used by the world.
         *
         * @param clock simulation clock
         * @return this builder
         */
        public Builder setClock(@NotNull Clock clock) {
            Clock value = Objects.requireNonNull(clock);
            this.clock = new Clock(value.getStartYear(), value.getTicksPerYear(), value.getCurrentTime());
            return this;
        }

        /**
         * Sets the identifier of the currently selected economic sentiment.
         *
         * @param currentSentimentId sentiment identifier
         * @return this builder
         */
        public Builder setCurrentSentimentId(int currentSentimentId) {
            this.currentSentimentId = currentSentimentId;
            return this;
        }

        /**
         * Sets whether cities expand at the end of each year.
         *
         * @param cityGrowthEnabled whether yearly city expansion is enabled
         * @return this builder
         */
        public Builder setCityGrowthEnabled(boolean cityGrowthEnabled) {
            this.cityGrowthEnabled = cityGrowthEnabled;
            return this;
        }

        /**
         * Sets the names a railroad can get at the start of a game.
         *
         * @param railroadNames the names
         * @return this builder
         */
        public Builder setRailroadNames(@NotNull List<String> railroadNames) {
            this.railroadNames = List.copyOf(railroadNames);
            return this;
        }

        /**
         * Builds a world from the configured data.
         *
         * @return the initialized world
         * @throws IllegalStateException if rules or map size have not been set
         * @throws IllegalArgumentException if the map size is outside supported limits
         *         or terrain ID 0 is not defined
         */
        public World build() {
            if (rules == null) {
                throw new IllegalStateException("Rules not specified");
            }
            if (mapSize == null) {
                throw new IllegalStateException("Map size not specified");
            }
            validateMapSize(mapSize);
            return new World(this);
        }
    }

    /**
     * Creates a world from builder configuration and initializes its map.
     *
     * @param builder configuration to copy
     * @throws NullPointerException if the builder or its map size is null
     * @throws IllegalArgumentException if the map dimensions exceed supported limits
     */
    public World(Builder builder) {
        Objects.requireNonNull(builder, "builder");
        validateMapSize(Objects.requireNonNull(builder.mapSize, "mapSize"));
        engines = new TreeSet<>(builder.engines);
        cities = new TreeSet<>(builder.cities);
        cargos = new TreeSet<>(builder.cargos);
        terrainTypes = new TreeSet<>(builder.terrainTypes);
        if (terrainTypes.stream().noneMatch(terrain -> terrain.getId() == 0)) {
            throw new IllegalArgumentException("Terrain definitions must include terrain ID 0.");
        }
        trackTypes = new TreeSet<>(builder.trackTypes);
        trains = new HashMap<>(builder.trains);
        stations = new HashMap<>(builder.stations);
        engineShops = new HashMap<>(builder.engineShops);
        rules = builder.rules;
        sentiments = new TreeSet<>(builder.sentiments);
        railroadNames = builder.railroadNames;

        clock = new Clock(builder.clock.getStartYear(), builder.clock.getTicksPerYear(),
                builder.clock.getCurrentTime());
        currentSentimentId = builder.currentSentimentId;
        cityGrowthEnabled = builder.cityGrowthEnabled;

        // setup map
        mapSize = new IntPoint2D(builder.mapSize);
        map = new TerrainTile[Math.toIntExact((long) mapSize.x() * mapSize.y())];

        Arrays.fill(map, new TerrainTile(0));
        initializeIndexes();
    }

    /**
     * Validates positive map dimensions and the configured width, height, and
     * tile-count limits.
     *
     * @param mapSize dimensions to validate
     * @throws IllegalArgumentException if any dimension or the tile count is invalid
     */
    private static void validateMapSize(IntPoint2D mapSize) {
        if (mapSize.x() <= 0 || mapSize.y() <= 0
                || mapSize.x() > MapConstants.MAX_MAP_DIMENSION
                || mapSize.y() > MapConstants.MAX_MAP_DIMENSION) {
            throw new IllegalArgumentException("Map dimensions must be between 1 and "
                    + MapConstants.MAX_MAP_DIMENSION + " tiles.");
        }
        long tileCount = (long) mapSize.x() * mapSize.y();
        if (tileCount > MapConstants.MAX_MAP_TILE_COUNT) {
            throw new IllegalArgumentException("Map cannot contain more than "
                    + MapConstants.MAX_MAP_TILE_COUNT + " tiles.");
        }
    }

    /** Rebuilds the transient stable-ID lookup tables from the world lists. */
    private void initializeIndexes() {
        engineById = IdentifiableUtils.mapById(engines);
        cityById = IdentifiableUtils.mapById(cities);
        cargoById = IdentifiableUtils.mapById(cargos);
        terrainById = IdentifiableUtils.mapById(terrainTypes);
        trackTypeById = IdentifiableUtils.mapById(trackTypes);
        sentimentById = IdentifiableUtils.mapById(sentiments);
        cargosByIndex = new ArrayList<>(cargos);
        cargoIndexById = IdentifiableUtils.mapIdToIndex(cargosByIndex);
        trackTypesByIndex = new ArrayList<>(trackTypes);
        trackTypeIndexById = IdentifiableUtils.mapIdToIndex(trackTypesByIndex);
        playerIndexById = IdentifiableUtils.mapIdToIndex(players);

        trainIndexByIdByPlayer = new HashMap<>();
        trains.forEach((playerId, playerTrains) ->
                trainIndexByIdByPlayer.put(playerId, IdentifiableUtils.mapIdToIndex(playerTrains)));
        stationByIdByPlayer = new HashMap<>();
        stations.forEach((playerId, playerStations) ->
                stationByIdByPlayer.put(playerId, IdentifiableUtils.mapById(playerStations)));
        engineShopByIdByPlayer = new HashMap<>();
        players.forEach(player -> {
            int playerId = player.getId();
            SortedSet<EngineShop> shops = engineShops.computeIfAbsent(playerId, ignored -> new TreeSet<>());
            engineShopByIdByPlayer.put(playerId, IdentifiableUtils.mapById(shops));
        });
    }

    /**
     * Restores serialized world state and reconstructs transient lookup indexes.
     *
     * @param input serialized data source
     * @throws IOException if reading the serialized object fails
     * @throws ClassNotFoundException if a serialized class cannot be resolved
     */
    @Serial
    private void readObject(ObjectInputStream input) throws IOException, ClassNotFoundException {
        input.defaultReadObject();
        initializeIndexes();
    }

    /** {@inheritDoc} */
    @Override
    public Collection<Engine> getEngines() {
        return Collections.unmodifiableSortedSet(engines);
    }

    /** {@inheritDoc} */
    @Override
    public Engine getEngine(int id) {
        return CollectionUtils.getExisting(engineById, id, "engine ID");
    }

    /** {@inheritDoc} */
    @Override
    public Collection<City> getCities() {
        return Collections.unmodifiableSortedSet(cities);
    }

    /** {@inheritDoc} */
    @Override
    public City getCity(int id) {
        return CollectionUtils.getExisting(cityById, id, "city ID");
    }

    /** {@inheritDoc} */
    @Override
    public Collection<Cargo> getCargos() {
        return Collections.unmodifiableList(cargosByIndex);
    }

    /** {@inheritDoc} */
    @Override
    public Cargo getCargo(int id) {
        return CollectionUtils.getExisting(cargoById, id, "cargo ID");
    }

    /** {@inheritDoc} */
    @Override
    public int getCargoIndex(int cargoId) {
        return CollectionUtils.getExisting(cargoIndexById, cargoId, "cargo ID");
    }

    /** {@inheritDoc} */
    @Override
    public Cargo getCargoAtIndex(int index) {
        return cargosByIndex.get(index);
    }

    /** {@inheritDoc} */
    @Override
    public Collection<Terrain> getTerrains() {
        return Collections.unmodifiableSortedSet(terrainTypes);
    }

    /** {@inheritDoc} */
    @Override
    public Terrain getTerrain(int id) {
        return CollectionUtils.getExisting(terrainById, id, "terrain ID");
    }

    /** {@inheritDoc} */
    @Override
    public Collection<TrackType> getTrackTypes() {
        return Collections.unmodifiableList(trackTypesByIndex);
    }

    /** {@inheritDoc} */
    @Override
    public TrackType getTrackType(int id) {
        return CollectionUtils.getExisting(trackTypeById, id, "track type ID");
    }

    /** {@inheritDoc} */
    @Override
    public int getTrackTypeIndex(int trackTypeId) {
        return CollectionUtils.getExisting(trackTypeIndexById, trackTypeId, "track type ID");
    }

    /** {@inheritDoc} */
    @Override
    public TrackType getTrackTypeAtIndex(int index) {
        return trackTypesByIndex.get(index);
    }

    /** {@inheritDoc} */
    @Override
    public Collection<Train> getTrains(Player player) {
        return Collections.unmodifiableList(trains.get(getPlayerId(player)));
    }

    /** {@inheritDoc} */
    @Override
    public Train getTrain(Player player, int id) {
        int playerId = getPlayerId(player);
        return trains.get(playerId).get(getTrainIndex(playerId, id));
    }

    /** {@inheritDoc} */
    @Override
    public int getTrainIndex(Player player, int trainId) {
        int playerId = getPlayerId(player);
        return getTrainIndex(playerId, trainId);
    }

    /**
     * Returns the train index.
     *
     * @param playerId the identifier to use
     * @param trainId the identifier to use
     * @return the train index
     */
    private int getTrainIndex(int playerId, int trainId) {
        Integer index = trainIndexByIdByPlayer.get(playerId).get(trainId);
        if (index == null) {
            throw new IllegalArgumentException("Unknown train ID " + trainId + " for player " + playerId);
        }
        return index;
    }

    /** {@inheritDoc} */
    @Override
    public int allocateTrainId(Player player) {
        int playerId = getPlayerId(player);
        Map<Integer, Integer> trainIndexes = trainIndexByIdByPlayer.get(playerId);
        int candidate = 0;
        while (trainIndexes.containsKey(candidate)) {
            candidate++;
        }
        return candidate;
    }

    /** {@inheritDoc} */
    @Override
    public int allocateStationId(Player player) {
        int playerId = getPlayerId(player);
        Map<Integer, Station> stationsById = stationByIdByPlayer.get(playerId);
        int candidate = 0;
        while (stationsById.containsKey(candidate)) {
            candidate++;
        }
        return candidate;
    }

    /**
     * Adds a train to a player's list.
     *
     * @param player owner of the train
     * @param train train to add
     * @throws IllegalArgumentException if the player already has a train with
     *         the same identifier or the train references an unknown engine or
     *         wagon type
     */
    public void addTrain(Player player, Train train) {
        int playerId = getPlayerId(player);
        List<Train> playerTrains = trains.get(playerId);
        Map<Integer, Integer> trainIndexes = trainIndexByIdByPlayer.get(playerId);
        if (trainIndexes.containsKey(train.getId())) {
            throw new IllegalArgumentException("Train with id already existing. Cannot add.");
        }
        validateTrainConfiguration(train.getConfiguration());
        playerTrains.add(train);
        trainIndexes.put(train.getId(), playerTrains.size() - 1);
    }

    /**
     * Replaces a train's configuration after validating its type identifiers.
     *
     * @param player owner of the train
     * @param trainId identifier of the train to update
     * @param configuration replacement configuration
     * @throws IllegalArgumentException if the train or any referenced type is unknown
     */
    public void updateTrainConfiguration(Player player, int trainId, TrainConfiguration configuration) {
        Train train = getTrain(player, trainId);
        validateTrainConfiguration(configuration);
        train.setConfiguration(configuration);
    }

    /**
     * Validates that a configuration's engine and wagon type identifiers exist in this world.
     *
     * @param configuration train configuration to validate
     * @throws IllegalArgumentException if any referenced type is unknown
     */
    private void validateTrainConfiguration(TrainConfiguration configuration) {
        Objects.requireNonNull(configuration);
        int engineId = configuration.engineId();
        if (!engineById.containsKey(engineId)) {
            throw new IllegalArgumentException("Unknown engine ID " + engineId);
        }
        for (int wagonTypeId : configuration.wagonTypes()) {
            if (!cargoById.containsKey(wagonTypeId)) {
                throw new IllegalArgumentException("Unknown wagon type ID " + wagonTypeId);
            }
        }
    }

    /**
     * Removes the identified train from a player's list.
     *
     * @param player owner of the train
     * @param id identifier of the train to remove
     * @throws IllegalArgumentException if no matching train exists
     */
    public void removeTrain(Player player, int id) {
        int playerId = getPlayerId(player);
        List<Train> playerTrains = trains.get(playerId);
        Map<Integer, Integer> trainIndexes = trainIndexByIdByPlayer.get(playerId);
        int index = getTrainIndex(playerId, id);
        playerTrains.remove(index);
        trainIndexes.remove(id);
        for (int i = index; i < playerTrains.size(); i++) {
            trainIndexes.put(playerTrains.get(i).getId(), i);
        }
    }

    /** {@inheritDoc} */
    @Override
    public Collection<Station> getStations(Player player) {
        return Collections.unmodifiableSortedSet(stations.get(getPlayerId(player)));
    }

    /** {@inheritDoc} */
    @Override
    public Station getStation(Player player, int id) {
        return CollectionUtils.getExisting(stationByIdByPlayer.get(getPlayerId(player)), id, "station ID");
    }

    /** {@inheritDoc} */
    @Override
    public Collection<EngineShop> getEngineShops(Player player) {
        return Collections.unmodifiableSortedSet(engineShops.get(getPlayerId(player)));
    }

    /** {@inheritDoc} */
    @Override
    public EngineShop getEngineShop(Player player, int id) {
        return CollectionUtils.getExisting(engineShopByIdByPlayer.get(getPlayerId(player)), id, "engine shop ID");
    }

    /**
     * Adds an engine shop to a player's facilities.
     *
     * @param player owner of the shop
     * @param engineShop shop to add
     * @throws IllegalArgumentException if the player already has a shop with
     *         the same identifier
     */
    public void addEngineShop(Player player, EngineShop engineShop) {
        int playerId = getPlayerId(player);
        SortedSet<EngineShop> playerShops = engineShops.get(playerId);
        Map<Integer, EngineShop> shopsById = engineShopByIdByPlayer.get(playerId);
        if (shopsById.containsKey(engineShop.getId())) {
            throw new IllegalArgumentException("Engine shop with id already existing. Cannot add.");
        }
        if (!playerShops.add(engineShop)) {
            throw new IllegalArgumentException("Engine shop cannot be added to the player's collection.");
        }
        shopsById.put(engineShop.getId(), engineShop);
    }

    /**
     * Removes an engine shop by identifier.
     *
     * @param player owner of the shop
     * @param id identifier of the shop to remove
     */
    public void removeEngineShop(Player player, int id) {
        int playerId = getPlayerId(player);
        SortedSet<EngineShop> playerShops = engineShops.get(playerId);
        Map<Integer, EngineShop> shopsById = engineShopByIdByPlayer.get(playerId);
        EngineShop engineShop = CollectionUtils.getExisting(shopsById, id, "engine shop ID");
        playerShops.remove(engineShop);
        shopsById.remove(id);
    }

    /**
     * Adds a station to a player's station set.
     *
     * @param player owner of the station
     * @param station station to add
     * @throws IllegalArgumentException if the player already has a station
     *         with the same identifier
     */
    public void addStation(Player player, Station station) {
        int playerId = getPlayerId(player);
        SortedSet<Station> playerStations = stations.get(playerId);
        Map<Integer, Station> stationsById = stationByIdByPlayer.get(playerId);
        if (stationsById.containsKey(station.getId())) {
            throw new IllegalArgumentException("Station with id already existing. Cannot add.");
        }
        if (!playerStations.add(station)) {
            throw new IllegalArgumentException("Station cannot be added to the player's collection.");
        }
        stationsById.put(station.getId(), station);
    }

    /**
     * Removes a station by identifier from a player's station set.
     *
     * @param player owner of the station
     * @param id identifier of the station to remove
     * @throws IllegalArgumentException if no matching station exists
     */
    public void removeStation(Player player, int id) {
        int playerId = getPlayerId(player);
        SortedSet<Station> playerStations = stations.get(playerId);
        Map<Integer, Station> stationsById = stationByIdByPlayer.get(playerId);
        Station station = CollectionUtils.getExisting(stationsById, id, "station ID");
        engineShops.get(playerId).stream()
                .filter(engineShop -> engineShop.getLocation().equals(station.getLocation()))
                .map(EngineShop::getId)
                .toList()
                .forEach(engineShopId -> removeEngineShop(player, engineShopId));
        playerStations.remove(station);
        stationsById.remove(id);
    }

    /** Returns the sentiment currently selected by this world. */
    @Override
    public Sentiment getSentiment() {
        return CollectionUtils.getExisting(sentimentById, currentSentimentId, "sentiment ID");
    }

    /** {@inheritDoc} */
    @Override
    public Collection<Sentiment> getSentiments() {
        return Collections.unmodifiableSortedSet(sentiments);
    }

    /** {@inheritDoc} */
    @Override
    public Rules getRules() {
        return rules;
    }

    /**
     * Records an activity on a train with a start time of at least the current
     * world tick.
     *
     * @param player owner of the train
     * @param trainId identifier of the train
     * @param activity activity to attach
     */
    public void addActivity(Player player, int trainId, TrainMotion activity) {
        Train train = getTrain(player, trainId);
        train.getRuntimeState().addActivity(activity, clock.getCurrentTime().ticks());
    }

    /**
     * Adds a player and initializes that player's trains, stations, account,
     * and transaction list. The railroad has the player's name until
     * {@link #setRailroadName} gives it another.
     *
     * @param player player to add
     * @return the new player's zero-based position
     * @throws IllegalArgumentException if the player identifier already exists
     * @throws IllegalStateException if player-specific state already exists
     *         for this player object
     */
    public int addPlayer(Player player) {
        Objects.requireNonNull(player);
        if (playerIndexById.containsKey(player.getId())) {
            throw new IllegalArgumentException("Player with ID already exists: " + player.getId());
        }

        if (trains.containsKey(player.getId())
                || stations.containsKey(player.getId())
                || transactions.containsKey(player.getId())) {
            throw new IllegalStateException("World already contains state for player " + player.getId());
        }
        int index = players.size();
        players.add(player);
        playerIndexById.put(player.getId(), index);
        railroadNameByPlayer.put(player.getId(), player.getName());
        transactions.put(player.getId(), new ArrayList<>());
        currentBalance.put(player.getId(), Money.ZERO);
        trains.put(player.getId(), new ArrayList<>());
        stations.put(player.getId(), new TreeSet<>());
        engineShops.put(player.getId(), new TreeSet<>());
        trainIndexByIdByPlayer.put(player.getId(), new HashMap<>());
        stationByIdByPlayer.put(player.getId(), new HashMap<>());
        engineShopByIdByPlayer.put(player.getId(), new HashMap<>());

        return index;
    }

    /**
     * Gives a player another name. The player keeps the identifier and everything it owns.
     *
     * @param playerId stable player identifier
     * @param name the new display name
     * @throws IllegalArgumentException if the player identifier is unknown
     */
    public void renamePlayer(int playerId, String name) {
        Objects.requireNonNull(name, "name");
        players.set(getPlayerIndex(playerId), new Player(playerId, name));
    }

    /**
     * Gives the railroad of a player a name.
     *
     * @param player the player
     * @param name the name
     * @throws IllegalArgumentException if the player is unknown
     */
    public void setRailroadName(Player player, String name) {
        railroadNameByPlayer.put(getPlayerId(player), Objects.requireNonNull(name, "name"));
    }

    /** {@inheritDoc} */
    @Override
    public String getRailroadName(Player player) {
        return railroadNameByPlayer.get(getPlayerId(player));
    }

    /** {@inheritDoc} */
    @Override
    public List<String> getRailroadNames() {
        return railroadNames;
    }

    /**
     * Adds a transaction to the player's history and updates the current
     * balance by its amount. History preserves append order and does not
     * require transaction timestamps to be chronological, but transactions
     * cannot be dated after the current world time.
     *
     * @param player account owner
     * @param transaction transaction to record
     * @throws NullPointerException if {@code transaction} is null
     * @throws IllegalArgumentException if the player is not in this world or
     *         the transaction is dated after the current world time
     */
    public void addTransaction(Player player, Transaction transaction) {
        Objects.requireNonNull(transaction, "transaction");
        int playerId = getPlayerId(player);
        if (transaction.getTime().compareTo(clock.getCurrentTime()) > 0) {
            throw new IllegalArgumentException("Transaction time cannot be in the future.");
        }
        List<Transaction> playerTransactions = transactions.get(playerId);

        // adjust balance
        Money newBalance = Money.add(transaction.getAmount(), currentBalance.get(playerId));
        playerTransactions.add(transaction);
        currentBalance.put(playerId, newBalance);
    }

    /**
     * Tests whether a tile coordinate lies inside the map.
     *
     * @param location coordinate to test
     * @return {@code true} if the coordinate is within the map boundaries
     */
    @Override
    public boolean boundsContain(IntPoint2D location) {
        IntPoint2D mapSize = getMapSize();
        return location.x() >= 0 && location.x() < mapSize.x() && location.y() >= 0 && location.y() < mapSize.y();
    }

    /** {@inheritDoc} */
    @Override
    public Clock getClock() {
        return clock;
    }

    /** {@inheritDoc} */
    @Override
    public boolean isCityGrowthEnabled() {
        return cityGrowthEnabled;
    }

    /** {@inheritDoc} */
    @Override
    public Speed getSpeed() {
        return speed;
    }

    /**
     * Sets the game speed.
     *
     * @param speed the new speed
     */
    public void setSpeed(@NotNull Speed speed) {
        this.speed = speed;
    }

    /**
     * Compares the complete game state, including map tiles and player data.
     *
     * @param obj object to compare
     * @return {@code true} if {@code obj} is a world with equal state
     */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof World o)) {
            return false;
        }

        return Objects.equals(players, o.players)
                && railroadNameByPlayer.equals(o.railroadNameByPlayer)
                && railroadNames.equals(o.railroadNames)
                && Objects.equals(clock, o.clock)
                && speed == o.speed
                && Objects.equals(rules, o.rules)
                && Objects.equals(engines, o.engines)
                && Objects.equals(cities, o.cities)
                && Objects.equals(cargos, o.cargos)
                && Objects.equals(terrainTypes, o.terrainTypes)
                && Objects.equals(trackTypes, o.trackTypes)
                && Objects.equals(sentiments, o.sentiments)
                && currentSentimentId == o.currentSentimentId
                && cityGrowthEnabled == o.cityGrowthEnabled
                && Objects.equals(trains, o.trains)
                && Objects.equals(stations, o.stations)
                && engineShopsEqual(engineShops, o.engineShops)
                && Objects.equals(transactions, o.transactions)
                && Objects.equals(currentBalance, o.currentBalance)
                && Objects.equals(mapSize, o.mapSize)
                && Arrays.equals(map, o.map);
    }

    /**
     * Returns the current account balance for a player.
     *
     * @param player account owner
     * @return player's current balance
     */
    @Override
    public Money getCurrentBalance(Player player) {
        return currentBalance.get(getPlayerId(player));
    }

    /** {@inheritDoc} */
    @Override
    public IntPoint2D getMapSize() {
        return mapSize;
    }

    /** {@inheritDoc} */
    @Override
    public Collection<Player> getPlayers() {
        return Collections.unmodifiableCollection(players);
    }

    /**
     * Returns the player at a zero-based list position.
     *
     * @param i player position
     * @return player at that position
     */
    @Override
    public Player getPlayer(int i) {
        return players.get(i);
    }

    /**
     * Converts a valid map coordinate to the backing array index.
     *
     * @param location map coordinate
     * @return corresponding map array index
     * @throws IndexOutOfBoundsException if the coordinate is outside the map
     */
    private int getMapIndex(IntPoint2D location) {
        if (location.x() < 0 || location.x() >= mapSize.x() || location.y() < 0 || location.y() >= mapSize.y()) {
            throw new IndexOutOfBoundsException();
        }
        return location.x() * mapSize.y() + location.y();
    }

    /** {@inheritDoc} */
    @Override
    public TerrainTile getTile(IntPoint2D location) {
        return map[getMapIndex(location)];
    }

    /**
     * Returns a player's transaction at a zero-based history position.
     *
     * @param player transaction owner
     * @param i transaction position
     * @return the transaction at that position
     */
    @Override
    public Transaction getTransaction(Player player, int i) {
        return transactions.get(getPlayerId(player)).get(i);
    }

    /** {@inheritDoc} */
    @Override
    public Collection<Transaction> getTransactions(Player player) {
        return Collections.unmodifiableList(transactions.get(getPlayerId(player)));
    }

    /**
     * Returns a hash code derived from the complete world state.
     *
     * @return hash code consistent with {@link #equals(Object)}
     */
    @Override
    public int hashCode() {
        return 31 * Objects.hash(players, clock, speed, rules, engines, cities, cargos, terrainTypes,
                trackTypes, sentiments, currentSentimentId, cityGrowthEnabled, trains, stations, transactions,
                engineShopsHashCode(engineShops), currentBalance, mapSize, railroadNameByPlayer, railroadNames)
                + Arrays.hashCode(map);
    }

    /**
     * Returns whether engine shops equal.
     *
     * @param first the first
     * @param second the second
     * @return the engine shops equal
     */
    private static boolean engineShopsEqual(Map<Integer, SortedSet<EngineShop>> first,
                                            Map<Integer, SortedSet<EngineShop>> second) {
        if (!first.keySet().equals(second.keySet())) {
            return false;
        }
        for (Integer playerId : first.keySet()) {
            SortedSet<EngineShop> firstShops = first.get(playerId);
            SortedSet<EngineShop> secondShops = second.get(playerId);
            if (firstShops.size() != secondShops.size()) {
                return false;
            }
            for (EngineShop firstShop : firstShops) {
                EngineShop secondShop = secondShops.stream()
                        .filter(shop -> shop.getId() == firstShop.getId())
                        .findFirst()
                        .orElse(null);
                if (secondShop == null
                        || !Objects.equals(firstShop.getLocation(), secondShop.getLocation())
                        || !Objects.equals(firstShop.getProduction(), secondShop.getProduction())) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Calculates a hash code for the engine shops grouped by player.
     *
     * @param shopsByPlayer the shops by player
     * @return the engine shops hash code
     */
    private static int engineShopsHashCode(Map<Integer, SortedSet<EngineShop>> shopsByPlayer) {
        int result = 0;
        for (Map.Entry<Integer, SortedSet<EngineShop>> entry : shopsByPlayer.entrySet()) {
            int shopsHash = 0;
            for (EngineShop shop : entry.getValue()) {
                shopsHash += Objects.hash(shop.getId(), shop.getLocation(), shop.getProduction());
            }
            result += Objects.hash(entry.getKey(), shopsHash);
        }
        return result;
    }

    /**
     * Removes and returns the last transaction in a player's history, restoring
     * the previous balance.
     *
     * @param player account owner
     * @return removed transaction
     * @throws IllegalStateException if the player has no transactions
     */
    public Transaction removeLastTransaction(Player player) {
        int playerId = getPlayerId(player);
        List<Transaction> transactions = this.transactions.get(playerId);
        if (transactions == null || transactions.isEmpty()) {
            throw new IllegalStateException("Player has no transactions to remove.");
        }
        Transaction transactionRecord = transactions.removeLast();

        Money oldBalance = currentBalance.get(playerId);
        Money newBalance = Money.subtract(oldBalance, transactionRecord.getAmount());
        currentBalance.put(playerId, newBalance);
        return transactionRecord;
    }

    /**
     * Validates a player reference and returns its stable identifier.
     *
     * @param player player to validate
     * @return the player's stable identifier
     * @throws IllegalArgumentException if the player identifier is unknown
     */
    private int getPlayerId(Player player) {
        int playerId = Objects.requireNonNull(player, "player").getId();
        getPlayerIndex(playerId);
        return playerId;
    }

    /**
     * Returns the player's zero-based position in the world.
     *
     * @param playerId stable player identifier
     * @return player position
     * @throws IllegalArgumentException if the player identifier is unknown
     */
    @Override
    public int getPlayerIndex(int playerId) {
        return CollectionUtils.getExisting(playerIndexById, playerId, "player ID");
    }

    /**
     * Replaces the tile at the specified position on the map.
     *
     * @param location map coordinate of the tile
     * @param tile replacement tile
     * @throws IndexOutOfBoundsException if the coordinate is outside the map
     */
    public void setTile(IntPoint2D location, TerrainTile tile) {
        map[getMapIndex(location)] = tile;
    }
}
