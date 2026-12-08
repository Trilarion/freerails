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

import freerails.client.concurrent.GameExecutor;
import freerails.client.concurrent.UiExecutor;
import freerails.client.render.asset.GraphicsAssets;
import freerails.client.render.asset.TileSetGraphicsAssets;
import freerails.client.render.map.MapFrameRenderer;
import freerails.client.render.map.MapRenderer;
import freerails.client.render.map.detail.DetailMapRenderer;
import freerails.client.render.map.overview.OverviewMapRenderer;
import freerails.client.service.audio.SoundService;
import freerails.client.service.construction.ConstructionService;
import freerails.client.service.construction.TrackChange;
import freerails.client.service.game.GameActions;
import freerails.client.service.game.GameQueries;
import freerails.client.service.game.GameQueries.StatusSnapshot;
import freerails.client.service.game.GameQueries.TrackChoice;
import freerails.client.service.notification.GameEvent;
import freerails.client.service.notification.GameEventNotifier;
import freerails.client.service.notification.GameMessages;
import freerails.client.service.notification.SoundEffects;
import freerails.client.session.ClientSession;
import freerails.client.session.GameLoop;
import freerails.client.session.GameThread;
import freerails.client.session.SessionListener;
import freerails.client.viewmodel.UiResults;
import freerails.client.viewmodel.format.MoneyFormatter;
import freerails.client.viewmodel.map.DisplayOptions;
import freerails.client.viewmodel.map.MapGeometry;
import freerails.client.viewmodel.map.MapViewModel;
import freerails.model.player.Player;
import freerails.model.simulation.Speed;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.WorldMapListener;
import freerails.move.MoveStatus;
import freerails.network.LogOnResponse;
import freerails.network.message.SetSeatsCommandToClient.Seat;
import freerails.util.concurrent.DirectExecutor;
import freerails.util.geometry.IntPoint2D;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Runs a game for the game window: it owns the {@link ClientSession}, its {@link GameThread} and
 * its {@link GameLoop}, listens to the session on the game thread, and creates the services, renderers, and view models of each new game
 * as a {@link GameScreen}. Its properties are confined to the user interface thread.
 */
public final class GameViewModel implements SessionListener {

    /** How often the date, cash, trains, and tile texts are read again, in milliseconds. */
    private static final long REFRESH_MILLIS = 250;
    /** The password of a player who enters none, so that games saved without one still load. */
    private static final String DEFAULT_PASSWORD = "password";
    private static final TaggedLogger LOGGER = Logger.tag("GameViewModel");

    private final ClientSession session;
    private final GameThread gameThread = new GameThread();
    private final GameExecutor gameExecutor = gameThread;
    private final GameLoop loop;
    private final SoundService soundService;
    private final UiExecutor ui;
    private final DisplayOptions displayOptions = new DisplayOptions();
    private final GameMessages messages = new GameMessages();
    private final GameEventNotifier notifier;
    private final GameActions actions;
    private final GameQueries queries;
    private final GameFilesViewModel files;
    private final LobbyViewModel lobby;
    private final AtomicBoolean stopped = new AtomicBoolean();
    private final ReadOnlyStringWrapper title = new ReadOnlyStringWrapper(this, "title", "Freerails");
    private final ReadOnlyObjectWrapper<StatusMessage> statusMessage = new ReadOnlyObjectWrapper<>(this, "statusMessage",
            new StatusMessage("Waiting for the game to start...", null));
    private final ReadOnlyObjectWrapper<GameScreen> screen = new ReadOnlyObjectWrapper<>(this, "screen");
    private final ReadOnlyObjectWrapper<Speed> speed = new ReadOnlyObjectWrapper<>(this, "speed");
    private final ReadOnlyBooleanWrapper host = new ReadOnlyBooleanWrapper(this, "host");
    /** Confined to the game thread. */
    private GraphicsAssets graphicsAssets;
    private ConstructionService construction;
    private MapFrameRenderer frameRenderer;
    private long lastRefresh;

    /**
     * Creates the game of a player.
     *
     * @param playerName the player's name
     * @param soundService plays the sounds of the game
     * @param ui the user interface thread
     */
    public GameViewModel(String playerName, SoundService soundService, UiExecutor ui) {
        session = new ClientSession(playerName);
        this.soundService = Objects.requireNonNull(soundService, "soundService");
        this.ui = Objects.requireNonNull(ui, "ui");
        actions = new GameActions(session, gameExecutor);
        queries = new GameQueries(session, gameExecutor);
        files = new GameFilesViewModel(actions, messages, ui, this::showError);
        lobby = new LobbyViewModel(actions, ui, this::showError);
        notifier = new GameEventNotifier(session, MoneyFormatter::format);
        session.addCompleteMoveReceiver(notifier);
        notifier.subscribe(messages::show, DirectExecutor.INSTANCE);
        notifier.subscribe(new SoundEffects(soundService), DirectExecutor.INSTANCE);
        notifier.subscribe(this::showInStatusBar, ui);
        session.subscribe(this, DirectExecutor.INSTANCE);
        session.addMapListener(new WorldMapListener() {
            @Override
            public void tilesChanged(freerails.util.geometry.IntRectangle changedTiles) {
                if (frameRenderer != null) {
                    frameRenderer.tilesChanged(changedTiles);
                }
                ui.execute(GameViewModel.this::refreshLabels);
            }
        });
        loop = new GameLoop(session, gameThread, exception -> ui.execute(
                () -> showError("The game update loop stopped: " + exception.getMessage())));
        loop.addTickParticipant(this::tick);
        displayOptions.playSoundsProperty().addListener(
                (observable, oldValue, newValue) -> soundService.setEnabled(newValue));
        soundService.setEnabled(displayOptions.playSoundsProperty().get());
    }

