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

import freerails.model.player.Player;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.model.world.WorldMapListener;
import freerails.move.Move;
import freerails.move.MoveGenerator;
import freerails.move.MoveReceiver;
import freerails.move.MoveStatus;
import freerails.move.game.RenamePlayerMove;
import freerails.network.ConnectionToServer;
import freerails.network.LogOnRequest;
import freerails.network.LogOnResponse;
import freerails.network.NetworkLimits;
import freerails.network.message.*;
import freerails.network.message.SetSeatsCommandToClient.Phase;
import freerails.network.message.SetSeatsCommandToClient.Seat;
import freerails.network.message.SetServerStatsCommandToClient.Stats;
import freerails.util.concurrent.Listeners;
import freerails.util.concurrent.Subscription;
import freerails.util.net.Received;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Executor;

/**
 * The client's side of a game on a server ({@code freerails.server.GameServer}): the connection,
 * the local copy of the world with the moves the server has not answered yet, and the local
 * player. It is the {@link GameSession} the services use.
 * <p>
 * Logging on enters the server's lobby, with a token the server gives and the session presents at
 * every later log-on; the session plays once the user has joined the game and the server sends a
 * world, with the id of the local player in it. The session tells its {@link SessionListener}s what happens,
 * including who is logged on and the seats of a saved game the host prepared. It resolves the
 * local player by that id in every world the server sends, and decides whether a resynchronized
 * world of the same game replaces the current one in place or counts as a new game.
 * <p>
 * Except {@link #getPlayerName()} and {@link #subscribe}, the session is confined to the
 * {@link freerails.client.concurrent.GameThread}: the game loop updates it there, and every other caller goes through the game
 * executor. The listeners are called there too.
 */
public final class ClientSession implements GameSession {

    private static final TaggedLogger logger = Logger.tag("ClientSession");
    private volatile String playerName;
    private volatile String token;
    private final MoveDispatcher moveDispatcher = new MoveDispatcher();
    private final Listeners<SessionListener> listeners = new Listeners<>();
    private ConnectionToServer connectionToServer;
    private SessionLoadMeter loadMeter = new SessionLoadMeter();
    private World world;
    private ReplaceableWorld worldView;
    private Player player;
    private boolean host;
    private MovePrecommitter movePrecommitter;
    private boolean connectionLost;
    private boolean worldRequested;

    /**
     * Creates a session for a player.
     *
     * @param playerName the local player's name, which identifies the player in every world
     */
    public ClientSession(String playerName) {
        this.playerName = Objects.requireNonNull(playerName, "playerName");
    }

    /**
     * Returns the name the server knows the local user by. It is the name the session was created
     * with until the server says otherwise, after a log-on with a known token or a rename.
     *
     * @return the player name
     */
    public String getPlayerName() {
        return playerName;
    }

    /**
     * Subscribes a listener to what happens to this session.
     *
     * @param listener the listener
     * @param executor the executor on which the listener is called
     * @return the subscription
     */
    public Subscription subscribe(SessionListener listener, Executor executor) {
        return listeners.subscribe(listener, executor);
    }

    /**
     * Connects this session to a server and logs on as an ordinary, new user.
     *
     * @param address the server's host name or address
     * @return the server's answer, or a failure that says why the log-on did not happen
     * @see #connect(String, int, String, String)
     */
    public LogOnResponse connect(String address, int port) {
        return connect(address, port, null, null);
    }

    /**
     * Connects this session to a server and logs on as an ordinary user with a token.
     *
     * @param address the server's host name or address
     * @param port the server's port
     * @param token the token the server gave the user before, or {@code null} for a new user
     * @return the server's answer, or a failure that says why the log-on did not happen
     * @see #connect(String, int, String, String)
     */
    public LogOnResponse connect(String address, int port, String token) {
        return connect(address, port, token, null);
    }

    /**
     * Connects this session to a server and logs on with the player name. A server that does
     * not answer the log-on within {@link NetworkLimits#LOG_ON_TIMEOUT} counts as a failed
     * log-on. A server that does not know the token, such as one that started anew, keeps it as
     * the token of a new user.
     *
     * @param address the server's host name or address
     * @param port the server's port
     * @param userToken the token the server gave the user before, or {@code null} or blank for a
     *                  new user
     * @param hostToken the server's host token, which makes the user the host, or {@code null}
     *                  or blank for none
     * @return the server's answer, whose token the caller keeps for this server; or a failure that
     *         says why the log-on did not happen
     */
    public LogOnResponse connect(String address, int port, String userToken, String hostToken) {
        logger.debug("Connect to remote server.  " + address + ':' + port);
        String presented = userToken == null || userToken.isBlank() ? null : userToken.strip();
        String hostPresented = hostToken == null || hostToken.isBlank() ? null : hostToken.strip();
        return logOn(address, port, presented, hostPresented);
    }

