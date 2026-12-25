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

package freerails.io.game;

import freerails.io.game.StateFiles.CargoEntry;
import freerails.io.game.StateFiles.Consist;
import freerails.io.game.StateFiles.ConstantAcceleration;
import freerails.io.game.StateFiles.EngineShopEntry;
import freerails.io.game.StateFiles.MotionEntry;
import freerails.io.game.StateFiles.OrderEntry;
import freerails.io.game.StateFiles.PlayerState;
import freerails.io.game.StateFiles.StationEntry;
import freerails.io.game.StateFiles.Tiles;
import freerails.io.game.StateFiles.Track;
import freerails.io.game.StateFiles.TrainEntry;
import freerails.io.game.StateFiles.TrainMotionEntry;
import freerails.io.game.StateFiles.TransactionEntry;
import freerails.io.game.StateFiles.TransactionKind;
import freerails.model.cargo.CargoBatch;
import freerails.model.cargo.CargoBatchBundle;
import freerails.model.cargo.UnmodifiableCargoBatchBundle;
import freerails.model.economy.Money;
import freerails.model.economy.transaction.BondItemTransaction;
import freerails.model.economy.transaction.CargoDeliveryTransaction;
import freerails.model.economy.transaction.ItemTransaction;
import freerails.model.economy.transaction.Transaction;
import freerails.model.map.PathOnTiles;
import freerails.model.map.TileTransition;
import freerails.model.player.Player;
import freerails.model.simulation.Time;
import freerails.model.station.EngineShop;
import freerails.model.station.Station;
import freerails.model.station.StationDemand;
import freerails.model.station.StationSupply;
import freerails.model.track.TrackConfiguration;
import freerails.model.track.TrackPiece;
import freerails.model.train.Train;
import freerails.model.train.TrainConfiguration;
import freerails.model.train.TrainTemplate;
import freerails.model.train.motion.CompositeMotion;
import freerails.model.train.motion.ConstantAccelerationMotion;
import freerails.model.train.motion.Motion;
import freerails.model.train.motion.TrainMotion;
import freerails.model.train.schedule.ScheduleState;
import freerails.model.train.schedule.TrainOrder;
import freerails.model.train.schedule.UnmodifiableSchedule;
import freerails.model.world.TerrainTile;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.util.geometry.IntArray2D;
import freerails.util.geometry.IntPoint2D;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

/**
 * Converts the state of a game between the world and the content of the state files
 * ({@link StateFiles}). Values that are not valid are reported as runtime exceptions.
 */
final class WorldState {

    /** The names of the compass directions in a path; the index is the index of the direction. */
    private static final List<String> DIRECTIONS = List.of("N", "NE", "E", "SE", "S", "SW", "W", "NW");

    /** Prevents instantiation of this utility class. */
    private WorldState() {}

    // ---- Tiles ----

    /**
     * Describes the variants and the track of the map tiles.
     *
     * @param world the world
     * @return the content of the tiles file
     */
    static Tiles tilesOf(UnmodifiableWorld world) {
        IntPoint2D size = world.getMapSize();
        int[][] variants = new int[size.y()][size.x()];
        List<Track> track = new ArrayList<>();
        for (int y = 0; y < size.y(); y++) {
            for (int x = 0; x < size.x(); x++) {
                TerrainTile tile = world.getTile(new IntPoint2D(x, y));
                variants[y][x] = tile.variant();
                if (tile.hasTrack()) {
                    TrackPiece piece = tile.trackPiece();
                    String bits = Integer.toBinaryString(piece.trackConfiguration().get8bitTemplate());
                    track.add(new Track(x, y, piece.trackType().getId(), "0".repeat(8 - bits.length()) + bits,
                            piece.playerId()));
                }
            }
        }
        return new Tiles(variants, track);
    }

    /**
     * Sets all tiles of a world.
     *
     * @param world the world
     * @param terrainMap the terrain types of the tiles
     * @param tiles the content of the tiles file
     */
    static void setTiles(World world, IntArray2D terrainMap, Tiles tiles) {
        IntPoint2D size = world.getMapSize();
        if (tiles.variants().length != size.y()) {
            throw new IllegalArgumentException("The terrain variants do not have the size of the map.");
        }
        for (int y = 0; y < size.y(); y++) {
            if (tiles.variants()[y].length != size.x()) {
                throw new IllegalArgumentException("The terrain variants do not have the size of the map.");
            }
            for (int x = 0; x < size.x(); x++) {
                world.setTile(new IntPoint2D(x, y), new TerrainTile(null, terrainMap.get(x, y), tiles.variants()[y][x]));
            }
        }
        for (Track track : tiles.track()) {
            IntPoint2D location = new IntPoint2D(track.x(), track.y());
            if (!world.boundsContain(location)) {
                throw new IllegalArgumentException("There is track outside the map at " + location + '.');
            }
            TrackPiece piece = new TrackPiece(TrackConfiguration.getFlatInstance(track.configuration()),
                    world.getTrackType(track.type()), track.owner());
            world.setTile(location, world.getTile(location).withTrackPiece(piece));
        }
    }

