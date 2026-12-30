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
import freerails.model.scenario.PlayerSetup;
import freerails.model.scenario.ScenarioWorldInitializer;
import freerails.model.simulation.Speed;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.move.ClientMove;
import freerails.move.Move;
import freerails.move.MoveGenerator;
import freerails.move.MoveReceiver;
import freerails.move.MoveStatus;
import freerails.move.game.ChangeGameSpeedMove;
import freerails.move.game.RenamePlayerMove;
import freerails.network.ConnectionToClient;
import freerails.network.LogOnRequest;
import freerails.network.LogOnResponse;
import freerails.network.NetworkLimits;
import freerails.network.message.*;
import freerails.server.simulation.GameSimulation;
import freerails.server.storage.GameData;
import freerails.server.storage.GameEntry;
import freerails.server.storage.GameStore;
import freerails.util.net.Received;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * The game server. It holds the authoritative world of the running game, lets clients log on,
 * executes the moves and commands they send, lets its {@link GameSimulation} advance the game,
 * and sends the changes to the clients. A {@link ServerHost} runs it.
 *
 * <p>A server runs exactly one game at a time. Logging on enters the server's lobby
 * ({@code Lobby}); a user plays only once they join the game, a second step, and hold a seat,
 * which is a player of the running game. Before a game starts, users join the list of players of
 * the next new game, and the host may add open seats that latecomers take. For a saved game, the
 * host first prepares it, the users take its seats, and then the host loads it. A seat stays
 * reserved for its user when the connection is lost, until the user leaves it or the host
 * releases it. Users without a seat stay logged on but get nothing of the game. Only the host may
 * start, load, and save games, release seats, change the game speed, and see the statistics. The
 * connections of the logged-on users are kept in {@code ConnectedClients}. All mutable state is
 * guarded by this server's monitor.
 */
public class GameServer {

    /** Shown to a user who logs on while a game runs in which they have no seat. */
    static final String NO_SEAT = "A game is running in which you have no seat. Join it when a seat is open, "
            + "or wait for the host to start the next one.";

    private static final TaggedLogger logger = Logger.tag("GameServer");
    private final Lobby lobby = new Lobby();
    private final ConnectedClients clients = new ConnectedClients();
    private final List<Consumer<List<String>>> connectedPlayersListeners = new CopyOnWriteArrayList<>();
    private final GameStore gameStore;
    private final GameSimulation simulation;
    private final MoveReceiver serverMoveReceiver = this::processServerMove;
    private final ServerLoad load = new ServerLoad();
    private final long startedAtMillis = System.currentTimeMillis();
    // What the owner of the server does when the host asks it to shut down, or null if it may not.
    private volatile Runnable shutdownHandler;
    private boolean closed;
    // The world of the running game, or null before a game has started.
    private World world;
    // The saved game the host prepared, or null; its seats are in the lobby.
    private PreparedGame prepared;

    /**
     * Creates a server without a host, which only the methods of this class can start games on.
     *
     * @param gameStore the store used to list, load, and save scenarios and games
     * @param simulation the simulation that advances a running game
     */
    public GameServer(GameStore gameStore, GameSimulation simulation) {
        this(gameStore, simulation, null);
    }

    /**
     * Creates a server. The host is part of the server's configuration, the same for a server
     * on this machine and one elsewhere: the user who logs on with its host token may start, load,
     * and save games through the protocol, and holds the first seat.
     *
     * @param gameStore the store used to list, load, and save scenarios and games
     * @param simulation the simulation that advances a running game
     * @param hostToken the secret that makes a user the host, or {@code null} for no host
     */
    public GameServer(GameStore gameStore, GameSimulation simulation,
                      String hostToken) {
        this.gameStore = Objects.requireNonNull(gameStore, "gameStore");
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
        return lobby.logOn(request.username(), request.token(), request.hostToken());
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
     * who is logged on now. A seat the user held stays reserved for them.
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
        announceConnectedPlayers(before);
        sendToAll(lobby.seats());
    }