    /**
     * Returns the player's name.
     *
     * @return the name
     */
    public String playerName() {
        return session.getPlayerName();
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
    public ReadOnlyObjectProperty<GameScreen> screenProperty() {
        return screen.getReadOnlyProperty();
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
     * Returns whether the player hosts the game, so may change its speed.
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
    public DisplayOptions displayOptions() {
        return displayOptions;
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
     * Returns the server's lobby, before and between games.
     *
     * @return the view model
     */
    public LobbyViewModel lobby() {
        return lobby;
    }

    /**
     * Connects to a server on the game thread and logs on with the player's name.
     *
     * @param serverHost the server's host name or address
     * @param port the server's port
     * @param password the password that protects the player's seat, or blank for none
     * @return the server's answer
     */
    public CompletableFuture<LogOnResponse> connect(String serverHost, int port, String password) {
        String logOnPassword = password.isBlank() ? DEFAULT_PASSWORD : password;
        return gameThread.supply(() -> {
            LogOnResponse response = session.connect(serverHost, port, logOnPassword);
            boolean localUserIsHost = session.isHost();
            ui.execute(() -> lobby.loggedOn(localUserIsHost));
            return response;
        });
    }

    /**
     * Starts the game loop once.
     *
     * @throws IllegalStateException if the loop was started or stopped before
     */
    public void start() {
        loop.start();
    }

    /**
     * Ends the game once: on the game thread, it stops the game loop and rendering and disconnects
     * from the server; then the game thread ends. May be called from any thread; it waits for the
     * game thread unless called there.
     */
    public void stop() {
        if (!stopped.compareAndSet(false, true)) {
            return;
        }
        try {
            gameThread.execute(() -> {
                loop.stop();
                if (frameRenderer != null) {
                    frameRenderer.close();
                }
                session.disconnect();
            });
        } catch (RejectedExecutionException exception) {
            LOGGER.debug("The game thread had already ended.");
        }
        gameThread.shutdown();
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
     * Runs on each tick of the game loop: continues the search for planned track, every
     * {@link #REFRESH_MILLIS} has the user interface read the game again, and renders the newest
     * requested map frame.
     */
    private void tick() {
        if (construction == null) {
            // no game has been loaded yet
            return;
        }
        construction.step();
        long now = System.currentTimeMillis();
        if (now - lastRefresh >= REFRESH_MILLIS) {
            lastRefresh = now;
            ui.execute(this::refresh);
        }
        frameRenderer.renderPending();
    }

    /**
     * Reads the date, cash, speed, trains, and tile texts again.
     */
    private void refresh() {
        GameScreen current = screen.get();
        if (current == null) {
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
        GameScreen current = screen.get();
        if (current != null) {
            current.statusBar().show(snapshot);
        }
        speed.set(snapshot.speed());
        host.set(snapshot.host());
    }

    /**
     * Reads the names on the map again.
     */
    private void refreshLabels() {
        GameScreen current = screen.get();
        if (current != null) {
            current.map().refreshLabels();
        }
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

    /**
     * Builds the services, renderers, and view models of a new world, or keeps the current ones
     * when the world replaced the previous one in place and the graphics fit it. A planned route
     * is then dropped, because it was planned on the old world. Runs on the game thread.
     *
     * @param world the session's world
     * @param player the local player
     * @param resynchronized whether the world replaced the previous one in place
     */
    @Override
    public void worldInstalled(UnmodifiableWorld world, Player player, boolean resynchronized) {
        if (resynchronized && construction != null && graphicsAssets != null && graphicsAssets.validate(world)) {
            construction.worldReplaced();
            // Refresh the date, cash, trains, tile texts, and names on this update.
            lastRefresh = 0;
            ui.execute(this::refreshLabels);
            return;
        }
        try {
            if (graphicsAssets == null || !graphicsAssets.validate(world)) {
                graphicsAssets = new TileSetGraphicsAssets(world);
            }
            if (frameRenderer != null) {
                frameRenderer.close();
            }
            ConstructionService newConstruction = ConstructionService.create(session, gameExecutor,
                    this::cursorMessage, this::trackChanged);
            DetailMapRenderer mainMap = new DetailMapRenderer(world, graphicsAssets, player);
            MapRenderer overviewMap = OverviewMapRenderer.create(world, new IntPoint2D(200, 200),
                    graphicsAssets.getTerrainColors());
            MapFrameRenderer newRenderer = new MapFrameRenderer(session, session::getLastTickTime, newConstruction,
                    messages, mainMap, overviewMap);
            MapGeometry geometry = new MapGeometry(world.getMapSize(), newRenderer.mapSizeInPixels(),
                    newRenderer.scale(), newRenderer.overviewScale());
            List<TrackChoice> trackTypes = queries.trackTypes().join();
            construction = newConstruction;
            frameRenderer = newRenderer;
            String newTitle = player.getName() + " - Freerails";
            ui.execute(() -> showGame(geometry, newConstruction, newRenderer, trackTypes, newTitle));
        } catch (IOException | RuntimeException exception) {
            LOGGER.error(exception, "Could not initialize the game for the new world.");
            ui.execute(() -> showError("Could not initialize the game: " + exception.getMessage()));
            loop.stop();
        }
    }

    /**
     * Creates the view models of a new game.
     *
     * @param geometry the sizes of the map
     * @param newConstruction the construction services of the game
     * @param renderer the frame renderer of the game
     * @param trackTypes the track types of the game
     * @param newTitle the title of the window
     */
    private void showGame(MapGeometry geometry, ConstructionService newConstruction, MapFrameRenderer renderer,
                          List<TrackChoice> trackTypes, String newTitle) {
        MapViewModel map = new MapViewModel(geometry, newConstruction, renderer::request, queries::mapLabels,
                displayOptions, ui, this::showError);
        GameScreen next = new GameScreen(map, newConstruction, actions, queries, ui, this::showError);
        next.buildPanel().load(trackTypes);
        title.set(newTitle);
        statusMessage.set(new StatusMessage("", null));
        screen.set(next);
        map.refreshLabels();
        refresh();
    }

    /**
     * Shows a message at the map cursor. Called on the game thread.
     *
     * @param message the message, or {@code null} for none
     */
    private void cursorMessage(String message) {
        ui.execute(() -> {
            GameScreen current = screen.get();
            if (current != null) {
                current.map().cursorMessageProperty().set(message);
            }
        });
    }

    /**
     * Publishes the track the planner built or removed. Called on the game thread.
     *
     * @param change the change
     */
    private void trackChanged(TrackChange change) {
        notifier.publish(switch (change) {
            case BUILT -> new GameEvent.TrackBuiltEvent();
            case REMOVED -> new GameEvent.TrackRemovedEvent();
        });
    }

    /**
     * Tells the player why the server rejected a move; the resync that follows takes it back.
     *
     * @param reason the server's reason
     */
    @Override
    public void moveRejected(String reason) {
        notifier.publish(new GameEvent.MoveRejectedEvent(reason));
    }

    /**
     * Shows a message from the server.
     *
     * @param message the text
     */
    @Override
    public void serverMessage(String message) {
        notifier.publish(new GameEvent.ServerMessageEvent(message));
    }

    /**
     * Drops the game on screen, because the server runs one in which the player has no seat, and
     * says so until another message replaces it.
     *
     * @param message why there is nothing to show
     */
    @Override
    public void seatLost(String message) {
        if (frameRenderer != null) {
            frameRenderer.close();
        }
        frameRenderer = null;
        construction = null;
        ui.execute(() -> {
            screen.set(null);
            statusMessage.set(new StatusMessage(message, null));
        });
    }

    /**
     * Shows the server's scenarios and saved games.
     *
     * @param scenarios the scenario names
     * @param savedGames the saved-game names
     */
    @Override
    public void gameListsChanged(List<String> scenarios, List<String> savedGames) {
        ui.execute(() -> files.gameListsChanged(scenarios, savedGames));
    }

    /**
     * Shows who is logged on to the server.
     *
     * @param playerNames the user names, in the order they logged on
     * @param hostName the name of the host, or {@code null}
     */
    @Override
    public void connectedPlayersChanged(List<String> playerNames, String hostName) {
        ui.execute(() -> lobby.usersChanged(playerNames, hostName));
    }

    /**
     * Shows the seats of the saved game the host prepared.
     *
     * @param savedGame the saved game, or {@code null}
     * @param seats the seats
     */
    @Override
    public void seatsChanged(String savedGame, List<Seat> seats) {
        ui.execute(() -> lobby.seatsChanged(savedGame, seats));
    }

    /**
     * Shows that the connection to the server was lost.
     *
     * @param cause what went wrong
     */
    @Override
    public void connectionLost(IOException cause) {
        ui.execute(() -> showError("The connection to the server was lost: " + cause.getMessage()));
    }

    /**
     * A message of the status bar. Each message is a new object, so showing the same text again
     * is a change the view sees.
     */
    public static final class StatusMessage {

        private final String text;
        private final Duration duration;

        /**
         * Creates a message.
         *
         * @param text the text, empty for none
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
        public String text() {
            return text;
        }

        /**
         * Returns how long the message stays.
         *
         * @return the duration, or {@code null} until another message replaces it
         */
        public Duration duration() {
            return duration;
        }
    }
}
