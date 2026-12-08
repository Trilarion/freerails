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
import freerails.model.economy.Money;
import freerails.model.finance.Broker;
import freerails.model.finance.reporting.BalanceSheet;
import freerails.model.finance.reporting.BrokerReport;
import freerails.model.finance.reporting.IncomeStatement;
import freerails.model.finance.reporting.Leaderboard;
import freerails.model.finance.reporting.NetWorthHistory;
import freerails.model.city.City;
import freerails.model.economy.EconomyConstants;
import freerails.model.operations.StationCargoSummary;
import freerails.model.operations.StationLookup;
import freerails.model.player.Player;
import freerails.model.simulation.Clock;
import freerails.model.simulation.Speed;
import freerails.model.simulation.Time;
import freerails.model.station.Station;
import freerails.model.terrain.Terrain;
import freerails.model.track.TrackCategory;
import freerails.model.track.TrackType;
import freerails.model.train.Train;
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
            return new StatusSnapshot(clock, clock.getCurrentTime(), world.getCurrentBalance(player),
                    world.getSpeed(), player.isHost());
        });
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
     * Returns the terrain of a tile and the player's station on it.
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
            Player player = session.getPlayer();
            int stationId = StationLookup.getStationIdAtLocation(world, player, position);
            Optional<TileInfo.StationInfo> station = Optional.empty();
            if (stationId >= 0) {
                Station found = world.getStation(player, stationId);
                station = Optional.of(new TileInfo.StationInfo(found.getStationName(),
                        StationCargoSummary.of(world, found).cargos()));
            }
            return Optional.of(new TileInfo(position, terrain.getName(), terrain.getTrackConstructionCostPerMile(),
                    terrain.getIndustryBuildCost(), supplies, demands, conversions, station));
        });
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
            List<Choice> shops = world.getEngineShops(session.getPlayer()).stream()
                    .map(shop -> new Choice(shop.getId(), "Engine Shop " + shop.getId() + " at " + shop.getLocation()))
                    .toList();
            List<Choice> engines = world.getEngines().stream()
                    .map(engine -> new Choice(engine.getId(), engine.getName() + " (" + engine.getPrice() + ")"))
                    .toList();
            return new BuildTrainOptions(shops, engines, cargoChoices(world));
        });
    }

    /**
     * Returns the wagon types.
     *
     * @return the cargo types, by name
     */
    public CompletableFuture<List<Choice>> cargoTypes() {
        return executor.supply(() -> cargoChoices(session.getWorld()));
    }

    /**
     * Returns the cargo types of a world as choices.
     *
     * @param world the world
     * @return the choices
     */
    private static List<Choice> cargoChoices(UnmodifiableWorld world) {
        return world.getCargos().stream().map(cargo -> new Choice(cargo.getId(), cargo.getName())).toList();
    }

    /**
     * Returns a train's schedule.
     *
     * @param trainId the train
     * @return the schedule, or empty if the player has no such train
     */
    public CompletableFuture<Optional<ScheduleSnapshot>> schedule(int trainId) {
        return executor.supply(() -> {
            UnmodifiableWorld world = session.getWorld();
            Player player = session.getPlayer();
            if (!IdentifiableUtils.containsId(trainId, world.getTrains(player))) {
                return Optional.empty();
            }
            UnmodifiableSchedule schedule = world.getTrain(player, trainId).getSchedule();
            List<TrainOrder> orders = new ArrayList<>();
            for (int index = 0; index < schedule.getNumberOfOrders(); index++) {
                orders.add(schedule.getOrder(index));
            }
            Map<Integer, String> stationNames = new HashMap<>();
            for (Station station : world.getStations(player)) {
                stationNames.put(station.getId(), station.getStationName());
            }
            return Optional.of(new ScheduleSnapshot(orders, schedule.getCurrentOrderIndex(), stationNames));
        });
    }

    /**
     * Returns the player's stations.
     *
     * @return the stations
     */
    public CompletableFuture<List<StationChoice>> stations() {
        return executor.supply(() -> session.getWorld().getStations(session.getPlayer()).stream()
                .map(GameQueries::stationChoice)
                .toList());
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
        IntPoint2D location = station.getLocation();
        return new StationChoice(station.getId(),
                station.getStationName() + " (" + location.x() + ", " + location.y() + ")", location);
    }

    /**
     * Returns the industries that may be built.
     *
     * @return the industries' terrain types
     */
    public CompletableFuture<List<Choice>> industryOptions() {
        return executor.supply(() -> session.getWorld().getTerrains().stream()
                .filter(terrain -> terrain.getIndustryBuildCost() != null)
                .map(terrain -> new Choice(terrain.getId(),
                        "Build " + terrain.getName() + " ($" + terrain.getIndustryBuildCost() + ")"))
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
            BrokerReport own = reports.get(world.getPlayerIndex(player.getId()));
            Optional<BrokerSnapshot.Target> target = Optional.empty();
            if (targetPlayerId != null && IdentifiableUtils.containsId(targetPlayerId, world.getPlayers())) {
                int index = world.getPlayerIndex(targetPlayerId);
                target = Optional.of(new BrokerSnapshot.Target(players.get(index), reports.get(index).pricePerShare(),
                        own.stockHeldInRailroads().get(index),
                        Broker.checkShareTrade(world, player, targetPlayerId, EconomyConstants.STOCK_BUNDLE_SIZE).isEmpty(),
                        Broker.checkShareTrade(world, player, targetPlayerId, -EconomyConstants.STOCK_BUNDLE_SIZE).isEmpty()));
            }
            return new BrokerSnapshot(players, reports, own.cash(), own.bonds(),
                    Broker.checkIssueBond(world, player).isEmpty(), Broker.checkRepayBond(world, player).isEmpty(),
                    target);
        });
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
     * Returns each player's yearly net worth and the year the game started.
     *
     * @param maximumYears the most years to return
     * @return the history
     */
    public CompletableFuture<NetWorthGraph> netWorthHistory(int maximumYears) {
        return executor.supply(() -> {
            UnmodifiableWorld world = session.getWorld();
            return new NetWorthGraph(world.getClock().getStartYear(), NetWorthHistory.of(world, maximumYears));
        });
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

    /**
     * The date, the player's cash, the game speed, and whether the player is the host.
     *
     * @param clock the game's clock, whose start year and year length are used
     * @param time the time of the snapshot
     * @param cash the player's cash
     * @param speed the game speed
     * @param host whether the player is the host
     */
    public record StatusSnapshot(Clock clock, Time time, Money cash, Speed speed, boolean host) {}

    /**
     * Something to choose, with its id.
     *
     * @param id the id
     * @param label the text shown
     */
    public record Choice(int id, String label) {}

    /**
     * A station to choose.
     *
     * @param id the station's id
     * @param label the station's name and tile
     * @param location the station's tile
     */
    public record StationChoice(int id, String label, IntPoint2D location) {}

    /**
     * A track type to choose.
     *
     * @param id the track type's id
     * @param name the track type's name
     * @param category the track type's category
     */
    public record TrackChoice(int id, String name, TrackCategory category) {}

    /**
     * The options to build a train from.
     *
     * @param shops the player's engine shops
     * @param engines the engine types
     * @param cargos the wagon types
     */
    public record BuildTrainOptions(List<Choice> shops, List<Choice> engines, List<Choice> cargos) {}

    /**
     * A train's schedule.
     *
     * @param orders the orders
     * @param currentIndex the index of the current order, or -1
     * @param stationNames the names of the player's stations by id
     */
    public record ScheduleSnapshot(List<TrainOrder> orders, int currentIndex, Map<Integer, String> stationNames) {
        /**
         * Copies the orders and names.
         *
         * @param orders the orders
         * @param currentIndex the index of the current order
         * @param stationNames the station names
         */
        public ScheduleSnapshot {
            orders = List.copyOf(orders);
            stationNames = Map.copyOf(stationNames);
        }
    }

    /**
     * The broker's figures.
     *
     * @param players the players, in the order of the world's player indices
     * @param reports the broker report of each player
     * @param cash the player's cash
     * @param bonds the player's outstanding bonds
     * @param canIssueBond whether the player may issue a bond
     * @param canRepayBond whether the player may repay a bond
     * @param target the railroad whose shares the player looks at, if any
     */
    public record BrokerSnapshot(List<Player> players, List<BrokerReport> reports, Money cash, int bonds,
                                 boolean canIssueBond, boolean canRepayBond, Optional<Target> target) {

        /**
         * The railroad whose shares the player looks at.
         *
         * @param player the railroad's player
         * @param pricePerShare the price of one share
         * @param sharesHeld the shares the player holds
         * @param canBuy whether the player may buy a bundle of shares
         * @param canSell whether the player may sell a bundle of shares
         */
        public record Target(Player player, Money pricePerShare, int sharesHeld, boolean canBuy, boolean canSell) {}
    }

    /**
     * The data of the net worth graph.
     *
     * @param startYear the year the game started
     * @param series each player's yearly net worth
     */
    public record NetWorthGraph(int startYear, List<NetWorthHistory.Series> series) {}

    /**
     * The names shown on the map.
     *
     * @param cities the cities
     * @param stations the stations of all players
     */
    public record MapLabels(List<Label> cities, List<Label> stations) {

        /**
         * A name at a tile.
         *
         * @param name the name
         * @param location the tile
         */
        public record Label(String name, IntPoint2D location) {}
    }

    /**
     * The terrain of a tile and the player's station on it.
     *
     * @param position the tile
     * @param terrainName the terrain's name
     * @param trackCostPerMile the cost of track per mile
     * @param industryCost the cost of building the terrain as an industry, or {@code null}
     * @param supplies the cargo the terrain supplies
     * @param demands the cargo the terrain demands
     * @param conversions the cargo the terrain converts
     * @param station the player's station on the tile, if any
     */
    public record TileInfo(IntPoint2D position, String terrainName, Money trackCostPerMile, Money industryCost,
                           List<Supply> supplies, List<Demand> demands, List<Conversion> conversions,
                           Optional<StationInfo> station) {

        /**
         * Cargo the terrain supplies.
         *
         * @param cargo the cargo's name
         * @param carLoadsPerYear the car loads per year
         */
        public record Supply(String cargo, double carLoadsPerYear) {}

        /**
         * Cargo the terrain demands.
         *
         * @param cargo the cargo's name
         * @param tilesNeeded the number of such tiles a station needs to demand the cargo
         */
        public record Demand(String cargo, int tilesNeeded) {}

        /**
         * Cargo the terrain converts.
         *
         * @param from the cargo it takes
         * @param to the cargo it makes
         */
        public record Conversion(String from, String to) {}

        /**
         * The player's station on the tile.
         *
         * @param name the station's name
         * @param cargos the station's cargo lines
         */
        public record StationInfo(String name, List<StationCargoSummary.CargoLine> cargos) {}
    }
}