    /**
     * Logs a user on through a connection, answers the request, and on success sends the lobby's
     * state to the client, the world if the user holds a seat of the running game, and the new
     * user list to all clients. A user who presents a token the server knows replaces the
     * connection they still had, which may be dead without the server having noticed.
     *
     * @param connection the client connection
     * @param request the client's log-on request
     */
    private synchronized void admit(ConnectionToClient connection, LogOnRequest request) {
        if (closed) {
            connection.close();
            return;
        }
        List<String> before = getConnectedPlayerNames();
        logger.debug("Trying to log on a user.");

        try {
            if (request.protocolVersion() != NetworkLimits.PROTOCOL_VERSION) {
                refuseVersion(connection, request.protocolVersion());
                return;
            }
            Lobby.LogOnResult result = lobby.logOn(request.username(), request.token(), request.hostToken());
            if (!result.success()) {
                connection.answerLogOn(LogOnResponse.failure(result.refusal()));
                connection.close();
                return;
            }
            int userId = result.userId();
            ConnectionToClient replaced = clients.remove(userId);
            if (replaced != null && replaced.isOpen()) {
                logger.debug("A user logged on again; the old connection is closed.");
                replaced.close();
            }
            clients.add(userId, connection);
            connection.answerLogOn(LogOnResponse.success(lobby.isHost(userId), result.token()));
            logger.debug("Login successful");

            connection.send(new SetNameCommandToClient(lobby.name(userId)));
            connection.send(gameListsCommand());
            connection.send(lobby.seats());
            if (isGameStarted()) {
                OptionalInt seat = lobby.seatOf(userId);
                connection.send(seat.isPresent()
                        ? new SetWorldCommandToClient(world, seat.getAsInt())
                        : new NoSeatCommandToClient(NO_SEAT));
            }
            announceConnectedPlayers(before);
            sendToAll(lobby.seats());
        } catch (IOException e) {
            logger.warn(e, "Could not complete client login.");
            removeConnection(connection);
        } catch (IllegalStateException e) {
            logger.debug("Client disconnected before completing login.", e);
            removeConnection(connection);
        }
    }

