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

/*
 *
 */
package freerails.server;

import freerails.model.cargo.CargoBatchBundle;
import freerails.model.economy.Money;
import freerails.model.finance.Broker;
import freerails.model.finance.Maintenance;
import freerails.model.economy.transaction.Transaction;
import freerails.model.economy.transaction.TransactionCategory;
import freerails.model.simulation.Clock;
import freerails.model.simulation.Time;
import freerails.model.player.Player;
import freerails.model.station.Station;
import freerails.model.track.NoTrackException;
import freerails.model.operations.OccupiedTracks;
import freerails.model.train.Train;
import freerails.model.train.TrainTemplate;
import freerails.model.station.EngineShop;
import freerails.model.train.schedule.ScheduleState;
import freerails.model.world.*;
import freerails.move.generator.BuildTrainMoveGenerator;
import freerails.move.generator.CityGrowthMoves;
import freerails.move.MoveGenerator;
import freerails.move.generator.AdvanceTrainMoves;
import freerails.model.operations.TrainMovement;
import freerails.model.operations.StationCargoSupply;
import freerails.move.finance.AddTransactionMove;
import freerails.move.game.AdvanceClockMove;
import freerails.move.station.ChangeStationCargoMove;
import freerails.move.station.ChangeEngineShopProductionMove;
import freerails.move.Move;
import freerails.move.MoveReceiver;
import freerails.move.MoveStatus;
import freerails.move.station.UpdateStationCargoPolicyMove;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Random;

/**
 * A ServerGameModel that contains the automations used in the actual game. Saved games store only the world (see
 * {@link freerails.server.persistence.SavedGame}), so this model holds no persistent state of its own.
 */
public class FullServerGameModel implements ServerGameModel {

    private World world;
    private long nextModelUpdateDue;
    private final Random random = new Random();

    /**
     * Maintains and advances the authoritative game world on the server.
     */
    public FullServerGameModel() {
        nextModelUpdateDue = System.currentTimeMillis();
    }

    /**
     * Call this method once a month.
     * <p>
     * Loops over the list of stations and sends a move that updates the cargo waiting at each station, as
     * calculated by {@link StationCargoSupply#calculateCargoAtStationAfterMonth}.
     *
     * @param world the world containing the stations and cargo
     * @param moveReceiver the receiver used to apply each generated move
     */
    public static void cargoAtStationsUpdate(UnmodifiableWorld world, MoveReceiver moveReceiver) {
        for (Player player: world.getPlayers()) {
            for (Station station: world.getStations(player)) {
                CargoBatchBundle after = StationCargoSupply.calculateCargoAtStationAfterMonth(world, station);
                Move move = new ChangeStationCargoMove(player, station.getId(), after);
                moveReceiver.process(move);
            }
        }
    }

    /**
     * Charges each player the yearly interest on their outstanding bonds, at
     * each bond's own interest rate (see {@link Broker#yearlyBondInterest}).
     * <p>
     * Done on the server side
     * @param world the game world used by this operation
     * @param moveReceiver the receiver used to apply each generated move
     */
    static void applyBondInterestMoves(UnmodifiableWorld world, MoveReceiver moveReceiver) {
        for (Player player: world.getPlayers()) {
            Money interestDue = Broker.yearlyBondInterest(world, player);

            if (interestDue.amount() > 0) {
                Transaction transaction = new Transaction(TransactionCategory.INTEREST_CHARGE, Money.opposite(interestDue), world.getClock().getCurrentTime());
                moveReceiver.process(new AddTransactionMove(player, transaction));
            }
        }
    }

    /**
     * Charges every player the yearly maintenance of their trains.
     *
     * @param world the game world used by this operation
     * @param moveReceiver receives the generated moves
     */
    private static void applyTrainMaintenanceMoves(UnmodifiableWorld world, MoveReceiver moveReceiver) {
        for (Player player: world.getPlayers()) {
            Money amount = Maintenance.yearlyTrainMaintenance(world, player);
            Transaction transaction = new Transaction(TransactionCategory.TRAIN_MAINTENANCE, Money.opposite(amount), world.getClock().getCurrentTime());
            moveReceiver.process(new AddTransactionMove(player, transaction));
        }
    }

