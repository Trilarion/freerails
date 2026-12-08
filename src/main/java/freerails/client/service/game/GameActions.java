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
import freerails.model.player.Player;
import freerails.model.simulation.Speed;
import freerails.model.train.Train;
import freerails.model.train.TrainTemplate;
import freerails.model.train.schedule.ScheduleState;
import freerails.move.MoveStatus;
import freerails.move.game.ChangeGameSpeedMove;
import freerails.move.generator.BuildEngineShopMoveGenerator;
import freerails.move.generator.BuildIndustryMoveGenerator;
import freerails.move.generator.IssueBondMoveGenerator;
import freerails.move.generator.RepayBondMoveGenerator;
import freerails.move.generator.TradeSharesMoveGenerator;
import freerails.move.station.ChangeEngineShopProductionMove;
import freerails.move.train.ChangeTrainScheduleMove;
import freerails.network.message.ClaimSeatCommandToServer;
import freerails.network.message.LoadGameCommandToServer;
import freerails.network.message.NewGameCommandToServer;
import freerails.network.message.PrepareLoadGameCommandToServer;
import freerails.network.message.RefreshGameListsCommandToServer;
import freerails.network.message.SaveGameCommandToServer;
import freerails.util.geometry.IntPoint2D;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.UnaryOperator;

/**
 * What the player does to the game, apart from construction: the game speed, engine shops,
 * industries, trains, the broker, and the server commands for the game files. The methods may be
 * called from any thread; they run their work on the {@link GameExecutor}. A move returns its
 * status in the local world; the server checks it again.
 */
public final class GameActions {

    private final GameSession session;
    private final GameExecutor executor;
    /** The speed to return to after a pause; confined to the game executor. */
    private Speed speedBeforePause = Speed.MODERATE;

    /**
     * Creates the actions.
     *
     * @param session the session
     * @param executor runs the work on the game
     */
    public GameActions(GameSession session, GameExecutor executor) {
        this.session = Objects.requireNonNull(session, "session");
        this.executor = Objects.requireNonNull(executor, "executor");
    }

    /**
     * Changes the game speed. Only the host may.
     *
     * @param speed the new speed
     * @return the result
     */
    public CompletableFuture<MoveStatus> setSpeed(Speed speed) {
        Objects.requireNonNull(speed, "speed");
        return executor.supply(() -> {
            Player player = session.getPlayer();
            if (!player.isHost()) {
                return MoveStatus.fail("Only the host can change the game speed.");
            }
            return session.applyMove(new ChangeGameSpeedMove(player, speed));
        });
    }

    /**
     * Pauses the game, or resumes it at the speed it had before it was paused. Only the host
     * may.
     *
     * @return the result
     */
    public CompletableFuture<MoveStatus> togglePause() {
        return executor.supply(() -> {
            Player player = session.getPlayer();
            if (!player.isHost()) {
                return MoveStatus.fail("Only the host can pause the game.");
            }
            Speed current = session.getWorld().getSpeed();
            Speed next = Speed.PAUSE;
            if (current == Speed.PAUSE) {
                next = speedBeforePause;
            } else {
                speedBeforePause = current;
            }
            return session.applyMove(new ChangeGameSpeedMove(player, next));
        });
    }

    /**
     * Builds an engine shop at a station.
     *
     * @param stationLocation the station's tile
     * @return the result
     */
    public CompletableFuture<MoveStatus> buildEngineShop(IntPoint2D stationLocation) {
        return executor.supply(() -> session.applyMoveGenerator(
                new BuildEngineShopMoveGenerator(stationLocation, session.getPlayer())));
    }

    /**
     * Builds an industry on a tile. The server checks the tile and charges the industry's cost.
     *
     * @param location the tile
     * @param terrainId the industry's terrain type
     * @return the result
     */
    public CompletableFuture<MoveStatus> buildIndustry(IntPoint2D location, int terrainId) {
        return executor.supply(() -> session.applyMoveGenerator(
                new BuildIndustryMoveGenerator(location, terrainId, session.getPlayer())));
    }