    /**
     * Opens a connection and logs on over it.
     *
     * @param address the server's host name or address
     * @param port the server's port
     * @param userToken the user's token, or {@code null}
     * @param hostToken the host token, or {@code null}
     * @return the server's answer
     */
    private LogOnResponse logOn(String address, int port, String userToken, String hostToken) {
        try {
            connectionToServer = ConnectionToServer.connect(new InetSocketAddress(address, port));
            connectionLost = false;
            loadMeter = new SessionLoadMeter();
        } catch (IOException e) {
            return LogOnResponse.failure(reason(e, "Could not connect to the server."));
        }

        try {
            LogOnResponse response = connectionToServer.logOn(new LogOnRequest(playerName, userToken, hostToken));
            host = response.success() && response.host();
            token = response.success() ? response.token() : null;
            return response;
        } catch (IOException | RuntimeException e) {
            connectionToServer.close();
            return LogOnResponse.failure(reason(e, "Could not log on to the server."));
        }
    }

    /**
     * Returns the token the server gave the local user at the last successful log-on.
     *
     * @return the token, or {@code null} before a successful log-on
     */
    public String getToken() {
        return token;
    }

    /**
     * Returns whether the local user is the host, who alone may start, load, and save games.
     *
     * @return whether the server said so when the user logged on
     */
    @Override
    public boolean isHost() {
        return host;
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
     * Disconnects the session from the server.
     */
    public void disconnect() {
        if (connectionToServer != null) {
            connectionToServer.close();
        }
    }

    /**
     * Reads and deals with all outstanding messages from the server, and asks for the server's
     * world when the local one may be out of sync.
     *
     * @return {@code false} once the connection to the server is lost, {@code true} otherwise
     * @throws IllegalStateException if the server sends a world without the local player
     */
    public boolean update() {
        if (connectionLost) {
            return false;
        }
        List<Received<MessageToClient>> messages = connectionToServer.receivedMessages();
        loadMeter.received(messages.size(), System.nanoTime());
        for (Received<MessageToClient> received : messages) {
            processMessage(received.message());
            long now = System.nanoTime();
            loadMeter.applied(received.ageMillis(now), now);
        }

        IOException readerFailure = connectionToServer.getReaderFailure();
        if (readerFailure != null) {
            logger.warn(readerFailure, "Connection to server closed after a reader failure.");
            loseConnection(readerFailure);
            return false;
        }
        try {
            requestWorldIfOutOfSync();
        } catch (IOException e) {
            logger.error(e, "Could not update client from server.");
            loseConnection(e);
            return false;
        }
        return true;
    }

    /**
     * Returns how well the client keeps up with the server, and pings the server now and then to
     * measure the round trip. Only somebody who shows the load should ask, so that nobody else pings.
     *
     * @return the load of the last seconds
     */
    public SessionLoad measureLoad() {
        long now = System.nanoTime();
        if (connectionToServer != null && !connectionLost && connectionToServer.isOpen() && loadMeter.pingDue(now)) {
            try {
                connectionToServer.send(new PingCommandToServer(now));
            } catch (IOException | IllegalStateException e) {
                // The next update notices the lost connection and tells the listeners.
                logger.debug(e, "Could not ping the server.");
            }
        }
        return loadMeter.load(now);
    }

    /**
     * Marks the connection as lost and tells the listeners once.
     *
     * @param cause what went wrong
     */
    private void loseConnection(IOException cause) {
        connectionLost = true;
        listeners.fire(listener -> listener.connectionLost(cause));
    }

    /**
     * Asks the server for its world when the local world may no longer match it, once until the
     * world arrives.
     *
     * @throws IOException if the request cannot be sent
     */
    void requestWorldIfOutOfSync() throws IOException {
        if (movePrecommitter != null && movePrecommitter.isOutOfSync() && !worldRequested) {
            logger.info("The local world is out of sync with the server's; requesting the server's world.");
            connectionToServer.send(new RequestWorldCommandToServer());
            worldRequested = true;
        }
    }

    /**
     * Handles one message received from the server. Called by {@link #update()}.
     *
     * @param message the message
     * @throws IllegalStateException if the server sends a world without the local player
     */
    public void processMessage(MessageToClient message) {
        switch (message) {
            case MoveToClient(Move move) -> {
                movePrecommitter.fromServer(move);
                moveDispatcher.process(move);
                if (move instanceof RenamePlayerMove(int renamedId, String ignored)) {
                    refreshPlayer(renamedId);
                }
            }
            case MoveReplyToClient reply -> movePrecommitter.fromServer(reply);
            case CommandToClient command -> {
                logger.debug(command.toString());
                switch (command) {
                    case SetWorldCommandToClient(World newWorld, int playerId) ->
                            installWorld(newWorld, playerId, false);
                    case ResyncWorldCommandToClient(World serverWorld, int playerId) ->
                            installWorld(serverWorld, playerId, true);
                    case SetGameListsCommandToClient(List<String> scenarios, List<String> savedGames) ->
                            setGameLists(scenarios, savedGames);
                    case SetConnectedPlayersCommandToClient(List<String> playerNames, String hostName) ->
                            setConnectedPlayers(playerNames, hostName);
                    case SetSeatsCommandToClient(Phase phase, String savedGame, List<Seat> seats) ->
                            listeners.fire(listener -> listener.seatsChanged(phase, savedGame, seats));
                    case NoSeatCommandToClient(String text) ->
                            listeners.fire(listener -> listener.seatLost(text));
                    case SetNameCommandToClient(String name) -> {
                        playerName = name;
                        listeners.fire(listener -> listener.nameChanged(name));
                    }
                    case SetServerStatsCommandToClient(Stats stats) ->
                            listeners.fire(listener -> listener.serverStatsChanged(stats));
                    case PongCommandToClient(long sentNanos) -> loadMeter.pongReceived(sentNanos, System.nanoTime());
                    case ShowMessageCommandToClient(String text) ->
                            listeners.fire(listener -> listener.serverMessage(text));
                }
            }
        }
    }

    /**
     * Takes the player with an id from the local world again, after the server renamed it.
     *
     * @param playerId the id of the player
     */
    private void refreshPlayer(int playerId) {
        for (Player candidate : world.getPlayers()) {
            if (candidate.getId() == playerId && player != null && player.getId() == playerId) {
                player = candidate;
            }
        }
    }

    /**
     * Replaces the client's world with one from the server, which is authoritative. The moves
     * and move generators the server has not answered yet are pre-committed again on the new
     * world, because the server handles them after it sent that world.
     * <p>
     * A world the client requested because its own was out of sync replaces the current one in
     * place when it is of the same game, so the views built for the current world fit it.
     *
     * @param newWorld the world from the server
     * @param playerId the id of the local player in the world
     * @param requested whether the client requested the world to resynchronize
     * @throws IllegalStateException if the world has no player with that id
     */
    private void installWorld(World newWorld, int playerId, boolean requested) {
        Player newPlayer = newWorld.getPlayers().stream()
                .filter(candidate -> candidate.getId() == playerId)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "The connected game does not contain player " + playerId + '.'));
        ReplaceableWorld currentView = worldView;
        boolean inPlace = requested && canReplaceInPlace(currentView, player, newWorld);

