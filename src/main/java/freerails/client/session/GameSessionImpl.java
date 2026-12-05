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

package freerails.client.session;

import freerails.client.ModelRootProperty;
import freerails.client.ClientProperties;
import freerails.model.player.Player;
import freerails.model.construction.BuildTrackStrategy;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.WorldMapListener;
import freerails.move.Move;
import freerails.move.MoveReceiver;
import freerails.move.MoveStatus;
import freerails.move.MoveGenerator;
import freerails.network.message.CommandToServer;
import freerails.network.message.ServerCommandReceiver;

import java.util.Objects;

/**
 * One loaded game as seen by the client: the world, the local player, the receivers that moves and
 * server commands are sent to, and the long-lived client properties. All parts are fixed at
 * construction except the world: when the server's world of the same game replaces the client's
 * (a resync), {@link #replaceWorld(UnmodifiableWorld)} swaps it in place, so the views and
 * controllers that use this game session keep their state. When a new game is started or loaded,
 * a new instance is created.
 */
public class GameSessionImpl implements GameSession {

    private final ClientProperties properties;
    private final ReplaceableWorld world;
    private final Player player;
    private final ServerBoundMoveReceiver moveReceiver;
    private final ServerCommandReceiver serverCommandReceiver;
    private final MoveDispatcher moveFork;

    /**
     * Creates the game session for a loaded game and resets the world-dependent client properties
     * (currently the build track strategy) to their defaults for this world.
     *
     * @param properties long-lived client properties
     * @param world the loaded game world
     * @param player the local player
     * @param moveReceiver receives the moves this client tries and applies
     * @param serverCommandReceiver receives the commands this client sends to the server
     * @param moveFork distributes committed moves to registered listeners
     */
    public GameSessionImpl(
            ClientProperties properties,
            UnmodifiableWorld world,
            Player player,
            ServerBoundMoveReceiver moveReceiver,
            ServerCommandReceiver serverCommandReceiver,
            MoveDispatcher moveFork) {
        this.properties = Objects.requireNonNull(properties, "properties");
        this.world = new ReplaceableWorld(Objects.requireNonNull(world, "world"));
        this.player = Objects.requireNonNull(player, "player");
        this.moveReceiver = Objects.requireNonNull(moveReceiver, "moveReceiver");
        this.serverCommandReceiver = Objects.requireNonNull(serverCommandReceiver, "serverCommandReceiver");
        this.moveFork = Objects.requireNonNull(moveFork, "moveFork");
        properties.setProperty(ModelRootProperty.BUILD_TRACK_STRATEGY, BuildTrackStrategy.getDefault(world));
    }

    /**
     * Adds a receiver for every committed move.
     *
     * @param receiver the receiver to add
     */
    public void addCompleteMoveReceiver(MoveReceiver receiver) {
        moveFork.addCompleteMoveReceiver(receiver);
    }

    /**
     * Removes a receiver for every committed move.
     *
     * @param receiver the receiver to remove
     */
    public void removeCompleteMoveReceiver(MoveReceiver receiver) {
        moveFork.removeCompleteMoveReceiver(receiver);
    }

    /**
     * Adds a receiver for the individual leaves of committed moves.
     *
     * @param receiver the receiver to add
     */
    public void addSplitMoveReceiver(MoveReceiver receiver) {
        moveFork.addSplitMoveReceiver(receiver);
    }

    /**
     * Adds a listener for map updates.
     *
     * @param listener the listener to add
     */
    public void addMapListener(WorldMapListener listener) {
        moveFork.addMapListener(listener);
    }

    /**
     * Removes a listener for map updates.
     *
     * @param listener listener to remove
     */
    public void removeMapListener(WorldMapListener listener) {
        moveFork.removeMapListener(listener);
    }

    /**
     * Checks a move and passes it on to the move receiver.
     *
     * @param move the move to apply
     * @return whether the move was applicable when it was checked
     */
    @Override
    public MoveStatus applyMove(Move move) {
        MoveStatus status = moveReceiver.applicable(move);
        moveReceiver.process(move);
        return status;
    }

    /**
     * Passes a move generator on to the move receiver.
     *
     * @param moveGenerator the move generator
     * @return whether the generated move was applicable when it was checked
     */
    @Override
    public MoveStatus applyMoveGenerator(MoveGenerator moveGenerator) {
        return moveReceiver.processMoveGenerator(moveGenerator);
    }

    /**
     * Checks whether a move is applicable without applying it.
     *
     * @param move the move to check
     * @return whether the move is applicable
     */
    @Override
    public MoveStatus tryMove(Move move) {
        return moveReceiver.applicable(move);
    }

    /**
     * Returns the local player.
     *
     * @return the local player
     */
    @Override
    public Player getPlayer() {
        return player;
    }

    /**
     * Returns the client's world. The returned object stays the same when the world is replaced,
     * and then reads from the new world.
     *
     * @return the client's world
     */
    @Override
    public UnmodifiableWorld getWorld() {
        return world;
    }

    /**
     * Replaces the world with the server's world of the same game. Unlike a new game session, this
     * keeps the client properties, including the build track strategy.
     *
     * @param newWorld the server's world
     */
    public void replaceWorld(UnmodifiableWorld newWorld) {
        world.replace(newWorld);
    }

    /**
     * Returns the long-lived client properties.
     *
     * @return the client properties
     */
    @Override
    public ClientProperties getProperties() {
        return properties;
    }

    /**
     * Sends a command to the server.
     *
     * @param message the command to send
     */
    @Override
    public void sendCommand(CommandToServer message) {
        serverCommandReceiver.sendCommand(message);
    }
}
