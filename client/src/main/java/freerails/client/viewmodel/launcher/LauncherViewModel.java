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

package freerails.client.viewmodel.launcher;

import freerails.client.concurrent.UiExecutor;
import freerails.client.i18n.Messages;
import freerails.client.service.host.LocalServer;
import freerails.client.service.host.RunningServer;
import freerails.client.settings.ClientSettings;
import freerails.client.settings.ServerTokens;
import freerails.client.settings.SettingsStore;
import freerails.client.viewmodel.UiResults;
import freerails.client.viewmodel.game.GameViewModel;
import freerails.client.viewmodel.game.ServerViewModel;
import freerails.network.message.SetSeatsCommandToClient.Phase;
import freerails.network.message.SetSeatsCommandToClient.Seat;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import org.tinylog.Logger;

import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The launcher: its two pages, and the operations that start a server, connect to one, and start a
 * game. The values the user enters are its {@link LaunchForm} and the chosen game its
 * {@link GameChoice}. The operations run asynchronously and report back through the
 * {@link UiExecutor}. Confined to the user interface thread.
 *
 * <p>On the first page the user connects to a server: the one on this computer, which the launcher
 * starts first unless another process of the user runs it already, or any other. Both are joined
 * the same way. The second page is the server's lobby. Whether the user plays is a choice there
 * ({@link #setPlaying}), which starts switched on for who starts a server; a host who does not
 * play controls the server from the lobby, which stays open while the game runs. From the lobby the
 * user can disconnect and connect again.
 *
 * <p>Once a client is connected, {@link #gameProperty()} holds its game; once the world of a game
 * the user plays arrives, {@link #finishedProperty()} turns true.
 */
public final class LauncherViewModel {

    /** The address of this computer, which its servers are joined at and their tokens kept for. */
    static final String THIS_COMPUTER = InetAddress.getLoopbackAddress().getHostAddress();

    private final LocalServer localServer;
    private final Supplier<Optional<RunningServer>> runningServerLookup;
    private final ServerTokens tokens;
    private final boolean serverRole;
    private final List<ServerChoice> choices;
    private final Function<String, GameViewModel> gameFactory;
    private final UiExecutor ui;
    private final LaunchForm form;
    private final GameChoice choice = new GameChoice();
    private final ReadOnlyObjectWrapper<Step> currentStep =
            new ReadOnlyObjectWrapper<>(this, "currentStep", Step.CONNECT);
    private final ReadOnlyStringWrapper status = new ReadOnlyStringWrapper(this, "status", "");
    private final ReadOnlyObjectWrapper<MessageKind> statusKind = new ReadOnlyObjectWrapper<>(this, "statusKind");
    private final ReadOnlyBooleanWrapper busy = new ReadOnlyBooleanWrapper(this, "busy");
    private final ReadOnlyStringWrapper thisComputerText = new ReadOnlyStringWrapper(this, "thisComputerText", "");
    private final ReadOnlyBooleanWrapper connectEnabled = new ReadOnlyBooleanWrapper(this, "connectEnabled");
    private final ReadOnlyBooleanWrapper startEnabled = new ReadOnlyBooleanWrapper(this, "startEnabled");
    private final ReadOnlyBooleanWrapper startAsNewEnabled = new ReadOnlyBooleanWrapper(this, "startAsNewEnabled");
    private final ReadOnlyBooleanWrapper playing = new ReadOnlyBooleanWrapper(this, "playing");
    private final ReadOnlyBooleanWrapper lobbyHost = new ReadOnlyBooleanWrapper(this, "lobbyHost");
    private final ReadOnlyStringWrapper lobbyText = new ReadOnlyStringWrapper(this, "lobbyText", "");
    private final ReadOnlyObjectWrapper<GameViewModel> game = new ReadOnlyObjectWrapper<>(this, "game");
    private final ReadOnlyBooleanWrapper finished = new ReadOnlyBooleanWrapper(this, "finished");
    private ServerViewModel lobby;
    // The server another process of the user runs, or null.
    private RunningServer runningServer;
    // Whether this launcher started the server it is connected to.
    private boolean serverStarted;
    // Whether the connected server runs a game, also while the host prepares the next one.
    private boolean gameRunning;
    // Whether the user wants to play, also in a saved game that is prepared later.
    private boolean wantsToPlay;
    // The prepared saved game in which the user already looked for a seat, or null.
    private String seatedFor;

    /**
     * Creates the launcher.
     *
     * @param localServer starts and stops the user's own server, or {@code null} if this process may
     *                    not run one
     * @param runningServerLookup looks up the server another process of the user runs, which is then
     *                            the server of this computer, or {@code null} if there is none; not
     *                            used together with {@code localServer}
     * @param tokens the tokens the servers gave this user
     * @param serverRole whether the application was started to run a server: it offers no other
     *                   server, opens its server to the network unless told otherwise, and the user
     *                   plays only if they choose to
     * @param settings the user's settings the launcher starts with
     * @param settingsChanged receives the settings whenever the user changes them
     * @param gameFactory creates the game of a player, on the user interface thread
     * @param ui the user interface thread
     */
    public LauncherViewModel(LocalServer localServer, Supplier<Optional<RunningServer>> runningServerLookup,
                             ServerTokens tokens, boolean serverRole, ClientSettings settings,
                             Consumer<ClientSettings> settingsChanged,
                             Function<String, GameViewModel> gameFactory, UiExecutor ui) {
        this.localServer = localServer;
        this.runningServerLookup = runningServerLookup;
        this.tokens = Objects.requireNonNull(tokens, "tokens");
        this.serverRole = serverRole;
        this.gameFactory = Objects.requireNonNull(gameFactory, "gameFactory");
        this.ui = Objects.requireNonNull(ui, "ui");
        choices = offeredChoices(localServer != null || runningServerLookup != null, serverRole);
        form = new LaunchForm(choices, localServer != null, serverRole, settings, settingsChanged);
        form.onChange(this::refresh);
        choice.selectedScenarioProperty().addListener((observable, oldValue, newValue) -> refresh());
        choice.selectedSavedGameProperty().addListener((observable, oldValue, newValue) -> {
            if (newValue != null) {
                prepareSavedGame(newValue);
            }
            refresh();
        });
        lookForServer();
    }

    /**
     * Returns the servers the role offers.
     *
     * @param thisComputer whether the user can have a server on this computer
     * @param serverRole whether the application was started to run a server
     * @return the choices, at least one
     * @throws IllegalArgumentException if the application shall run a server but may not
     */
    private static List<ServerChoice> offeredChoices(boolean thisComputer, boolean serverRole) {
        List<ServerChoice> result = new ArrayList<>();
        if (thisComputer) {
            result.add(ServerChoice.THIS_COMPUTER);
        }
        if (!serverRole) {
            result.add(ServerChoice.OTHER_SERVER);
        }
        if (result.isEmpty()) {
            throw new IllegalArgumentException("A launcher that runs a server needs one.");
        }
        return List.copyOf(result);
    }

    // ---- State ----

    /**
     * Returns the values the user enters on the first page.
     *
     * @return the form
     */
    public LaunchForm form() {
        return form;
    }

    /**
     * Returns the choice of a scenario or saved game. Selecting a saved game as the host in the
     * lobby offers its seats to the players.
     *
     * @return the choice
     */
    public GameChoice choice() {
        return choice;
    }

    /**
     * Returns whether a server may be chosen.
     *
     * @param server the server
     * @return whether the role offers it
     */
    public boolean isOffered(ServerChoice server) {
        return choices.contains(server);
    }

    /**
     * Returns whether the choice of this computer starts a server, which has a port and can be open
     * to other computers, rather than joining one that runs.
     *
     * @return whether this launcher may start a server
     */
    public boolean startsServer() {
        return localServer != null;
    }

    /**
     * Returns the shown page.
     *
     * @return the property
     */
    public ReadOnlyObjectProperty<Step> currentStepProperty() {
        return currentStep.getReadOnlyProperty();
    }

    /**
     * Returns the server's lobby, once a client is connected.
     *
     * @return the lobby, or {@code null} while no client is connected
     */
    public ServerViewModel lobby() {
        return lobby;
    }

    /**
     * Returns the number of open seats a new game gets besides those of the players who joined,
     * which latecomers can take. Only the host starts games.
     *
     * @return the property, or {@code null} while no client is connected
     */
    public IntegerProperty extraSeatsProperty() {
        GameViewModel connected = game.get();
        return connected == null ? null : connected.files().extraSeatsProperty();
    }

    /**
     * Returns the number of computer-controlled railroads that are added to a new game.
     *
     * @return the property, or {@code null} while no client is connected
     */
    public IntegerProperty computerRailroadsProperty() {
        GameViewModel connected = game.get();
        return connected == null ? null : connected.files().computerRailroadsProperty();
    }

    /**
     * Returns the status message.
     *
     * @return the property
     */
    public ReadOnlyStringProperty statusProperty() {
        return status.getReadOnlyProperty();
    }

    /**
     * Returns the kind of the status message, or {@code null} without one.
     *
     * @return the property
     */
    public ReadOnlyObjectProperty<MessageKind> statusKindProperty() {
        return statusKind.getReadOnlyProperty();
    }

    /**
     * Returns whether an operation runs.
     *
     * @return the property
     */
    public ReadOnlyBooleanProperty busyProperty() {
        return busy.getReadOnlyProperty();
    }

    /**
     * Returns what connecting to the server of this computer does.
     *
     * @return the property
     */
    public ReadOnlyStringProperty thisComputerTextProperty() {
        return thisComputerText.getReadOnlyProperty();
    }

    /**
     * Returns whether the user can connect now.
     *
     * @return the property
     */
    public ReadOnlyBooleanProperty connectEnabledProperty() {
        return connectEnabled.getReadOnlyProperty();
    }

    /**
     * Returns whether the user can start the chosen game now, which only the host can.
     *
     * @return the property
     */
    public ReadOnlyBooleanProperty startEnabledProperty() {
        return startEnabled.getReadOnlyProperty();
    }

    /**
     * Returns whether the host can start a new game from the position of the selected saved game.
     *
     * @return the property
     */
    public ReadOnlyBooleanProperty startAsNewEnabledProperty() {
        return startAsNewEnabled.getReadOnlyProperty();
    }

    /**
     * Returns whether the user is in the game, as the server says: on the list of players of the
     * next new game, or holding a seat.
     *
     * @return the property
     */
    public ReadOnlyBooleanProperty playingProperty() {
        return playing.getReadOnlyProperty();
    }

    /**
     * Returns whether the user is the host of the connected server.
     *
     * @return the property
     */
    public ReadOnlyBooleanProperty lobbyHostProperty() {
        return lobbyHost.getReadOnlyProperty();
    }

    /**
     * Returns what the lobby waits for.
     *
     * @return the property
     */
    public ReadOnlyStringProperty lobbyTextProperty() {
        return lobbyText.getReadOnlyProperty();
    }

    /**
     * Returns the game of the connected client, or {@code null}.
     *
     * @return the property
     */
    public ReadOnlyObjectProperty<GameViewModel> gameProperty() {
        return game.getReadOnlyProperty();
    }

    /**
     * Returns whether the launcher is done and its window may close, because the game the user plays
     * has begun.
     *
     * @return the property
     */
    public ReadOnlyBooleanProperty finishedProperty() {
        return finished.getReadOnlyProperty();
    }

    // ---- Connecting ----

    /**
     * Looks again for the server another process of the user runs, which may have started or stopped
     * one since. Without such a process it only says what connecting does.
     */
    public void lookForServer() {
        if (currentStep.get() != Step.CONNECT || busy.get()) {
            return;
        }
        runningServer = runningServerLookup == null ? null : runningServerLookup.get().orElse(null);
        if (localServer != null) {
            thisComputerText.set(Messages.text("launcher.server.start"));
        } else if (runningServer == null) {
            thisComputerText.set(Messages.text("launcher.server.no_game"));
        } else if (runningServer.insideApplication()) {
            thisComputerText.set(Messages.text("launcher.server.other_window", runningServer.port()));
        } else {
            thisComputerText.set(Messages.text("launcher.server.running", runningServer.port()));
        }
        refresh();
    }

    /**
     * Connects to the chosen server and shows its lobby.
     */
    public void connect() {
        lookForServer();
        if (!connectEnabled.get()) {
            return;
        }
        String name = form.playerNameProperty().get();
        if (form.serverChoiceProperty().get() == ServerChoice.OTHER_SERVER) {
            connectToOtherServer(name);
        } else if (localServer != null) {
            startServer(name);
        } else if (runningServer.insideApplication()) {
            joinServer(name, THIS_COMPUTER, runningServer.port(), null, ServerTokens.inMemory());
        } else {
            joinServer(name, THIS_COMPUTER, runningServer.port(), runningServer.hostToken(), tokens);
        }
    }

    /**
     * Connects to the server at the entered address. If that is the server inside another window of
     * the user, the user is an additional one there, as with the choice of this computer.
     *
     * @param name the player's name
     */
    private void connectToOtherServer(String name) {
        String host = form.remoteHostProperty().get().strip();
        int port = LaunchForm.parsePort(form.remotePortProperty().get());
        boolean otherWindow = runningServer != null && runningServer.insideApplication()
                && runningServer.port() == port
                && (THIS_COMPUTER.equals(host) || "localhost".equalsIgnoreCase(host));
        joinServer(name, host, port, form.hostTokenProperty().get(), otherWindow ? ServerTokens.inMemory() : tokens);
    }

    /**
     * Starts the user's own server and then joins it with the server's host token, as a client joins
     * any server. Apart from starting and stopping it, the application leaves the server alone; the
     * client does the rest.
     *
     * @param name the player's name
     */
    private void startServer(String name) {
        int requestedPort = LaunchForm.parsePort(form.serverPortProperty().get());
        run(Messages.text("launcher.starting"),
                () -> localServer.start(requestedPort, form.openToNetworkProperty().get())
                .thenComposeAsync(started -> join(name, THIS_COMPUTER, started.port(), started.hostToken(), tokens)
                        .exceptionallyCompose(this::stopUnusedServer), ui),
                connected -> {
                    serverStarted = true;
                    connected.server().setInsideApplication();
                    enterLobby(connected);
                    if (!serverRole) {
                        // Whoever starts a server plays on it, unless the server is all they want.
                        setPlaying(true);
                    }
                });
    }

    /**
     * Stops the server that was started but could not be joined.
     *
     * @param joinError why it could not be joined
     * @return a future that fails with that error when the server is stopped
     */
    private CompletableFuture<GameViewModel> stopUnusedServer(Throwable joinError) {
        return localServer.stop().handle((stopped, stopError) -> {
            throw joinError instanceof CompletionException completion ? completion
                    : new CompletionException(joinError);
        });
    }

    /**
     * Joins a server that is already running. A server inside another window of the user is joined as
     * a new user, whose token is not kept: with the kept token the server would take this client for
     * that window and close its connection, and keeping the new token would lose the seat of that
     * window's player.
     *
     * @param name the player's name
     * @param host the server's host
     * @param port the server's port
     * @param hostToken the server's host token, or {@code null} or blank for none
     * @param usedTokens the tokens that tell the server who the user is
     */
    private void joinServer(String name, String host, int port, String hostToken, ServerTokens usedTokens) {
        run(Messages.text("launcher.connecting"), () -> join(name, host, port, hostToken, usedTokens),
                this::enterLobby);
    }

    /**
     * Creates a game and joins a server with its client: the one way a client reaches a server.
     *
     * @param name the player's name
     * @param host the server's host
     * @param port the server's port
     * @param hostToken the server's host token, or {@code null} or blank for none
     * @param usedTokens the tokens that tell the server who the user is, which keep the one it gives
     * @return the connected game
     */
    private CompletableFuture<GameViewModel> join(String name, String host, int port, String hostToken,
                                                  ServerTokens usedTokens) {
        GameViewModel newGame = gameFactory.apply(name);
        String token = usedTokens.get(host, port).orElse(null);
        return newGame.connect(host, port, token, hostToken).handle((response, error) -> {
            if (error != null) {
                newGame.stop();
                throw error instanceof CompletionException completion ? completion : new CompletionException(error);
            }
            if (!response.success()) {
                newGame.stop();
                throw new IllegalStateException(response.message());
            }
            usedTokens.put(host, port, response.token());
            return newGame;
        });
    }

    /**
     * Disconnects from the server, stops it if this launcher started it, and shows the first page
     * again.
     */
    public void disconnect() {
        if (busy.get() || currentStep.get() != Step.LOBBY) {
            return;
        }
        GameViewModel connected = game.get();
        game.set(null);
        lobby = null;
        gameRunning = false;
        wantsToPlay = false;
        seatedFor = null;
        connected.stop();
        currentStep.set(Step.CONNECT);
        clearStatus();
        if (serverStarted) {
            serverStarted = false;
            run(Messages.text("launcher.stopping"), localServer::stop, stopped -> {
                clearStatus();
                lookForServer();
            });
        } else {
            lookForServer();
        }
    }

    /**
     * Returns what others or the user lose when the user disconnects or closes the launcher.
     *
     * @return the warning, or an empty string if nothing is lost
     */
    public String disconnectWarning() {
        if (!serverStarted || lobby == null) {
            return "";
        }
        int others = lobby.users().size() - 1;
        if (others > 0) {
            return Messages.text("launcher.disconnect.others", others);
        }
        return gameRunning ? Messages.text("launcher.disconnect.game") : "";
    }

    /**
     * Stops the game of the connected client, if any.
     */
    public void stop() {
        GameViewModel current = game.get();
        if (current != null) {
            current.stop();
        }
    }

    // ---- Lobby ----

    /**
     * Shows the lobby of a connected client and starts its game loop, which receives the lobby's
     * state. The launcher is done when the world of a game the user plays arrives.
     *
     * @param connected the connected game
     */
    private void enterLobby(GameViewModel connected) {
        lobby = connected.server();
        game.set(connected);
        // What still arrives from a client the user disconnected meanwhile is ignored.
        lobby.hostProperty().addListener((observable, oldValue, newValue) -> ifCurrent(connected, this::refresh));
        lobby.hostNameProperty().addListener((observable, oldValue, newValue) -> ifCurrent(connected, this::refresh));
        lobby.joinedProperty().addListener((observable, oldValue, newValue) -> ifCurrent(connected, this::refresh));
        lobby.seatUpdatesProperty().addListener((observable, oldValue, newValue) ->
                ifCurrent(connected, this::seatsChanged));
        connected.statusMessageProperty().addListener((observable, oldValue, newValue) -> ifCurrent(connected, () -> {
            if (!newValue.text().isEmpty()) {
                showStatus(newValue.text(), MessageKind.WARNING);
            }
        }));
        connected.viewModelsProperty().addListener((observable, oldValue, newValue) -> ifCurrent(connected, () -> {
            if (newValue != null) {
                finished.set(true);
            }
        }));
        currentStep.set(Step.LOBBY);
        clearStatus();
        choice.follow(connected.files().scenarios(), connected.files().savedGames(), this::refresh);
        connected.start();
        refresh();
    }

    /**
     * Runs a task if a client is still the connected one.
     *
     * @param connected the game of the client
     * @param task the task
     */
    private void ifCurrent(GameViewModel connected, Runnable task) {
        if (game.get() == connected) {
            task.run();
        }
    }

    /**
     * Follows the seats: a user who wants to play takes an open seat once when the host prepares a
     * saved game in which they own none. They do not take one again when the host releases it.
     */
    private void seatsChanged() {
        Phase phase = lobby.phaseProperty().get();
        gameRunning |= phase == Phase.RUNNING;
        if (phase != Phase.PREPARED) {
            seatedFor = null;
        } else if (!Objects.equals(lobby.preparedGameProperty().get(), seatedFor)) {
            seatedFor = lobby.preparedGameProperty().get();
            if (wantsToPlay && !lobby.joinedProperty().get()) {
                if (lobby.seats().stream().anyMatch(Seat::isOpen)) {
                    lobby.join();
                } else {
                    showStatus(isLobbyHost()
                            ? Messages.text("launcher.no_seat.host")
                            : Messages.text("launcher.no_seat"), MessageKind.WARNING);
                }
            }
        }
        refresh();
    }

    /**
     * Says whether the user wants to play. Who does joins the list of players of the next new game,
     * or takes the first open seat of the prepared or running game; who does not leaves the game and
     * stays logged on. {@link #playingProperty()} follows when the server has agreed.
     *
     * @param play whether the user wants to play
     */
    public void setPlaying(boolean play) {
        if (lobby == null) {
            return;
        }
        wantsToPlay = play;
        clearStatus();
        if (play) {
            lobby.join();
        } else {
            lobby.leave();
        }
    }

    /**
     * Takes an open seat of the prepared saved game or of the running game.
     *
     * @param seat the seat
     */
    public void takeSeat(Seat seat) {
        if (lobby != null && seat != null) {
            wantsToPlay = true;
            clearStatus();
            lobby.take(seat);
        }
    }

    /**
     * Offers the seats of a saved game the host selected in the lobby.
     *
     * @param savedGame the saved game
     */
    private void prepareSavedGame(String savedGame) {
        if (currentStep.get() == Step.LOBBY && isLobbyHost()) {
            // A game that is prepared again has the seats it was saved with.
            seatedFor = null;
            clearStatus();
            lobby.prepare(savedGame);
        }
    }

    /**
     * Starts the chosen game; only the host may. If the user plays, the launcher is done when the
     * world arrives; otherwise the lobby stays.
     */
    public void startGame() {
        GameViewModel connected = game.get();
        if (connected == null || !startEnabled.get()) {
            return;
        }
        clearStatus();
        lobby.start(choice.selectedScenarioProperty().get(), choice.selectedSavedGameProperty().get(),
                Math.max(0, connected.files().extraSeatsProperty().get()),
                connected.files().computerRailroadsProperty().get());
    }

    /**
     * Starts a new game from the position of the selected saved game: the users who play take over its
     * players, whoever owned them.
     */
    public void startAsNewGame() {
        GameViewModel connected = game.get();
        if (connected == null || !startAsNewEnabled.get()) {
            return;
        }
        clearStatus();
        lobby.startAsNewGame(choice.selectedSavedGameProperty().get(),
                Math.max(0, connected.files().extraSeatsProperty().get()),
                connected.files().computerRailroadsProperty().get());
    }

    /**
     * Returns what is lost when the host starts a game now.
     *
     * @return the warning, or an empty string if nothing is lost
     */
    public String startWarning() {
        return gameRunning ? Messages.text("launcher.start.ends_game") : "";
    }

    /**
     * Returns whether the local user is the host of the connected server.
     *
     * @return whether the lobby says so
     */
    private boolean isLobbyHost() {
        return lobby != null && lobby.hostProperty().get();
    }

    /**
     * Returns what the lobby waits for.
     *
     * @return the text, or an empty string without a lobby
     */
    private String describeLobby() {
        if (lobby == null) {
            return "";
        }
        if (isLobbyHost()) {
            if (!gameRunning) {
                return Messages.text("launcher.lobby.choose");
            }
            return serverStarted ? Messages.text("launcher.lobby.running.own_server")
                    : Messages.text("launcher.lobby.running");
        }
        if (lobby.phaseProperty().get() == Phase.RUNNING) {
            return Messages.text("launcher.lobby.take_seat", Messages.text("launcher.playing"));
        }
        String hostName = lobby.hostNameProperty().get();
        return hostName == null ? Messages.text("launcher.lobby.no_host")
                : Messages.text("launcher.lobby.waiting", hostName);
    }

    // ---- Operations and status ----

    /**
     * Tells the user if the settings file could not be used, in the status message.
     *
     * @param loaded the result of loading the settings
     */
    public void reportSettingsProblem(SettingsStore.Loaded loaded) {
        switch (loaded.problem()) {
            case NONE -> { }
            case DAMAGED -> showStatus(Messages.text("launcher.settings.damaged", loaded.keptAs()),
                    MessageKind.WARNING);
            case UNUSABLE -> showStatus(Messages.text("launcher.settings.unusable"), MessageKind.WARNING);
        }
    }

    /**
     * Runs an operation; while it runs, the launcher is busy.
     *
     * @param progressMessage the status shown while the operation runs
     * @param operation starts the operation
     * @param onSuccess receives the result on the user interface thread
     * @param <T> the result type
     */
    private <T> void run(String progressMessage, Supplier<CompletableFuture<T>> operation, Consumer<T> onSuccess) {
        busy.set(true);
        showStatus(progressMessage, MessageKind.INFO);
        refresh();
        CompletableFuture<T> future;
        try {
            future = operation.get();
        } catch (RuntimeException exception) {
            future = CompletableFuture.failedFuture(exception);
        }
        UiResults.handle(future, ui, result -> {
            busy.set(false);
            onSuccess.accept(result);
            refresh();
        }, message -> {
            Logger.tag("LauncherViewModel").warn("Launcher operation failed: {}", message);
            busy.set(false);
            showStatus(message, MessageKind.WARNING);
            refresh();
        });
    }

    /**
     * Brings the buttons and texts up to date, and shows the first invalid value of the first page.
     */
    private void refresh() {
        boolean connecting = currentStep.get() == Step.CONNECT;
        String invalid = connecting ? form.validationMessage() : "";
        boolean serverThere = form.serverChoiceProperty().get() == ServerChoice.OTHER_SERVER
                || localServer != null || runningServer != null;
        connectEnabled.set(connecting && !busy.get() && invalid.isEmpty() && serverThere);
        startEnabled.set(!connecting && !busy.get() && isLobbyHost() && choice.isMade());
        startAsNewEnabled.set(startEnabled.get() && choice.selectedSavedGameProperty().get() != null);
        playing.set(lobby != null && lobby.joinedProperty().get());
        lobbyHost.set(isLobbyHost());
        lobbyText.set(describeLobby());
        if (busy.get()) {
            return;
        }
        if (!invalid.isEmpty()) {
            showStatus(invalid, MessageKind.ERROR);
        } else if (statusKind.get() == MessageKind.ERROR) {
            clearStatus();
        }
    }

    /**
     * Shows a status message.
     *
     * @param message the message
     * @param kind its kind
     */
    private void showStatus(String message, MessageKind kind) {
        status.set(message);
        statusKind.set(kind);
    }

    /**
     * Clears the status message.
     */
    private void clearStatus() {
        status.set("");
        statusKind.set(null);
    }

    /** The pages of the launcher. */
    public enum Step {
        /** The player's name and the server to connect to. */
        CONNECT,
        /** The server's lobby: the host's choice of a game, and who plays. */
        LOBBY
    }

    /** The kinds of status messages. */
    public enum MessageKind {
        /** Progress or success. */
        INFO,
        /** A failed operation. */
        WARNING,
        /** An invalid value. */
        ERROR
    }
}
