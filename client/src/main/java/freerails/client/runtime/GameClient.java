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

package freerails.client.runtime;

import freerails.client.audio.SoundService;
import freerails.client.concurrent.GameLoop;
import freerails.client.concurrent.GameThread;
import freerails.client.render.GraphicsAssets;
import freerails.client.render.SideOnImages;
import freerails.client.render.TileSetGraphicsAssets;
import freerails.client.render.frame.FrameLoad;
import freerails.client.render.frame.MapFrameRenderer;
import freerails.client.render.frame.MapFrameRequest;
import freerails.client.render.map.MapOverlay;
import freerails.client.render.map.MapRenderer;
import freerails.client.render.map.detail.DetailMapRenderer;
import freerails.client.render.map.overview.OverviewMapRenderer;
import freerails.client.render.terrain.TerrainBlocks;
import freerails.client.render.terrain.TerrainStyle;
import freerails.client.service.construction.ConstructionService;
import freerails.client.service.construction.TrackChange;
import freerails.client.service.game.GameActions;
import freerails.client.service.game.GameQueries;
import freerails.client.service.game.ServerCommands;
import freerails.client.service.game.TrackChoice;
import freerails.client.service.notification.GameEvent;
import freerails.client.service.notification.GameEventNotifier;
import freerails.client.service.notification.MapMessages;
import freerails.client.service.notification.SoundEffects;
import freerails.client.session.ClientSession;
import freerails.client.session.SessionListener;
import freerails.model.player.Player;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.WorldMapListener;
import freerails.network.LogOnResponse;
import freerails.util.concurrent.DirectExecutor;
import freerails.util.concurrent.Subscription;
import freerails.util.geometry.IntPoint2D;
import freerails.util.geometry.IntRectangle;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * The client of a player: it owns the {@link ClientSession}, its {@link GameThread} and its
 * {@link GameLoop}, and creates the services and renderers of each new game. It needs no user
 * interface; a {@link GameClientListener} learns what happens.
 */
public final class GameClient {

    /** How often the listener is told to read the changing facts again, in milliseconds. */
    private static final long REFRESH_MILLIS = 250;
    private static final TaggedLogger LOGGER = Logger.tag("GameClient");

    private final ClientSession session;
    private final SoundService soundService;
    private final GameThread gameThread = new GameThread();
    private final GameLoop loop;
    private final ExecutorService terrainThreads = TerrainBlocks.newThreads();
    private final MapMessages messages = new MapMessages();
    private final GameEventNotifier notifier;
    private final GameActions actions;
    private final GameQueries queries;
    private final ServerCommands serverCommands;
    private final AtomicBoolean stopped = new AtomicBoolean();
    private GameClientListener listener;
    /** The look the user chose last; the next tick draws the map in it. */
    private volatile TerrainStyle terrainStyle = TerrainStyle.NATURAL;
    /** Confined to the game thread, as are the following. */
    private GraphicsAssets graphicsAssets;
    private ConstructionService construction;
    private MapFrameRenderer frameRenderer;
    private TerrainBlocks terrain;
    private long lastRefresh;

    /**
     * Creates the client of a session.
     *
     * @param session the player's session, not yet connected
     * @param soundService plays the sounds of the game
     */
    public GameClient(ClientSession session, SoundService soundService) {
        this.session = Objects.requireNonNull(session, "session");
        this.soundService = Objects.requireNonNull(soundService, "soundService");
        actions = new GameActions(session, gameThread);
        queries = new GameQueries(session, gameThread);
        serverCommands = new ServerCommands(session, gameThread);
        notifier = new GameEventNotifier(session);
        session.addCompleteMoveReceiver(notifier);
        notifier.subscribe(messages::show, DirectExecutor.INSTANCE);
        notifier.subscribe(new SoundEffects(soundService), DirectExecutor.INSTANCE);
        session.subscribe(new Events(), DirectExecutor.INSTANCE);
        session.addMapListener(changedTiles -> {
            if (frameRenderer != null) {
                frameRenderer.tilesChanged(changedTiles);
            }
            listener.mapChanged();
        });
        loop = new GameLoop(gameThread, session::update,
                exception -> listener.failed("The game update loop stopped: " + exception.getMessage()));
        loop.addTickParticipant(this::tick);
    }

