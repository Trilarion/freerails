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
import freerails.client.service.host.HostServices;
import freerails.client.settings.ClientSettings;
import freerails.client.viewmodel.UiResults;
import freerails.client.viewmodel.game.GameViewModel;
import freerails.client.viewmodel.game.LobbyViewModel;
import freerails.network.message.SetSeatsCommandToClient.Seat;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import org.tinylog.Logger;

import java.net.InetAddress;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The launcher: its pages, its fields, their validation, and the operations that start a server
 * or connect to one. The operations run asynchronously and report back through the
 * {@link UiExecutor}. Confined to the user interface thread.
 * <p>
 * Hosting and joining a game work the same way: the player enters a name and the server, the
 * client logs on to the server's lobby, and on the lobby page the host chooses a scenario or a
 * saved game, whose seats the players claim, and starts the game. The server-only role chooses
 * the game itself and starts it without a client. Once a client is connected,
 * {@link #gameProperty()} holds its game; once its world arrives, or the server-only role is
 * closed, {@link #finishedProperty()} turns true.
 */
public final class LauncherViewModel {

    /** The message for an invalid port. */
    static final String INVALID_PORT = "A valid port value is between 0 and 65535.";

    private final HostServices services;
    private final LaunchMode forcedMode;
    private final boolean allowServerOnly;
    private final Consumer<ClientSettings> settingsChanged;
    private final Function<String, GameViewModel> gameFactory;
    private final UiExecutor ui;
    private final ReadOnlyObjectWrapper<Step> currentStep = new ReadOnlyObjectWrapper<>(this, "currentStep", Step.GAME_TYPE);
    private final ObjectProperty<LaunchMode> mode = new SimpleObjectProperty<>(this, "mode", LaunchMode.HOST_GAME);
    private final ObservableList<String> scenarios = FXCollections.observableArrayList();
    private final ObservableList<String> savedGames = FXCollections.observableArrayList();
    private final StringProperty selectedScenario = new SimpleStringProperty(this, "selectedScenario");
    private final StringProperty selectedSavedGame = new SimpleStringProperty(this, "selectedSavedGame");
    private final StringProperty serverPort = new SimpleStringProperty(this, "serverPort");
    private final StringProperty playerName = new SimpleStringProperty(this, "playerName");
    private final StringProperty password = new SimpleStringProperty(this, "password", "");
    private final StringProperty remoteHost = new SimpleStringProperty(this, "remoteHost");
    private final StringProperty remotePort = new SimpleStringProperty(this, "remotePort");
    private final BooleanProperty fullScreen = new SimpleBooleanProperty(this, "fullScreen");
    private final ObservableList<String> connectedPlayers = FXCollections.observableArrayList();
    private final ReadOnlyStringWrapper status = new ReadOnlyStringWrapper(this, "status", "");
    private final ReadOnlyObjectWrapper<MessageKind> statusKind = new ReadOnlyObjectWrapper<>(this, "statusKind");
    private final ReadOnlyBooleanWrapper busy = new ReadOnlyBooleanWrapper(this, "busy");
    private final ReadOnlyBooleanWrapper nextEnabled = new ReadOnlyBooleanWrapper(this, "nextEnabled", true);
    private final ReadOnlyBooleanWrapper backEnabled = new ReadOnlyBooleanWrapper(this, "backEnabled");
    private final ReadOnlyBooleanWrapper backVisible = new ReadOnlyBooleanWrapper(this, "backVisible");
    private final ReadOnlyStringWrapper nextText = new ReadOnlyStringWrapper(this, "nextText", "Next...");
    private final ReadOnlyBooleanWrapper remoteServerVisible = new ReadOnlyBooleanWrapper(this, "remoteServerVisible");
    private final ReadOnlyBooleanWrapper serverPortVisible = new ReadOnlyBooleanWrapper(this, "serverPortVisible");
    private final ReadOnlyBooleanWrapper mapChoiceEnabled = new ReadOnlyBooleanWrapper(this, "mapChoiceEnabled", true);
    private final ReadOnlyObjectWrapper<GameViewModel> game = new ReadOnlyObjectWrapper<>(this, "game");
    private final ReadOnlyBooleanWrapper finished = new ReadOnlyBooleanWrapper(this, "finished");
    private ClientSettings settings;
    private boolean serverOnlyReady;
    private boolean serverRunning;

    /**
     * Creates the launcher.
     *
     * @param services the operations of the local server, or {@code null} for a client-only role
     * @param forcedMode the launch mode required by the role, or {@code null}
     * @param allowServerOnly whether the server-only mode is available
     * @param settings the user's settings the launcher starts with
     * @param settingsChanged receives the settings whenever the user changes them
     * @param gameFactory creates the game of a player, on the user interface thread
     * @param ui the user interface thread
     */
    public LauncherViewModel(HostServices services, LaunchMode forcedMode, boolean allowServerOnly,
                             ClientSettings settings, Consumer<ClientSettings> settingsChanged,
                             Function<String, GameViewModel> gameFactory, UiExecutor ui) {
        this.services = services;
        this.forcedMode = forcedMode;
        this.allowServerOnly = allowServerOnly;
        this.settings = Objects.requireNonNull(settings, "settings");
        this.settingsChanged = Objects.requireNonNull(settingsChanged, "settingsChanged");
        this.gameFactory = Objects.requireNonNull(gameFactory, "gameFactory");
        this.ui = Objects.requireNonNull(ui, "ui");
        if (forcedMode != null) {
            mode.set(forcedMode);
        } else if (services == null) {
            mode.set(LaunchMode.JOIN_GAME);
        }
        serverPort.set(String.valueOf(settings.serverPort()));
        playerName.set(settings.playerName());
        remoteHost.set(settings.serverHost());
        remotePort.set(String.valueOf(settings.serverPort()));
        fullScreen.set(settings.fullScreen());

        selectedScenario.addListener((observable, oldValue, newValue) -> {
            if (newValue != null) {
                selectedSavedGame.set(null);
            }
            refresh();
        });
        selectedSavedGame.addListener((observable, oldValue, newValue) -> {
            if (newValue != null) {
                selectedScenario.set(null);
                prepareSavedGame(newValue);
            }
            refresh();
        });
        for (StringProperty field : List.of(serverPort, playerName, remoteHost, remotePort)) {
            field.addListener((observable, oldValue, newValue) -> {
                persistOptions();
                refresh();
            });
        }
        fullScreen.addListener((observable, oldValue, newValue) -> persistOptions());
        mode.addListener((observable, oldValue, newValue) -> refresh());
        if (services != null) {
            services.addConnectedPlayersListener(names -> ui.execute(() -> showConnectedPlayers(names)));
        }
        showStep(Step.GAME_TYPE);
    }

    /**
     * Returns whether a launch mode may be chosen.
     *
     * @param launchMode the mode
     * @return whether it may be chosen
     */
    public boolean isModeSelectable(LaunchMode launchMode) {
        if (forcedMode != null) {
            return launchMode == forcedMode;
        }
        if (launchMode != LaunchMode.JOIN_GAME && services == null) {
            return false;
        }
        return launchMode != LaunchMode.SERVER_ONLY || allowServerOnly;
    }

    /**
     * Returns whether the server-only mode is offered.
     *
     * @return whether the mode is offered
     */
    public boolean isServerOnlyOffered() {
        return allowServerOnly;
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
     * Returns the launch mode.
     *
     * @return the property
     */
    public ObjectProperty<LaunchMode> modeProperty() {
        return mode;
    }

    /**
     * Returns the scenarios: on the lobby page those of the server, in the server-only role those
     * of the local server.
     *
     * @return the scenario names
     */
    public ObservableList<String> scenarios() {
        return scenarios;
    }

    /**
     * Returns the saved games, from the same place as the scenarios.
     *
     * @return the saved-game names
     */
    public ObservableList<String> savedGames() {
        return savedGames;
    }

    /**
     * Returns the selected scenario; selecting one clears the selected saved game.
     *
     * @return the property
     */
    public StringProperty selectedScenarioProperty() {
        return selectedScenario;
    }

    /**
     * Returns the selected saved game; selecting one clears the selected scenario and, for the
     * host in the lobby, offers its seats to the players.
     *
     * @return the property
     */
    public StringProperty selectedSavedGameProperty() {
        return selectedSavedGame;
    }

    /**
     * Returns whether the scenario and saved game may be chosen: in the server-only role, and for
     * the host in the lobby.
     *
     * @return the property
     */
    public ReadOnlyBooleanProperty mapChoiceEnabledProperty() {
        return mapChoiceEnabled.getReadOnlyProperty();
    }

    /**
     * Returns the port of the local server.
     *
     * @return the property
     */
    public StringProperty serverPortProperty() {
        return serverPort;
    }

    /**
     * Returns the player name.
     *
     * @return the property
     */
    public StringProperty playerNameProperty() {
        return playerName;
    }

    /**
     * Returns the password that protects the player's seat; blank for none. It is not saved in
     * the settings.
     *
     * @return the property
     */
    public StringProperty passwordProperty() {
        return password;
    }

    /**
     * Returns the host name of the remote server.
     *
     * @return the property
     */
    public StringProperty remoteHostProperty() {
        return remoteHost;
    }

    /**
     * Returns the port of the remote server.
     *
     * @return the property
     */
    public StringProperty remotePortProperty() {
        return remotePort;
    }

    /**
     * Returns whether the game window is full screen.
     *
     * @return the property
     */
    public BooleanProperty fullScreenProperty() {
        return fullScreen;
    }

    /**
     * Returns the names of the players connected to the local server, in the server-only role.
     *
     * @return the names, or a line saying that none is connected
     */
    public ObservableList<String> connectedPlayers() {
        return connectedPlayers;
    }

    /**
     * Returns the server's lobby, once a client is connected.
     *
     * @return the lobby, or {@code null} before a client is connected
     */
    public LobbyViewModel lobby() {
        GameViewModel current = game.get();
        return current == null ? null : current.lobby();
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
     * Returns whether the next button is enabled.
     *
     * @return the property
     */
    public ReadOnlyBooleanProperty nextEnabledProperty() {
        return nextEnabled.getReadOnlyProperty();
    }

    /**
     * Returns whether the back button is enabled.
     *
     * @return the property
     */
    public ReadOnlyBooleanProperty backEnabledProperty() {
        return backEnabled.getReadOnlyProperty();
    }

    /**
     * Returns whether the back button is shown.
     *
     * @return the property
     */
    public ReadOnlyBooleanProperty backVisibleProperty() {
        return backVisible.getReadOnlyProperty();
    }

    /**
     * Returns the text of the next button.
     *
     * @return the property
     */
    public ReadOnlyStringProperty nextTextProperty() {
        return nextText.getReadOnlyProperty();
    }

    /**
     * Returns whether the address of the remote server is shown.
     *
     * @return the property
     */
    public ReadOnlyBooleanProperty remoteServerVisibleProperty() {
        return remoteServerVisible.getReadOnlyProperty();
    }

    /**
     * Returns whether the port of the local server is shown on the player page.
     *
     * @return the property
     */
    public ReadOnlyBooleanProperty serverPortVisibleProperty() {
        return serverPortVisible.getReadOnlyProperty();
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
     * Returns whether the launcher is done and its window may close: the game of the connected
     * client has begun, or the server-only role is closed.
     *
     * @return the property
     */
    public ReadOnlyBooleanProperty finishedProperty() {
        return finished.getReadOnlyProperty();
    }

    /**
     * Goes to the next page, or runs the operation of the shown page.
     */
    public void next() {
        if (busy.get()) {
            return;
        }
        clearStatus();
        switch (currentStep.get()) {
            case GAME_TYPE -> {
                if (mode.get() == LaunchMode.SERVER_ONLY) {
                    showServerGames();
                } else {
                    showStep(Step.CLIENT_OPTIONS);
                }
            }
            case MAP_SELECTION -> mapSelectionNext();
            case CLIENT_OPTIONS -> clientOptionsNext();
            case LOBBY -> lobbyNext();
            case CONNECTED_PLAYERS -> connectedPlayersNext();
        }
    }

    /**
     * Goes back to the previous page.
     */
    public void back() {
        if (busy.get()) {
            return;
        }
        clearStatus();
        switch (currentStep.get()) {
            case MAP_SELECTION, CLIENT_OPTIONS -> showStep(Step.GAME_TYPE);
            case GAME_TYPE, LOBBY, CONNECTED_PLAYERS -> {
                // There is no previous page.
            }
        }
    }

    /**
     * Claims a seat of the saved game the host prepared.
     *
     * @param seat the seat
     */
    public void claimSeat(Seat seat) {
        LobbyViewModel lobby = lobby();
        if (lobby != null && seat != null) {
            lobby.claim(seat);
        }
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

    /**
     * Reads the scenarios and saved games of the local server and shows them for the
     * server-only role.
     */
    private void showServerGames() {
        run("Reading the games...", () -> requireServices().gameLists(), lists -> {
            scenarios.setAll(lists.scenarios());
            savedGames.setAll(lists.savedGames());
            selectFirstMap();
            showStep(Step.MAP_SELECTION);
        });
    }

    /**
     * Selects the first scenario, or the first saved game without scenarios, unless something is
     * selected.
     */
    private void selectFirstMap() {
        if (hasSelectedMap()) {
            return;
        }
        if (!scenarios.isEmpty()) {
            selectedScenario.set(scenarios.getFirst());
        } else if (!savedGames.isEmpty()) {
            selectedSavedGame.set(savedGames.getFirst());
        }
    }

    /**
     * Lets the local server of the server-only role listen.
     */
    private void mapSelectionNext() {
        if (!hasSelectedMap()) {
            showStatus("Select a scenario or saved game.", MessageKind.ERROR);
            return;
        }
        int port;
        try {
            port = parsePort(serverPort.get());
        } catch (IllegalArgumentException e) {
            showStatus(e.getMessage(), MessageKind.ERROR);
            return;
        }
        persistOptions();
        run("Starting server...", () -> requireServices().startHosting(port, null), actualPort -> {
            serverOnlyReady = true;
            showStep(Step.CONNECTED_PLAYERS);
            nextText.set("Start server");
            showStatus("Listening on port " + actualPort + ".", MessageKind.INFO);
        });
    }

    /**
     * Connects to the local or a remote server.
     */
    private void clientOptionsNext() {
        String name = playerName.get();
        if (name == null || name.isEmpty()) {
            showStatus("Please set a name for your player.", MessageKind.ERROR);
            return;
        }
        persistOptions();
        try {
            if (mode.get() == LaunchMode.HOST_GAME) {
                startLocalClient(name, parsePort(serverPort.get()));
            } else {
                String host = remoteHost.get();
                if (host == null || host.isEmpty()) {
                    showStatus("Please enter a host name.", MessageKind.ERROR);
                    return;
                }
                startRemoteClient(name, host, parsePort(remotePort.get()));
            }
        } catch (IllegalArgumentException e) {
            showStatus(e.getMessage(), MessageKind.ERROR);
        }
    }

    /**
     * Starts the chosen game; only the host may. The launcher closes when the world arrives.
     */
    private void lobbyNext() {
        LobbyViewModel lobby = lobby();
        if (lobby == null || !lobby.hostProperty().get()) {
            return;
        }
        showStatus("Starting the game...", MessageKind.INFO);
        lobby.start(selectedScenario.get(), selectedSavedGame.get());
    }

    /**
     * Starts the game of the server-only role, or closes the launcher once it runs.
     */
    private void connectedPlayersNext() {
        if (serverRunning) {
            finished.set(true);
            return;
        }
        String savedGame = selectedSavedGame.get();
        String scenario = selectedScenario.get();
        run("Starting server game...", () -> savedGame != null ? requireServices().loadGame(savedGame)
                : requireServices().startServerGame(scenario), ignored -> {
            serverRunning = true;
            nextText.set("Close");
            showStatus("Server is running. Close this window to stop it.", MessageKind.INFO);
        });
    }

    /**
     * Lets the local server listen with the player as host and connects a client to it.
     *
     * @param name the player's name
     * @param requestedPort the port to listen on
     */
    private void startLocalClient(String name, int requestedPort) {
        run("Starting local game...", () -> requireServices().startHosting(requestedPort, name)
                .thenComposeAsync(port -> connect(name, InetAddress.getLoopbackAddress().getHostAddress(), port,
                        "Could not connect to the local server: "), ui), this::enterLobby);
    }

    /**
     * Connects a client to a remote server.
     *
     * @param name the player's name
     * @param host the server's host
     * @param port the server's port
     */
    private void startRemoteClient(String name, String host, int port) {
        run("Connecting to server...", () -> connect(name, host, port, ""), this::enterLobby);
    }

    /**
     * Shows the lobby of a connected client and starts its game loop, which receives the lobby's
     * state. The launcher is done when the game's world arrives.
     *
     * @param connected the connected game
     */
    private void enterLobby(GameViewModel connected) {
        game.set(connected);
        LobbyViewModel lobby = connected.lobby();
        selectedScenario.set(null);
        selectedSavedGame.set(null);
        bindList(scenarios, connected.files().scenarios());
        bindList(savedGames, connected.files().savedGames());
        lobby.hostProperty().addListener((observable, oldValue, newValue) -> refresh());
        connected.statusMessageProperty().addListener((observable, oldValue, newValue) -> {
            if (currentStep.get() == Step.LOBBY && newValue != null && !newValue.text().isEmpty()) {
                showStatus(newValue.text(), MessageKind.WARNING);
            }
        });
        connected.screenProperty().addListener((observable, oldValue, newValue) -> {
            if (newValue != null) {
                finished.set(true);
            }
        });
        connected.start();
        showStep(Step.LOBBY);
        showStatus(lobby.hostProperty().get()
                ? "Choose a scenario or saved game and start when everybody is here."
                : "Logged on. Wait for the host to start the game.", MessageKind.INFO);
    }

    /**
     * Keeps a list equal to a source list.
     *
     * @param target the list to fill
     * @param source the list to follow
     */
    private void bindList(ObservableList<String> target, ObservableList<String> source) {
        target.setAll(source);
        source.addListener((ListChangeListener<String>) change -> {
            target.setAll(source);
            refresh();
        });
    }

    /**
     * Offers the seats of a saved game the host selected in the lobby.
     *
     * @param savedGame the saved game
     */
    private void prepareSavedGame(String savedGame) {
        LobbyViewModel lobby = lobby();
        if (currentStep.get() == Step.LOBBY && lobby != null && lobby.hostProperty().get()) {
            lobby.prepare(savedGame);
        }
    }

    /**
     * Creates a game and connects its client.
     *
     * @param name the player's name
     * @param host the server's host
     * @param port the server's port
     * @param failurePrefix put before the server's reason for a refused log-on
     * @return the connected game
     */
    private CompletableFuture<GameViewModel> connect(String name, String host, int port, String failurePrefix) {
        GameViewModel newGame = gameFactory.apply(name);
        return newGame.connect(host, port, password.get()).handle((response, error) -> {
            if (error != null) {
                newGame.stop();
                throw error instanceof CompletionException completion ? completion : new CompletionException(error);
            }
            if (!response.success()) {
                newGame.stop();
                throw new IllegalStateException(failurePrefix + response.message());
            }
            return newGame;
        });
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
     * Shows the players connected to the local server.
     *
     * @param names the names
     */
    private void showConnectedPlayers(List<String> names) {
        if (names == null || names.isEmpty()) {
            connectedPlayers.setAll("No players are connected.");
        } else {
            connectedPlayers.setAll(names);
        }
    }

    /**
     * Shows a page.
     *
     * @param step the page
     */
    private void showStep(Step step) {
        currentStep.set(step);
        remoteServerVisible.set(step == Step.CLIENT_OPTIONS && mode.get() == LaunchMode.JOIN_GAME);
        serverPortVisible.set(step == Step.MAP_SELECTION
                || step == Step.CLIENT_OPTIONS && mode.get() == LaunchMode.HOST_GAME);
        backVisible.set(step == Step.MAP_SELECTION || step == Step.CLIENT_OPTIONS);
        if (!serverOnlyReady) {
            nextText.set(switch (step) {
                case LOBBY -> "Start game";
                case CONNECTED_PLAYERS -> "Start";
                case CLIENT_OPTIONS -> "Log on";
                default -> "Next...";
            });
        }
        clearStatus();
        refresh();
    }

    /**
     * Returns whether the local user is the host of the connected server.
     *
     * @return whether the lobby says so
     */
    private boolean isLobbyHost() {
        LobbyViewModel lobby = lobby();
        return lobby != null && lobby.hostProperty().get();
    }

    /**
     * Enables the buttons as the page's values allow and shows the first validation message.
     */
    private void refresh() {
        String validation = validationMessage();
        boolean valid = validation.isEmpty();
        Step step = currentStep.get();
        boolean mayGoOn = step != Step.LOBBY || isLobbyHost();
        mapChoiceEnabled.set(step == Step.MAP_SELECTION || step == Step.LOBBY && isLobbyHost());
        nextEnabled.set(!busy.get() && (serverRunning || valid && mayGoOn));
        backEnabled.set(!busy.get() && (step == Step.MAP_SELECTION || step == Step.CLIENT_OPTIONS));
        if (step == Step.LOBBY && !isLobbyHost()) {
            return;
        }
        if (!busy.get() && !valid) {
            if (statusKind.get() != MessageKind.ERROR) {
                showStatus(validation, MessageKind.ERROR);
            }
        } else if (valid && statusKind.get() == MessageKind.ERROR) {
            clearStatus();
        }
    }

    /**
     * Returns the first validation message of the shown page.
     *
     * @return the message, or an empty string if the page's values are valid
     */
    String validationMessage() {
        return switch (currentStep.get()) {
            case GAME_TYPE, CONNECTED_PLAYERS -> "";
            case MAP_SELECTION -> !hasSelectedMap() ? "Select a scenario or saved game." : invalidPortMessage(serverPort.get());
            case LOBBY -> !hasSelectedMap() ? "Select a scenario or saved game." : "";
            case CLIENT_OPTIONS -> {
                String name = playerName.get();
                if (name == null || name.isEmpty()) {
                    yield "Please set a name for your player.";
                }
                if (mode.get() == LaunchMode.HOST_GAME) {
                    yield invalidPortMessage(serverPort.get());
                }
                String host = remoteHost.get();
                if (host == null || host.isEmpty()) {
                    yield "Please enter a host name.";
                }
                yield invalidPortMessage(remotePort.get());
            }
        };
    }

    /**
     * Returns whether a scenario or a saved game is selected.
     *
     * @return whether a map is selected
     */
    private boolean hasSelectedMap() {
        return selectedScenario.get() != null || selectedSavedGame.get() != null;
    }

    /**
     * Takes the valid field values into the settings and reports changed settings.
     */
    private void persistOptions() {
        ClientSettings changed = settings;
        String name = playerName.get();
        if (name != null && !name.isEmpty()) {
            changed = changed.withPlayerName(name);
        }
        String host = remoteHost.get();
        if (host != null && !host.isEmpty()) {
            changed = changed.withServerHost(host);
        }
        String portText = mode.get() == LaunchMode.JOIN_GAME ? remotePort.get() : serverPort.get();
        if (invalidPortMessage(portText).isEmpty()) {
            changed = changed.withServerPort(parsePort(portText));
        }
        changed = changed.withFullScreen(fullScreen.get());
        if (!changed.equals(settings)) {
            settings = changed;
            settingsChanged.accept(changed);
        }
    }

    /**
     * Returns the message for an invalid port.
     *
     * @param value the entered port
     * @return the message, or an empty string if the port is valid
     */
    private static String invalidPortMessage(String value) {
        try {
            parsePort(value);
            return "";
        } catch (IllegalArgumentException e) {
            return INVALID_PORT;
        }
    }

    /**
     * Parses a TCP port.
     *
     * @param value the entered port
     * @return the port
     * @throws IllegalArgumentException if the value is not a port from 0 to 65535
     */
    public static int parsePort(String value) {
        int port;
        try {
            port = Integer.parseInt(Objects.requireNonNullElse(value, ""));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(INVALID_PORT);
        }
        if (port < 0 || port > 65535) {
            throw new IllegalArgumentException(INVALID_PORT);
        }
        return port;
    }

    /**
     * Returns the operations of the local server.
     *
     * @return the operations
     * @throws IllegalStateException if the role has no local server
     */
    private HostServices requireServices() {
        if (services == null) {
            throw new IllegalStateException("This launcher role has no local server services.");
        }
        return services;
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
        /** The choice of hosting, joining, or only serving a game. */
        GAME_TYPE,
        /** The choice of a scenario or saved game and the server port, for the server-only role. */
        MAP_SELECTION,
        /** The player name, the local server's port or the remote server, and the screen mode. */
        CLIENT_OPTIONS,
        /** The server's lobby: who is logged on, the host's choice of a game, and its seats. */
        LOBBY,
        /** The players connected to the local server, for the server-only role. */
        CONNECTED_PLAYERS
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
