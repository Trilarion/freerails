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

package freerails.client.service.game;

import freerails.client.concurrent.GameExecutor;
import freerails.client.session.GameSession;
import freerails.model.cargo.Cargo;
import freerails.model.cargo.WagonLoad;
import freerails.model.construction.PlacementRules;
import freerails.model.finance.Broker;
import freerails.model.finance.reporting.BalanceSheet;
import freerails.model.finance.reporting.BrokerReport;
import freerails.model.finance.reporting.IncomeStatement;
import freerails.model.finance.reporting.Leaderboard;
import freerails.model.finance.reporting.NetWorthHistory;
import freerails.model.city.City;
import freerails.model.economy.EconomyConstants;
import freerails.model.operations.CargoChart;
import freerails.model.operations.StationCargoSummary;
import freerails.model.operations.StationLookup;
import freerails.model.operations.StationRevenue;
import freerails.model.operations.StationStops;
import freerails.model.player.Player;
import freerails.model.simulation.Clock;
import freerails.model.station.Station;
import freerails.model.terrain.Terrain;
import freerails.model.track.TrackPiece;
import freerails.model.map.TileTransition;
import freerails.model.train.Train;
import freerails.model.train.motion.TrainMotion;
import freerails.model.train.motion.TrainState;
import freerails.model.operations.TrainLoading;
import freerails.model.operations.TrainLookup;
import freerails.model.train.schedule.UnmodifiableSchedule;
import freerails.model.train.schedule.TrainOrder;
import freerails.model.world.UnmodifiableWorld;
import freerails.util.IdentifiableUtils;
import freerails.util.geometry.IntPoint2D;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;

/**
 * Answers questions about the game with immutable snapshots, which may be used on any thread.
 * The methods may be called from any thread; they read the game on the {@link GameExecutor}.
 */
public final class GameQueries {

    private final GameSession session;
    private final GameExecutor executor;

    /**
     * Creates the queries.
     *
     * @param session the session
     * @param executor reads the game
     */
    public GameQueries(GameSession session, GameExecutor executor) {
        this.session = Objects.requireNonNull(session, "session");
        this.executor = Objects.requireNonNull(executor, "executor");
    }

    /**
     * Returns the date, the player's cash, the game speed, and whether the player is the host.
     *
     * @return the status
     */
    public CompletableFuture<StatusSnapshot> statusSnapshot() {
        return executor.supply(() -> {
            UnmodifiableWorld world = session.getWorld();
            Player player = session.getPlayer();
            Clock clock = world.getClock();
            return new StatusSnapshot(world.getRailroadName(player), clock, clock.getCurrentTime(),
                    world.getCurrentBalance(player), world.getSpeed(), session.isHost());
        });
    }

    /**
     * Returns what the train list shows of the player's trains.
     *
     * @return the trains, in the world's order
     */
    public CompletableFuture<List<TrainSummary>> trainSummaries() {
        return executor.supply(() -> {
            UnmodifiableWorld world = session.getWorld();
            Player player = session.getPlayer();
            return world.getTrains(player).stream().map(train -> summary(world, player, train)).toList();
        });
    }

    /**
     * Describes a train for the train list.
     *
     * @param world the world
     * @param player the train's owner
     * @param train the train
     * @return the summary
     */
    private static TrainSummary summary(UnmodifiableWorld world, Player player, Train train) {
        List<Integer> loads = TrainLoading.wagonLoads(train.getCargoBatchBundle(), train.getConsist());
        List<TrainSummary.Wagon> wagons = new ArrayList<>();
        for (int i = 0; i < loads.size(); i++) {
            wagons.add(new TrainSummary.Wagon(world.getCargo(train.getWagonType(i)).getName(), loads.get(i)));
        }
        int stationId = train.getSchedule().getNextStationId();
        String destination = stationId < 0 ? null : world.getStation(player, stationId).getStationName();
        int time = world.getClock().getCurrentTime().ticks();
        double speed = train.speedAt(time);
        TrainSummary.Status status = TrainSummary.Status.STOPPED;
        if (speed > 0) {
            status = TrainSummary.Status.MOVING;
        } else if (train.findCurrentMotion(time).getTrainState() == TrainState.WAITING_FOR_FULL_LOAD) {
            status = TrainSummary.Status.WAITING_FOR_FULL_LOAD;
        }
        return new TrainSummary(consist(world, train), wagons, destination, status,
                train.getSchedule().isPriority(),
                Math.clamp(speed / TrainMotion.topSpeed(train.getNumberOfWagons()), 0.0, 1.0));
    }

