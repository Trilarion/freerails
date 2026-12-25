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

import freerails.model.economy.transaction.TransactionCategory;
import freerails.model.simulation.Speed;
import freerails.model.train.motion.TrainState;
import freerails.model.train.schedule.TrainOrder.LoadingPolicy;

import java.util.List;
import java.util.Map;

/**
 * The content of the files that a game file holds besides those of its scenario. The records
 * mirror the JSON: they are independent of the model classes, so that changing those does not
 * silently change the format. A property that is null is left out of the JSON.
 */
final class StateFiles {

    /** Prevents instantiation of this utility class. */
    private StateFiles() {}

    /**
     * The file that identifies a game file.
     *
     * @param formatVersion the version of the format
     * @param build the build that wrote the file, for information
     * @param speed the game speed, or null without game state
     */
    record Header(int formatVersion, String build, Speed speed) {}

    /**
     * What the map tiles have besides their terrain types, which are in the terrain map of the
     * scenario.
     *
     * @param variants the terrain variants, as rows of tiles
     * @param track the tiles with track
     */
    record Tiles(int[][] variants, List<Track> track) {}

    /**
     * The track on a tile.
     *
     * @param x the column of the tile
     * @param y the row of the tile
     * @param type the id of the track type
     * @param configuration the track configuration as in the track types, such as {@code 00010001}
     * @param owner the id of the player who owns the track
     */
    record Track(int x, int y, int type, String configuration, int owner) {}

    /**
     * A player, in the list of players that is ordered by player id.
     *
     * @param id the player id
     * @param name the player name
     * @param tokenHash the hash of the token of the user who holds the seat, or null if it is open
     *                  or the computer's
     * @param computer whether the computer controls the player
     * @param railroadName the name of the player's railroad
     */
    record PlayerEntry(int id, String name, String tokenHash, boolean computer, String railroadName) {}

    /**
     * What a player owns.
     *
     * @param stations the stations
     * @param engineShops the engine shops
     * @param trains the trains
     * @param transactions the transactions, from the first to the last; the balance is their sum
     */
    record PlayerState(List<StationEntry> stations, List<EngineShopEntry> engineShops, List<TrainEntry> trains,
                       List<TransactionEntry> transactions) {}

    /**
     * A station.
     *
     * @param id the station id
     * @param name the station name
     * @param x the column of the tile
     * @param y the row of the tile
     * @param supply the supply by cargo id
     * @param demand the ids of the demanded cargos
     * @param cargo the waiting cargo
     */
    record StationEntry(int id, String name, int x, int y, Map<Integer, Integer> supply, List<Integer> demand,
                        List<CargoEntry> cargo) {}

    /**
     * An amount of cargo of the same origin.
     *
     * @param type the cargo id
     * @param x the column of the tile the cargo comes from
     * @param y the row of the tile the cargo comes from
     * @param station the id of the station the cargo comes from
     * @param time the time the cargo was created, in ticks
     * @param amount the amount
     */
    record CargoEntry(int type, int x, int y, int station, int time, int amount) {}

    /**
     * An engine shop.
     *
     * @param id the engine shop id
     * @param x the column of the tile
     * @param y the row of the tile
     * @param production the ordered trains
     */
    record EngineShopEntry(int id, int x, int y, List<Consist> production) {}

    /**
     * An engine with wagons.
     *
     * @param engine the engine id
     * @param wagons the cargo ids of the wagons
     */
    record Consist(int engine, List<Integer> wagons) {}

    /**
     * A train.
     *
     * @param id the train id
     * @param consist the engine and the wagons
     * @param cargo the cargo on the train
     * @param currentOrder the index of the current order in the schedule, -1 without orders
     * @param orders the orders of the schedule
     * @param priority whether the train goes first on contested track; a missing value means no
     * @param motions the motions, from the first to the last
     */
    record TrainEntry(int id, Consist consist, List<CargoEntry> cargo, int currentOrder, List<OrderEntry> orders,
                      boolean priority, List<TrainMotionEntry> motions) {}

    /**
     * An order of a schedule.
     *
     * @param station the station id
     * @param policy the loading policy
     * @param wagons the cargo ids of the specified wagons
     * @param waitUntilFull whether the train waits for a full load
     * @param oneShot whether the order is carried out only once
     */
    record OrderEntry(int station, LoadingPolicy policy, List<Integer> wagons, boolean waitUntilFull,
                      boolean oneShot) {}

    /**
     * A motion or a stop of a train.
     *
     * @param state the state of the train
     * @param startTime the start time in ticks
     * @param duration the duration in ticks
     * @param x the column of the tile the path starts on
     * @param y the row of the tile the path starts on
     * @param path the compass directions of the steps of the path, such as {@code E E NE}
     * @param initialPosition the distance of the engine from the start of the path at the start
     * @param trainLength the length of the train
     * @param speeds the motion of the engine along the path
     */
    record TrainMotionEntry(TrainState state, double startTime, double duration, int x, int y, String path,
                            double initialPosition, int trainLength, MotionEntry speeds) {}

    /**
     * A motion profile: either a motion with constant acceleration or a sequence of motions.
     *
     * @param constant the motion with constant acceleration, or null for a sequence
     * @param sequence the motions of a sequence, or null for a motion with constant acceleration
     */
    record MotionEntry(ConstantAcceleration constant, List<MotionEntry> sequence) {}

    /**
     * A motion with constant acceleration.
     *
     * @param speed the speed at the start
     * @param acceleration the acceleration
     * @param distance the whole distance
     * @param time the whole time
     */
    record ConstantAcceleration(double speed, double acceleration, double distance, double time) {}

    /** The kinds of transactions, which say what a transaction has besides its amount and time. */
    enum TransactionKind {
        /** Only an amount, a category, and a time. */
        PLAIN,
        /** Also a quantity and an item. */
        ITEM,
        /** Also a quantity and an interest rate. */
        BOND,
        /** Also a station, a train, and the delivered cargo, whose amount is the quantity. */
        DELIVERY
    }

    /**
     * A transaction.
     *
     * @param kind the kind, which says which of the other properties are given
     * @param category the category
     * @param amount the amount of money
     * @param time the time in ticks
     * @param quantity the quantity of an item or bond transaction, otherwise null
     * @param item the item id of an item transaction, otherwise null
     * @param rate the interest rate of a bond transaction, otherwise null
     * @param station the station id of a delivery, otherwise null
     * @param train the train id of a delivery, otherwise null
     * @param cargo the cargo of a delivery, otherwise null
     */
    record TransactionEntry(TransactionKind kind, TransactionCategory category, long amount, int time,
                            Integer quantity, Integer item, Double rate, Integer station, Integer train,
                            CargoEntry cargo) {}
}
