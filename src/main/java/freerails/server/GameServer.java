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

package freerails.server;

import freerails.model.player.Player;
import freerails.model.scenario.ScenarioData;
import freerails.model.scenario.ScenarioWorldInitializer;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.move.ClientMove;
import freerails.move.Move;
import freerails.move.MoveGenerator;
import freerails.move.MoveReceiver;
import freerails.move.MoveStatus;
import freerails.network.ConnectionToClient;
import freerails.network.LogOnRequest;
import freerails.network.LogOnResponse;
import freerails.network.message.*;
import freerails.server.simulation.GameSimulation;
import freerails.server.storage.PlayerAccount;
import freerails.server.storage.SavedGame;
import freerails.server.storage.SavedGameStore;
import freerails.server.storage.ScenarioSource;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * The game server. It holds the authoritative world of the running game, lets clients log on,
 * executes the moves and commands they send, lets its {@link GameSimulation} advance the game,
 * and sends the changes to the clients. A {@link ServerHost} runs it.
 *
 * <p>Players are identified by their player id, which is their index in the list of registered
 * players and is returned to the client in {@link LogOnResponse#id()}. The accounts and the log-on
 * rules are kept in a {@code PlayerRegistry}, the connections of the logged-on players in
 * {@code ConnectedClients}. All mutable state is guarded by this server's monitor.
 */
public class GameServer {

    private static final TaggedLogger logger = Logger.tag("GameServer");
    private final PlayerRegistry registry = new PlayerRegistry();
    private final ConnectedClients clients = new ConnectedClients();
    private final List<Consumer<List<String>>> connectedPlayersListeners = new CopyOnWriteArrayList<>();
    private final ScenarioSource scenarioSource;
    private final SavedGameStore savedGameStore;
    private final GameSimulation simulation;
    private final MoveReceiver serverMoveReceiver = this::processServerMove;
    // The world of the running game, or null before a game has started.
    private World world;

    /**
     * Creates a server.
     *
     * @param scenarioSource the source used to list and load scenarios
     * @param savedGameStore the store used to list, load, and save games
     * @param simulation the simulation that advances a running game
     */
    public GameServer(ScenarioSource scenarioSource, SavedGameStore savedGameStore, GameSimulation simulation) {
        this.scenarioSource = Objects.requireNonNull(scenarioSource, "scenarioSource");
        this.savedGameStore = Objects.requireNonNull(savedGameStore, "savedGameStore");
        this.simulation = Objects.requireNonNull(simulation, "simulation");
    }

    // ---- Connections and log-on ----

    /**
     * Handles a new client connection: waits for the client's log-on request, then logs the player
     * on and sends the initial state. The server is not locked while it waits, so a client that
     * does not log on cannot hold up the game or other clients; its connection is closed when the
     * log-on fails or times out. The method returns once the log-on is done or has failed.
     *
     * @param connection the client connection to add to the server
     */
    public void addConnection(ConnectionToClient connection) {
        LogOnRequest request;
        try {
            request = connection.awaitLogOnRequest();
        } catch (IOException e) {
            logger.warn("A client did not log on: " + e.getMessage());
            connection.close();
            return;
        }
        admit(connection, request);
    }

    /**
     * Registers a listener that gets the usernames of the logged-on players whenever they change.
     * The listener is called while the server's lock is held.
     *
     * @param listener the listener, which gets the usernames ordered by player id
     */
    public void addConnectedPlayersListener(Consumer<List<String>> listener) {
        connectedPlayersListeners.add(Objects.requireNonNull(listener, "listener"));
    }

    /**
     * Returns the usernames of the players who are currently logged on.
     *
     * @return the logged-on player usernames, ordered by player id
     */
    public synchronized List<String> getConnectedPlayerNames() {
        return registry.loggedOnNames();
    }

    /**
     * Returns the usernames of all players registered for the current game,
     * whether or not they are currently logged on.
     *
     * @return the player usernames, ordered by player id
     */
    synchronized List<String> getPlayerNames() {
        return registry.names();
    }

    /**
     * Returns the number of currently open client connections.
     *
     * @return the number of open connections
     */
    synchronized int getNumberOpenConnections() {
        return clients.countOpen();
    }

    /**
     * Authenticates a log-on request and, on success, marks the player as logged on. A player who
     * is not registered yet gets an account, unless a game is in progress. The player has no
     * connection until {@link #addConnection} adds one.
     *
     * @param request the log-on request to authenticate
     * @return the login response
     */
    synchronized LogOnResponse logOn(LogOnRequest request) {
        PlayerRegistry.LogOnResult result = registry.logOn(
                new PlayerAccount(request.username(), request.password()), !isGameStarted());
        return result.success() ? LogOnResponse.success(result.id()) : LogOnResponse.failure(result.refusal());
    }

    /**
     * Logs off the player with the specified id, closes their connection, and tells the remaining
     * clients and the listeners who is logged on now.
     *
     * @param player the player id
     */
    synchronized void disconnectPlayer(int player) {
        List<String> before = getConnectedPlayerNames();
        ConnectionToClient connection = clients.remove(player);
        boolean wasLoggedOn = registry.logOff(player);
        if (connection == null && !wasLoggedOn) {
            return;
        }

        /*
         * Fix for bug 1047439 Shutting down remote client crashes server We get
         * an IllegalStateException if we try to disconnect a connection that is
         * not open.
         */
        if (connection != null && connection.isOpen()) {
            connection.close();
        }
        announceConnectedPlayers(before);
    }

    /**
     * Logs a player on through a connection, answers the request, and on success sends the
     * initial state to the client and the new player list to all clients.
     *
     * @param connection the client connection
     * @param request the client's log-on request
     */
    private synchronized void admit(ConnectionToClient connection, LogOnRequest request) {
        List<String> before = getConnectedPlayerNames();
        logger.debug("Trying to login player: " + request.username());

        try {
            LogOnResponse response = logOn(request);
            if (response.success()) {
                clients.add(response.id(), connection);
            }
            connection.answerLogOn(response);
            if (response.success()) {
                logger.debug("Login successful");

                // Just send to the new client.
                connection.send(gameListsCommand());

                // A client that joins a game in progress needs its world.
                if (isGameStarted()) {
                    connection.send(new SetWorldCommandToClient(world));
                }

                announceConnectedPlayers(before);
            } else {
                connection.close();
            }
        } catch (IOException e) {
            logger.warn(e, "Could not complete client login.");
            removeConnection(connection);
        } catch (IllegalStateException e) {
            logger.debug("Client disconnected before completing login.", e);
            removeConnection(connection);
        }
    }

    /**
     * Removes the specified connection and logs its player off. A connection
     * that belongs to no player is just closed.
     *
     * @param connection the connection to remove
     */
    private void removeConnection(ConnectionToClient connection) {
        OptionalInt player = clients.playerIdOf(connection);
        if (player.isPresent()) {
            disconnectPlayer(player.getAsInt());
        } else if (connection.isOpen()) {
            connection.close();
        }
    }

    // ---- Games ----

    /**
     * Creates a new game from the specified scenario, with a player for each registered account.
     *
     * @param scenarioName the name of the scenario to load
     */
    public synchronized void newGame(String scenarioName) {
        ScenarioData scenario;
        try {
            scenario = scenarioSource.load(scenarioName);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not load scenario: " + scenarioName, e);
        }
        installWorld(ScenarioWorldInitializer.createWorld(scenario, registry.names()));

        sendToAll(new SetWorldCommandToClient(world));
        logger.info("Started scenario: " + scenarioName);
    }

    /**
     * Loads a saved game. Logged-on players who take part in the saved game,
     * with the same password, keep their connection under their player id in
     * that game; all others are disconnected.
     *
     * @param name the name of the saved game to load
     * @throws IOException if the operation cannot complete because of an input/output error
     */
    public synchronized void loadGame(String name) throws IOException {
        logger.info("load game " + name);
        List<String> before = getConnectedPlayerNames();

        SavedGame savedGame = savedGameStore.load(name);
        Map<Integer, Integer> newIds = registry.replaceAccounts(savedGame.accounts());
        clients.renumber(newIds);

        installWorld(savedGame.world());
        sendToAll(new SetWorldCommandToClient(world));
        announceConnectedPlayers(before);
    }

    /**
     * Saves the running game under the supplied name.
     *
     * @param name the name of the saved game
     * @throws IOException if the game cannot be written
     * @throws IllegalStateException if no game is in progress
     */
    synchronized void saveGame(String name) throws IOException {
        logger.info("save game as " + name);
        if (!isGameStarted()) {
            throw new IllegalStateException("There is no game in progress.");
        }

        savedGameStore.save(name, new SavedGame(world, registry.accounts()));
        sendToAll(gameListsCommand());
    }

    /**
     * Returns the world of the running game. Only the server changes it, through moves, and only
     * while it holds its lock, so a caller on another thread must not keep reading it.
     *
     * @return the world, or null before a game has started
     */
    synchronized UnmodifiableWorld getWorld() {
        return world;
    }

    /**
     * Returns whether a game is in progress. New players may only join before
     * a game starts: {@link #newGame(String)} and {@link #loadGame(String)} fix
     * the player list into the world, so later joiners would have no player.
     *
     * @return true if a game world is installed
     */
    private boolean isGameStarted() {
        return world != null;
    }

    /**
     * Installs the world of a new or loaded game and restarts the simulation's timing.
     *
     * @param newWorld the world
     */
    private void installWorld(World newWorld) {
        world = newWorld;
        simulation.restart();
    }

    // ---- Updates and client messages ----

    /**
     * Advances the running game, then reads and deals with the outstanding messages from each of
     * the connected clients. This method is synchronized to prevent moves being sent out while
     * a client is being logged on.
     */
    public synchronized void update() {
        if (isGameStarted()) {
            simulation.update(world, serverMoveReceiver, this::sendMessageToPlayer);
        }

        // Iterate over a snapshot: commands such as loading a game and failed
        // sends may change the connections while messages are processed.
        for (ConnectionToClient connection : clients.snapshot()) {
            try {
                if (connection.isOpen()) {
                    processMessages(connection);
                } else {
                    IOException readerFailure = connection.getReaderFailure();
                    if (readerFailure != null) {
                        logger.warn(readerFailure, "Client connection closed after a reader failure.");
                    }
                    removeConnection(connection);
                }
            } catch (IOException e) {
                logger.warn(e, "Could not process client connection.");
            }
        }
    }

    /**
     * Applies a move made by the simulation to the world and sends it to all clients.
     *
     * @param move the move made by the simulation
     */
    private void processServerMove(Move move) {
        MoveStatus status = move.applicable(world);

        if (status.isSuccess()) {
            move.apply(world);
            sendToAll(new MoveToClient(move));
        } else {
            logger.warn(status.getMessage());
        }
    }

    /**
     * Reads and executes the outstanding commands and moves from one client.
     *
     * @param connection the client connection
     * @throws IOException if a reply cannot be sent
     */
    private void processMessages(ConnectionToClient connection) throws IOException {
        for (MessageToServer message : connection.receivedMessages()) {
            handle(connection, message);
        }
    }

    /**
     * Handles one message from a client. Moves and move generators are answered with their
     * status, in the order they arrived.
     *
     * @param connection the client connection the message arrived on
     * @param message the message
     * @throws IOException if a reply cannot be sent
     */
    private void handle(ConnectionToClient connection, MessageToServer message) throws IOException {
        switch (message) {
            case MoveToServer(Move move) -> connection.send(MoveReplyToClient.forMove(
                    applyClientMove(connection, sender -> ClientMove.withPlayer(move, sender))));
            case MoveGeneratorToServer(MoveGenerator generator) -> connection.send(MoveReplyToClient.forGenerator(
                    applyClientMove(connection, sender -> generator.withPlayer(sender).generate(world))));
            case CommandToServer command -> executeCommand(connection, command);
        }
    }

    /**
     * Returns the player of the supplied connection in the current game world.
     *
     * @param connection a client connection
     * @return the player logged on through the connection
     * @throws IllegalArgumentException if no player of the current game is logged on through it
     */
    private Player senderOf(ConnectionToClient connection) {
        if (!isGameStarted()) {
            throw new IllegalArgumentException("There is no game in progress.");
        }
        int playerId = clients.playerIdOf(connection)
                .orElseThrow(() -> new IllegalArgumentException("The connection has no logged-on player."));
        return world.getPlayer(world.getPlayerIndex(playerId));
    }

    /**
     * Checks a move of a client and, if it is applicable, applies it and sends it to all other
     * clients. The sender does not get the move back; it already pre-committed it.
     *
     * @param connection the client connection the move arrived on
     * @param moveForSender creates the move for the player of the connection
     * @return the status of the move
     */
    private MoveStatus applyClientMove(ConnectionToClient connection, Function<Player, Move> moveForSender) {
        Move move;
        MoveStatus status;
        try {
            // Never trust the player identity in a client's message: act for the
            // player of the connection it arrived on.
            move = moveForSender.apply(senderOf(connection));
            status = move.applicable(world);
        } catch (RuntimeException e) {
            // Anything a client sends that the server cannot generate or check is refused,
            // rather than ending the server update.
            logger.warn("Rejected a move from a client: " + e.getMessage());
            return MoveStatus.fail(e.getMessage() == null ? "The move was rejected." : e.getMessage());
        }
        if (status.isSuccess()) {
            move.apply(world);
            sendToAllExcept(connection, new MoveToClient(move));
        }
        return status;
    }

    /**
     * Executes a command of a client. A command that fails does not end the server update; the
     * failure is logged and shown to the player who sent the command.
     *
     * @param connection the client connection the command arrived on
     * @param command the command
     * @throws IOException if the failure cannot be sent to the client
     */
    private void executeCommand(ConnectionToClient connection, CommandToServer command) throws IOException {
        logger.debug(command.toString());
        try {
            switch (command) {
                case LoadGameCommandToServer(String name) -> loadGame(name);
                case SaveGameCommandToServer(String name) -> saveGame(name);
                case NewGameCommandToServer(String scenarioName) -> newGame(scenarioName);
                case RefreshGameListsCommandToServer() -> sendToAll(gameListsCommand());
                case RequestWorldCommandToServer() -> sendWorldTo(connection);
            }
        } catch (IOException | RuntimeException e) {
            logger.warn(e, "Could not execute a command from a client: " + command);
            connection.send(new ShowMessageCommandToClient(commandFailure(command, e)));
        }
    }

    /**
     * Returns the text that tells a player why their command failed.
     *
     * @param command the command that failed
     * @param failure the reason it failed
     * @return the message for the player
     */
    private static String commandFailure(CommandToServer command, Exception failure) {
        String action = switch (command) {
            case LoadGameCommandToServer load -> "Could not load the game " + load.name();
            case SaveGameCommandToServer save -> "Could not save the game as " + save.name();
            case NewGameCommandToServer newGame -> "Could not start the scenario " + newGame.scenarioName();
            default -> "The server could not carry out the request";
        };
        String reason = failure.getMessage();
        return reason == null || reason.isBlank() ? action + '.' : action + ": " + reason;
    }

    // ---- Sending ----

    /**
     * Sends the world of the game in progress to one client, which asked for it because its own
     * may differ. The messages this client sent earlier are already handled, so the world includes
     * their effects.
     *
     * @param connection the client connection
     * @throws IOException if the world cannot be sent
     */
    private void sendWorldTo(ConnectionToClient connection) throws IOException {
        if (isGameStarted()) {
            connection.send(new ResyncWorldCommandToClient(world));
        } else {
            logger.debug("Ignored a world request before a game has started.");
        }
    }

    /**
     * Returns a command with the current scenario and saved-game lists.
     *
     * @return the command
     */
    private SetGameListsCommandToClient gameListsCommand() {
        return new SetGameListsCommandToClient(scenarioSource.names(), savedGameStore.names());
    }

    /**
     * Tells all clients who is logged on, and the listeners too if that changed.
     *
     * @param before the usernames of the logged-on players before the change
     */
    private void announceConnectedPlayers(List<String> before) {
        sendToAll(new SetConnectedPlayersCommandToClient(getConnectedPlayerNames()));
        // Sending may have disconnected clients whose connection failed.
        List<String> after = getConnectedPlayerNames();
        if (!after.equals(before)) {
            for (Consumer<List<String>> listener : connectedPlayersListeners) {
                listener.accept(after);
            }
        }
    }

    /**
     * Sends a message to all clients. Clients whose connection fails are disconnected.
     *
     * @param message the message
     */
    private void sendToAll(MessageToClient message) {
        sendToAllExcept(null, message);
    }

    /**
     * Sends a message to all clients except one. Clients whose connection fails are disconnected
     * after the message has been sent to the others.
     *
     * @param except the connection not to send to, or null to send to all
     * @param message the message
     */
    private void sendToAllExcept(ConnectionToClient except, MessageToClient message) {
        for (int player : clients.sendToAll(message, except)) {
            disconnectPlayer(player);
        }
    }

    /**
     * Shows a message to one player, if the player is logged on; otherwise the message is dropped.
     * A player whose connection fails is disconnected.
     *
     * @param player the player the message is for
     * @param message the text to show
     */
    private void sendMessageToPlayer(Player player, String message) {
        if (!clients.sendTo(player.getId(), new ShowMessageCommandToClient(message))) {
            disconnectPlayer(player.getId());
        }
    }
}
