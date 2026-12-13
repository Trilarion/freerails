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
import freerails.client.settings.ClientSettings;
import freerails.client.settings.ServerTokens;
import freerails.client.viewmodel.UiResults;
import freerails.client.viewmodel.game.GameViewModel;
import freerails.network.message.SetSeatsCommandToClient.Seat;
import freerails.client.service.host.LocalServer;
import freerails.client.viewmodel.game.ServerViewModel;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.SimpleObjectProperty;
import org.tinylog.Logger;

import java.net.InetAddress;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The launcher: its pages, its buttons, and the operations that start a server or connect to one.
 * The values the user enters are its {@link LaunchForm} and the chosen game its {@link GameChoice}.
 * The operations run asynchronously and report back through the {@link UiExecutor}. Confined to the
 * user interface thread.
 * <p>
 * Hosting, joining, and serving a game work the same way: the player enters a name and the server
 * (hosting and serving start a local server first, which is only started and not controlled),
 * the client logs on to the server's lobby, and on the lobby page the player joins the game, a step
 * of its own: before a game starts by joining the list of players of the next new game, later by
 * taking an open seat. The host chooses a scenario or a saved game, with some open seats for
 * latecomers, and starts the game. A player who hosts joins automatically. The server-only role is
 * a host client that does not show the game: its launcher stays on the lobby page while the game
 * runs. Once a client is connected, {@link #gameProperty()} holds its game; once its world
 * arrives, or the launcher of the server-only role is closed, {@link #finishedProperty()} turns
 * true.
 */
public final class LauncherViewModel {

    private final LocalServer localServer;
    private final ServerTokens tokens;
    private final LaunchMode forcedMode;
    private final boolean allowServerOnly;
    private final Function<String, GameViewModel> gameFactory;
    private final UiExecutor ui;
    private final ReadOnlyObjectWrapper<Step> currentStep = new ReadOnlyObjectWrapper<>(this, "currentStep", Step.GAME_TYPE);
    private final ObjectProperty<LaunchMode> mode = new SimpleObjectProperty<>(this, "mode", LaunchMode.HOST_GAME);
    private final LaunchForm form;
    private final GameChoice choice = new GameChoice();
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
    private ServerViewModel lobby;
    private boolean serverRunning;

    /**
     * Creates the launcher.
     *
     * @param localServer the operations of the local server, or {@code null} for a client-only role
     * @param tokens the tokens the servers gave this user
     * @param forcedMode the launch mode required by the role, or {@code null}
     * @param allowServerOnly whether the server-only mode is available
     * @param settings the user's settings the launcher starts with
     * @param settingsChanged receives the settings whenever the user changes them
     * @param gameFactory creates the game of a player, on the user interface thread
     * @param ui the user interface thread
     */
    public LauncherViewModel(LocalServer localServer, ServerTokens tokens, LaunchMode forcedMode,
                             boolean allowServerOnly, ClientSettings settings,
                             Consumer<ClientSettings> settingsChanged,
                             Function<String, GameViewModel> gameFactory, UiExecutor ui) {
        this.localServer = localServer;
        this.tokens = Objects.requireNonNull(tokens, "tokens");
        this.forcedMode = forcedMode;
        this.allowServerOnly = allowServerOnly;
        this.gameFactory = Objects.requireNonNull(gameFactory, "gameFactory");
        this.ui = Objects.requireNonNull(ui, "ui");
        if (forcedMode != null) {
            mode.set(forcedMode);
        } else if (localServer == null) {
            mode.set(LaunchMode.JOIN_GAME);
        }
        form = new LaunchForm(mode, settings, settingsChanged);

        form.onChange(this::refresh);
        choice.selectedScenarioProperty().addListener((observable, oldValue, newValue) -> refresh());
        choice.selectedSavedGameProperty().addListener((observable, oldValue, newValue) -> {
            if (newValue != null) {
                prepareSavedGame(newValue);
            }
            refresh();
        });
        mode.addListener((observable, oldValue, newValue) -> refresh());
        showStep(Step.GAME_TYPE);
    }

    /**
     * Returns the values the user enters.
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
     * Returns whether a launch mode may be chosen.
     *
     * @param launchMode the mode
     * @return whether it may be chosen
     */
    public boolean isModeSelectable(LaunchMode launchMode) {
        if (forcedMode != null) {
            return launchMode == forcedMode;
        }
        if (launchMode != LaunchMode.JOIN_GAME && localServer == null) {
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
     * Returns whether the scenario and saved game may be chosen: for the host in the lobby.
     *
     * @return the property
     */
    public ReadOnlyBooleanProperty mapChoiceEnabledProperty() {
        return mapChoiceEnabled.getReadOnlyProperty();
    }

    /**
     * Returns the server's lobby, once a client is connected.
     *
     * @return the lobby, or {@code null} before a client is connected
     */
    public ServerViewModel lobby() {
        return lobby;
    }

    /**
     * Returns the number of open seats a new game gets besides those of the players who joined,
     * which latecomers can take. Only the host starts games.
     *
     * @return the property, or {@code null} before a client is connected
     */
    public IntegerProperty extraSeatsProperty() {
        GameViewModel connected = game.get();
        return connected == null ? null : connected.files().extraSeatsProperty();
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
            case GAME_TYPE -> showStep(Step.CLIENT_OPTIONS);
            case CLIENT_OPTIONS -> clientOptionsNext();
            case LOBBY -> lobbyNext();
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
            case CLIENT_OPTIONS -> showStep(Step.GAME_TYPE);
            case GAME_TYPE, LOBBY -> {
                // There is no previous page.
            }
        }
    }

    /**
     * Joins the game: before a game starts, the user will play the next new game; otherwise the
     * user takes the first open seat.
     */
    public void joinGame() {
        if (lobby != null) {
            lobby.join();
        }
    }

    /**
     * Takes an open seat of the prepared saved game or of the running game.
     *
     * @param seat the seat
     */
    public void takeSeat(Seat seat) {
        if (lobby != null && seat != null) {
            lobby.take(seat);
        }
    }

    /** Leaves the game and stays logged on. */
    public void leaveGame() {
        if (lobby != null) {
            lobby.leave();
        }
    }

    /**
     * Changes the user's name without logging on again.
     *
     * @param name the new name
     */
    public void rename(String name) {
        if (lobby != null) {
            lobby.rename(name);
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
     * Connects to the local or a remote server.
     */
    private void clientOptionsNext() {
        String message = form.playerMessage();
        if (!message.isEmpty()) {
            showStatus(message, MessageKind.ERROR);
            return;
        }
        form.persist();
        String name = form.playerNameProperty().get();
        if (mode.get() != LaunchMode.JOIN_GAME) {
            startLocalClient(name, LaunchForm.parsePort(form.serverPortProperty().get()));
        } else {
            startRemoteClient(name, form.remoteHostProperty().get(),
                    LaunchForm.parsePort(form.remotePortProperty().get()));
        }
    }

    /**
     * Starts the chosen game; only the host may. The launcher closes when the world arrives, or
     * in the server-only role when the user closes it after the game runs.
     */
    private void lobbyNext() {
        if (serverRunning) {
            finished.set(true);
            return;
        }
        if (!isLobbyHost()) {
            return;
        }
        showStatus("Starting the game...", MessageKind.INFO);
        lobby.start(choice.selectedScenarioProperty().get(), choice.selectedSavedGameProperty().get(),
                Math.max(0, extraSeatsProperty().get()));
    }

    /**
     * Starts the local server and then joins it with the server's host token, as a client joins any
     * server. Starting is all the application does for the local server; the client does the rest.
     *
     * @param name the player's name
     * @param requestedPort the port to listen on
     */
    private void startLocalClient(String name, int requestedPort) {
        run("Starting local server...", () -> requireServices()
                .start(requestedPort, form.openToNetworkProperty().get())
                .thenComposeAsync(started -> join(name, InetAddress.getLoopbackAddress().getHostAddress(),
                        started.port(), started.hostToken()), ui),
                connected -> {
                    connected.server().setInsideApplication();
                    enterLobby(connected);
                });
    }

    /**
     * Joins a server that is already running, remote or local, with the host token the user
     * entered, if any.
     *
     * @param name the player's name
     * @param host the server's host
     * @param port the server's port
     */
    private void startRemoteClient(String name, String host, int port) {
        run("Connecting to server...", () -> join(name, host, port, form.hostTokenProperty().get()),
                this::enterLobby);
    }

    /**
     * Shows the lobby of a connected client and starts its game loop, which receives the lobby's
     * state. The launcher is done when the game's world arrives.
     *
     * @param connected the connected game
     */
    private void enterLobby(GameViewModel connected) {
        lobby = connected.server();
        game.set(connected);
        choice.clear();
        choice.follow(connected.files().scenarios(), connected.files().savedGames(), this::refresh);
        lobby.hostProperty().addListener((observable, oldValue, newValue) -> refresh());
        connected.statusMessageProperty().addListener((observable, oldValue, newValue) -> {
            if (currentStep.get() == Step.LOBBY && newValue != null && !newValue.text().isEmpty()) {
                showStatus(newValue.text(), MessageKind.WARNING);
            }
        });
        connected.viewModelsProperty().addListener((observable, oldValue, newValue) -> {
            if (newValue == null) {
                return;
            }
            if (mode.get() == LaunchMode.SERVER_ONLY) {
                serverRunning = true;
                nextText.set("Close");
                showStatus("Server is running. Close this window to stop it.", MessageKind.INFO);
                refresh();
            } else {
                finished.set(true);
            }
        });
        connected.start();
        showStep(Step.LOBBY);
        if (mode.get() == LaunchMode.HOST_GAME) {
            // Whoever hosts a game plays it; the others join it themselves.
            lobby.join();
        }
        showStatus(lobby.hostProperty().get()
                ? "Choose a scenario or saved game and start when everybody has joined."
                : "Logged on. Join the game, then wait for the host to start it.", MessageKind.INFO);
    }

    /**
     * Offers the seats of a saved game the host selected in the lobby.
     *
     * @param savedGame the saved game
     */
    private void prepareSavedGame(String savedGame) {
        if (currentStep.get() == Step.LOBBY && isLobbyHost()) {
            lobby.prepare(savedGame);
        }
    }

    /**
     * Creates a game and joins a server with its client: the one way a client reaches a server.
     *
     * @param name the player's name
     * @param host the server's host
     * @param port the server's port
     * @param hostToken the server's host token, or { null} or blank for none
     * @return the connected game
     */
    private CompletableFuture<GameViewModel> join(String name, String host, int port, String hostToken) {
        GameViewModel newGame = gameFactory.apply(name);
        String token = tokens.get(host, port).orElse(null);
        return newGame.connect(host, port, token, hostToken).handle((response, error) -> {
            if (error != null) {
                newGame.stop();
                throw error instanceof CompletionException completion ? completion : new CompletionException(error);
            }
            if (!response.success()) {
                newGame.stop();
                throw new IllegalStateException(response.message());
            }
            tokens.put(host, port, response.token());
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
     * Shows a page.
     *
     * @param step the page
     */
    private void showStep(Step step) {
        currentStep.set(step);
        remoteServerVisible.set(step == Step.CLIENT_OPTIONS && mode.get() == LaunchMode.JOIN_GAME);
        serverPortVisible.set(step == Step.CLIENT_OPTIONS && mode.get() != LaunchMode.JOIN_GAME);
        backVisible.set(step == Step.CLIENT_OPTIONS);
        nextText.set(switch (step) {
            case LOBBY -> serverRunning ? "Close" : "Start game";
            case CLIENT_OPTIONS -> "Log on";
            case GAME_TYPE -> "Next...";
        });
        clearStatus();
        refresh();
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
     * Enables the buttons as the page's values allow and shows the first validation message.
     */
    private void refresh() {
        String validation = validationMessage();
        boolean valid = validation.isEmpty();
        Step step = currentStep.get();
        boolean mayGoOn = step != Step.LOBBY || isLobbyHost();
        mapChoiceEnabled.set(step == Step.LOBBY && isLobbyHost());
        nextEnabled.set(!busy.get() && (serverRunning || valid && mayGoOn));
        backEnabled.set(!busy.get() && step == Step.CLIENT_OPTIONS);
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
        String noGame = "Select a scenario or saved game.";
        return switch (currentStep.get()) {
            case GAME_TYPE -> "";
            case LOBBY -> choice.isMade() ? "" : noGame;
            case CLIENT_OPTIONS -> form.playerMessage();
        };
    }

    /**
     * Returns the operations of the local server.
     *
     * @return the operations
     * @throws IllegalStateException if the role has no local server
     */
    private LocalServer requireServices() {
        if (localServer == null) {
            throw new IllegalStateException("This launcher role has no local server services.");
        }
        return localServer;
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
        /** The player name, the local server's port or the remote server, and the screen mode. */
        CLIENT_OPTIONS,
        /** The server's lobby: who is logged on, the host's choice of a game, and its seats. */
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
