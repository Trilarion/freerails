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

import freerails.move.game.AddPlayerMove;
import freerails.move.ClientMove;
import freerails.move.Move;
import freerails.move.MoveReceiver;
import freerails.move.MoveStatus;
import freerails.move.MoveGenerator;
import freerails.model.player.Player;
import freerails.model.scenario.ScenarioData;
import freerails.model.scenario.ScenarioWorldInitializer;
import freerails.model.world.World;
import freerails.network.*;
import freerails.network.message.*;
import freerails.server.persistence.PlayerAccount;
import freerails.server.persistence.SaveGamesManager;
import freerails.server.persistence.SavedGame;
import freerails.server.persistence.ScenarioSource;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.function.Function;

/**
 * When executed by a thread, this class does the following: reads and executes
 * moves and commands received from connected clients; sends moves and commands
 * to connected clients.
 *
 * <p>Players are identified by their player id, which is their index in the
 * list of registered players and is returned to the client in
 * {@link LogOnResponse#id()}. Passwords are only checked in
 * {@link #logon(LogOnRequest)}. All mutable state is guarded by this
 * server's monitor.
 */
public class FreerailsGameServer implements GameServer, Runnable {

    private static final TaggedLogger logger = Logger.tag("FreerailsGameServer");
    /**
     * Used as a property name for property change events.
     */
    public static final String CONNECTED_PLAYERS = "CONNECTED_PLAYERS";
    // Ids of the players who are currently logged on.
    private final SortedSet<Integer> loggedOn = new TreeSet<>();
    // Client connections of logged-on players, keyed by player id.
    private final SortedMap<Integer, ConnectionToClient> connections = new TreeMap<>();
    private final PropertyChangeSupport propertyChangeSupport = new PropertyChangeSupport(this);
    private final SaveGamesManager saveGamesManager;
    private final ScenarioSource scenarioSource;
    private final CountDownLatch status = new CountDownLatch(1);
    // Registered players; the index is the player id.
    private List<PlayerAccount> players = new ArrayList<>();
    private ServerGameModel serverGameModel;
    private final MoveReceiver serverMoveReceiver = this::processServerMove;

    /**
     * Creates a server that uses the supplied scenario source and save-game manager.
     *
     * @param scenarioSource the source used to list and load scenarios
     * @param saveGamesManager the manager used to load and save games
     */
    public FreerailsGameServer(ScenarioSource scenarioSource, SaveGamesManager saveGamesManager) {
        this.scenarioSource = Objects.requireNonNull(scenarioSource, "scenarioSource");
        this.saveGamesManager = Objects.requireNonNull(saveGamesManager, "saveGamesManager");
    }

    /**
     * Handles a new client connection: waits for the client's log-on request, then logs the player
     * on and sends the initial state. The server is not locked while it waits, so a client that
     * does not log on cannot hold up the game or other clients; its connection is closed when the
     * log-on fails or times out.
     *
     * @param connection the client connection to add to the server
     */
    @Override
    public void addConnection(ConnectionToClient connection) {
        LogOnRequest request;
        try {
            request = connection.awaitLogOnRequest();
        } catch (IOException e) {
            logger.warn("A client did not log on: " + e.getMessage());
            connection.close();
            return;
        }
        logOn(connection, request);
    }

