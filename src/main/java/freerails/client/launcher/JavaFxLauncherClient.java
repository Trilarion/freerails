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

package freerails.client.launcher;

import freerails.client.ActionRoot;
import freerails.client.ClientProperties;
import freerails.client.FreerailsClient;
import freerails.client.ModelRootImpl;
import freerails.client.ModelRootProperty;
import freerails.client.UserMessageGenerator;
import freerails.client.renderer.RendererRoot;
import freerails.client.renderer.RendererRootImpl;
import freerails.client.renderer.map.detail.DetailMapRenderer;
import freerails.client.renderer.map.overview.OverviewMapRenderer;
import freerails.client.controller.BuildTrackController;
import freerails.model.player.Player;
import freerails.model.simulation.Speed;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.network.command.ClientProperty;
import freerails.client.util.SoundManager;
import javafx.util.Duration;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.awt.Dimension;
import java.io.IOException;
import java.io.Serializable;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Client-side game session used by the JavaFX launcher and gameplay window.
 */
public final class JavaFxLauncherClient extends FreerailsClient {

    private static final TaggedLogger LOGGER = Logger.tag("JavaFxLauncherClient");
    private final String playerName;
    private final JavaFxGameSession session = new JavaFxGameSession();
    private final AtomicBoolean running = new AtomicBoolean();
    private final AtomicBoolean closed = new AtomicBoolean();
    private final ClientProperties properties = new ClientProperties();
    private final ActionRoot actionRoot = new ActionRoot();
    private volatile ModelRootImpl modelRoot;
    private UserMessageGenerator userMessageGenerator;
    private volatile JavaFxGameplayWindow gameplayWindow;
    private volatile RendererRoot rendererRoot;
    private volatile BuildTrackController buildTrackController;
    private volatile long lastStatusUpdate;

    /**
     * Creates a JavaFX gameplay client for the selected player.
     *
     * @param playerName player name used when identifying the local player
     */
    public JavaFxLauncherClient(String playerName) {
        this.playerName = Objects.requireNonNull(playerName, "playerName");
        properties.addPropertyChangeListener((property, oldValue, newValue) -> {
            if (property == ModelRootProperty.PLAY_SOUNDS) {
                SoundManager.getInstance().setPlayingSounds((Boolean) newValue);
            }
        });
        properties.setProperty(ModelRootProperty.PLAY_SOUNDS, Boolean.FALSE);
    }