    /**
     * Returns the player's train on or next to a tile now.
     *
     * @param location the tile
     * @return the id of the nearest such train, or empty if there is none
     */
    public CompletableFuture<OptionalInt> trainAt(IntPoint2D location) {
        return executor.supply(() -> TrainLookup.nearestTrain(session.getWorld(), session.getPlayer(), location));
    }

    /**
     * Returns the engine and wagons of a train.
     *
     * @param world the world
     * @param train the train
     * @return the consist
     */
    private static TrainConsist consist(UnmodifiableWorld world, Train train) {
        return new TrainConsist(train.getId(), train.getEngine(), world.getEngine(train.getEngine()).getName(),
                train.getConsist());
    }

    /**
     * Returns the ids of the player's trains.
     *
     * @return the train ids, in the world's order
     */
    public CompletableFuture<List<Integer>> trainIds() {
        return executor.supply(() -> session.getWorld().getTrains(session.getPlayer()).stream()
                .map(Train::getId)
                .toList());
    }

    /**
     * Returns the tile a train is on now.
     *
     * @param trainId the train
     * @return the tile, or empty if the player has no such train
     */
    public CompletableFuture<Optional<IntPoint2D>> trainLocation(int trainId) {
        return executor.supply(() -> {
            UnmodifiableWorld world = session.getWorld();
            Player player = session.getPlayer();
            if (!IdentifiableUtils.containsId(trainId, world.getTrains(player))) {
                return Optional.empty();
            }
            return Optional.of(world.getTrain(player, trainId).getLocation(world.getClock().getCurrentTime()));
        });
    }

    /**
     * Returns the terrain of a tile.
     *
     * @param position the tile
     * @return the tile information, or empty if the tile is not on the map
     */
    public CompletableFuture<Optional<TileInfo>> tileInfo(IntPoint2D position) {
        return executor.supply(() -> {
            UnmodifiableWorld world = session.getWorld();
            if (position == null || !world.boundsContain(position)) {
                return Optional.empty();
            }
            Terrain terrain = world.getTerrain(world.getTile(position).terrainTypeId());
            List<TileInfo.Supply> supplies = terrain.getProductions().stream()
                    .map(production -> new TileInfo.Supply(world.getCargo(production.cargoId()).getName(),
                            WagonLoad.toCarLoads(production.rate())))
                    .toList();
            List<TileInfo.Demand> demands = terrain.getConsumptions().stream()
                    .map(consumption -> new TileInfo.Demand(world.getCargo(consumption.cargoId()).getName(),
                            consumption.prerequisite()))
                    .toList();
            List<TileInfo.Conversion> conversions = terrain.getConversions().stream()
                    .map(conversion -> new TileInfo.Conversion(world.getCargo(conversion.sourceCargoId()).getName(),
                            world.getCargo(conversion.productCargoId()).getName()))
                    .toList();
            return Optional.of(new TileInfo(position, terrain.getName(), terrain.getTrackConstructionCostPerMile(),
                    terrain.getIndustryBuildCost(), supplies, demands, conversions));
        });
    }

    /**
     * Returns the report of the player's station on a tile.
     *
     * @param position the tile
     * @return the report, or empty if the player has no station there
     */
    public CompletableFuture<Optional<StationReport>> stationReport(IntPoint2D position) {
        return executor.supply(() -> {
            UnmodifiableWorld world = session.getWorld();
            if (position == null || !world.boundsContain(position)) {
                return Optional.empty();
            }
            Player player = session.getPlayer();
            int stationId = StationLookup.getStationIdAtLocation(world, player, position);
            if (stationId < 0) {
                return Optional.empty();
            }
            Station station = world.getStation(player, stationId);
            Map<Integer, String> stationNames = new HashMap<>();
            world.getStations(player).forEach(other -> stationNames.put(other.getId(), other.getStationName()));
            Map<Integer, String> cargoNames = new HashMap<>();
            world.getCargos().forEach(cargo -> cargoNames.put(cargo.getId(), cargo.getName()));
            boolean engineShop = world.getEngineShops(player).stream()
                    .anyMatch(shop -> shop.getLocation().equals(position));
            return Optional.of(new StationReport(station.getStationName(), stationType(world, station), position,
                    StationCargoSummary.of(world, station).cargos(), StationStops.of(world, player, stationId),
                    engineShop, stationNames, cargoNames));
        });
    }

