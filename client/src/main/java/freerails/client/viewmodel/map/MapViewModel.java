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

package freerails.client.viewmodel.map;

import freerails.client.i18n.Messages;
import freerails.client.render.asset.ZoomLevel;
import freerails.client.concurrent.UiExecutor;
import freerails.client.service.construction.ConstructionService;
import freerails.client.viewmodel.UiResults;
import freerails.model.map.TileTransition;
import freerails.util.geometry.IntPoint2D;
import freerails.client.render.frame.MapFrameRequest;
import freerails.client.render.frame.RenderedFrame;
import freerails.client.service.game.MapLabels;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The map of a game: the map cursor, what the mouse and the keyboard do on the map, the frames
 * the view shows, and the names on the map. Confined to the user interface thread.
 * <p>
 * Only building track is done with the keyboard: a cursor move builds track from the old to the
 * new tile only if the key may build track (the number pad) and the build mode is building track.
 * Upgrading and removing track need a mouse drag, so a cursor move never changes them by accident.
 */
public final class MapViewModel {

    private static final TaggedLogger LOGGER = Logger.tag("MapViewModel");
    private MapGeometry geometry;
    private final ConstructionService construction;
    private final Function<MapFrameRequest, CompletableFuture<RenderedFrame>> frames;
    private final Supplier<CompletableFuture<MapLabels>> labelSource;
    private final GameOptions gameOptions;
    private final UiExecutor ui;
    private final Consumer<String> errors;
    private final ObjectProperty<IntPoint2D> cursor = new SimpleObjectProperty<>(this, "cursor", IntPoint2D.ZERO);
    private final StringProperty cursorMessage = new SimpleStringProperty(this, "cursorMessage");
    private final ReadOnlyObjectWrapper<RenderedFrame> currentFrame = new ReadOnlyObjectWrapper<>(this, "currentFrame");
    private final ReadOnlyObjectWrapper<MapLabels> labels = new ReadOnlyObjectWrapper<>(this, "labels");
    private final ReadOnlyObjectWrapper<ZoomLevel> zoom = new ReadOnlyObjectWrapper<>(this, "zoom");
    private Consumer<IntPoint2D> centerHandler = tile -> {};
    private BooleanSupplier stationMode = () -> false;
    private Runnable leaveStationMode = () -> {};
    private Consumer<IntPoint2D> doubleClickHandler = tile -> {};
    private IntPoint2D dragStart;
    /** Whether the last press, and the one before it, were in the place station mode. */
    private boolean pressedInStationMode;
    private boolean pressedInStationModeBefore;
    private boolean rendering;
    /** Whether the last frame failed, so that a lasting failure is reported once. */
    private boolean failed;
    private MapViewport pendingViewport;

    /**
     * Creates the map of a game.
     *
     * @param geometry the sizes of the map at the first zoom level
     * @param construction the construction services of the game
     * @param frames renders a frame
     * @param labelSource reads the names on the map
     * @param gameOptions what the map shows
     * @param ui the user interface thread
     * @param errors shows an error to the player
     */
    public MapViewModel(MapGeometry geometry, ConstructionService construction,
                        Function<MapFrameRequest, CompletableFuture<RenderedFrame>> frames,
                        Supplier<CompletableFuture<MapLabels>> labelSource, GameOptions gameOptions,
                        UiExecutor ui, Consumer<String> errors) {
        this.geometry = Objects.requireNonNull(geometry, "geometry");
        zoom.set(geometry.zoom());
        this.construction = Objects.requireNonNull(construction, "construction");
        this.frames = Objects.requireNonNull(frames, "frames");
        this.labelSource = Objects.requireNonNull(labelSource, "labelSource");
        this.gameOptions = Objects.requireNonNull(gameOptions, "gameOptions");
        this.ui = Objects.requireNonNull(ui, "ui");
        this.errors = Objects.requireNonNull(errors, "errors");
        cursorMessage.addListener((observable, oldValue, newValue) -> {
            if (newValue != null && newValue.isEmpty()) {
                cursorMessage.set(null);
            }
        });
    }

    /**
     * Returns the sizes of the map at the current zoom level.
     *
     * @return the geometry
     */
    public MapGeometry geometry() {
        return geometry;
    }