    /**
     * Creates the move that charges a player the yearly maintenance of their track or stations.
     *
     * @param world the game world used by this operation
     * @param player the player who owns the track
     * @param category {@code TRACK_MAINTENANCE} or {@code STATION_MAINTENANCE}
     * @return the maintenance move
     */
    private static Move generateTrackMaintenanceMoves(World world, Player player, TransactionCategory category) {
        Money amount = Maintenance.yearlyTrackMaintenance(world, player, category);
        Transaction transaction = new Transaction(category, Money.opposite(amount), world.getClock().getCurrentTime());
        return new AddTransactionMove(player, transaction);
    }

    /**
     * @param world the game world used by this operation
     */
    static void applyTrackMaintenanceMoves(World world, MoveReceiver moveReceiver) {
        for (Player player: world.getPlayers()) {
            Move move = generateTrackMaintenanceMoves(world, player, TransactionCategory.TRACK_MAINTENANCE);
            moveReceiver.process(move);

            move = generateTrackMaintenanceMoves(world, player, TransactionCategory.STATION_MAINTENANCE);
            moveReceiver.process(move);
        }
    }

    /**
     * Builds the trains ordered at each engine shop, in order, and clears the orders. A train the
     * player cannot buy, for example for lack of money, is not built; its order is dropped too, and
     * the player gets one message per engine shop about the trains that were not built.
     *
     * @param world the world, which the move receiver updates with each applied move
     * @param moveReceiver applies the generated moves
     * @param messageReceiver receives the messages about trains that were not built
     */
    static void buildTrains(UnmodifiableWorld world, MoveReceiver moveReceiver,
                            PlayerMessageReceiver messageReceiver) {
        for (Player player: world.getPlayers()) {
            for (EngineShop engineShop : world.getEngineShops(player)) {
                List<TrainTemplate> production = List.copyOf(engineShop.getProduction());
                if (production.isEmpty()) {
                    continue;
                }

                int notBuilt = 0;
                String reason = null;
                for (TrainTemplate trainTemplate : production) {
                    int engineId = trainTemplate.engineId();
                    List<Integer> wagonTypes = trainTemplate.wagonTypes();

                    // If there are no wagons, set up an automatic schedule.
                    List<Integer> stationIds = world.getStations(player).stream().map(Station::getId).toList();
                    ScheduleState schedule = ScheduleState.initialSchedule(stationIds, wagonTypes.isEmpty());

                    MoveGenerator addTrain = new BuildTrainMoveGenerator(engineId, wagonTypes, engineShop.getLocation(), player, schedule);
                    Move move = addTrain.generate(world);

                    // Each train is checked against the world after the trains before it were bought.
                    MoveStatus status = move.applicable(world);
                    if (status.isSuccess()) {
                        moveReceiver.process(move);
                    } else {
                        notBuilt++;
                        if (reason == null) {
                            reason = status.getMessage();
                        }
                    }
                }
                // Removes all orders, built or not.
                moveReceiver.process(new ChangeEngineShopProductionMove(new ArrayList<>(), engineShop.getId(), player));

                if (notBuilt > 0) {
                    messageReceiver.send(player, notBuiltMessage(world, player, engineShop, notBuilt,
                            production.size(), reason));
                }
            }
        }
    }

    /**
     * Returns the message about ordered trains that were not built at an engine shop.
     *
     * @param world the world
     * @param player the owner of the engine shop
     * @param engineShop the engine shop
     * @param notBuilt the number of trains that were not built
     * @param ordered the number of trains that were ordered
     * @param reason why the first of them was not built
     * @return the message
     */
    private static String notBuiltMessage(UnmodifiableWorld world, Player player, EngineShop engineShop,
                                          int notBuilt, int ordered, String reason) {
        String shop = world.getStations(player).stream()
                .filter(station -> station.getLocation().equals(engineShop.getLocation()))
                .map(Station::getStationName)
                .findFirst()
                .orElse("the engine shop");
        String why = reason == null || reason.isBlank() ? "" : ": " + reason;
        if (ordered == 1) {
            return "The train ordered at " + shop + " was not built" + why;
        }
        return notBuilt + " of " + ordered + " trains ordered at " + shop + " were not built" + why;
    }

