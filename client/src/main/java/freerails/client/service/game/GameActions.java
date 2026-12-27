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
import freerails.client.i18n.Messages;
import freerails.client.session.GameSession;
import freerails.model.player.Player;
import freerails.model.simulation.Speed;
import freerails.model.train.Train;
import freerails.model.train.TrainTemplate;
import freerails.model.train.schedule.ScheduleState;
import freerails.model.world.UnmodifiableWorld;
import freerails.move.MoveStatus;
import freerails.move.game.ChangeGameSpeedMove;
import freerails.move.game.RenameRailroadMove;
import freerails.move.generator.BuildEngineShopMoveGenerator;
import freerails.move.generator.BuildIndustryMoveGenerator;
import freerails.move.generator.IssueBondMoveGenerator;
import freerails.move.generator.RepayBondMoveGenerator;
import freerails.move.generator.TradeSharesMoveGenerator;
import freerails.move.station.ChangeEngineShopProductionMove;
import freerails.move.train.ChangeTrainScheduleMove;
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
    /** The speed a game resumes at that started paused and that the player has not paused yet. */
    static final Speed FIRST_SPEED = Speed.SLOW;

    /**
     * The speed to return to after a pause, and the world of the game it belongs to: a new game
     * brings another world object. Both are confined to the game executor.
     */
    private Speed speedBeforePause = FIRST_SPEED;
    private UnmodifiableWorld speedBeforePauseWorld;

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
            if (!session.isHost()) {
                return MoveStatus.fail(Messages.text("speed.host_only"));
            }
            if (speed == Speed.PAUSE) {
                rememberSpeedBeforePause();
            }
            return session.applyMove(new ChangeGameSpeedMove(player, speed));
        });
    }

    /**
     * Pauses the game, or resumes it at the speed it had before it was paused. A game that started
     * paused resumes at {@link #FIRST_SPEED}. Only the host may.
     *
     * @return the result
     */
    public CompletableFuture<MoveStatus> togglePause() {
        return executor.supply(() -> {
            Player player = session.getPlayer();
            if (!session.isHost()) {
                return MoveStatus.fail(Messages.text("speed.pause.host_only"));
            }
            Speed next = Speed.PAUSE;
            if (session.getWorld().getSpeed() == Speed.PAUSE) {
                next = speedBeforePauseWorld == session.getWorld() ? speedBeforePause : FIRST_SPEED;
            } else {
                rememberSpeedBeforePause();
            }
            return session.applyMove(new ChangeGameSpeedMove(player, next));
        });
    }

    /**
     * Remembers the current speed of the game, unless it is paused already, to resume at it later.
     */
    private void rememberSpeedBeforePause() {
        UnmodifiableWorld world = session.getWorld();
        if (world.getSpeed() != Speed.PAUSE) {
            speedBeforePause = world.getSpeed();
            speedBeforePauseWorld = world;
        }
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
     * Gives the player's railroad another name.
     *
     * @param name the name
     * @return the result
     */
    public CompletableFuture<MoveStatus> renameRailroad(String name) {
        Objects.requireNonNull(name, "name");
        return executor.supply(() -> session.applyMove(new RenameRailroadMove(session.getPlayer(), name)));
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
}