    /**
     * Returns the type of a station.
     *
     * @param world the world
     * @param station the station
     * @return the name of its track type, such as "Depot", or an empty text
     */
    private static String stationType(UnmodifiableWorld world, Station station) {
        TrackPiece trackPiece = world.getTile(station.getLocation()).trackPiece();
        return trackPiece == null ? "" : capitalized(trackPiece.trackType().getName());
    }

    /**
     * Returns the track types of the game.
     *
     * @return the track types, in the world's order
     */
    public CompletableFuture<List<TrackChoice>> trackTypes() {
        return executor.supply(() -> session.getWorld().getTrackTypes().stream()
                .map(type -> new TrackChoice(type.getId(), type.getName(), type.getCategory()))
                .toList());
    }

    /**
     * Returns the engine shops, engines, and wagon types to build a train from.
     *
     * @return the options
     */
    public CompletableFuture<BuildTrainOptions> buildTrainOptions() {
        return executor.supply(() -> {
            UnmodifiableWorld world = session.getWorld();
            List<ShopChoice> shops = world.getEngineShops(session.getPlayer()).stream()
                    .map(shop -> new ShopChoice(shop.getId(), shop.getLocation()))
                    .toList();
            List<EngineChoice> engines = world.getEngines().stream()
                    .map(engine -> new EngineChoice(engine.getId(), engine.getName(), engine.getPrice()))
                    .toList();
            return new BuildTrainOptions(shops, engines, cargoChoices(world));
        });
    }

    /**
     * Returns the wagon types.
     *
     * @return the cargo types, by name
     */
    public CompletableFuture<List<CargoChoice>> cargoTypes() {
        return executor.supply(() -> cargoChoices(session.getWorld()));
    }

    /**
     * Returns the cargo types of a world as choices.
     *
     * @param world the world
     * @return the choices
     */
    private static List<CargoChoice> cargoChoices(UnmodifiableWorld world) {
        return world.getCargos().stream().map(cargo -> new CargoChoice(cargo.getId(), cargo.getName())).toList();
    }

    /**
     * Returns what the train report shows of a train: its consist, the cargo on board, and its
     * schedule.
     *
     * @param trainId the train
     * @return the report, or empty if the player has no such train
     */
    public CompletableFuture<Optional<TrainReportSnapshot>> trainReport(int trainId) {
        return executor.supply(() -> {
            UnmodifiableWorld world = session.getWorld();
            Player player = session.getPlayer();
            if (!IdentifiableUtils.containsId(trainId, world.getTrains(player))) {
                return Optional.empty();
            }
            Train train = world.getTrain(player, trainId);
            UnmodifiableSchedule schedule = train.getSchedule();
            List<TrainOrder> orders = new ArrayList<>();
            for (int index = 0; index < schedule.getNumberOfOrders(); index++) {
                orders.add(schedule.getOrder(index));
            }
            Map<Integer, String> stationNames = new HashMap<>();
            for (Station station : world.getStations(player)) {
                stationNames.put(station.getId(), station.getStationName());
            }
            Map<Integer, String> cargoNames = new HashMap<>();
            Map<String, Integer> cargoOnBoard = new TreeMap<>();
            for (Cargo cargo : world.getCargos()) {
                cargoNames.put(cargo.getId(), cargo.getName());
                int amount = train.getCargoBatchBundle().getAmountOfType(cargo.getId());
                if (amount > 0) {
                    cargoOnBoard.put(cargo.getName(), amount);
                }
            }
            return Optional.of(new TrainReportSnapshot(consist(world, train), cargoOnBoard, orders,
                    schedule.getCurrentOrderIndex(), schedule.isPriority(), stationNames, cargoNames));
        });
    }

