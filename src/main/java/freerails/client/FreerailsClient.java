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

package freerails.client;

import freerails.move.Move;
import freerails.move.MoveStatus;
import freerails.move.MoveGenerator;
import freerails.network.*;
import freerails.network.command.*;
import freerails.client.receiver.MoveChainFork;
import freerails.client.receiver.ServerBoundMoveReceiver;
import freerails.model.world.World;
import freerails.util.net.Connection;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.io.IOException;
import java.io.Serializable;
import java.net.InetSocketAddress;
import java.util.List;

/**
 * A client for FreerailsGameServer.
 */
public class FreerailsClient implements ClientCommandTarget, ServerBoundMoveReceiver, ServerCommandReceiver {

    private static final TaggedLogger logger = Logger.tag("FreerailsClient");
    private final MoveChainFork moveChainFork = new MoveChainFork();
    protected Connection connectionToServer;
    private World world;
    private List<String> scenarioNames = List.of();
    private List<String> savedGameNames = List.of();
    private List<String> connectedPlayerNames = List.of();
    private MovePrecommitter movePrecommitter;
    private boolean readerFailureReported;
    private boolean worldRequested;

    /**
     * Creates a freerails client instance.
     */
    public FreerailsClient() {}

    /**
     * Returns the move fork.
     *
     * @return the move fork produced by this method
     */
    protected final MoveChainFork getMoveFork() {
        return moveChainFork;
    }

    /**
     * Connects this client to a remote server.
     */
    public final LogOnResponse connect(String address, int port, String username, String password) {
        logger.debug("Connect to remote server.  " + address + ':' + port);

        try {
            connectionToServer = Connection.make(new InetSocketAddress(address, port), NetworkLimits.MESSAGE_FILTER);
            readerFailureReported = false;
        } catch (IOException e) {
            return LogOnResponse.failure(e.getMessage());
        }

        try {
            Serializable request = new LogOnCredentials(username, password);
            connectionToServer.sendObject(request);

            return (LogOnResponse) connectionToServer.receiveObject();
        } catch (Exception e) {
            connectionToServer.close();
            return LogOnResponse.failure(e.getMessage());
        }
    }

    /**
     * Disconnect the client from the server.
     */
    public final void disconnect() {
        if (connectionToServer != null) {
            connectionToServer.close();
        }
    }

    /**
     * Replaces the client's world with one from the server, which is authoritative. The moves
     * and move generators the server has not answered yet are pre-committed again on the new
     * world, because the server handles them after it sent that world.
     *
     * @param world the world from the server
     */
    @Override
    public final void setWorld(World world) {
        installWorld(world);
        newWorld(world);
    }

    /**
     * Replaces the client's world with the server's world of the same game, which the client
     * requested because its own was out of sync. The unanswered moves carry over as in
     * {@link #setWorld(World)}.
     *
     * @param world the world from the server
     */
    @Override
    public final void resyncWorld(World world) {
        installWorld(world);
        worldResynchronized(world);
    }

    private void installWorld(World world) {
        this.world = world;
        movePrecommitter = movePrecommitter == null
                ? new MovePrecommitter(world, this::moveRejected)
                : movePrecommitter.carryOverTo(world);
        worldRequested = false;
    }

    /**
     * Subclasses should override this method if they need to respond to the
     * world being changed.
     */
    protected void newWorld(World world) {}

    /**
     * Called on the update thread when the server rejects a move this client already applied,
     * which the client then corrects by requesting the server's world. Subclasses should override
     * this to tell the player why; by default it does nothing.
     *
     * @param reason the server's reason
     */
    protected void moveRejected(String reason) {}

    /**
     * Called when the server's world of the same game replaced the client's. Subclasses that can
     * keep their views should override this; by default it is the same as a new world.
     *
     * @param world the world from the server
     */
    protected void worldResynchronized(World world) {
        newWorld(world);
    }

    /**
     * Keeps the scenarios and saved games available on the server. Subclasses that override
     * this must call it.
     *
     * @param scenarioNames the names of the scenarios available on the server
     * @param savedGameNames the names of the saved games available on the server
     */
    @Override
    public void setGameLists(List<String> scenarioNames, List<String> savedGameNames) {
        this.scenarioNames = List.copyOf(scenarioNames);
        this.savedGameNames = List.copyOf(savedGameNames);
    }