    /**
     * Logs a player on through a connection, answers the request, and on success sends the
     * initial state to the client and the new player list to all clients.
     *
     * @param connection the client connection
     * @param request the client's log-on request
     */
    private synchronized void logOn(ConnectionToClient connection, LogOnRequest request) {
        String[] before = getConnectedPlayerNames();
        logger.debug("Trying to login player: " + request.username());

        try {
            LogOnResponse response = logon(request);
            if (response.success()) {
                connections.put(response.id(), connection);
            }
            connection.answerLogOn(response);
            if (response.success()) {
                logger.debug("Login successful");

                // Just send to the new client.
                connection.send(gameListsCommand());

                /*
                 * If there is a game in progress, we need to send the client a
                 * copy of the world object.
                 */
                if (isGameStarted()) {
                    MessageToClient command = new SetWorldCommandToClient(serverGameModel.getWorld());
                    connection.send(command);
                }

                // Send to all clients.
                sendConnectedPlayers();

                propertyChangeSupport.firePropertyChange(CONNECTED_PLAYERS, before, getConnectedPlayerNames());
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
     * Registers a listener for server property changes.
     *
     * @param listener the property-change listener to register
     */
    public void addPropertyChangeListener(PropertyChangeListener listener) {
        propertyChangeSupport.addPropertyChangeListener(listener);
    }

    /**
     * Returns the number of currently open client connections.
     *
     * @return the number of open connections
     */
    @Override
    public synchronized int getNumberOpenConnections() {
        int numberOpenConnections = 0;
        for (ConnectionToClient connection : connections.values()) {
            if (connection.isOpen()) {
                numberOpenConnections++;
            }
        }
        return numberOpenConnections;
    }

    /**
     * Returns the usernames of all players registered for the current game,
     * whether or not they are currently logged on.
     *
     * @return the player usernames, ordered by player id
     */
    public synchronized String[] getPlayerNames() {
        String[] playerNames = new String[players.size()];

        for (int i = 0; i < players.size(); i++) {
            playerNames[i] = players.get(i).username();
        }

        return playerNames;
    }

    /**
     * Returns the usernames of the players who are currently logged on.
     *
     * @return the logged-on player usernames, ordered by player id
     */
    public synchronized String[] getConnectedPlayerNames() {
        return loggedOn.stream()
                .map(id -> players.get(id).username())
                .toArray(String[]::new);
    }

    /**
     * Returns whether a game is in progress. New players may only join before
     * a game starts: {@link #newGame(String)} and {@link #loadGame(String)} fix
     * the player list into the world, so later joiners would have no player.
     *
     * @return true if a game world is installed
     */
    private boolean isGameStarted() {
        return serverGameModel != null && serverGameModel.getWorld() != null;
    }

    /**
     * Returns the id of the registered player with the specified username.
     *
     * @param username the username
     * @return the player id, or -1 if no such player is registered
     */
    private int findPlayerId(String username) {
        for (int i = 0; i < players.size(); i++) {
            if (players.get(i).username().equals(username)) return i;
        }
        return -1;
    }

    /**
     * Loads a saved game. Logged-on players who take part in the saved game
     * keep their connection under their player id in that game; all others
     * are disconnected.
     *
     * @param saveGameName the name of the saved game to load
     * @throws IOException if the operation cannot complete because of an input/output error
     */
    public synchronized void loadGame(String saveGameName) throws IOException {
        logger.info("load game " + saveGameName);
        String[] before = getConnectedPlayerNames();

        SavedGame savedGame = saveGamesManager.loadGame(saveGameName);
        List<PlayerAccount> newPlayers = new ArrayList<>(savedGame.accounts());

        SortedSet<Integer> newLoggedOn = new TreeSet<>();
        SortedMap<Integer, ConnectionToClient> newConnections = new TreeMap<>();
        for (int oldId : loggedOn) {
            int newId = newPlayers.indexOf(players.get(oldId));
            ConnectionToClient connection = connections.get(oldId);
            if (newId < 0) {
                // Not a participant in the loaded game.
                if (connection != null && connection.isOpen()) {
                    connection.close();
                }
            } else {
                newLoggedOn.add(newId);
                if (connection != null) {
                    newConnections.put(newId, connection);
                }
            }
        }
        loggedOn.clear();
        loggedOn.addAll(newLoggedOn);
        connections.clear();
        connections.putAll(newConnections);
        players = newPlayers;

        serverGameModel.setWorld(savedGame.world());
        sendWorldUpdatedCommand();
        sendConnectedPlayers();
        propertyChangeSupport.firePropertyChange(CONNECTED_PLAYERS, before, getConnectedPlayerNames());
    }

    /**
     * Logs off the player with the specified id and closes their connection.
     *
     * @param player the id of the player to log off
     */
    public synchronized void logoff(int player) {
        disconnectPlayer(player);
    }

    /**
     * Authenticates a log-on request and, on success, marks the player as logged on. A player who
     * is not registered yet gets an account, unless a game is in progress.
     *
     * @param request the log-on request to authenticate
     * @return the login response
     */
    public synchronized LogOnResponse logon(LogOnRequest request) {
        int id = findPlayerId(request.username());

        if (id < 0) {
            if (isGameStarted()) {
                return LogOnResponse.failure("New logins not allowed.");
            }
            players.add(new PlayerAccount(request.username(), request.password()));
            id = players.size() - 1;
        } else {
            if (!players.get(id).password().equals(request.password())) {
                return LogOnResponse.failure("Incorrect password.");
            }
            if (loggedOn.contains(id)) {
                return LogOnResponse.failure("Already logged on.");
            }
        }
        loggedOn.add(id);
        return LogOnResponse.success(id);
    }

    /**
     * Creates a new game from the specified scenario.
     *
     * @param scenarioName the name of the scenario to load
     */
    public synchronized void newGame(String scenarioName) {
        World world;
        try {
            ScenarioData scenario = scenarioSource.loadScenario(scenarioName);
            world = ScenarioWorldInitializer.createWorld(scenario);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not load scenario: " + scenarioName, e);
        }

        // Add players to world.
        for (int i = 0; i < players.size(); i++) {
            String name = players.get(i).username();
            Player player = new Player(i, name);

            // add a new player
            Move addPlayerMove = new AddPlayerMove(player);
            MoveStatus status = addPlayerMove.applicable(world);
            if (!status.isSuccess()) {
                throw new IllegalStateException("Could not add player " + name + ": " + status.getMessage());
            }
            addPlayerMove.apply(world);
        }

        serverGameModel.setWorld(world);

        sendWorldUpdatedCommand();
        logger.info("Started scenario: " + scenarioName);
    }

    /**
     * Logs off the player with the specified id, closes their connection and
     * informs the remaining clients and listeners.
     *
     * @param player the player id
     */
    private void disconnectPlayer(int player) {
        String[] before = getConnectedPlayerNames();
        ConnectionToClient connection = connections.remove(player);
        boolean wasLoggedOn = loggedOn.remove(player);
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

        sendConnectedPlayers();
        propertyChangeSupport.firePropertyChange(CONNECTED_PLAYERS, before, getConnectedPlayerNames());
    }

    /**
     * Performs the run operation.
     */
    @Override
    public void run() {
        status.countDown();
    }

    /**
     * Saves the current server game model under the supplied name.
     *
     * @param saveGameName the name of the saved game to load or save
     * @throws IOException if the game cannot be written
     */
    public synchronized void saveGame(String saveGameName) throws IOException {
        logger.info("save game as " + saveGameName);

        saveGamesManager.saveGame(saveGameName, new SavedGame(serverGameModel.getWorld(), players));
        sendToAll(gameListsCommand());
    }

    /**
     * Performs send to all operation.
     *
     * @param message the message
     */
    private void sendToAll(MessageToClient message) {
        sendToAllExcept(null, message);
    }

    /**
     * Sends the specified message to all connections except the specified one.
     * Connections that fail are removed after the message has been sent to the
     * others.
     */
    private void sendToAllExcept(ConnectionToClient donotSend2, MessageToClient message) {
        List<Integer> failed = new ArrayList<>();

        for (Map.Entry<Integer, ConnectionToClient> entry : connections.entrySet()) {
            ConnectionToClient connection = entry.getValue();

            if (donotSend2 != connection) {
                try {
                    connection.send(message);
                } catch (Exception e) {
                    failed.add(entry.getKey());
                }
            }
        }

        for (int player : failed) {
            disconnectPlayer(player);
        }
    }

    /**
     * Shows a message to one player, if the player is logged on; otherwise the message is dropped.
     * A connection that fails is removed.
     *
     * @param player the player the message is for
     * @param message the text to show
     */
    private void sendMessageToPlayer(Player player, String message) {
        ConnectionToClient connection = connections.get(player.getId());
        if (connection == null) {
            return;
        }
        try {
            connection.send(new ShowMessageCommandToClient(message));
        } catch (Exception e) {
            disconnectPlayer(player.getId());
        }
    }

    /**
     * Sends the list of logged-on players to all clients.
     */
    private void sendConnectedPlayers() {
        sendToAll(new SetConnectedPlayersCommandToClient(List.of(getConnectedPlayerNames())));
    }

    /**
     * Performs the send world updated command operation.
     */
    private void sendWorldUpdatedCommand() {
        // Send the world to the clients.

        MessageToClient command = new SetWorldCommandToClient(serverGameModel.getWorld());

        sendToAll(command);
    }

    /**
     * Installs the server-side model.
     *
     * @param serverGameModel the server-side model to install
     */
    public synchronized void setServerGameModel(ServerGameModel serverGameModel) {
        this.serverGameModel = serverGameModel;
    }

    /**
     * Applies a move generated by the server game model to the world and sends it to all clients.
     *
     * @param move the move generated by the server game model
     */
    private void processServerMove(Move move) {
        MoveStatus status = move.applicable(serverGameModel.getWorld());

        if (status.isSuccess()) {
            move.apply(serverGameModel.getWorld());
            sendToAll(new MoveToClient(move));
        } else {
            logger.warn(status.getMessage());
        }
    }

    /**
     * Updates the game model, then reads and deals with the outstanding
     * messages from each of the connected clients. This method is synchronized
     * to prevent moves being sent out while addConnection(.) is executing.
     */
    public synchronized void update() {
        if (null != serverGameModel) {
            serverGameModel.update(serverMoveReceiver, this::sendMessageToPlayer);
        }

        // Iterate over a snapshot: commands such as loading a game and failed
        // sends may change the connections while messages are processed.
        for (ConnectionToClient connection : List.copyOf(connections.values())) {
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
     * Removes the specified connection and logs its player off. A connection
     * that is not registered is just closed.
     *
     * @param connection the connection to remove
     */
    private void removeConnection(ConnectionToClient connection) {
        for (Map.Entry<Integer, ConnectionToClient> entry : connections.entrySet()) {
            if (entry.getValue() == connection) {
                disconnectPlayer(entry.getKey());
                return;
            }
        }
        if (connection.isOpen()) {
            connection.close();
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
        if (serverGameModel == null) {
            throw new IllegalArgumentException("There is no game in progress.");
        }
        World world = serverGameModel.getWorld();
        for (Map.Entry<Integer, ConnectionToClient> entry : connections.entrySet()) {
            if (entry.getValue() == connection) {
                int playerId = entry.getKey();
                return world.getPlayers().stream()
                        .filter(player -> player.getId() == playerId)
                        .findFirst()
                        .orElseThrow(() -> new IllegalArgumentException("The player does not take part in this game."));
            }
        }
        throw new IllegalArgumentException("The connection has no logged-on player.");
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
                    applyClientMove(connection, sender -> generator.withPlayer(sender).generate(serverGameModel.getWorld()))));
            case CommandToServer command -> executeCommand(connection, command);
        }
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
            status = move.applicable(serverGameModel.getWorld());
        } catch (RuntimeException e) {
            // Anything a client sends that the server cannot generate or check is refused,
            // rather than ending the server update.
            logger.warn("Rejected a move from a client: " + e.getMessage());
            return MoveStatus.fail(e.getMessage() == null ? "The move was rejected." : e.getMessage());
        }
        if (status.isSuccess()) {
            move.apply(serverGameModel.getWorld());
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
                case LoadGameCommandToServer(String filename) -> loadGame(filename);
                case SaveGameCommandToServer(String filename) -> saveGame(filename);
                case NewGameCommandToServer(String scenarioName) -> newGame(scenarioName);
                case RefreshGameListsCommandToServer() -> refreshGameLists();
                case RequestWorldCommandToServer() -> sendWorldTo(connection);
            }
        } catch (IOException | RuntimeException e) {
            logger.warn(e, "Could not execute a command from a client: " + command);
            connection.send(new ShowMessageCommandToClient(commandFailure(command, e)));
        }
    }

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
            connection.send(new ResyncWorldCommandToClient(serverGameModel.getWorld()));
        } else {
            logger.debug("Ignored a world request before a game has started.");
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
            case LoadGameCommandToServer load -> "Could not load the game " + load.filename();
            case SaveGameCommandToServer save -> "Could not save the game as " + save.filename();
            case NewGameCommandToServer newGame -> "Could not start the scenario " + newGame.scenarioName();
            default -> "The server could not carry out the request";
        };
        String reason = failure.getMessage();
        return reason == null || reason.isBlank() ? action + '.' : action + ": " + reason;
    }

    /**
     * Sends the current scenario and saved-game lists to all clients.
     */
    public synchronized void refreshGameLists() {
        sendToAll(gameListsCommand());
    }

    /**
     * Returns a command with the current scenario and saved-game lists.
     *
     * @return the command
     */
    private SetGameListsCommandToClient gameListsCommand() {
        return new SetGameListsCommandToClient(List.of(scenarioSource.getAvailableScenarioNames()),
                List.of(saveGamesManager.getSaveGameNames()));
    }

    /**
     * Returns the status.
     *
     * @return the status
     */
    public CountDownLatch getStatus() {
        return status;
    }
}