    /**
     * Returns the simplified map on which the player selects a station.
     *
     * @return the player's stations and track
     */
    public CompletableFuture<StationMap> stationMap() {
        return executor.supply(() -> {
            UnmodifiableWorld world = session.getWorld();
            Player player = session.getPlayer();
            List<StationMap.Station> stations = world.getStations(player).stream()
                    .map(station -> new StationMap.Station(stationChoice(station),
                            StationCargoSummary.of(world, station).cargos()))
                    .toList();
            return new StationMap(stations, track(world, player));
        });
    }

    /**
     * Returns the track of a player. Each connection has track on both of its tiles, so only half
     * of the directions are looked at.
     *
     * @param world the world
     * @param player the owner of the track
     * @return the lines between the tiles
     */
    private static List<StationMap.Line> track(UnmodifiableWorld world, Player player) {
        List<TileTransition> directions = List.of(TileTransition.EAST, TileTransition.SOUTH_EAST, TileTransition.SOUTH,
                TileTransition.SOUTH_WEST);
        List<StationMap.Line> lines = new ArrayList<>();
        IntPoint2D size = world.getMapSize();
        for (int y = 0; y < size.y(); y++) {
            for (int x = 0; x < size.x(); x++) {
                IntPoint2D tile = new IntPoint2D(x, y);
                TrackPiece piece = world.getTile(tile).trackPiece();
                if (piece == null || piece.playerId() != player.getId()) {
                    continue;
                }
                for (TileTransition direction : directions) {
                    if (piece.trackConfiguration().contains(direction.get8bitTemplate())) {
                        lines.add(new StationMap.Line(tile, IntPoint2D.add(tile, direction.getD())));
                    }
                }
            }
        }
        return lines;
    }

    /**
     * Returns the rows of the station list: each of the player's stations with its type, the
     * cargo waiting there, and its revenue this year.
     *
     * @return the summaries, in the world's order of the stations
     */
    public CompletableFuture<List<StationSummary>> stationSummaries() {
        return executor.supply(() -> {
            UnmodifiableWorld world = session.getWorld();
            Player player = session.getPlayer();
            Map<Integer, StationRevenue> revenue = StationRevenue.thisYear(world, player);
            List<StationSummary> summaries = new ArrayList<>();
            for (Station station : world.getStations(player)) {
                int carLoads = 0;
                List<StationSummary.Waiting> waiting = new ArrayList<>();
                for (StationCargoSummary.CargoLine line : StationCargoSummary.of(world, station).cargos()) {
                    if (line.waitingCarLoads() > 0) {
                        carLoads += line.waitingCarLoads();
                        waiting.add(new StationSummary.Waiting(line.cargo().getName(), line.waitingCarLoads()));
                    }
                }
                summaries.add(new StationSummary(station.getId(), station.getStationName(), stationType(world, station),
                        station.getLocation(), carLoads, waiting,
                        revenue.getOrDefault(station.getId(), StationRevenue.NONE)));
            }
            return summaries;
        });
    }

