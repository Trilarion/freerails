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

package freerails.client.viewmodel.game;

import freerails.client.render.asset.ZoomLevel;
import freerails.client.render.terrain.TerrainStyle;
import freerails.client.settings.MapStyle;
import freerails.client.concurrent.UiExecutor;
import freerails.client.service.game.GameActions;
import freerails.client.service.game.GameQueries;
import freerails.client.service.notification.GameEvent;
import freerails.client.session.SessionListener;
import freerails.client.viewmodel.UiResults;
import freerails.client.viewmodel.map.MapGeometry;
import freerails.client.viewmodel.map.MapViewModel;
import freerails.model.simulation.Speed;
import freerails.move.MoveStatus;
import freerails.network.LogOnResponse;
import freerails.client.service.game.StatusSnapshot;
import freerails.client.viewmodel.map.GameOptions;
import freerails.client.service.game.ServerCommands;
import freerails.client.runtime.ClientLoad;
import freerails.client.runtime.GameClient;
import freerails.client.runtime.GameClientListener;
import freerails.client.runtime.StartedGame;

import java.util.function.Consumer;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

/**
 * The game window's view of a {@link GameClient}: the title, the status bar, the speed, and the
 * view models of each new game as a {@link GameViewModelSet}, with the commands of the window.
 * Its properties are confined to the user interface thread.
 */
public final class GameViewModel {

    private final GameClient client;
    private final UiExecutor ui;
    private final GameOptions gameOptions;
    private final GameActions actions;
    private final GameQueries queries;
    private final GameFilesViewModel files;
    private final ServerViewModel server;
    private final ServerCommands serverCommands;
    private final DiagnosticsViewModel diagnostics;
    /** Whether the game was stopped, so that the game thread takes no more tasks. */
    private volatile boolean stopped;
    private final ReadOnlyStringWrapper title = new ReadOnlyStringWrapper(this, "title", "Freerails");
    private final ReadOnlyObjectWrapper<StatusMessage> statusMessage = new ReadOnlyObjectWrapper<>(this, "statusMessage",
            new StatusMessage("Waiting for the game to start...", null));
    private final ReadOnlyObjectWrapper<GameViewModelSet> viewModels = new ReadOnlyObjectWrapper<>(this, "viewModels");
    private final ReadOnlyObjectWrapper<Speed> speed = new ReadOnlyObjectWrapper<>(this, "speed");
    private final ReadOnlyBooleanWrapper host = new ReadOnlyBooleanWrapper(this, "host");

    /**
     * Creates the view model of a client.
     *
     * @param client the client, not yet connected
     * @param gameOptions what the user switched on, which the window's menu changes
     * @param ui the user interface thread
     */
    public GameViewModel(GameClient client, GameOptions gameOptions, UiExecutor ui) {
        this.client = Objects.requireNonNull(client, "client");
        this.gameOptions = Objects.requireNonNull(gameOptions, "gameOptions");
        this.ui = Objects.requireNonNull(ui, "ui");
        actions = client.actions();
        queries = client.queries();
        serverCommands = client.serverCommands();
        files = new GameFilesViewModel(serverCommands, client.messages(), ui, this::showError);
        server = new ServerViewModel(serverCommands, host.getReadOnlyProperty(), ui, this::showError);
        diagnostics = new DiagnosticsViewModel(
                () -> stopped ? CompletableFuture.completedFuture(ClientLoad.NONE) : client.measureLoad(),
                gameOptions.showDiagnosticsProperty(), ui, this::showError);
        client.setListener(new ClientEvents());
        client.subscribeToSession(server, ui);
        client.subscribeToSession(new ServerEvents(), ui);
        client.subscribeToEvents(this::showInStatusBar, ui);
        gameOptions.playSoundsProperty().addListener((observable, oldValue, newValue) ->
                client.setSoundsEnabled(newValue));
        client.setSoundsEnabled(gameOptions.playSoundsProperty().get());
        gameOptions.mapStyleProperty().addListener((observable, oldValue, newValue) ->
                client.setTerrainStyle(terrainStyle(newValue)));
        client.setTerrainStyle(terrainStyle(gameOptions.mapStyleProperty().get()));
    }

    /**
     * Returns how the terrain is drawn in a look of the map.
     *
     * @param style the look the user chose
     * @return the look of the terrain
     */
    private static TerrainStyle terrainStyle(MapStyle style) {
        return switch (style) {
            case NATURAL -> TerrainStyle.NATURAL;
            case VINTAGE -> TerrainStyle.VINTAGE;
        };
    }

    /**
     * Returns the player's name.
     *
     * @return the name
     */
    public String playerName() {
        return client.playerName();
    }

    /**
     * Returns the title of the game window.
     *
     * @return the property
     */
    public ReadOnlyStringProperty titleProperty() {
        return title.getReadOnlyProperty();
    }