    /**
     * Refuses a client that uses another version of the protocol. A client that knows versions
     * compares them itself and shows a text of its own; this one is for older clients.
     *
     * @param connection the client connection, which is closed
     * @param version the client's version of the protocol
     * @throws IOException if the answer cannot be sent
     */
    private static void refuseVersion(ConnectionToClient connection, int version) throws IOException {
        logger.info("Refused a client with version {} of the protocol; this server has version {}.", version,
                NetworkLimits.PROTOCOL_VERSION);
        connection.answerLogOn(LogOnResponse.failure(version < NetworkLimits.PROTOCOL_VERSION
                ? "The server runs a newer version of FreeRails. Update your game."
                : "The server runs an older version of FreeRails. It has to be updated."));
        connection.close();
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

    /**
     * Disconnects all clients. Clients that log on later are disconnected, too. Called by whoever
     * runs the server once it is not updated any more.
     */
    synchronized void close() {
        closed = true;
        for (ConnectionToClient connection : clients.snapshot()) {
            clients.userIdOf(connection).ifPresent(clients::remove);
            try {
                connection.close();
            } catch (IllegalStateException e) {
                logger.warn(e, "Could not close a client connection.");
            }
        }
    }

    // ---- Games ----

    /**
     * Creates a new game from the specified scenario, with a player for each user who joined the
     * game. Each seated user gets the world.
     *
     * @param scenarioName the name of the scenario to load
     */
    public void newGame(String scenarioName) {
        newGame(scenarioName, 0);
    }

    /**
     * Creates a new game like {@link #newGame(String, int, int)}, without adding
     * computer-controlled railroads.
     *
     * @param name the name of the scenario or saved game to start from
     * @param extraSeats the number of open seats that are added
     */
    public void newGame(String name, int extraSeats) {
        newGame(name, extraSeats, 0);
    }

    /**
     * Creates a new game from the specified scenario, with a player for each user who joined the
     * game, in the order they joined, and some open seats that latecomers can take. A new game can
     * also start from the position of a saved game: then the users take over its players, whoever
     * owned them except those of the computer, and players are added only if there are not enough,
     * for the extra seats, and for the computer. Each seated user gets
     * the world; the other users are told that they have no seat.
     *
     * @param name the name of the scenario or saved game to start from
     * @param extraSeats the number of open seats besides those of the users who joined, and of the
     * players of a saved game
     * @param computerRailroads the number of computer-controlled railroads that are added
     */
    public synchronized void newGame(String name, int extraSeats, int computerRailroads) {
        GameData game;
        try {
            game = loadOrPrepared(name);
        } catch (IOException e) {
            throw new UncheckedIOException(e.getMessage(), e);
        }
        World newWorld;
        SeatTable seats;
        if (game.hasState()) {
            newWorld = game.world();
            seats = lobby.positionSeats(name, game.accounts(), extraSeats, computerRailroads);
            Random random = new Random();
            List<String> names = seats.names();
            for (int id = game.accounts().size(); id < names.size(); id++) {
                PlayerSetup.addPlayer(newWorld, new Player(id, names.get(id)), random);
            }
        } else {
            seats = lobby.newGameSeats(extraSeats, computerRailroads);
            newWorld = ScenarioWorldInitializer.createWorld(game.scenario(), seats.names());
        }
        lobby.seatNewGame(seats);
        prepared = null;
        installWorld(newWorld);
        sendToAll(lobby.seats());
        sendWorldToEveryone();
        logger.info("Started a new game from " + name);
    }

    /**
     * Returns the prepared saved game, if it has the specified name, or else loads the game.
     *
     * @param name the name of the scenario or saved game
     * @return the game, whose world the caller may change
     * @throws IOException if the game cannot be read
     */
    private GameData loadOrPrepared(String name) throws IOException {
        return prepared != null && prepared.name().equals(name) ? prepared.game() : gameStore.load(name);
    }

    /**
     * Loads a game that can be continued.
     *
     * @param name the name of the saved game
     * @return the saved game
     * @throws IOException if the game cannot be read or is only a scenario
     */
    private GameData loadSavedGame(String name) throws IOException {
        GameData game = loadOrPrepared(name);
        if (!game.hasState()) {
            throw new IOException("It is a scenario, not a saved game");
        }
        return game;
    }

    /**
     * Prepares a saved game: reads it and sends every client its seats, which the users then
     * take. The users the saved game remembers hold their seats again when they are logged on.
     *
     * @param name the name of the saved game
     * @throws IOException if the saved game cannot be read
     */
    synchronized void prepareLoadGame(String name) throws IOException {
        GameData savedGame = gameStore.load(name);
        if (!savedGame.hasState()) {
            throw new IOException("It is a scenario, not a saved game");
        }
        prepared = new PreparedGame(name, savedGame);
        lobby.prepare(name, savedGame.accounts());
        sendToAll(lobby.seats());
    }

    /**
     * Joins the game: puts the user on the list of players of the next new game, or gives them an
     * open seat. A user who takes a seat of the running game gets its world.
     *
     * @param userId the user id
     * @param playerName the name of the seat to take, or {@code null} for the first open seat
     * @throws IllegalArgumentException if the user cannot take the seat
     */
    synchronized void joinGame(int userId, String playerName) {
        boolean live = lobby.showsRunningGame();
        lobby.join(userId, playerName);
        sendToAll(lobby.seats());
        OptionalInt seat = lobby.seatOf(userId);
        if (live && seat.isPresent() && !clients.sendTo(userId, new SetWorldCommandToClient(world, seat.getAsInt()))) {
            disconnectUser(userId);
        }
    }

    /**
     * Leaves the game: the seat the user holds becomes open at once, and the user is told that
     * they have none.
     *
     * @param userId the user id
     */
    synchronized void leaveGame(int userId) {
        boolean seated = lobby.seatOf(userId).isPresent();
        lobby.leave(userId);
        sendToAll(lobby.seats());
        if (seated && !clients.sendTo(userId, new NoSeatCommandToClient("You left the game."))) {
            disconnectUser(userId);
        }
    }

    /**
     * Makes a seat open again, whoever holds or has reserved it. The user who held it is told that
     * they have no seat now.
     *
     * @param playerName the name of the seat's player
     * @param kick whether the user who held the seat may not take it again
     * @throws IllegalArgumentException if there is no such seat
     */
    synchronized void releaseSeat(String playerName, boolean kick) {
        Lobby.Removal removal = lobby.release(playerName, kick);
        sendToAll(lobby.seats());
        if (removal.running() && removal.user().isPresent()) {
            int userId = removal.user().getAsInt();
            String text = kick ? "The host removed you from the game." : "The host released your seat.";
            if (!clients.sendTo(userId, new NoSeatCommandToClient(text))) {
                disconnectUser(userId);
            }
        }
    }

    /**
     * Changes the name of a user, and of the player whose seat the user holds in the running game.
     *
     * @param userId the user id
     * @param name the new name
     * @throws IllegalArgumentException if the name cannot be used
     */
    synchronized void rename(int userId, String name) {
        List<String> before = getConnectedPlayerNames();
        Lobby.Renamed renamed = lobby.rename(userId, name);
        if (renamed.seat().isPresent()) {
            processServerMove(new RenamePlayerMove(renamed.seat().getAsInt(), renamed.name()));
        }
        if (!clients.sendTo(userId, new SetNameCommandToClient(renamed.name()))) {
            disconnectUser(userId);
        }
        announceConnectedPlayers(before);
        sendToAll(lobby.seats());
    }

    /**
     * Loads a saved game. If the host prepared it, the users who took its seats keep them; the
     * users the saved game remembers hold their seats when they are logged on, and the other
     * seats are open. Users who hold a seat get the world; the others stay logged on without one.
     *
     * @param name the name of the saved game to load
     * @throws IOException if the operation cannot complete because of an input/output error
     */
    public synchronized void loadGame(String name) throws IOException {
        logger.info("load game " + name);
        boolean usePrepared = prepared != null && prepared.name().equals(name);
        GameData game = loadSavedGame(name);
        lobby.seatLoaded(game.accounts(), usePrepared);
        prepared = null;
        installWorld(game.world());
        sendToAll(lobby.seats());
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

        gameStore.save(name, GameData.ofGame(world, lobby.seatAccounts()));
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
     * Installs the world of a new or loaded game and restarts the simulation's timing. The game
     * starts paused, whatever speed a saved game had, so that the players can look around until
     * the host starts the clock.
     *
     * @param newWorld the world
     */
    private void installWorld(World newWorld) {
        newWorld.setSpeed(Speed.PAUSE);
        world = newWorld;
        simulation.restart();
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
        long start = System.nanoTime();
        long behindMillis = 0;
        int messages = 0;
        if (isGameStarted()) {
            simulation.update(world, serverMoveReceiver, this::sendMessageToPlayer);
            behindMillis = simulation.behindMillis();
        }

        // Iterate over a snapshot: commands such as loading a game and failed
        // sends may change the connections while messages are processed.
        for (ConnectionToClient connection : clients.snapshot()) {
            try {
                if (connection.isOpen()) {
                    messages += processMessages(connection);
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

        if (load.updated(messages, start, behindMillis, System.nanoTime())) {
            logger.warn("The server cannot keep up: the game was {} ms behind its schedule.", behindMillis);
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
     * @return how many messages waited
     * @throws IOException if a reply cannot be sent
     */
    private int processMessages(ConnectionToClient connection) throws IOException {
        List<Received<MessageToServer>> waiting = connection.receivedMessages();
        for (Received<MessageToServer> received : waiting) {
            // A command may have disconnected the client.
            if (clients.userIdOf(connection).isEmpty()) {
                break;
            }
            handle(connection, received.message());
            if (!(received.message() instanceof CommandToServer)) {
                long now = System.nanoTime();
                load.moveAnswered(received.ageMillis(now), now);
            }
        }
        return waiting.size();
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
            if (move instanceof ChangeGameSpeedMove && !lobby.isHost(userOf(connection))) {
                return MoveStatus.fail("Only the host may change the game speed.");
            }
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
     * and saving games, releasing seats, and reading the statistics are for the host only.
     *
     * @param connection the client connection the command arrived on
     * @param command the command
     * @throws IOException if the failure cannot be sent to the client
     */
    private void executeCommand(ConnectionToClient connection, CommandToServer command) throws IOException {
        logger.debug("Received " + command.getClass().getSimpleName());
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
                case NewGameCommandToServer(String name, int extraSeats, int computerRailroads) -> {
                    requireHost(userId);
                    newGame(name, extraSeats, computerRailroads);
                }
                case PrepareLoadGameCommandToServer(String name) -> {
                    requireHost(userId);
                    prepareLoadGame(name);
                }
                case JoinGameCommandToServer(String playerName) -> joinGame(userId, playerName);
                case LeaveGameCommandToServer() -> leaveGame(userId);
                case ReleaseSeatCommandToServer(String playerName, boolean kick) -> {
                    requireHost(userId);
                    releaseSeat(playerName, kick);
                }
                case RenameCommandToServer(String name) -> rename(userId, name);
                case RequestServerStatsCommandToServer() -> {
                    requireHost(userId);
                    connection.send(new SetServerStatsCommandToClient(stats()));
                }
                case PingCommandToServer(long sentNanos) -> connection.send(new PongCommandToClient(sentNanos));
                case ShutdownCommandToServer() -> shutDown(userId);
                case RefreshGameListsCommandToServer() -> sendToAll(gameListsCommand());
                case RequestWorldCommandToServer() -> sendWorldTo(connection, userId);
            }
        } catch (IOException | RuntimeException e) {
            logger.warn(e, "Could not execute a command from a client: " + command);
            connection.send(new ShowMessageCommandToClient(commandFailure(command, e)));
        }
    }

    /**
     * Lets the owner of the server say what happens when the host asks it to shut down. The
     * handler only has to signal the owner, which then stops the server; it runs on a thread of the
     * server.
     *
     * @param handler what to do, or null if the server may not be shut down by a client
     */
    public void setShutdownHandler(Runnable handler) {
        this.shutdownHandler = handler;
    }

    /**
     * Shuts the server down on the host's request.
     *
     * @param userId the user who asked
     * @throws IllegalArgumentException if the user is not the host or the server may not be shut down
     */
    private void shutDown(int userId) {
        requireHost(userId);
        Runnable handler = shutdownHandler;
        if (handler == null) {
            throw new IllegalArgumentException("This server cannot be shut down by a client.");
        }
        logger.info("The host asked the server to shut down.");
        sendToAll(new ShowMessageCommandToClient("The server is shutting down."));
        handler.run();
    }

    private void requireHost(int userId) {
        if (!lobby.isHost(userId)) {
            throw new IllegalStateException("Only the host may do that.");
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
            case NewGameCommandToServer newGame -> "Could not start a new game from " + newGame.name();
            case JoinGameCommandToServer join -> join.playerName() == null ? "Could not join the game"
                    : "Could not take the seat of " + join.playerName();
            case ReleaseSeatCommandToServer release -> "Could not free the seat of " + release.playerName();
            case RenameCommandToServer rename -> "Could not change your name to " + rename.name();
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
        List<GameEntry> games = gameStore.list();
        return new SetGameListsCommandToClient(
                games.stream().filter(game -> !game.savedGame()).map(GameEntry::name).toList(),
                games.stream().filter(GameEntry::savedGame).map(GameEntry::name).toList());
    }

    /**
     * Returns the statistics of the server.
     *
     * @return the statistics
     */
    private SetServerStatsCommandToClient.Stats stats() {
        Lobby.Counts counts = lobby.counts();
        Runtime runtime = Runtime.getRuntime();
        return new SetServerStatsCommandToClient.Stats(System.currentTimeMillis() - startedAtMillis,
                lobby.userIds().size(), clients.countOpen(), isGameStarted(), lobby.seatNames().size(),
                counts.held(), counts.reserved(), counts.open(), counts.computer(), counts.waiting(),
                isGameStarted() ? world.getClock().getCurrentTime().ticks() : -1,
                runtime.totalMemory() - runtime.freeMemory(), runtime.maxMemory(),
                load.load(System.nanoTime()));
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
                host.isPresent() ? lobby.name(host.getAsInt()) : null));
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
     * A saved game the host prepared; the seats the users took are in the lobby.
     *
     * @param name the name of the saved game
     * @param game the saved game
     */
    private record PreparedGame(String name, GameData game) {
    }
}