    /**
     * Returns a name with its first letter in upper case.
     *
     * @param name the name
     * @return the capitalized name
     */
    private static String capitalized(String name) {
        return name.isEmpty() ? name : Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    /**
     * Returns the player's stations at which an engine shop may be built.
     *
     * @return the stations
     */
    public CompletableFuture<List<StationChoice>> engineShopSites() {
        return executor.supply(() -> {
            UnmodifiableWorld world = session.getWorld();
            Player player = session.getPlayer();
            return world.getStations(player).stream()
                    .filter(station -> PlacementRules.checkEngineShopPlacement(
                            world, player, station.getLocation()).isEmpty())
                    .map(GameQueries::stationChoice)
                    .toList();
        });
    }

    /**
     * Describes a station for a choice.
     *
     * @param station the station
     * @return the choice
     */
    private static StationChoice stationChoice(Station station) {
        return new StationChoice(station.getId(), station.getStationName(), station.getLocation());
    }

    /**
     * Returns the industries that may be built.
     *
     * @return the industries' terrain types
     */
    public CompletableFuture<List<IndustryChoice>> industryOptions() {
        return executor.supply(() -> session.getWorld().getTerrains().stream()
                .filter(terrain -> terrain.getIndustryBuildCost() != null)
                .map(terrain -> new IndustryChoice(terrain.getId(), terrain.getName(), terrain.getIndustryBuildCost()))
                .toList());
    }

    /**
     * Returns the broker reports of all railroads and what the player may do at the broker.
     *
     * @param targetPlayerId the railroad whose shares the player looks at, or {@code null}
     * @return the broker's figures
     * @throws IllegalStateException through the future if a report cannot be made
     */
    public CompletableFuture<BrokerSnapshot> brokerSnapshot(Integer targetPlayerId) {
        return executor.supply(() -> {
            UnmodifiableWorld world = session.getWorld();
            Player player = session.getPlayer();
            List<Player> players = List.copyOf(world.getPlayers());
            List<BrokerReport> reports = new ArrayList<>();
            for (Player each : players) {
                reports.add(BrokerReport.create(world, each));
            }
            Optional<BrokerSnapshot.Shares> target = Optional.empty();
            if (targetPlayerId != null && IdentifiableUtils.containsId(targetPlayerId, world.getPlayers())) {
                target = Optional.of(shares(world, player, players.get(world.getPlayerIndex(targetPlayerId))));
            }
            return new BrokerSnapshot(players, players.stream().map(world::getRailroadName).toList(), reports,
                    shares(world, player, player),
                    Broker.checkIssueBond(world, player).isEmpty(), Broker.checkRepayBond(world, player).isEmpty(),
                    target);
        });
    }

    /**
     * Returns which shares of a railroad a player may trade.
     *
     * @param world the world
     * @param player the player who trades
     * @param railroad the player of the railroad
     * @return the railroad with what the player may do
     */
    private static BrokerSnapshot.Shares shares(UnmodifiableWorld world, Player player, Player railroad) {
        int bundle = EconomyConstants.STOCK_BUNDLE_SIZE;
        return new BrokerSnapshot.Shares(railroad,
                Broker.checkShareTrade(world, player, railroad.getId(), bundle).isEmpty(),
                Broker.checkShareTrade(world, player, railroad.getId(), -bundle).isEmpty());
    }

    /**
     * Returns the name of the player's railroad.
     *
     * @return the name
     */
    public CompletableFuture<String> railroadName() {
        return executor.supply(() -> session.getWorld().getRailroadName(session.getPlayer()));
    }

    /**
     * Returns the player's balance sheet.
     *
     * @return the balance sheet
     */
    public CompletableFuture<BalanceSheet> balanceSheet() {
        return executor.supply(() -> BalanceSheet.of(session.getWorld(), session.getPlayer()));
    }

    /**
     * Returns the player's income statement.
     *
     * @return the income statement
     */
    public CompletableFuture<IncomeStatement> incomeStatement() {
        return executor.supply(() -> IncomeStatement.of(session.getWorld(), session.getPlayer()));
    }

    /**
     * Returns the players ranked by net worth.
     *
     * @return the ranking
     */
    public CompletableFuture<List<Leaderboard.Entry>> leaderboard() {
        return executor.supply(() -> Leaderboard.rank(session.getWorld()));
    }

    /**
     * Returns each player's yearly net worth in the last years, but not before the game started.
     *
     * @param maximumYears the most years to return
     * @return the history
     */
    public CompletableFuture<NetWorthGraph> netWorthHistory(int maximumYears) {
        return executor.supply(() -> {
            UnmodifiableWorld world = session.getWorld();
            return new NetWorthGraph(NetWorthHistory.firstYear(world.getClock(), maximumYears),
                    NetWorthHistory.of(world, maximumYears));
        });
    }

    /**
     * Returns where each cargo type is supplied and demanded.
     *
     * @return the chart
     */
    public CompletableFuture<CargoChart> cargoChart() {
        return executor.supply(() -> CargoChart.of(session.getWorld()));
    }

    /**
     * Returns the names of the cities and of all players' stations with their tiles.
     *
     * @return the labels
     */
    public CompletableFuture<MapLabels> mapLabels() {
        return executor.supply(() -> {
            UnmodifiableWorld world = session.getWorld();
            List<MapLabels.Label> cities = new ArrayList<>();
            for (City city : world.getCities()) {
                cities.add(new MapLabels.Label(city.getName(), city.getLocation()));
            }
            List<MapLabels.Label> stations = new ArrayList<>();
            for (Player player : world.getPlayers()) {
                for (Station station : world.getStations(player)) {
                    stations.add(new MapLabels.Label(station.getStationName(), station.getLocation()));
                }
            }
            return new MapLabels(cities, stations);
        });
    }
}