    /**
     * Returns the message of the status bar.
     *
     * @return the property; its value is never null
     */
    public ReadOnlyObjectProperty<StatusMessage> statusMessageProperty() {
        return statusMessage.getReadOnlyProperty();
    }

    /**
     * Returns the view models of the current game, or {@code null} without one: before the first
     * game, and while the server runs a game in which the player has no seat.
     *
     * @return the property
     */
    public ReadOnlyObjectProperty<GameViewModelSet> viewModelsProperty() {
        return viewModels.getReadOnlyProperty();
    }

    /**
     * Returns the game speed.
     *
     * @return the property
     */
    public ReadOnlyObjectProperty<Speed> speedProperty() {
        return speed.getReadOnlyProperty();
    }

    /**
     * Returns whether the player is the host, who may start games and change the speed.
     *
     * @return the property
     */
    public ReadOnlyBooleanProperty hostProperty() {
        return host.getReadOnlyProperty();
    }

    /**
     * Returns the display options, which outlive the games.
     *
     * @return the display options
     */
    public GameOptions gameOptions() {
        return gameOptions;
    }

    /**
     * Returns the game files, which outlive the games.
     *
     * @return the view model
     */
    public GameFilesViewModel files() {
        return files;
    }

    /**
     * Returns the server as the local user sees it: who is logged on, the seats, and what the
     * user and the host can do about them. It outlives the games.
     *
     * @return the view model
     */
    public ServerViewModel server() {
        return server;
    }

    /**
     * Returns the diagnostics of the client, which outlive the games.
     *
     * @return the view model
     */
    public DiagnosticsViewModel diagnostics() {
        return diagnostics;
    }

    /**
     * Returns the commands about the server's games.
     *
     * @return the commands
     */
    public ServerCommands serverCommands() {
        return serverCommands;
    }

    /**
     * Adds a listener of what the server says, run on the user interface thread. Added before
     * {@link #start()}, it misses nothing.
     *
     * @param listener the listener
     */
    public void subscribeToSession(SessionListener listener) {
        client.subscribeToSession(listener, ui);
    }

    /**
     * Connects to a server on the game thread and logs on with the player's name.
     *
     * @param serverHost the server's host name or address
     * @param port the server's port
     * @param token the token the server gave the user before, or {@code null} for a new user
     * @return the server's answer
     */
    public CompletableFuture<LogOnResponse> connect(String serverHost, int port, String token) {
        return connect(serverHost, port, token, null);
    }

    /**
     * Logs on to a server as its host.
     *
     * @param serverHost the server's host name or address
     * @param port the server's port
     * @param token the token the server gave the user before, or {@code null} for a new user
     * @param hostToken the server's host token, or {@code null} or blank for none
     * @return the server's answer, with the token to keep for this server
     */
    public CompletableFuture<LogOnResponse> connect(String serverHost, int port, String token,
                                                    String hostToken) {
        return client.connect(serverHost, port, token, hostToken);
    }

    /**
     * Starts the game loop once.
     *
     * @throws IllegalStateException if the loop was started or stopped before
     */
    public void start() {
        client.start();
    }

    /**
     * Ends the game once: on the game thread, it stops the game loop and rendering and disconnects
     * from the server; then the game thread ends. May be called from any thread; it waits for the
     * game thread unless called there.
     */
    public void stop() {
        // Updates may still wait for the user interface thread; they must not ask the game thread any more.
        stopped = true;
        client.stop();
    }

    /**
     * Changes the game speed.
     *
     * @param newSpeed the speed
     */
    public void setSpeed(Speed newSpeed) {
        report(actions.setSpeed(newSpeed));
    }

    /**
     * Pauses the game, or resumes it at the speed it had before.
     */
    public void togglePause() {
        report(actions.togglePause());
    }

    /**
     * Shows the failure of a move.
     *
     * @param result the result
     */
    private void report(CompletableFuture<MoveStatus> result) {
        UiResults.handle(result, ui, status -> {
            if (!status.isSuccess()) {
                showError(status.getMessage());
            }
        }, this::showError);
    }

    /**
     * Shows an error in the status bar until another message replaces it.
     *
     * @param message the error
     */
    public void showError(String message) {
        statusMessage.set(new StatusMessage(message, null));
    }

    /**
     * Shows the report of the selected train, or says that one has to be selected.
     *
     * @param show shows the report and returns when it is closed
     */
    public void showTrainReport(Consumer<TrainReportViewModel> show) {
        GameViewModelSet current = viewModels.get();
        if (current == null) {
            showError("Select a train to view its report.");
            return;
        }
        current.showReportOfSelectedTrain(show);
    }

    /**
     * Opens the player manual, or says that it is missing.
     *
     * @param browser shows the page with an address in the system browser
     */
    public void openManual(Consumer<String> browser) {
        Manual.find().ifPresentOrElse(page -> browser.accept(page.toString()),
                () -> showError("The manual is missing in this installation."));
    }