    // ---- Players ----

    /**
     * Describes what a player owns.
     *
     * @param world the world
     * @param player the player
     * @return the content of the player's file
     */
    static PlayerState stateOf(UnmodifiableWorld world, Player player) {
        return new PlayerState(
                world.getStations(player).stream().map(WorldState::entryOf).toList(),
                world.getEngineShops(player).stream().map(WorldState::entryOf).toList(),
                world.getTrains(player).stream().map(WorldState::entryOf).toList(),
                world.getTransactions(player).stream().map(WorldState::entryOf).toList());
    }

    /**
     * Gives a player, who is in the world and owns nothing yet, everything the player owned.
     *
     * @param world the world
     * @param player the player
     * @param state the content of the player's file
     */
    static void restore(World world, Player player, PlayerState state) {
        state.stations().forEach(station -> world.addStation(player, stationOf(station)));
        state.engineShops().forEach(shop -> world.addEngineShop(player, engineShopOf(shop)));
        state.trains().forEach(train -> world.addTrain(player, trainOf(train)));
        state.transactions().forEach(transaction -> world.addTransaction(player, transactionOf(transaction)));
    }

    // ---- Stations and engine shops ----

    private static StationEntry entryOf(Station station) {
        IntPoint2D location = station.getLocation();
        return new StationEntry(station.getId(), station.getStationName(), location.x(), location.y(),
                new TreeMap<>(station.getSupply().supplyByCargoId()),
                station.getDemandForCargo().demandedCargoIds().stream().sorted().toList(),
                entriesOf(station.getCargoBatchBundle()));
    }

    private static Station stationOf(StationEntry entry) {
        Station station = new Station(entry.id(), new IntPoint2D(entry.x(), entry.y()), entry.name(),
                cargoOf(entry.cargo()));
        station.setSupply(new StationSupply(entry.supply()));
        station.setDemandForCargo(new StationDemand(entry.demand()));
        return station;
    }

    private static EngineShopEntry entryOf(EngineShop shop) {
        IntPoint2D location = shop.getLocation();
        return new EngineShopEntry(shop.getId(), location.x(), location.y(), shop.getProduction().stream()
                .map(template -> new Consist(template.engineId(), template.wagonTypes())).toList());
    }

    private static EngineShop engineShopOf(EngineShopEntry entry) {
        EngineShop shop = new EngineShop(entry.id(), new IntPoint2D(entry.x(), entry.y()));
        shop.setProduction(entry.production().stream()
                .map(consist -> new TrainTemplate(consist.engine(), consist.wagons())).toList());
        return shop;
    }

    // ---- Cargo ----

    private static List<CargoEntry> entriesOf(UnmodifiableCargoBatchBundle cargo) {
        return cargo.getCargoBatches().stream().map(batch -> entryOf(batch, cargo.getAmount(batch))).toList();
    }

    private static CargoEntry entryOf(CargoBatch batch, int amount) {
        return new CargoEntry(batch.cargoTypeId(), batch.sourceP().x(), batch.sourceP().y(),
                batch.originalStationId(), batch.creationTime().ticks(), amount);
    }

    private static CargoBatchBundle cargoOf(List<CargoEntry> entries) {
        CargoBatchBundle cargo = new CargoBatchBundle();
        entries.forEach(entry -> cargo.addCargo(batchOf(entry), entry.amount()));
        return cargo;
    }

    private static CargoBatch batchOf(CargoEntry entry) {
        return new CargoBatch(entry.type(), new IntPoint2D(entry.x(), entry.y()), new Time(entry.time()),
                entry.station());
    }

    // ---- Trains ----

    private static TrainEntry entryOf(Train train) {
        UnmodifiableSchedule schedule = train.getSchedule();
        List<OrderEntry> orders = new ArrayList<>();
        for (int i = 0; i < schedule.getNumberOfOrders(); i++) {
            TrainOrder order = schedule.getOrder(i);
            orders.add(new OrderEntry(order.getStationId(), order.getLoadingPolicy(), order.getConsist(),
                    order.isWaitUntilFull(), order.isOneShot()));
        }
        List<TrainMotionEntry> motions = new ArrayList<>();
        train.getActivities().forEachRemaining(motion -> motions.add(entryOf(motion)));
        return new TrainEntry(train.getId(), new Consist(train.getEngine(), train.getConsist()),
                entriesOf(train.getCargoBatchBundle()), schedule.getCurrentOrderIndex(), orders,
                schedule.isPriority(), motions);
    }

    private static Train trainOf(TrainEntry entry) {
        Train train = new Train(entry.id(),
                new TrainConfiguration(entry.consist().engine(), entry.consist().wagons()));
        train.setCargoBatchBundle(cargoOf(entry.cargo()));
        TrainOrder[] orders = entry.orders().stream().map(WorldState::orderOf).toArray(TrainOrder[]::new);
        train.setSchedule(new ScheduleState(orders, entry.currentOrder()).withPriority(entry.priority()));
        entry.motions().forEach(motion -> train.addActivity(trainMotionOf(motion)));
        return train;
    }

