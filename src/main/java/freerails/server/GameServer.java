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
import freerails.network.message.SetSeatsCommandToClient.Seat;
import freerails.server.simulation.GameSimulation;
import freerails.server.storage.PlayerAccount;
import freerails.server.storage.SavedGame;
import freerails.server.storage.SavedGameStore;
import freerails.server.storage.ScenarioSource;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashMap;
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
 * <p>Logging on enters the server's lobby ({@code Lobby}); a user plays only once they hold a
 * seat, which is a player of the running game. A new game seats every logged-on user. For a saved
 * game, the host first prepares it, the users claim its seats, and then the host loads it. Users
 * without a seat stay logged on but get nothing of the game. Only the host may start, load, and
 * save games. The connections of the logged-on users are kept in {@code ConnectedClients}. All
 * mutable state is guarded by this server's monitor.
 */
public class GameServer {

    /** Shown to a user who logs on while a game runs in which they have no seat. */
    static final String NO_SEAT = "A game is running in which you have no seat. Wait for the host to start the next one.";

    private static final TaggedLogger logger = Logger.tag("GameServer");
    private final Lobby lobby = new Lobby();
    private final ConnectedClients clients = new ConnectedClients();
    private final List<Consumer<List<String>>> connectedPlayersListeners = new CopyOnWriteArrayList<>();
    private final ScenarioSource scenarioSource;
    private final SavedGameStore savedGameStore;
    private final GameSimulation simulation;
    private final MoveReceiver serverMoveReceiver = this::processServerMove;
    // The world of the running game, or null before a game has started.
    private World world;
    // The saved game the host prepared, or null.
    private PreparedGame prepared;

    /**
     * Creates a server without a host, which only the methods of this class can start games on.
     *
     * @param scenarioSource the source used to list and load scenarios
     * @param savedGameStore the store used to list, load, and save games
     * @param simulation the simulation that advances a running game
     */
    public GameServer(ScenarioSource scenarioSource, SavedGameStore savedGameStore, GameSimulation simulation) {
        this(scenarioSource, savedGameStore, simulation, null);
    }

    /**
     * Creates a server. The host is part of the server's configuration, the same for a server
     * on this machine and one elsewhere: the user who logs on with its host token may start, load,
     * and save games through the protocol, and holds the first seat.
     *
     * @param scenarioSource the source used to list and load scenarios
     * @param savedGameStore the store used to list, load, and save games
     * @param simulation the simulation that advances a running game
     * @param hostToken the secret that makes a user the host, or {@code null} for no host
     */
    public GameServer(ScenarioSource scenarioSource, SavedGameStore savedGameStore, GameSimulation simulation,
                      String hostToken) {
        this.scenarioSource = Objects.requireNonNull(scenarioSource, "scenarioSource");
        this.savedGameStore = Objects.requireNonNull(savedGameStore, "savedGameStore");
        this.simulation = Objects.requireNonNull(simulation, "simulation");
        lobby.setHostToken(hostToken);
    }

    // ---- Connections and log-on ----

    /**
     * Handles a new client connection: waits for the client's log-on request, then logs the user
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
     * Registers a listener that gets the usernames of the logged-on users whenever they change.
     * The listener is called while the server's lock is held.
     *
     * @param listener the listener, which gets the usernames in the order the users logged on
     */
    public void addConnectedPlayersListener(Consumer<List<String>> listener) {
        connectedPlayersListeners.add(Objects.requireNonNull(listener, "listener"));
    }

    /**
     * Returns the usernames of the users who are logged on.
     *
     * @return the usernames, in the order the users logged on
     */
    public synchronized List<String> getConnectedPlayerNames() {
        return lobby.userNames();
    }