    /**
     * Reads the date, cash, speed, trains, and tile texts again.
     */
    private void refresh() {
        GameViewModelSet current = viewModels.get();
        if (current == null || stopped) {
            return;
        }
        UiResults.handle(queries.statusSnapshot(), ui, this::showStatus, this::showError);
        current.refresh();
    }

    /**
     * Shows a status snapshot.
     *
     * @param snapshot the snapshot
     */
    private void showStatus(StatusSnapshot snapshot) {
        GameViewModelSet current = viewModels.get();
        if (current != null) {
            current.statusBar().show(snapshot);
        }
        title.set(snapshot.railroadName() + " - Freerails");
        speed.set(snapshot.speed());
        host.set(snapshot.host());
    }

    /**
     * Reads the names on the map again.
     */
    private void refreshLabels() {
        GameViewModelSet current = viewModels.get();
        if (current != null && !stopped) {
            current.map().refreshLabels();
        }
    }

    /**
     * Shows a new game.
     *
     * @param game the game
     */
    private void showGame(StartedGame game) {
        if (stopped) {
            return;
        }
        MapGeometry geometry = new MapGeometry(game.mapSize(), ZoomLevel.CLOSE, game.renderer().overviewScale());
        MapViewModel map = new MapViewModel(geometry, game.construction(), game.renderer()::request,
                queries::mapLabels, gameOptions, ui, this::showError);
        GameViewModelSet next = new GameViewModelSet(map, game.construction(), actions, queries, ui,
                this::showError);
        next.buildPanel().load(game.trackTypes());
        next.setSideOnImages(game.sideOnImages());
        // The map view centers on the cursor when it is first shown.
        map.cursorProperty().set(game.startTile());
        statusMessage.set(new StatusMessage("", null));
        viewModels.set(next);
        map.refreshLabels();
        refresh();
    }

    /**
     * Shows the server's messages and rejections in the status bar for a few seconds.
     *
     * @param event a game event
     */
    private void showInStatusBar(GameEvent event) {
        switch (event) {
            case GameEvent.ServerMessageEvent(String message) ->
                    statusMessage.set(new StatusMessage(message, Duration.ofSeconds(8)));
            case GameEvent.MoveRejectedEvent(String reason) ->
                    statusMessage.set(new StatusMessage("Rejected by the server: " + reason, Duration.ofSeconds(6)));
            default -> {
                // shown elsewhere
            }
        }
    }

    /** Follows the client on the game thread and carries what happens to the user interface. */
    private final class ClientEvents implements GameClientListener {

        @Override
        public void loggedOn(boolean localUserIsHost) {
            ui.execute(() -> host.set(localUserIsHost));
        }

        @Override
        public void gameStarted(StartedGame game) {
            ui.execute(() -> showGame(game));
        }

        @Override
        public void gameRefreshed() {
            ui.execute(GameViewModel.this::refresh);
        }

        @Override
        public void mapChanged() {
            ui.execute(GameViewModel.this::refreshLabels);
        }

        @Override
        public void cursorMessage(String message) {
            ui.execute(() -> {
                GameViewModelSet current = viewModels.get();
                if (current != null) {
                    current.map().cursorMessageProperty().set(message);
                }
            });
        }

        @Override
        public void gameClosed(String reason) {
            ui.execute(() -> {
                // Without a game there is nothing to close; the lobby shows that a game runs.
                if (viewModels.get() != null) {
                    viewModels.set(null);
                    statusMessage.set(new StatusMessage(reason, null));
                }
            });
        }

        @Override
        public void failed(String message) {
            ui.execute(() -> showError(message));
        }
    }

    /** Follows what the server says besides the games, on the user interface thread. */
    private final class ServerEvents implements SessionListener {

        @Override
        public void gameListsChanged(List<String> scenarios, List<String> savedGames) {
            files.gameListsChanged(scenarios, savedGames);
        }

        @Override
        public void connectionLost(IOException cause) {
            showError("The connection to the server was lost: " + cause.getMessage());
        }
    }

    /**
         * A message of the status bar. Each message is a new object, so showing the same text again
         * is a change the view sees. It is not a record, as equal messages would be no change.
         */
        public record StatusMessage(String text, Duration duration) {

            /**
             * Creates a message.
             *
             * @param text     the text, empty for none
             * @param duration how long the message stays, or {@code null} until another replaces it
             */
            public StatusMessage(String text, Duration duration) {
                this.text = Objects.requireNonNull(text, "text");
                this.duration = duration;
            }

            /**
             * Returns the text.
             *
             * @return the text, empty for none
             */
            @Override
            public String text() {
                return text;
            }

            /**
             * Returns how long the message stays.
             *
             * @return the duration, or {@code null} until another message replaces it
             */
            @Override
            public Duration duration() {
                return duration;
            }
        }
}