    /**
     * Attaches the JavaFX gameplay window before processing incoming game state.
     *
     * @param window JavaFX gameplay window to display the game
     */
    public void attachGameplayWindow(JavaFxGameplayWindow window) {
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
        BuildTrackController controller = buildTrackController;
        if (controller != null) {
            controller.update();
        }

        ModelRootImpl currentModelRoot = modelRoot;
        if (currentModelRoot == null) {
            // no game has been loaded yet
            return;
        }
        UnmodifiableWorld world = currentModelRoot.getWorld();

        long currentTime = System.currentTimeMillis();
        double ticks = world.getClock().getCurrentTime().ticks();
        Speed speed = world.getSpeed();
        if (speed.getTicksPerSecond() > 0) {
            ticks += Math.min(currentTime - getLastTickTime(), 1.0d);
        }
        properties.setProperty(ModelRootProperty.TIME, ticks);

        if (currentTime - lastStatusUpdate >= 250) {
            lastStatusUpdate = currentTime;
            JavaFxGameplayWindow window = gameplayWindow;
            if (window != null) {
                window.updateStatus(
                        world.getClock().getCurrentDateAsString(),
                        freerails.client.MoneyFormatter.format(
                                world.getCurrentBalance(currentModelRoot.getPlayer())));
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
        JavaFxGameplayWindow window = gameplayWindow;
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
    JavaFxGameSession getSession() {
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
            RendererRoot currentRendererRoot = rendererRoot;
            if (currentRendererRoot == null || !currentRendererRoot.validate(world)) {
                currentRendererRoot = new RendererRootImpl(world);
                rendererRoot = currentRendererRoot;
            }

            Player localPlayer = world.getPlayers().stream()
                    .filter(player -> player.getName().equals(playerName))
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException(
                            "The connected game does not contain player " + playerName + "."));
            ModelRootImpl newModelRoot = new ModelRootImpl(
                    properties, world, localPlayer, this, this, getMoveFork());
            if (userMessageGenerator != null) {
                newModelRoot.removeCompleteMoveReceiver(userMessageGenerator);
            }
            userMessageGenerator = new UserMessageGenerator(newModelRoot);
            newModelRoot.addCompleteMoveReceiver(userMessageGenerator);
            modelRoot = newModelRoot;
            properties.setProperty(ModelRootProperty.SERVER, "");
            actionRoot.setup(newModelRoot, currentRendererRoot);

            // Views and controllers read the model root's world, which a resync can replace in place.
            UnmodifiableWorld clientWorld = newModelRoot.getWorld();
            BuildTrackController controller = new BuildTrackController(clientWorld, newModelRoot);
            buildTrackController = controller;
            DetailMapRenderer mainMap = new DetailMapRenderer(clientWorld, currentRendererRoot, newModelRoot);
            var overviewMap = OverviewMapRenderer.getInstance(clientWorld, new Dimension(200, 200), currentRendererRoot.getTerrainColors());
            var cursor = new freerails.client.view.FreerailsCursor(properties, currentRendererRoot);

            JavaFxGameplayWindow window = Objects.requireNonNull(
                    gameplayWindow, "JavaFX gameplay window must be attached before starting the client.");
            window.setup(
                    newModelRoot,
                    mainMap,
                    overviewMap,
                    cursor,
                    actionRoot,
                    controller,
                    localPlayer.getName() + " - " + properties.getProperty(ModelRootProperty.SERVER) + " - Freerails");
        } catch (Exception e) {
            LOGGER.error(e, "Could not initialize JavaFX gameplay for the new world.");
            JavaFxGameplayWindow window = gameplayWindow;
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
        JavaFxGameplayWindow window = gameplayWindow;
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
    public void showMessage(String message) {
        JavaFxGameplayWindow window = gameplayWindow;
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
        ModelRootImpl currentModelRoot = modelRoot;
        if (!canReplaceInPlace(currentModelRoot, rendererRoot, world)) {
            LOGGER.info("The server's world does not fit the current views; rebuilding them.");
            newWorld(world);
            return;
        }

        currentModelRoot.replaceWorld(world);
        BuildTrackController controller = buildTrackController;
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
     * @param currentModelRoot the current model root, or {@code null} before the first game
     * @param currentRendererRoot the current renderer root, or {@code null} before the first game
     * @param world the world from the server
     * @return whether the world can be swapped into the existing views
     */
    static boolean canReplaceInPlace(
            ModelRootImpl currentModelRoot, RendererRoot currentRendererRoot, UnmodifiableWorld world) {
        if (currentModelRoot == null || currentRendererRoot == null || !currentRendererRoot.validate(world)) {
            return false;
        }
        if (!currentModelRoot.getWorld().getMapSize().equals(world.getMapSize())) {
            return false;
        }
        Player player = currentModelRoot.getPlayer();
        return world.getPlayers().stream()
                .anyMatch(candidate -> candidate.equals(player) && candidate.getName().equals(player.getName()));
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
            JavaFxGameplayWindow window = gameplayWindow;
            if (window != null) {
                window.showError("The game update loop stopped: " + e.getMessage());
            }
            running.set(false);
        }
    }

    /**
     * Processes a client property received from the local server.
     *
     * @param property server property
     * @param value serialized property value
     */
    @Override
    public void setProperty(ClientProperty property, Serializable value) {
        super.setProperty(property, value);
        if (property == ClientProperty.SAVED_GAMES) {
            properties.setProperty(ModelRootProperty.SAVED_GAMES_LIST, value);
        } else if (property == ClientProperty.MAPS_AVAILABLE) {
            properties.setProperty(ModelRootProperty.SCENARIOS_LIST, value);
        }
    }
}
