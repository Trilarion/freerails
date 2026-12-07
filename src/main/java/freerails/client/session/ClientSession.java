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

import freerails.move.Move;
import freerails.move.MoveStatus;
import freerails.move.MoveGenerator;
import freerails.network.*;
import freerails.network.message.*;
import freerails.model.world.World;
import freerails.util.concurrent.Listeners;
import freerails.util.concurrent.Subscription;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.concurrent.Executor;

/**
 * A client for the game server ({@code freerails.server.GameServer}).
 */
public class ClientSession implements ServerBoundMoveReceiver, ServerCommandReceiver {

    private static final TaggedLogger logger = Logger.tag("ClientSession");
    private final MoveDispatcher moveDispatcher = new MoveDispatcher();
    private ConnectionToServer connectionToServer;
    private World world;
    private final Listeners<Runnable> gameListListeners = new Listeners<>();
    private volatile List<String> scenarioNames = List.of();
    private volatile List<String> savedGameNames = List.of();
    private List<String> connectedPlayerNames = List.of();
    private MovePrecommitter movePrecommitter;
    private boolean readerFailureReported;
    private boolean worldRequested;

    /**
     * Creates a freerails client instance.
     */
    public ClientSession() {}

    /**
     * Returns the move fork.
     *
     * @return the move fork produced by this method
     */
    protected final MoveDispatcher getMoveFork() {
        return moveDispatcher;
    }

    /**
     * Connects this client to a server and logs on. A server that does not answer the log-on
     * within {@link NetworkLimits#LOG_ON_TIMEOUT} counts as a failed log-on.
     *
     * @param address the server's host name or address
     * @param port the server's port
     * @param username the player's name
     * @param password the player's password
     * @return the server's answer, or a failure that says why the log-on did not happen
     */
    public final LogOnResponse connect(String address, int port, String username, String password) {
        logger.debug("Connect to remote server.  " + address + ':' + port);

        try {
            connectionToServer = ConnectionToServer.connect(new InetSocketAddress(address, port));
            readerFailureReported = false;
        } catch (IOException e) {
            return LogOnResponse.failure(reason(e, "Could not connect to the server."));
        }

        try {
            return connectionToServer.logOn(new LogOnRequest(username, password));
        } catch (IOException | RuntimeException e) {
            connectionToServer.close();
            return LogOnResponse.failure(reason(e, "Could not log on to the server."));
        }
    }

    /**
     * Returns the message of an exception, or a default text if it has none.
     *
     * @param e the exception
     * @param fallback the text to use if the exception has no message
     * @return the reason
     */
    private static String reason(Exception e, String fallback) {
        return e.getMessage() == null || e.getMessage().isBlank() ? fallback : e.getMessage();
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
    private void setWorld(World world) {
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
    private void resyncWorld(World world) {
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
     * Keeps the scenarios and saved games available on the server and tells the game-list
     * listeners.
     *
     * @param scenarioNames the names of the scenarios available on the server
     * @param savedGameNames the names of the saved games available on the server
     */
    private void setGameLists(List<String> scenarioNames, List<String> savedGameNames) {
        this.scenarioNames = List.copyOf(scenarioNames);
        this.savedGameNames = List.copyOf(savedGameNames);
        gameListListeners.fire(Runnable::run);
    }

    /**
     * Subscribes a listener that is called whenever the server sends its lists of scenarios
     * and saved games.
     *
     * @param listener the listener; it reads the lists with {@link #getScenarioNames()} and
     *                 {@link #getSavedGameNames()}
     * @param executor the executor on which the listener is called
     * @return the subscription
     */
    public final Subscription subscribeGameLists(Runnable listener, Executor executor) {
        return gameListListeners.subscribe(listener, executor);
    }

    /**
     * Keeps the names of the players logged on to the server.
     *
     * @param playerNames the names of the logged-on players, ordered by player id
     */
    protected void setConnectedPlayers(List<String> playerNames) {
        connectedPlayerNames = List.copyOf(playerNames);
    }

    /**
     * Shows a message from the server to the player, such as that ordered trains could not be
     * built. By default the message is not shown; clients with a user interface override this.
     *
     * @param message the text to show
     */
    protected void showMessage(String message) {}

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
     * Waits for the next message from the server.
     * @return the next message
     */
    public final MessageToClient read() {
        return connectionToServer.awaitMessage();
    }

    /**
     * Sends a message to the server.
     *
     * @param message the message
     * @throws IllegalStateException if the message cannot be sent
     */
    private void send(MessageToServer message) {
        try {
            connectionToServer.send(message);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Reads and deals with all outstanding messages from the server.
     */
    public final void update() {
        try {
            for (MessageToClient message : connectionToServer.receivedMessages()) {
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
            connectionToServer.send(new RequestWorldCommandToServer());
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
     * Handles one message received from the server. Called by update().
     *
     * @param message the message
     */
    public final void processMessage(MessageToClient message) {
        switch (message) {
            case MoveToClient(Move move) -> {
                movePrecommitter.fromServer(move);
                moveDispatcher.process(move);
            }
            case MoveReplyToClient reply -> movePrecommitter.fromServer(reply);
            case CommandToClient command -> {
                logger.debug(command.toString());
                switch (command) {
                    case SetWorldCommandToClient(World newWorld) -> setWorld(newWorld);
                    case ResyncWorldCommandToClient(World serverWorld) -> resyncWorld(serverWorld);
                    case SetGameListsCommandToClient(List<String> scenarios, List<String> savedGames) ->
                            setGameLists(scenarios, savedGames);
                    case SetConnectedPlayersCommandToClient(List<String> playerNames) -> setConnectedPlayers(playerNames);
                    case ShowMessageCommandToClient(String text) -> showMessage(text);
                }
            }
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
        moveDispatcher.process(move);
        send(new MoveToServer(move));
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
        send(message);
    }

    /**
     * Pre-commits the generated move and sends the generator to the server.
     */
    @Override
    public MoveStatus processMoveGenerator(MoveGenerator moveGenerator) {
        Move move = moveGenerator.generate(world);
        MoveStatus status = move.applicable(world);
        movePrecommitter.toServer(moveGenerator);
        moveDispatcher.process(move);
        send(new MoveGeneratorToServer(moveGenerator));
        return status;
    }

    /**
     * Returns the last tick time.
     *
     * @return the last tick time produced by this method
     */
    protected long getLastTickTime() {
        return moveDispatcher.getLastTickTime();
    }
}