    /**
     * Changes the zoom level. It does nothing while the primary mouse button is pressed on the map,
     * so that a drag plans track on one level.
     *
     * @param level the zoom level
     * @return whether the level changed
     */
    public boolean zoomTo(ZoomLevel level) {
        if (dragStart != null || level == geometry.zoom()) {
            return false;
        }
        geometry = geometry.at(level);
        zoom.set(level);
        return true;
    }

    /**
     * Returns the current zoom level.
     *
     * @return the property
     */
    public ReadOnlyObjectProperty<ZoomLevel> zoomProperty() {
        return zoom.getReadOnlyProperty();
    }

    /**
     * Returns the tile of the map cursor.
     *
     * @return the property
     */
    public ObjectProperty<IntPoint2D> cursorProperty() {
        return cursor;
    }

    /**
     * Returns the message shown at the cursor, or {@code null}.
     *
     * @return the property
     */
    public StringProperty cursorMessageProperty() {
        return cursorMessage;
    }

    /**
     * Returns the frame last rendered.
     *
     * @return the property
     */
    public ReadOnlyObjectProperty<RenderedFrame> currentFrameProperty() {
        return currentFrame.getReadOnlyProperty();
    }

    /**
     * Returns the names of the cities and stations.
     *
     * @return the property
     */
    public ReadOnlyObjectProperty<MapLabels> labelsProperty() {
        return labels.getReadOnlyProperty();
    }

    /**
     * Sets what centers the view on a tile.
     *
     * @param handler centers the view on a tile
     */
    public void setCenterHandler(Consumer<IntPoint2D> handler) {
        centerHandler = Objects.requireNonNull(handler, "handler");
    }

    /**
     * Sets what a double-click on a tile does.
     *
     * @param handler gets the tile
     */
    public void setDoubleClickHandler(Consumer<IntPoint2D> handler) {
        doubleClickHandler = Objects.requireNonNull(handler, "handler");
    }

    /**
     * Double-clicks a tile, after both presses and releases. It does nothing if one of the clicks
     * was in the place station mode, where a click builds and may end the mode.
     *
     * @param tile the tile
     */
    public void doubleClick(IntPoint2D tile) {
        if (!pressedInStationMode && !pressedInStationModeBefore && isOnMap(tile)) {
            doubleClickHandler.accept(tile);
        }
    }

    /**
     * Returns whether a tile is on the map.
     *
     * @param tile the tile
     * @return whether it is on the map
     */
    public boolean isOnMap(IntPoint2D tile) {
        IntPoint2D tiles = geometry.tiles();
        return tile.x() >= 0 && tile.y() >= 0 && tile.x() < tiles.x() && tile.y() < tiles.y();
    }

    /**
     * Presses the primary mouse button on a tile: moves the cursor there and starts a drag.
     *
     * @param tile the tile
     */
    public void pressPrimary(IntPoint2D tile) {
        dragStart = tile;
        pressedInStationModeBefore = pressedInStationMode;
        pressedInStationMode = stationMode.getAsBoolean();
        if (isOnMap(tile)) {
            cursor.set(tile);
        }
    }

    /**
     * Drags the mouse with the primary button to a tile: plans track from the cursor to it.
     *
     * @param tile the tile
     */
    public void drag(IntPoint2D tile) {
        if (dragStart != null && !tile.equals(dragStart)) {
            UiResults.handle(construction.planTo(cursor.get(), tile), ui, ignored -> {}, errors);
        }
    }

    /**
     * Releases the primary mouse button on a tile: builds a station there in the station mode,
     * or else builds the planned track and moves the cursor to its end.
     *
     * @param tile the tile
     */
    public void release(IntPoint2D tile) {
        if (dragStart == null) {
            return;
        }
        dragStart = null;
        UiResults.handle(construction.finishDrag(cursor.get(), tile), ui, end -> {
            end.cursor().ifPresent(cursor::set);
            // A built station ends the place station mode; a failed one stays in it.
            if (end.stationBuilt()) {
                leaveStationMode.run();
            }
        }, errors);
    }

