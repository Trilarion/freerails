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

import freerails.network.NetworkLimits;
import freerails.move.Move;
import freerails.move.MovePrecommitter;
import freerails.move.Status;
import freerails.move.TryMoveStatus;
import freerails.move.generator.MoveGenerator;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A client for FreerailsGameServer.
 */
public class FreerailsClient implements ClientControlInterface, ServerBoundMoveReceiver, ServerCommandReceiver {

    private static final TaggedLogger logger = Logger.tag("FreerailsClient");
    private final Map<ClientProperty, Serializable> properties = new HashMap<>();
    private final MoveChainFork moveChainFork = new MoveChainFork();
    protected Connection connectionToServer;
    private World world;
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
    public final void setGameModel(World world) {
        installWorld(world);
        newWorld(world);
    }

    /**
     * Replaces the client's world with the server's world of the same game, which the client
     * requested because its own was out of sync. The unanswered moves carry over as in
     * {@link #setGameModel(World)}.
     *
     * @param world the world from the server
     */
    @Override
    public final void resyncGameModel(World world) {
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
     * Sets the property.
     * @param property the property
     * @param value the value
     */
    @Override
    public void setProperty(ClientProperty property, Serializable value) {
        properties.put(property, value);
    }

    /**
     * Returns the property.
     *
     * @param property the client property to access
     * @return the property produced by this method
     */
    public final Serializable getProperty(ClientProperty property) {
        return properties.get(property);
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
            case CommandToClient request -> {
                CommandStatus status = request.execute(this);
                logger.debug(request.toString());

                connectionToServer.sendObject(status);
            }
            case Move move -> {
                movePrecommitter.fromServer(move);
                moveChainFork.process(move);
            }
            case Status status -> movePrecommitter.fromServer(status);
            case MoveGenerator moveGenerator -> {
                Move move = movePrecommitter.fromServer(moveGenerator);
                moveChainFork.process(move);
            }
            case TryMoveStatus tryMoveStatus -> movePrecommitter.fromServer(tryMoveStatus);
            default -> logger.debug(message.toString());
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
    public final Status applicable(Move move) {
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
    public Status processMoveGenerator(MoveGenerator moveGenerator) {
        Move move = moveGenerator.generate(world);
        Status status = move.applicable(world);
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