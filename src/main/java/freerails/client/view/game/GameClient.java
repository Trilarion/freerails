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

package freerails.client.view.game;

import freerails.client.ActionRoot;
import freerails.client.ClientProperties;
import freerails.client.session.ClientSession;
import freerails.client.session.GameSessionImpl;
import freerails.client.ModelRootProperty;
import freerails.client.service.notification.GameEventNotifier;
import freerails.client.render.asset.GraphicsAssets;
import freerails.client.render.asset.TileSetGraphicsAssets;
import freerails.client.render.map.detail.DetailMapRenderer;
import freerails.client.render.map.overview.OverviewMapRenderer;
import freerails.client.service.construction.TrackPlanner;
import freerails.client.viewmodel.format.GameDateFormatter;
import freerails.client.viewmodel.format.MoneyFormatter;
import freerails.model.player.Player;
import freerails.model.simulation.Speed;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.client.service.audio.SoundService;
import javafx.util.Duration;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.awt.Dimension;
import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Client-side game session used by the JavaFX launcher and gameplay window.
 */
public final class GameClient extends ClientSession {

    private static final TaggedLogger LOGGER = Logger.tag("GameClient");
    private final String playerName;
    private final GameSessionLock session = new GameSessionLock();
    private final AtomicBoolean running = new AtomicBoolean();
    private final AtomicBoolean closed = new AtomicBoolean();
    private final ClientProperties properties = new ClientProperties();
    private final ActionRoot actionRoot = new ActionRoot();
    private volatile GameSessionImpl gameSession;
    private GameEventNotifier gameEventNotifier;
    private volatile GameWindow gameplayWindow;
    private volatile GraphicsAssets graphicsAssets;
    private volatile TrackPlanner trackPlanner;
    private volatile long lastStatusUpdate;

    /**
     * Creates a JavaFX gameplay client for the selected player.
     *
     * @param playerName player name used when identifying the local player
     */
    public GameClient(String playerName) {
        this.playerName = Objects.requireNonNull(playerName, "playerName");
        properties.addPropertyChangeListener((property, oldValue, newValue) -> {
            if (property == ModelRootProperty.PLAY_SOUNDS) {
                SoundService.getInstance().setPlayingSounds((Boolean) newValue);
            }
        });
        properties.setProperty(ModelRootProperty.PLAY_SOUNDS, Boolean.FALSE);
    }

    /**
     * Attaches the JavaFX gameplay window before processing incoming game state.
     *
     * @param window JavaFX gameplay window to display the game
     */
    public void attachGameplayWindow(GameWindow window) {
        gameplayWindow = Objects.requireNonNull(window, "window");
    }

    /**
     * Starts the background network and game update loop once.
     */
    public void start() {
        if (closed.get()) {
            throw new IllegalStateException("The JavaFX client has been closed.");
        }
        if (!running.compareAndSet(false, true)) {
            throw new IllegalStateException("The JavaFX client is already running.");
        }
        Thread updateThread = new Thread(this::runUpdates, "JavaFX game updates");
        updateThread.setDaemon(true);
        updateThread.start();
    }

    /**
     * Stops the network and game update loop.
     */
    public void stop() {
        if (closed.compareAndSet(false, true)) {
            synchronized (session.updateLock()) {
                running.set(false);
                disconnect();
            }
        }
    }

    /**
     * Updates sub-tick time and delegates gradual build-path searches.
     */
    @Override
    protected void clientUpdates() {
        TrackPlanner controller = trackPlanner;
        if (controller != null) {
            controller.update();
        }

        GameSessionImpl currentGameSession = gameSession;
        if (currentGameSession == null) {
            // no game has been loaded yet
            return;
        }
        UnmodifiableWorld world = currentGameSession.getWorld();

        long currentTime = System.currentTimeMillis();
        double ticks = world.getClock().getCurrentTime().ticks();
        Speed speed = world.getSpeed();
        if (speed.getTicksPerSecond() > 0) {
            ticks += Math.min(currentTime - getLastTickTime(), 1.0d);
        }
        properties.setProperty(ModelRootProperty.TIME, ticks);

        if (currentTime - lastStatusUpdate >= 250) {
            lastStatusUpdate = currentTime;
            GameWindow window = gameplayWindow;
            if (window != null) {
                window.updateStatus(
                        GameDateFormatter.format(world.getClock()),
                        MoneyFormatter.format(
                                world.getCurrentBalance(currentGameSession.getPlayer())));
                window.refreshTrainList();
            }
        }
    }

    /**
     * Reports server communication failures in JavaFX without terminating the process.
     *
     * @param exception update failure
     */
    @Override
    protected void onUpdateFailure(IOException exception) {
        LOGGER.error(exception, "Could not update JavaFX client from server.");
        GameWindow window = gameplayWindow;
        if (window != null) {
            window.showError("The connection to the server was lost: " + exception.getMessage());
        }
        running.set(false);
    }

    /**
     * Returns the action root used by JavaFX map controls.
     *
     * @return available game actions
     */
    ActionRoot getActionRoot() {
        return actionRoot;
    }

    /**
     * Returns the session context shared with the gameplay window.
     *
     * @return this client's JavaFX game session
     */
    public GameSessionLock getSession() {
        return session;
    }