    /**
     * Moves the mouse over a tile without a button pressed: in the place station mode the cursor
     * follows the mouse, so that it shows where the station would go before the click.
     *
     * @param tile the tile
     */
    public void hover(IntPoint2D tile) {
        if (dragStart == null && stationMode.getAsBoolean() && isOnMap(tile)) {
            cursor.set(tile);
        }
    }

    /**
     * Presses the secondary mouse button, which pans the map: drops the planned track.
     */
    public void pressSecondary() {
        UiResults.handle(construction.cancelPlan(), ui, ignored -> {}, errors);
    }

    /**
     * Clicks the secondary mouse button without panning: cancels the place station mode.
     */
    public void clickSecondary() {
        if (stationMode.getAsBoolean()) {
            leaveStationMode.run();
        }
    }

    /**
     * Cancels, as Esc does: drops the planned track and cancels the place station mode.
     */
    public void cancel() {
        UiResults.handle(construction.cancelPlan(), ui, ignored -> {}, errors);
        if (stationMode.getAsBoolean()) {
            leaveStationMode.run();
        }
    }

    /**
     * Sets how the map learns of the place station mode and leaves it.
     *
     * @param isStationMode tells whether the place station mode is on
     * @param leave returns to the build mode before the place station mode
     */
    public void setStationMode(BooleanSupplier isStationMode, Runnable leave) {
        stationMode = Objects.requireNonNull(isStationMode, "isStationMode");
        leaveStationMode = Objects.requireNonNull(leave, "leave");
    }

    /**
     * Moves the cursor one tile with the keyboard and, if allowed, builds track along the move.
     * The result of building is shown as the cursor message.
     *
     * @param direction the direction of the move
     * @param mayBuildTrack whether the key may build track
     * @return whether the cursor moved; false if the move would leave the map
     */
    public boolean keyMove(TileTransition direction, boolean mayBuildTrack) {
        IntPoint2D current = cursor.get();
        IntPoint2D next = IntPoint2D.add(current, direction.getD());
        if (!isOnMap(next)) {
            return false;
        }
        cursor.set(next);
        if (mayBuildTrack) {
            UiResults.handle(construction.moveCursorBuilding(current, direction), ui,
                    status -> status.ifPresent(built -> cursorMessage.set(built.isSuccess() ? null : built.getMessage())),
                    errors);
        }
        return true;
    }

    /**
     * Centers the view on the cursor.
     */
    public void centerOnCursor() {
        centerOn(cursor.get());
    }

    /**
     * Centers the view on a tile.
     *
     * @param tile the tile
     */
    public void centerOn(IntPoint2D tile) {
        centerHandler.accept(Objects.requireNonNull(tile, "tile"));
    }

    /**
     * Asks for a frame of the visible part of the map. While a frame is rendered, only the last
     * request is kept and rendered afterwards. A frame that fails is left out, so the map keeps the
     * last one, and the first of several failures in a row is reported. A frame that the renderer
     * dropped, because the game ended, is ignored.
     *
     * @param viewport the visible part of the map
     */
    public void requestFrame(MapViewport viewport) {
        Objects.requireNonNull(viewport, "viewport");
        if (rendering) {
            pendingViewport = viewport;
            return;
        }
        rendering = true;
        MapFrameRequest request = new MapFrameRequest(geometry.zoom(), viewport.visibleArea(geometry.pixels()),
                cursor.get(), cursorMessage.get(),
                gameOptions.showCargoAtStationsProperty().get(), gameOptions.showStationBordersProperty().get());
        frames.apply(request).whenCompleteAsync((frame, error) -> {
            rendering = false;
            MapViewport pending = pendingViewport;
            pendingViewport = null;
            if (error == null) {
                failed = false;
                currentFrame.set(frame);
            } else if (error instanceof CancellationException || error.getCause() instanceof CancellationException) {
                return;
            } else if (!failed) {
                failed = true;
                LOGGER.error(error, "Could not draw a frame of the map.");
                errors.accept(Messages.text("map.draw_failed", UiResults.message(error)));
            }
            if (pending != null) {
                requestFrame(pending);
            }
        }, ui);
    }

    /**
     * Reads the names of the cities and stations again.
     */
    public void refreshLabels() {
        UiResults.handle(labelSource.get(), ui, labels::set, errors);
    }
}
