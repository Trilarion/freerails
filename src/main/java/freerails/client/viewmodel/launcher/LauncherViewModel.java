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
import freerails.client.service.host.GameCatalog;
import freerails.client.service.host.HostServices;
import freerails.client.settings.ClientSettings;
import freerails.client.viewmodel.UiResults;
import freerails.client.viewmodel.game.GameViewModel;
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
 * Once a client is connected, {@link #gameProperty()} holds its game; once the launcher is done,
 * {@link #finishedProperty()} turns true.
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
    private final ReadOnlyObjectWrapper<PlayerNameMode> playerNameMode =
            new ReadOnlyObjectWrapper<>(this, "playerNameMode", PlayerNameMode.FREE);
    private final ObservableList<String> playerNameChoices = FXCollections.observableArrayList();
    private final StringProperty selectedPlayerChoice = new SimpleStringProperty(this, "selectedPlayerChoice");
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
    private final ReadOnlyObjectWrapper<GameViewModel> game = new ReadOnlyObjectWrapper<>(this, "game");
    private final ReadOnlyBooleanWrapper finished = new ReadOnlyBooleanWrapper(this, "finished");
    private ClientSettings settings;
    private List<String> allowedPlayerNames;
    private boolean serverOnlyReady;
    private boolean serverRunning;

    /**
     * Creates the launcher.
     *
     * @param services the operations of the local server, or {@code null} for a client-only role
     * @param catalog the scenarios and saved games available on this computer
     * @param forcedMode the launch mode required by the role, or {@code null}
     * @param allowServerOnly whether the server-only mode is available
     * @param settings the user's settings the launcher starts with
     * @param settingsChanged receives the settings whenever the user changes them
     * @param gameFactory creates the game of a player, on the user interface thread
     * @param ui the user interface thread
     */
    public LauncherViewModel(HostServices services, GameCatalog catalog, LaunchMode forcedMode,
                             boolean allowServerOnly, ClientSettings settings,
                             Consumer<ClientSettings> settingsChanged, Function<String, GameViewModel> gameFactory,
                             UiExecutor ui) {
        this.services = services;
        this.forcedMode = forcedMode;
        this.allowServerOnly = allowServerOnly;
        this.settings = Objects.requireNonNull(settings, "settings");
        this.settingsChanged = Objects.requireNonNull(settingsChanged, "settingsChanged");
        this.gameFactory = Objects.requireNonNull(gameFactory, "gameFactory");
        this.ui = Objects.requireNonNull(ui, "ui");
        if (forcedMode != null) {
            mode.set(forcedMode);
        }
        scenarios.setAll(catalog.getScenarioNames());
        savedGames.setAll(catalog.getSaveGameNames());
        if (!scenarios.isEmpty()) {
            selectedScenario.set(scenarios.getFirst());
        } else if (!savedGames.isEmpty()) {
            selectedSavedGame.set(savedGames.getFirst());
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
            }
            refresh();
        });
        for (StringProperty field : List.of(serverPort, playerName, selectedPlayerChoice, remoteHost, remotePort)) {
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
     * Returns the scenarios.
     *
     * @return the scenario names
     */
    public ObservableList<String> scenarios() {
        return scenarios;
    }

    /**
     * Returns the saved games.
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
     * Returns the selected saved game; selecting one clears the selected scenario.
     *
     * @return the property
     */
    public StringProperty selectedSavedGameProperty() {
        return selectedSavedGame;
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
     * Returns the typed player name.
     *
     * @return the property
     */
    public StringProperty playerNameProperty() {
        return playerName;
    }

    /**
     * Returns how the player name is chosen.
     *
     * @return the property
     */
    public ReadOnlyObjectProperty<PlayerNameMode> playerNameModeProperty() {
        return playerNameMode.getReadOnlyProperty();
    }

    /**
     * Returns the player names of a saved game to choose from.
     *
     * @return the names
     */
    public ObservableList<String> playerNameChoices() {
        return playerNameChoices;
    }

    /**
     * Returns the chosen player name of a saved game.
     *
     * @return the property
     */
    public StringProperty selectedPlayerChoiceProperty() {
        return selectedPlayerChoice;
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
     * Returns the names of the players connected to the local server.
     *
     * @return the names, or a line saying that none is connected
     */
    public ObservableList<String> connectedPlayers() {
        return connectedPlayers;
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
     * Returns the game of the connected client, or {@code null}.
     *
     * @return the property
     */
    public ReadOnlyObjectProperty<GameViewModel> gameProperty() {
        return game.getReadOnlyProperty();
    }

    /**
     * Returns whether the launcher is done and its window may close. The game, if any, is then
     * started.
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
            case GAME_TYPE -> showStep(mode.get() == LaunchMode.JOIN_GAME ? Step.CLIENT_OPTIONS : Step.MAP_SELECTION);
            case MAP_SELECTION -> mapSelectionNext();
            case CLIENT_OPTIONS -> clientOptionsNext();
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
            case MAP_SELECTION -> showStep(Step.GAME_TYPE);
            case CLIENT_OPTIONS -> showStep(mode.get() == LaunchMode.JOIN_GAME ? Step.GAME_TYPE : Step.MAP_SELECTION);
            case GAME_TYPE, CONNECTED_PLAYERS -> {
                // There is no previous page.
            }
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
     * Loads the selected saved game or starts the server-only role.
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
        String savedGame = selectedSavedGame.get();
        if (mode.get() == LaunchMode.SERVER_ONLY) {
            startServerOnly(port, savedGame);
        } else if (savedGame != null) {
            run("Loading saved game...",
                    () -> requireServices().loadGame(savedGame).thenCompose(ignored -> requireServices().playerNames()),
                    names -> {
                        allowedPlayerNames = List.copyOf(names);
                        updatePlayerNameChoices();
                        showStep(Step.CLIENT_OPTIONS);
                    });
        } else {
            allowedPlayerNames = null;
            updatePlayerNameChoices();
            showStep(Step.CLIENT_OPTIONS);
        }
    }

    /**
     * Connects to the local or a remote server.
     */
    private void clientOptionsNext() {
        String name = selectedPlayerName();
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
     * Starts the game of the server-only role or of the hosted game.
     */
    private void connectedPlayersNext() {
        boolean savedGameSelected = selectedSavedGame.get() != null;
        String scenario = selectedScenario.get();
        if (mode.get() == LaunchMode.SERVER_ONLY) {
            if (serverRunning) {
                finished.set(true);
                return;
            }
            run("Starting server game...", () -> startGame(savedGameSelected, scenario), ignored -> {
                serverRunning = true;
                nextText.set("Close");
                showStatus("Server is running. Close this window to stop it.", MessageKind.INFO);
            });
            return;
        }
        GameViewModel current = game.get();
        if (current == null) {
            showStatus("The local client is not connected.", MessageKind.ERROR);
            return;
        }
        run("Starting game...", () -> startGame(savedGameSelected, scenario), ignored -> {
            current.start();
            finished.set(true);
        });
    }

    /**
     * Starts the scenario on the local server, unless a saved game was loaded.
     *
     * @param savedGameSelected whether a saved game was loaded
     * @param scenario the scenario
     * @return completes when the game is started
     */
    private CompletableFuture<Void> startGame(boolean savedGameSelected, String scenario) {
        return savedGameSelected ? CompletableFuture.completedFuture(null) : requireServices().startServerGame(scenario);
    }

    /**
     * Loads a saved game if one is selected, lets the server listen, and shows the connected
     * players.
     *
     * @param port the port to listen on
     * @param savedGame the saved game, or {@code null} for a new scenario
     */
    private void startServerOnly(int port, String savedGame) {
        run("Starting server...", () -> {
            HostServices host = requireServices();
            CompletableFuture<Void> loaded = savedGame == null ? CompletableFuture.completedFuture(null)
                    : host.loadGame(savedGame);
            return loaded.thenCompose(ignored -> host.startHosting(port))
                    .thenCompose(actualPort -> host.playerNames().thenApply(names -> new ServerSetup(actualPort, names)));
        }, setup -> {
            serverOnlyReady = true;
            showConnectedPlayers(setup.playerNames());
            showStep(Step.CONNECTED_PLAYERS);
            nextText.set("Start server");
            showStatus("Listening on port " + setup.port() + ".", MessageKind.INFO);
        });
    }

    /**
     * Lets the local server listen and connects a client to it.
     *
     * @param name the player's name
     * @param requestedPort the port to listen on
     */
    private void startLocalClient(String name, int requestedPort) {
        run("Starting local game...", () -> requireServices().startHosting(requestedPort)
                .thenComposeAsync(port -> connect(name, InetAddress.getLoopbackAddress().getHostAddress(), port,
                        "Could not connect to the local server: "), ui), connected -> {
            game.set(connected);
            showStep(Step.CONNECTED_PLAYERS);
            showStatus("Connected to the local server. Start when ready.", MessageKind.INFO);
        });
    }

    /**
     * Connects a client to a remote server and starts its game.
     *
     * @param name the player's name
     * @param host the server's host
     * @param port the server's port
     */
    private void startRemoteClient(String name, String host, int port) {
        run("Connecting to server...", () -> connect(name, host, port, ""), connected -> {
            game.set(connected);
            connected.start();
            showStatus("Logged on and waiting for the game to start.", MessageKind.INFO);
            finished.set(true);
        });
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
        return newGame.connect(host, port).handle((response, error) -> {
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
     * Returns the selected player name.
     *
     * @return the name, or {@code null}
     */
    String selectedPlayerName() {
        return playerNameMode.get() == PlayerNameMode.CHOICE ? selectedPlayerChoice.get() : playerName.get();
    }

    /**
     * Updates how the player name is chosen: freely, or from the players of a saved game.
     */
    private void updatePlayerNameChoices() {
        if (allowedPlayerNames == null) {
            playerNameMode.set(PlayerNameMode.FREE);
        } else if (allowedPlayerNames.size() == 1) {
            playerName.set(allowedPlayerNames.getFirst());
            playerNameMode.set(PlayerNameMode.FIXED);
        } else {
            playerNameChoices.setAll(allowedPlayerNames);
            selectedPlayerChoice.set(allowedPlayerNames.isEmpty() ? null : allowedPlayerNames.getFirst());
            playerNameMode.set(PlayerNameMode.CHOICE);
        }
        refresh();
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
        backVisible.set(step != Step.GAME_TYPE && step != Step.CONNECTED_PLAYERS);
        if (!serverOnlyReady) {
            nextText.set(step == Step.CONNECTED_PLAYERS ? "Start" : "Next...");
        }
        clearStatus();
        refresh();
    }

    /**
     * Enables the buttons as the page's values allow and shows the first validation message.
     */
    private void refresh() {
        String validation = validationMessage();
        boolean valid = validation.isEmpty();
        Step step = currentStep.get();
        nextEnabled.set(!busy.get() && (serverRunning || valid));
        backEnabled.set(!busy.get() && step != Step.GAME_TYPE && step != Step.CONNECTED_PLAYERS && !serverRunning);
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
            case CLIENT_OPTIONS -> {
                if (allowedPlayerNames != null && allowedPlayerNames.isEmpty()) {
                    yield "No players are available in this saved game.";
                }
                String name = selectedPlayerName();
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
        String name = selectedPlayerName();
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
        /** The choice of a scenario or saved game and the server port. */
        MAP_SELECTION,
        /** The player name, the remote server, and the screen mode. */
        CLIENT_OPTIONS,
        /** The players connected to the local server. */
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

    /** How the player name is chosen. */
    public enum PlayerNameMode {
        /** The name is typed. */
        FREE,
        /** The saved game has one player, whose name is shown but cannot be changed. */
        FIXED,
        /** The name is chosen from the players of the saved game. */
        CHOICE
    }

    /**
     * The port the server listens on and its players.
     *
     * @param port the port
     * @param playerNames the player names
     */
    private record ServerSetup(int port, List<String> playerNames) {}
}