    private static TrainOrder orderOf(OrderEntry entry) {
        TrainOrder order = TrainOrder.keepConsist(entry.station())
                .withPolicy(entry.policy(), entry.wagons(), entry.waitUntilFull());
        return entry.oneShot() ? order.asOneShot() : order;
    }

    private static TrainMotionEntry entryOf(TrainMotion motion) {
        PathOnTiles path = motion.getPath();
        List<String> steps = new ArrayList<>();
        for (int i = 0; i < path.steps(); i++) {
            // The configuration bits follow the compass, as the indexes do.
            steps.add(DIRECTIONS.get(Integer.numberOfTrailingZeros(path.getStep(i).get8bitTemplate())));
        }
        return new TrainMotionEntry(motion.getTrainState(), motion.getStartTime(), motion.getDuration(),
                path.getStart().x(), path.getStart().y(), String.join(" ", steps), motion.getInitialPosition(),
                motion.getTrainLength(), entryOf(motion.getSpeeds()));
    }

    private static TrainMotion trainMotionOf(TrainMotionEntry entry) {
        List<TileTransition> steps = new ArrayList<>();
        for (String step : entry.path().isEmpty() ? new String[0] : entry.path().split(" ")) {
            int direction = DIRECTIONS.indexOf(step);
            if (direction < 0) {
                throw new IllegalArgumentException("Unknown direction in the path of a train: " + step);
            }
            steps.add(TileTransition.getInstance(TileTransition.TileDirection.fromCompassIndex(direction)));
        }
        PathOnTiles path = new PathOnTiles(new IntPoint2D(entry.x(), entry.y()), steps);
        return TrainMotion.restore(path, entry.initialPosition(), entry.trainLength(), motionOf(entry.speeds()),
                entry.duration(), entry.state(), entry.startTime());
    }

    private static MotionEntry entryOf(Motion motion) {
        return switch (motion) {
            case ConstantAccelerationMotion constant -> new MotionEntry(new ConstantAcceleration(
                    constant.getInitialSpeed(), constant.getAcceleration(), constant.getTotalDistance(),
                    constant.getTotalTime()), null);
            case CompositeMotion composite -> new MotionEntry(null,
                    composite.getMotions().stream().map(WorldState::entryOf).toList());
            default -> throw new IllegalArgumentException("Cannot store a " + motion.getClass().getSimpleName() + '.');
        };
    }

    private static Motion motionOf(MotionEntry entry) {
        ConstantAcceleration constant = entry.constant();
        if (constant != null) {
            return ConstantAccelerationMotion.restore(constant.speed(), constant.acceleration(), constant.distance(),
                    constant.time());
        }
        return new CompositeMotion(entry.sequence().stream().map(WorldState::motionOf).toArray(Motion[]::new));
    }

    // ---- Transactions ----

    private static TransactionEntry entryOf(Transaction transaction) {
        TransactionKind kind = TransactionKind.PLAIN;
        Integer quantity = null;
        Integer item = null;
        Double rate = null;
        Integer station = null;
        Integer train = null;
        CargoEntry cargo = null;
        switch (transaction) {
            case BondItemTransaction bond -> {
                kind = TransactionKind.BOND;
                quantity = bond.getQuantity();
                rate = bond.getInterestRate();
            }
            case ItemTransaction itemTransaction -> {
                kind = TransactionKind.ITEM;
                quantity = itemTransaction.getQuantity();
                item = itemTransaction.getId();
            }
            case CargoDeliveryTransaction delivery -> {
                kind = TransactionKind.DELIVERY;
                station = delivery.getStationId();
                train = delivery.getTrainId();
                cargo = entryOf(delivery.getCargoBatch(), delivery.getQuantity());
            }
            default -> {
                if (transaction.getClass() != Transaction.class) {
                    throw new IllegalArgumentException(
                            "Cannot store a " + transaction.getClass().getSimpleName() + '.');
                }
            }
        }
        return new TransactionEntry(kind, transaction.getCategory(), transaction.getAmount().amount(),
                transaction.getTime().ticks(), quantity, item, rate, station, train, cargo);
    }

    private static Transaction transactionOf(TransactionEntry entry) {
        Money amount = new Money(entry.amount());
        Time time = new Time(entry.time());
        return switch (entry.kind()) {
            case PLAIN -> new Transaction(entry.category(), amount, time);
            case ITEM -> new ItemTransaction(entry.category(), amount, time, entry.quantity(), entry.item());
            case BOND -> new BondItemTransaction(amount, time, entry.quantity(), entry.rate());
            case DELIVERY -> new CargoDeliveryTransaction(amount, time, entry.cargo().amount(), entry.station(),
                    entry.train(), batchOf(entry.cargo()));
        };
    }
}