    /**
     * Is used by the server to generate moves that add trains, move trains, and handle stops at stations.
     */
    private static void moveTrains(UnmodifiableWorld world, MoveReceiver moveReceiver) {
        Time currentTime = world.getClock().getCurrentTime();

        for (Player player: world.getPlayers()) {
            OccupiedTracks occupiedTracks = new OccupiedTracks(player, world);
            // If a train is moving, we want it to keep moving rather than stop
            // to allow an already stationary train to start moving. To achieve
            // this we process moving trains first.
            Collection<AdvanceTrainMoves> movingTrains = new ArrayList<>();
            Collection<AdvanceTrainMoves> stoppedTrains = new ArrayList<>();
            for (Train train: world.getTrains(player)) {
                AdvanceTrainMoves moveTrain = new AdvanceTrainMoves(train.getId(), player, occupiedTracks);
                if (TrainMovement.isUpdateDue(world, player, train.getId())) {
                    if (train.isMoving(currentTime)) {
                        movingTrains.add(moveTrain);
                    } else {
                        stoppedTrains.add(moveTrain);
                    }
                }
            }
            for (AdvanceTrainMoves trainMoves : movingTrains) {
                Move move;
                try {
                    move = trainMoves.createMove(world);
                } catch (NoTrackException e) {
                    continue; // user deleted track, continue and ignore train!
                }
                moveReceiver.process(move);
            }
            for (AdvanceTrainMoves trainMoves : stoppedTrains) {
                Move move = trainMoves.createMove(world);
                moveReceiver.process(move);
            }
        }
    }

    /**
     * Runs all ticks that are due: builds queued trains and, unless paused, advances the clock, moves trains and
     * handles month and year ends.
     *
     * @param moveReceiver the receiver to which generated moves are submitted
     * @param messageReceiver the receiver of messages for single players
     */
    @Override
    public synchronized void update(MoveReceiver moveReceiver, PlayerMessageReceiver messageReceiver) {
        if (world == null) {
            return;
        }

        long frameStartTime = System.currentTimeMillis();

        while (nextModelUpdateDue <= frameStartTime) {
            // First do the things that need doing whether or not the game is paused.

            buildTrains(world, moveReceiver, messageReceiver);

            int gameSpeed = world.getSpeed().getTicksPerSecond();

            if (gameSpeed > 0) {
                // update the time first, since other updates might need to know the current time.
                moveReceiver.process(new AdvanceClockMove(Player.AUTHORITATIVE));

                // now do the other updates like moving the trains
                moveTrains(world, moveReceiver);

                // Check whether we are about to start a new year...
                Clock clock = world.getClock();

                if (clock.isLastTickOfYear()) {
                    yearEnd(moveReceiver);
                }

                // And a new month...
                if (clock.isLastTickOfMonth()) {
                    monthEnd(moveReceiver);
                }

                // calculate "ideal world" time for next tick
                nextModelUpdateDue = nextModelUpdateDue + 1000 / gameSpeed;

            } else {
                nextModelUpdateDue = System.currentTimeMillis();
            }
        }
    }

    /**
     * @return the authoritative world maintained by this server model
     */
    @Override
    public World getWorld() {
        return world;
    }

    /**
     * @param world the game world used by this operation
     */
    @Override
    public synchronized void setWorld(World world) {
        this.world = world;
        nextModelUpdateDue = System.currentTimeMillis();
    }

    /**
     * This is called on the last tick of each year.
     */
    private void yearEnd(MoveReceiver moveReceiver) {

        applyTrackMaintenanceMoves(world, moveReceiver);
        applyTrainMaintenanceMoves(world, moveReceiver);

        applyBondInterestMoves(world, moveReceiver);

        // Grow cities
        CityGrowthMoves.create(world, random).ifPresent(moveReceiver::process);
    }

    /**
     * This is called at the start of each new month.
     */
    private void monthEnd(MoveReceiver moveReceiver) {
        supplyAtStationsUpdate(world, moveReceiver);
        cargoAtStationsUpdate(world, moveReceiver);
    }

    /**
     * Loops through all the known stations and recalculates the
     * cargoes that they supply, demand, and convert.
     *
     * @param world the world containing stations and track
     * @param moveReceiver the receiver used to apply each generated move
     */
    public static void supplyAtStationsUpdate(UnmodifiableWorld world, MoveReceiver moveReceiver) {
        for (Player player: world.getPlayers()) {
            for (Station station: world.getStations(player)) {
                Station stationAfter = StationCargoSupply.calculateCargoSupplyRateAtStation(world, station);

                boolean policyChanged = !stationAfter.hasSameCargoPolicy(station);

                if (policyChanged) {
                    Move move = UpdateStationCargoPolicyMove.of(player, stationAfter);
                    moveReceiver.process(move);
                }
            }
        }
    }

}