    /**
     * Returns the usernames of the running game's players, whether or not a user holds their seat.
     *
     * @return the player usernames, ordered by player id
     */
    synchronized List<String> getPlayerNames() {
        return lobby.seatNames();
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
     * Logs a user on without a connection, for tests: the user has no connection until
     * {@link #admit} adds one.
     *
     * @param request the log-on request
     * @return the outcome, with the user id
     */
    synchronized Lobby.LogOnResult logOn(LogOnRequest request) {
        return lobby.logOn(new PlayerAccount(request.username(), request.password()), request.hostToken());
    }

    /**
     * Returns the seat a user holds, for tests.
     *
     * @param userId the user id
     * @return the seat, which is the player id, or empty
     */
    synchronized OptionalInt seatOf(int userId) {
        return lobby.seatOf(userId);
    }

    /**
     * Logs off a user, closes their connection, and tells the remaining clients and the listeners
     * who is logged on now. A seat the user held or claimed becomes free.
     *
     * @param userId the user id
     */
    synchronized void disconnectUser(int userId) {
        List<String> before = getConnectedPlayerNames();
        ConnectionToClient connection = clients.remove(userId);
        boolean wasLoggedOn = lobby.logOff(userId);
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
        if (prepared != null && prepared.claims().values().remove(userId)) {
            sendToAll(seatsCommand());
        }
        announceConnectedPlayers(before);
    }

    /**
     * Logs a user on through a connection, answers the request, and on success sends the lobby's
     * state to the client, the world if the user holds a seat of the running game, and the new
     * user list to all clients.
     *
     * @param connection the client connection
     * @param request the client's log-on request
     */
    private synchronized void admit(ConnectionToClient connection, LogOnRequest request) {
        List<String> before = getConnectedPlayerNames();
        logger.debug("Trying to log on user: " + request.username());

        try {
            Lobby.LogOnResult result = lobby.logOn(new PlayerAccount(request.username(), request.password()),
                    request.hostToken());
            if (!result.success()) {
                connection.answerLogOn(LogOnResponse.failure(result.refusal()));
                connection.close();
                return;
            }
            int userId = result.userId();
            clients.add(userId, connection);
            connection.answerLogOn(LogOnResponse.success(lobby.isHost(userId)));
            logger.debug("Login successful");

            connection.send(gameListsCommand());
            if (prepared != null) {
                connection.send(seatsCommand());
            }
            if (isGameStarted()) {
                OptionalInt seat = lobby.seatOf(userId);
                connection.send(seat.isPresent()
                        ? new SetWorldCommandToClient(world, seat.getAsInt())
                        : new NoSeatCommandToClient(NO_SEAT));
            }
            announceConnectedPlayers(before);
        } catch (IOException e) {
            logger.warn(e, "Could not complete client login.");
            removeConnection(connection);
        } catch (IllegalStateException e) {
            logger.debug("Client disconnected before completing login.", e);
            removeConnection(connection);
        }
    }

    /**
     * Removes the specified connection and logs its user off. A connection that belongs to no user
     * is just closed.
     *
     * @param connection the connection to remove
     */
    private void removeConnection(ConnectionToClient connection) {
        OptionalInt user = clients.userIdOf(connection);
        if (user.isPresent()) {
            disconnectUser(user.getAsInt());
        } else if (connection.isOpen()) {
            connection.close();
        }
    }

    // ---- Games ----

    /**
     * Creates a new game from the specified scenario, with a player for each logged-on user: the
     * host first, then the others in the order they logged on. Each user gets the world.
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
        List<String> players = lobby.seatEveryone();
        installWorld(ScenarioWorldInitializer.createWorld(scenario, players));
        dropPreparedGame();
        sendWorldToEveryone();
        logger.info("Started scenario: " + scenarioName);
    }

    /**
     * Prepares a saved game: reads it, gives the host its first seat, and sends every client its
     * seats, which the users then claim.
     *
     * @param name the name of the saved game
     * @throws IOException if the saved game cannot be read
     */
    synchronized void prepareLoadGame(String name) throws IOException {
        SavedGame savedGame = savedGameStore.load(name);
        Map<Integer, Integer> claims = new HashMap<>();
        lobby.host().ifPresent(host -> claims.put(0, host));
        prepared = new PreparedGame(name, savedGame, claims);
        sendToAll(seatsCommand());
    }

    /**
     * Claims a seat of the prepared saved game for a user, who gives up the seat claimed before.
     *
     * @param userId the user id
     * @param playerName the name of the player in the saved game
     * @throws IllegalStateException if no saved game is prepared
     * @throws IllegalArgumentException if the seat cannot be claimed
     */
    synchronized void claimSeat(int userId, String playerName) {
        if (prepared == null) {
            throw new IllegalStateException("The host has not chosen a saved game.");
        }
        List<PlayerAccount> accounts = prepared.game().accounts();
        int seat = -1;
        for (int i = 0; i < accounts.size(); i++) {
            if (accounts.get(i).username().equalsIgnoreCase(playerName)) {
                seat = i;
            }
        }
        if (seat < 0) {
            throw new IllegalArgumentException("The saved game has no player " + playerName + '.');
        }
        if (lobby.isHost(userId)) {
            throw new IllegalArgumentException("The host plays the first player.");
        }
        Integer holder = prepared.claims().get(seat);
        if (holder != null && holder != userId) {
            throw new IllegalArgumentException(playerName + " is taken by "
                    + lobby.user(holder).username() + '.');
        }
        if (!accounts.get(seat).password().equals(lobby.user(userId).password())) {
            throw new IllegalArgumentException("Your password does not match the one of " + playerName + '.');
        }
        prepared.claims().values().remove(userId);
        prepared.claims().put(seat, userId);
        sendToAll(seatsCommand());
    }

    /**
     * Loads a saved game. If the host prepared it, the users who claimed its seats get them; then
     * each logged-on user without a seat takes the seat of the same name, if the password matches.
     * Users who get a seat get the world; the others stay logged on without one.
     *
     * @param name the name of the saved game to load
     * @throws IOException if the operation cannot complete because of an input/output error
     */
    public synchronized void loadGame(String name) throws IOException {
        logger.info("load game " + name);
        PreparedGame game = prepared != null && prepared.name().equals(name)
                ? prepared : new PreparedGame(name, savedGameStore.load(name), Map.of());
        lobby.seatLoaded(game.game().accounts(), game.claims());
        installWorld(game.game().world());
        dropPreparedGame();
        sendWorldToEveryone();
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

        savedGameStore.save(name, new SavedGame(world, lobby.seats()));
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
     * Returns whether a game is in progress.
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

    /**
     * Forgets the prepared saved game and tells the clients, if one was prepared.
     */
    private void dropPreparedGame() {
        if (prepared != null) {
            prepared = null;
            sendToAll(SetSeatsCommandToClient.none());
        }
    }

    /**
     * Sends the world of the new game to each user who holds a seat, with their player id, and
     * tells the others that they have none.
     */
    private void sendWorldToEveryone() {
        List<Integer> failed = new ArrayList<>();
        for (int userId : lobby.userIds()) {
            OptionalInt seat = lobby.seatOf(userId);
            MessageToClient message = seat.isPresent()
                    ? new SetWorldCommandToClient(world, seat.getAsInt())
                    : new NoSeatCommandToClient(NO_SEAT);
            if (!clients.sendTo(userId, message)) {
                failed.add(userId);
            }
        }
        failed.forEach(this::disconnectUser);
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
     * Applies a move made by the simulation to the world and sends it to the seated users.
     *
     * @param move the move made by the simulation
     */
    private void processServerMove(Move move) {
        MoveStatus status = move.applicable(world);

        if (status.isSuccess()) {
            move.apply(world);
            sendToSeatedExcept(null, new MoveToClient(move));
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
            // A command may have disconnected the client.
            if (clients.userIdOf(connection).isEmpty()) {
                return;
            }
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
     * Returns the user of a connection.
     *
     * @param connection a client connection
     * @return the user id
     * @throws IllegalArgumentException if no user is logged on through it
     */
    private int userOf(ConnectionToClient connection) {
        return clients.userIdOf(connection)
                .orElseThrow(() -> new IllegalArgumentException("The connection has no logged-on user."));
    }

    /**
     * Returns the player of the supplied connection in the current game world.
     *
     * @param connection a client connection
     * @return the player whose seat the user of the connection holds
     * @throws IllegalArgumentException if the user of the connection holds no seat
     */
    private Player senderOf(ConnectionToClient connection) {
        if (!isGameStarted()) {
            throw new IllegalArgumentException("There is no game in progress.");
        }
        int playerId = lobby.seatOf(userOf(connection))
                .orElseThrow(() -> new IllegalArgumentException("You have no seat in the running game."));
        return world.getPlayer(world.getPlayerIndex(playerId));
    }

    /**
     * Checks a move of a client and, if it is applicable, applies it and sends it to all other
     * seated clients. The sender does not get the move back; it already pre-committed it.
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
            sendToSeatedExcept(connection, new MoveToClient(move));
        }
        return status;
    }

    /**
     * Executes a command of a client. A command that fails does not end the server update; the
     * failure is logged and shown to the user who sent the command. Starting, preparing, loading,
     * and saving games is for the host only.
     *
     * @param connection the client connection the command arrived on
     * @param command the command
     * @throws IOException if the failure cannot be sent to the client
     */
    private void executeCommand(ConnectionToClient connection, CommandToServer command) throws IOException {
        logger.debug(command.toString());
        try {
            int userId = userOf(connection);
            switch (command) {
                case LoadGameCommandToServer(String name) -> {
                    requireHost(userId);
                    loadGame(name);
                }
                case SaveGameCommandToServer(String name) -> {
                    requireHost(userId);
                    saveGame(name);
                }
                case NewGameCommandToServer(String scenarioName) -> {
                    requireHost(userId);
                    newGame(scenarioName);
                }
                case PrepareLoadGameCommandToServer(String name) -> {
                    requireHost(userId);
                    prepareLoadGame(name);
                }
                case ClaimSeatCommandToServer(String playerName) -> claimSeat(userId, playerName);
                case RefreshGameListsCommandToServer() -> sendToAll(gameListsCommand());
                case RequestWorldCommandToServer() -> sendWorldTo(connection, userId);
            }
        } catch (IOException | RuntimeException e) {
            logger.warn(e, "Could not execute a command from a client: " + command);
            connection.send(new ShowMessageCommandToClient(commandFailure(command, e)));
        }
    }

    /**
     * Checks that a user is the host.
     *
     * @param userId the user id
     * @throws IllegalStateException if the user is not the host
     */
    private void requireHost(int userId) {
        if (!lobby.isHost(userId)) {
            throw new IllegalStateException("Only the host may start, load, or save games.");
        }
    }

    /**
     * Returns the text that tells a user why their command failed.
     *
     * @param command the command that failed
     * @param failure the reason it failed
     * @return the message for the user
     */
    private static String commandFailure(CommandToServer command, Exception failure) {
        String action = switch (command) {
            case LoadGameCommandToServer load -> "Could not load the game " + load.name();
            case PrepareLoadGameCommandToServer load -> "Could not read the game " + load.name();
            case SaveGameCommandToServer save -> "Could not save the game as " + save.name();
            case NewGameCommandToServer newGame -> "Could not start the scenario " + newGame.scenarioName();
            case ClaimSeatCommandToServer claim -> "Could not take the seat of " + claim.playerName();
            default -> "The server could not carry out the request";
        };
        String reason = failure.getMessage();
        return reason == null || reason.isBlank() ? action + '.' : action + ": " + reason;
    }

    // ---- Sending ----

    /**
     * Sends the world of the game in progress to one client, which asked for it because its own
     * may differ. The messages this client sent earlier are already handled, so the world includes
     * their effects. A user without a seat gets nothing.
     *
     * @param connection the client connection
     * @param userId the user of the connection
     * @throws IOException if the world cannot be sent
     */
    private void sendWorldTo(ConnectionToClient connection, int userId) throws IOException {
        OptionalInt seat = lobby.seatOf(userId);
        if (isGameStarted() && seat.isPresent()) {
            connection.send(new ResyncWorldCommandToClient(world, seat.getAsInt()));
        } else {
            logger.debug("Ignored a world request of a user without a seat.");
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
     * Returns a command with the seats of the prepared saved game and who claimed them.
     *
     * @return the command
     */
    private SetSeatsCommandToClient seatsCommand() {
        if (prepared == null) {
            return SetSeatsCommandToClient.none();
        }
        List<Seat> seats = new ArrayList<>();
        List<PlayerAccount> accounts = prepared.game().accounts();
        for (int i = 0; i < accounts.size(); i++) {
            Integer holder = prepared.claims().get(i);
            seats.add(new Seat(accounts.get(i).username(), holder == null ? null : lobby.user(holder).username()));
        }
        return new SetSeatsCommandToClient(prepared.name(), seats);
    }

    /**
     * Tells all clients who is logged on and who is the host, and the listeners too if the users
     * changed.
     *
     * @param before the usernames of the logged-on users before the change
     */
    private void announceConnectedPlayers(List<String> before) {
        OptionalInt host = lobby.host();
        sendToAll(new SetConnectedPlayersCommandToClient(getConnectedPlayerNames(),
                host.isPresent() ? lobby.user(host.getAsInt()).username() : null));
        // Sending may have disconnected clients whose connection failed.
        List<String> after = getConnectedPlayerNames();
        if (!after.equals(before)) {
            for (Consumer<List<String>> listener : connectedPlayersListeners) {
                listener.accept(after);
            }
        }
    }

    /**
     * Sends a message to all logged-on clients. Clients whose connection fails are disconnected.
     *
     * @param message the message
     */
    private void sendToAll(MessageToClient message) {
        for (int userId : clients.sendToAll(message, null)) {
            disconnectUser(userId);
        }
    }

    /**
     * Sends a message of the game to the clients of the users who hold a seat, except one.
     * Clients whose connection fails are disconnected after the message has been sent to the
     * others.
     *
     * @param except the connection not to send to, or null to send to all
     * @param message the message
     */
    private void sendToSeatedExcept(ConnectionToClient except, MessageToClient message) {
        for (int userId : clients.sendToEach(lobby.seatedUserIds(), message, except)) {
            disconnectUser(userId);
        }
    }

    /**
     * Shows a message to the user who holds a player's seat; without one, the message is dropped.
     * A user whose connection fails is disconnected.
     *
     * @param player the player the message is for
     * @param message the text to show
     */
    private void sendMessageToPlayer(Player player, String message) {
        OptionalInt userId = lobby.holderOf(player.getId());
        if (userId.isPresent() && !clients.sendTo(userId.getAsInt(), new ShowMessageCommandToClient(message))) {
            disconnectUser(userId.getAsInt());
        }
    }

    /**
     * A saved game the host prepared, and the seats claimed so far.
     *
     * @param name the name of the saved game
     * @param game the saved game
     * @param claims the user id that claimed each seat
     */
    private record PreparedGame(String name, SavedGame game, Map<Integer, Integer> claims) {

        /**
         * Keeps a changeable copy of the claims.
         *
         * @param name the name of the saved game
         * @param game the saved game
         * @param claims the user id that claimed each seat
         */
        private PreparedGame {
            claims = new HashMap<>(claims);
        }
    }
}