    /**
     * Keeps the names of the players logged on to the server.
     *
     * @param playerNames the names of the logged-on players, ordered by player id
     */
    @Override
    public void setConnectedPlayers(List<String> playerNames) {
        connectedPlayerNames = List.copyOf(playerNames);
    }

    /**
     * Returns the names of the scenarios available on the server.
     *
     * @return the scenario names, empty until the server sent them
     */
    public final List<String> getScenarioNames() {
        return scenarioNames;
    }

    /**
     * Returns the names of the saved games available on the server.
     *
     * @return the saved-game names, empty until the server sent them
     */
    public final List<String> getSavedGameNames() {
        return savedGameNames;
    }

    /**
     * Returns the names of the players logged on to the server.
     *
     * @return the player names, ordered by player id, empty until the server sent them
     */
    public final List<String> getConnectedPlayerNames() {
        return connectedPlayerNames;
    }

    /**
     * Reads the next object received from the server.
     * @return the received object
     */
    public final Serializable read() {
        return connectionToServer.receiveObject();
    }

    /**
     * Write.
     * @param fs the fs
     */
    public final void write(Serializable fs) {
        try {
            connectionToServer.sendObject(fs);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Reads and deals with all outstanding messages from the server.
     */
    public final void update() {
        try {
            List<Serializable> messages = connectionToServer.getReceivedObjects();

            for (Serializable message : messages) {
                processMessage(message);
            }

            IOException readerFailure = connectionToServer.getReaderFailure();
            if (readerFailure != null && !readerFailureReported) {
                readerFailureReported = true;
                logger.warn(readerFailure, "Connection to server closed after a reader failure.");
            }

            requestWorldIfOutOfSync();
            clientUpdates();
        } catch (IOException e) {
            onUpdateFailure(e);
        }
    }

    /**
     * Asks the server for its world when the local world may no longer match it, once until the
     * world arrives.
     *
     * @throws IOException if the request cannot be sent
     */
    final void requestWorldIfOutOfSync() throws IOException {
        if (movePrecommitter != null && movePrecommitter.isOutOfSync() && !worldRequested) {
            logger.info("The local world is out of sync with the server's; requesting the server's world.");
            connectionToServer.sendObject(new RequestWorldCommandToServer());
            worldRequested = true;
        }
    }

    /**
     * Handles a failure while reading or processing server updates.
     *
     * @param exception update failure
     */
    protected void onUpdateFailure(IOException exception) {
        logger.error(exception, "Could not update client from server.");
    }

    /**
     * Empty method called by update(), subclasses should override this method
     * instead of overriding update().
     */
    protected void clientUpdates() {
    }

    /**
     * Processes a message received from the server. Called by update().
     */
    public final void processMessage(Serializable message) throws IOException {
        switch (message) {
            case CommandToClient command -> {
                command.execute(this);
                logger.debug(command.toString());
            }
            case Move move -> {
                movePrecommitter.fromServer(move);
                moveChainFork.process(move);
            }
            case MoveStatus status -> movePrecommitter.fromServer(status);
            case MoveGeneratorReply reply -> movePrecommitter.fromServer(reply);
            default -> logger.warn("Unexpected message from the server: " + message);
        }
    }

    /**
     * Returns the world.
     *
     * @return the world produced by this method
     */
    public final World getWorld() {
        return world;
    }

    /**
     * Sends move to the server.
     */
    @Override
    public final void process(Move move) {
        movePrecommitter.toServer(move);
        moveChainFork.process(move);
        write(move);
    }

    /**
     * Tests a move before sending it to the server.
     */
    @Override
    public final MoveStatus applicable(Move move) {
        return move.applicable(world);
    }

    /**
     * Performs the send command operation.
     *
     * @param message the message parameter
     */
    @Override
    public void sendCommand(CommandToServer message) {
        write(message);
    }

    /**
     * Pre-commits the generated move and sends the generator to the server.
     */
    @Override
    public MoveStatus processMoveGenerator(MoveGenerator moveGenerator) {
        Move move = moveGenerator.generate(world);
        MoveStatus status = move.applicable(world);
        movePrecommitter.toServer(moveGenerator);
        moveChainFork.process(move);
        write(moveGenerator);
        return status;
    }

    /**
     * Returns the last tick time.
     *
     * @return the last tick time produced by this method
     */
    protected long getLastTickTime() {
        return moveChainFork.getLastTickTime();
    }
}