        world = newWorld;
        movePrecommitter = movePrecommitter == null
                ? new MovePrecommitter(newWorld, this::rejected)
                : movePrecommitter.carryOverTo(newWorld);
        worldRequested = false;
        player = newPlayer;
        ReplaceableWorld installed;
        if (inPlace) {
            currentView.replace(newWorld);
            installed = currentView;
            moveDispatcher.mapReplaced(newWorld.getMapSize());
        } else {
            if (requested) {
                logger.info("The server's world does not fit the current views; rebuilding them.");
            }
            installed = new ReplaceableWorld(newWorld);
            worldView = installed;
        }
        listeners.fire(listener -> listener.worldInstalled(installed, newPlayer, inPlace));
    }

    /**
     * Returns whether a world can replace the current one in place: it must be of the same game,
     * so the views fit it, with the same map size and the local player in it.
     *
     * @param current the current world, or {@code null} before the first world
     * @param currentPlayer the current local player, or {@code null} before the first world
     * @param replacement the world from the server
     * @return whether the world can replace the current one in place
     */
    static boolean canReplaceInPlace(UnmodifiableWorld current, Player currentPlayer, UnmodifiableWorld replacement) {
        return current != null && currentPlayer != null && current.canBeReplacedBy(replacement, currentPlayer);
    }

    /**
     * Tells the listeners that the server rejected a pre-committed move.
     *
     * @param reason the server's reason
     */
    private void rejected(String reason) {
        listeners.fire(listener -> listener.moveRejected(reason));
    }

    /**
     * Tells the listeners which scenarios and saved games the server offers.
     *
     * @param scenarios the names of the scenarios available on the server
     * @param savedGames the names of the saved games available on the server
     */
    private void setGameLists(List<String> scenarios, List<String> savedGames) {
        List<String> scenarioCopy = List.copyOf(scenarios);
        List<String> savedGameCopy = List.copyOf(savedGames);
        listeners.fire(listener -> listener.gameListsChanged(scenarioCopy, savedGameCopy));
    }

    /**
     * Tells the listeners who is logged on to the server.
     *
     * @param playerNames the names of the logged-on users, in the order they logged on
     * @param hostName the name of the host, or {@code null}
     */
    private void setConnectedPlayers(List<String> playerNames, String hostName) {
        List<String> copy = List.copyOf(playerNames);
        listeners.fire(listener -> listener.connectedPlayersChanged(copy, hostName));
    }

    /**
     * Returns the session's world. A resynchronization replaces what it reads from in place;
     * a new game installs another object.
     *
     * @return the world, or {@code null} before the server sent one
     */
    @Override
    public UnmodifiableWorld getWorld() {
        return worldView;
    }

    /**
     * Returns the world that the session changes, for tests in this package.
     *
     * @return the local world, or {@code null} before the server sent one
     */
    World localWorld() {
        return world;
    }

    /**
     * Returns the local player.
     *
     * @return the player, or {@code null} before the server sent a world
     */
    @Override
    public Player getPlayer() {
        return player;
    }

    /**
     * Pre-commits a move, hands it to the move listeners, and sends it to the server.
     *
     * @param move the move
     * @return whether the move was applicable to the local world before it was applied
     */
    @Override
    public MoveStatus applyMove(Move move) {
        MoveStatus status = move.applicable(world);
        movePrecommitter.toServer(move);
        moveDispatcher.process(move);
        send(new MoveToServer(move));
        return status;
    }

    /**
     * Pre-commits the generated move and sends the generator to the server.
     *
     * @param moveGenerator the move generator
     * @return whether the generated move was applicable to the local world
     */
    @Override
    public MoveStatus applyMoveGenerator(MoveGenerator moveGenerator) {
        Move move = moveGenerator.generate(world);
        MoveStatus status = move.applicable(world);
        movePrecommitter.toServer(moveGenerator);
        moveDispatcher.process(move);
        send(new MoveGeneratorToServer(moveGenerator));
        return status;
    }

    /**
     * Tests a move against the local world.
     *
     * @param move the move
     * @return whether the move is applicable
     */
    @Override
    public MoveStatus tryMove(Move move) {
        return move.applicable(world);
    }

    /**
     * Sends a command to the server.
     *
     * @param message the command
     */
    @Override
    public void sendCommand(CommandToServer message) {
        send(message);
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
     * Adds a receiver of each complete move applied to the local world.
     *
     * @param receiver the receiver
     */
    public void addCompleteMoveReceiver(MoveReceiver receiver) {
        moveDispatcher.addCompleteMoveReceiver(receiver);
    }

    /**
     * Removes a receiver of complete moves.
     *
     * @param receiver the receiver
     */
    public void removeCompleteMoveReceiver(MoveReceiver receiver) {
        moveDispatcher.removeCompleteMoveReceiver(receiver);
    }

    /**
     * Adds a listener for changed map tiles.
     *
     * @param listener the listener
     */
    public void addMapListener(WorldMapListener listener) {
        moveDispatcher.addMapListener(listener);
    }

    /**
     * Removes a listener for changed map tiles.
     *
     * @param listener the listener
     */
    public void removeMapListener(WorldMapListener listener) {
        moveDispatcher.removeMapListener(listener);
    }

    /**
     * Returns when the game clock last advanced.
     *
     * @return the time in milliseconds since the epoch
     */
    public long getLastTickTime() {
        return moveDispatcher.getLastTickTime();
    }
}