    /**
     * Orders a train at an engine shop.
     *
     * @param shopId the engine shop
     * @param engineId the engine type
     * @param wagonTypes the cargo types of the wagons
     * @return the result
     */
    public CompletableFuture<MoveStatus> orderTrain(int shopId, int engineId, List<Integer> wagonTypes) {
        List<Integer> wagons = List.copyOf(wagonTypes);
        return executor.supply(() -> session.applyMove(new ChangeEngineShopProductionMove(
                session.getPlayer(), shopId, List.of(new TrainTemplate(engineId, wagons)))));
    }

    /**
     * Changes a train's schedule: the update is applied to the current schedule. An update that
     * throws {@link IllegalArgumentException} or {@link IllegalStateException} fails with the
     * exception's message.
     *
     * @param trainId the train
     * @param update creates the new schedule from the current one
     * @return the result
     */
    public CompletableFuture<MoveStatus> changeSchedule(int trainId, UnaryOperator<ScheduleState> update) {
        Objects.requireNonNull(update, "update");
        return executor.supply(() -> {
            try {
                Player player = session.getPlayer();
                Train train = session.getWorld().getTrain(player, trainId);
                ScheduleState updated = update.apply(new ScheduleState(train.getSchedule()));
                return session.applyMove(new ChangeTrainScheduleMove(player, trainId, updated));
            } catch (IllegalArgumentException | IllegalStateException exception) {
                return MoveStatus.fail(exception.getMessage());
            }
        });
    }

    /**
     * Buys or sells shares of a railroad. The server sets the price.
     *
     * @param railroadId the player whose shares are traded
     * @param quantity positive to buy, negative to sell
     * @return the result
     */
    public CompletableFuture<MoveStatus> tradeShares(int railroadId, int quantity) {
        return executor.supply(() -> session.applyMoveGenerator(
                new TradeSharesMoveGenerator(railroadId, quantity, session.getPlayer())));
    }

    /**
     * Issues a bond. The server checks the bond rules and sets the interest rate.
     *
     * @return the result
     */
    public CompletableFuture<MoveStatus> issueBond() {
        return executor.supply(() -> session.applyMoveGenerator(new IssueBondMoveGenerator(session.getPlayer())));
    }

    /**
     * Repays a bond.
     *
     * @return the result
     */
    public CompletableFuture<MoveStatus> repayBond() {
        return executor.supply(() -> session.applyMoveGenerator(new RepayBondMoveGenerator(session.getPlayer())));
    }

    /**
     * Asks the server to save the game; only the host may.
     *
     * @param name the name of the saved game
     * @return completes when the command is sent
     */
    public CompletableFuture<Void> saveGame(String name) {
        return executor.run(() -> session.sendCommand(new SaveGameCommandToServer(name)));
    }

    /**
     * Asks the server to load a saved game; only the host may.
     *
     * @param name the name of the saved game
     * @return completes when the command is sent
     */
    public CompletableFuture<Void> loadGame(String name) {
        return executor.run(() -> session.sendCommand(new LoadGameCommandToServer(name)));
    }

    /**
     * Asks the server to start a new game; only the host may.
     *
     * @param scenario the scenario of the new game
     * @return completes when the command is sent
     */
    public CompletableFuture<Void> newGame(String scenario) {
        return executor.run(() -> session.sendCommand(new NewGameCommandToServer(scenario)));
    }

    /**
     * Asks the server to offer the seats of a saved game; only the host may.
     *
     * @param name the name of the saved game
     * @return completes when the command is sent
     */
    public CompletableFuture<Void> prepareLoadGame(String name) {
        return executor.run(() -> session.sendCommand(new PrepareLoadGameCommandToServer(name)));
    }

    /**
     * Claims a seat of the saved game the host prepared.
     *
     * @param playerName the name of the player in the saved game
     * @return completes when the command is sent
     */
    public CompletableFuture<Void> claimSeat(String playerName) {
        return executor.run(() -> session.sendCommand(new ClaimSeatCommandToServer(playerName)));
    }

    /**
     * Asks the server for its lists of scenarios and saved games.
     *
     * @return completes when the command is sent
     */
    public CompletableFuture<Void> refreshGameLists() {
        return executor.run(() -> session.sendCommand(new RefreshGameListsCommandToServer()));
    }
}