    /**
     * Handles a newly received game world and initializes its JavaFX views.
     *
     * @param world new game world
     */
    @Override
    protected void newWorld(World world) {
        try {
            GraphicsAssets currentGraphicsAssets = graphicsAssets;
            if (currentGraphicsAssets == null || !currentGraphicsAssets.validate(world)) {
                currentGraphicsAssets = new TileSetGraphicsAssets(world);
                SoundService.getInstance().preloadGameSounds();
                graphicsAssets = currentGraphicsAssets;
            }

            Player localPlayer = world.getPlayers().stream()
                    .filter(player -> player.getName().equals(playerName))
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException(
                            "The connected game does not contain player " + playerName + "."));
            GameSessionImpl newGameSession = new GameSessionImpl(
                    properties, world, localPlayer, this, this, getMoveFork());
            if (gameEventNotifier != null) {
                newGameSession.removeCompleteMoveReceiver(gameEventNotifier);
            }
            gameEventNotifier = new GameEventNotifier(newGameSession);
            newGameSession.addCompleteMoveReceiver(gameEventNotifier);
            gameSession = newGameSession;
            actionRoot.setup(newGameSession, currentGraphicsAssets);

            // Views and controllers read the game session's world, which a resync can replace in place.
            UnmodifiableWorld clientWorld = newGameSession.getWorld();
            TrackPlanner controller = new TrackPlanner(clientWorld, newGameSession);
            trackPlanner = controller;
            DetailMapRenderer mainMap = new DetailMapRenderer(clientWorld, currentGraphicsAssets, newGameSession);
            var overviewMap = OverviewMapRenderer.create(clientWorld, new Dimension(200, 200), currentGraphicsAssets.getTerrainColors());
            var cursor = new freerails.client.render.map.detail.CursorRenderer(properties, currentGraphicsAssets);

            GameWindow window = Objects.requireNonNull(
                    gameplayWindow, "JavaFX gameplay window must be attached before starting the client.");
            window.setup(
                    newGameSession,
                    mainMap,
                    overviewMap,
                    cursor,
                    actionRoot,
                    controller,
                    localPlayer.getName() + " - Freerails");
        } catch (Exception e) {
            LOGGER.error(e, "Could not initialize JavaFX gameplay for the new world.");
            GameWindow window = gameplayWindow;
            if (window != null) {
                window.showError("Could not initialize the game: " + e.getMessage());
            }
            running.set(false);
        }
    }

    /**
     * Shows the server's reason for rejecting a move the player already saw happen; the resync
     * that follows takes the move back.
     *
     * @param reason the server's reason
     */
    @Override
    protected void moveRejected(String reason) {
        GameWindow window = gameplayWindow;
        if (window != null) {
            window.showTransientMessage("Rejected by the server: " + reason, Duration.seconds(6));
        }
    }

    /**
     * Shows a message from the server in the status bar for a few seconds.
     *
     * @param message the text to show
     */
    @Override
    protected void showMessage(String message) {
        GameWindow window = gameplayWindow;
        if (window != null) {
            window.showTransientMessage(message, Duration.seconds(8));
        }
    }

    /**
     * Swaps the server's world of the same game into the existing views, so the map position, the
     * build mode, and the other view state stay as they are. A route being dragged is cancelled,
     * because it was planned on the old world. Falls back to rebuilding the views when the world
     * does not fit them.
     *
     * @param world the world from the server
     */
    @Override
    protected void worldResynchronized(World world) {
        GameSessionImpl currentGameSession = gameSession;
        if (!canReplaceInPlace(currentGameSession, graphicsAssets, world)) {
            LOGGER.info("The server's world does not fit the current views; rebuilding them.");
            newWorld(world);
            return;
        }

        currentGameSession.replaceWorld(world);
        TrackPlanner controller = trackPlanner;
        if (controller != null) {
            controller.hide();
        }
        getMoveFork().mapReplaced(world.getMapSize());
        // Refresh the date, cash, trains, and context tabs on this update.
        lastStatusUpdate = 0;
    }

    /**
     * Returns whether a world can replace the current one in place: it must be of the same game,
     * so the views' renderers fit it, the map size is the same, and the local player is in it.
     *
     * @param currentGameSession the current game session, or {@code null} before the first game
     * @param currentGraphicsAssets the current graphics assets, or {@code null} before the first game
     * @param world the world from the server
     * @return whether the world can be swapped into the existing views
     */
    static boolean canReplaceInPlace(
            GameSessionImpl currentGameSession, GraphicsAssets currentGraphicsAssets, UnmodifiableWorld world) {
        if (currentGameSession == null || currentGraphicsAssets == null || !currentGraphicsAssets.validate(world)) {
            return false;
        }
        return currentGameSession.getWorld().canBeReplacedBy(world, currentGameSession.getPlayer());
    }

    /**
     * Runs regular game updates away from the JavaFX application thread.
     */
    private void runUpdates() {
        try {
            while (running.get()) {
                long frameStart = System.nanoTime();
                synchronized (session.updateLock()) {
                    if (running.get()) {
                        update();
                    }
                }
                long remainingNanos = 25_000_000L - (System.nanoTime() - frameStart);
                if (remainingNanos > 0) {
                    Thread.sleep(remainingNanos / 1_000_000L,
                            (int) (remainingNanos % 1_000_000L));
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            if (running.get()) {
                LOGGER.warn(e, "JavaFX game update thread was interrupted unexpectedly.");
            }
        } catch (RuntimeException e) {
            LOGGER.error(e, "Unexpected exception in the JavaFX game update loop.");
            GameWindow window = gameplayWindow;
            if (window != null) {
                window.showError("The game update loop stopped: " + e.getMessage());
            }
            running.set(false);
        }
    }

    /**
     * Shows the scenarios and saved games available on the server in the game dialogs.
     *
     * @param scenarioNames the names of the scenarios available on the server
     * @param savedGameNames the names of the saved games available on the server
     */
    @Override
    protected void setGameLists(List<String> scenarioNames, List<String> savedGameNames) {
        super.setGameLists(scenarioNames, savedGameNames);
        properties.setProperty(ModelRootProperty.SCENARIOS_LIST, getScenarioNames());
        properties.setProperty(ModelRootProperty.SAVED_GAMES_LIST, getSavedGameNames());
    }
}