    /**
     * Creates the client of a player.
     *
     * @param playerName the player's name
     * @param soundService plays the sounds of the game
     */
    public GameClient(String playerName, SoundService soundService) {
        this(new ClientSession(playerName), soundService);
    }

    /**
     * Sets who learns what happens. Must be called once, before connecting.
     *
     * @param newListener the listener
     */
    public void setListener(GameClientListener newListener) {
        if (listener != null) {
            throw new IllegalStateException("The client already has a listener.");
        }
        listener = Objects.requireNonNull(newListener, "newListener");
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
     * Returns the commands that change the game.
     *
     * @return the actions
     */
    public GameActions actions() {
        return actions;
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
     * Returns the reading of the game.
     *
     * @return the queries
     */
    public GameQueries queries() {
        return queries;
    }

    /**
     * Returns the messages shown on the map.
     *
     * @return the messages
     */
    public MapMessages messages() {
        return messages;
    }

    /**
     * Adds a listener of what the server says, besides the games themselves.
     *
     * @param sessionListener the listener
     * @param executor runs the listener
     * @return the subscription
     */
    public Subscription subscribeToSession(SessionListener sessionListener, Executor executor) {
        return session.subscribe(sessionListener, executor);
    }

    /**
     * Adds a listener of the game's events.
     *
     * @param eventListener the listener
     * @param executor runs the listener
     * @return the subscription
     */
    public Subscription subscribeToEvents(Consumer<GameEvent> eventListener, Executor executor) {
        return notifier.subscribe(eventListener, executor);
    }

    /**
     * Switches the sounds on or off.
     *
     * @param enabled whether sounds are played
     */
    public void setSoundsEnabled(boolean enabled) {
        soundService.setEnabled(enabled);
    }

    /**
     * Changes the look of the terrain on the main map, also during a game.
     *
     * @param style the look
     */
    public void setTerrainStyle(TerrainStyle style) {
        terrainStyle = Objects.requireNonNull(style, "style");
    }

    /**
     * Logs on to a server.
     *
     * @param serverHost the server's host name or address
     * @param port the server's port
     * @param token the token the server gave the user before, or {@code null} for a new user
     * @param hostToken the server's host token, or {@code null} for none
     * @return the server's answer, with the token to keep for this server
     */
    public CompletableFuture<LogOnResponse> connect(String serverHost, int port, String token,
                                                    String hostToken) {
        return gameThread.supply(() -> {
            LogOnResponse response = session.connect(serverHost, port, token, hostToken);
            listener.loggedOn(session.isHost());
            return response;
        });
    }

    /**
     * Measures how busy the client is. This pings the server now and then, so only somebody who
     * shows the result should ask.
     *
     * @return the load of the last seconds
     */
    public CompletableFuture<ClientLoad> measureLoad() {
        return gameThread.supply(() -> new ClientLoad(session.measureLoad(),
                frameRenderer == null ? FrameLoad.NONE : frameRenderer.load()));
    }

    /** Starts the updates of the game. */
    public void start() {
        loop.start();
    }

    /**
     * Ends the game and disconnects from the server. Later calls do nothing.
     */
    public void stop() {
        if (!stopped.compareAndSet(false, true)) {
            return;
        }
        try {
            gameThread.execute(() -> {
                loop.stop();
                closeRenderer();
                terrainThreads.shutdownNow();
                session.disconnect();
            });
        } catch (RejectedExecutionException exception) {
            LOGGER.debug("The game thread had already ended.");
        }
        gameThread.shutdown();
    }

    /** Lets construction and rendering work, once for each update of the session. */
    private void tick() {
        if (construction == null) {
            // no game has been loaded yet
            return;
        }
        construction.step();
        long now = System.currentTimeMillis();
        if (now - lastRefresh >= REFRESH_MILLIS) {
            lastRefresh = now;
            listener.gameRefreshed();
        }
        terrain.setStyle(terrainStyle);
        frameRenderer.renderPending();
    }

    /** Stops the drawing of the current game, if there is one. */
    private void closeRenderer() {
        if (frameRenderer != null) {
            frameRenderer.close();
        }
    }

    /**
     * Creates the services and renderers of a new world. A resynchronized world that still fits
     * them keeps them.
     *
     * @param world the world
     * @param player the local player
     * @param resynchronized whether the world replaced the previous one in place
     */
    private void install(UnmodifiableWorld world, Player player, boolean resynchronized) {
        if (resynchronized && construction != null && graphicsAssets != null && graphicsAssets.validate(world)) {
            construction.worldReplaced();
            // Refresh the date, cash, trains, tile texts, and names on this update.
            lastRefresh = 0;
            listener.mapChanged();
            return;
        }
        try {
            if (graphicsAssets == null || !graphicsAssets.validate(world)) {
                graphicsAssets = new TileSetGraphicsAssets(world);
            }
            closeRenderer();
            ConstructionService newConstruction = ConstructionService.create(session, gameThread,
                    listener::cursorMessage, this::trackChanged);
            TerrainBlocks newTerrain = new TerrainBlocks(world, terrainStyle, terrainThreads);
            DetailMapRenderer mainMap = new DetailMapRenderer(world, graphicsAssets, newTerrain, player);
            MapRenderer overviewMap = OverviewMapRenderer.create(world, OverviewMapRenderer.SPACE,
                    graphicsAssets.getTerrainColors());
            MapFrameRenderer newRenderer = new MapFrameRenderer(world,
                    request -> overlay(world, newConstruction, request), mainMap, overviewMap);
            List<TrackChoice> trackTypes = queries.trackTypes().join();
            construction = newConstruction;
            frameRenderer = newRenderer;
            terrain = newTerrain;
            listener.gameStarted(new StartedGame(player.getName(), world.getMapSize(), newConstruction, newRenderer,
                    trackTypes, StartTile.of(world, player), new SideOnImages(graphicsAssets)));
        } catch (IOException | RuntimeException exception) {
            LOGGER.error(exception, "Could not initialize the game for the new world.");
            listener.failed("Could not initialize the game: " + exception.getMessage());
            loop.stop();
        }
    }

    /**
     * Collects what is drawn over the map in a frame.
     *
     * @param world the world of the frame
     * @param services the construction services of the game
     * @param request the user interface's part of the frame
     * @return the overlay
     */
    private MapOverlay overlay(UnmodifiableWorld world, ConstructionService services, MapFrameRequest request) {
        double time = MapOverlay.interpolatedTime(world.getClock().getCurrentTime().ticks(),
                world.getSpeed().getTicksPerSecond(), session.getLastTickTime(), System.currentTimeMillis());
        return new MapOverlay(request.cursor(), request.cursorMessage(), services.settings().mode(),
                services.proposedTrack(), services.targetPoint(), services.stationPreview(request.cursor()),
                request.showCargoAtStations(), request.showStationBorders(),
                messages.quickMessage(), messages.permanentMessage(), time);
    }

    /**
     * Announces a change of the player's track.
     *
     * @param change the change
     */
    private void trackChanged(TrackChange change) {
        notifier.publish(switch (change) {
            case BUILT -> new GameEvent.TrackBuiltEvent();
            case REMOVED -> new GameEvent.TrackRemovedEvent();
        });
    }

    /** Follows the session on the game thread. */
    private final class Events implements SessionListener {

        @Override
        public void worldInstalled(UnmodifiableWorld world, Player player, boolean resynchronized) {
            install(world, player, resynchronized);
        }

        @Override
        public void moveRejected(String reason) {
            notifier.publish(new GameEvent.MoveRejectedEvent(reason));
        }

        @Override
        public void serverMessage(String message) {
            notifier.publish(new GameEvent.ServerMessageEvent(message));
        }

        @Override
        public void seatLost(String message) {
            closeRenderer();
            frameRenderer = null;
            construction = null;
            listener.gameClosed(message);
        }
    }
}
