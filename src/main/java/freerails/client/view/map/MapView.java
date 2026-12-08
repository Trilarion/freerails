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

package freerails.client.view.map;

import freerails.client.render.asset.TileGeometry;
import freerails.client.render.map.RenderedFrame;
import freerails.client.service.game.GameQueries.MapLabels;
import freerails.client.viewmodel.game.DisplayOptions;
import freerails.client.viewmodel.map.MapGeometry;
import freerails.client.viewmodel.map.MapViewModel;
import freerails.client.viewmodel.map.MapViewModel.MapViewport;
import freerails.util.geometry.IntPoint2D;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.value.ChangeListener;
import javafx.geometry.Bounds;
import javafx.geometry.Rectangle2D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The detailed map in a scroll pane and the overview map. It shows the frames of the
 * {@link MapViewModel}, asks it for a new frame every 40 ms and whenever the map scrolls, pans
 * the map with the secondary mouse button, and passes the mouse and the keys to the view model.
 */
public final class MapView implements AutoCloseable {

    private final MapViewModel viewModel;
    private final MapGeometry geometry;
    private final DisplayOptions displayOptions;
    private final ScrollPane scrollPane = new ScrollPane();
    private final Pane mapContent = new Pane();
    private final ImageView backgroundImage = new ImageView();
    private final ImageView mapImage = new ImageView();
    private final Pane cityLabels = new Pane();
    private final Pane stationLabels = new Pane();
    private final Pane overviewPane = new Pane();
    private final ImageView overviewImage = new ImageView();
    private final javafx.scene.shape.Rectangle overviewViewport = new javafx.scene.shape.Rectangle();
    private final Timeline animation;
    private final ChangeListener<Boolean> stationNamesListener;
    private final int mapWidth;
    private final int mapHeight;
    private double visibleX;
    private double visibleY;
    private double retainedViewportX;
    private double retainedViewportY;
    private double panStartScreenX;
    private double panStartScreenY;
    private double panStartHorizontalValue;
    private double panStartVerticalValue;
    private boolean panning;
    private MapViewport viewport = new MapViewport(1, 1, 0, 0);

    /**
     * Creates the controls of the detailed and the overview map.
     *
     * @param viewModel the map
     * @param displayOptions what the map shows
     */
    public MapView(MapViewModel viewModel, DisplayOptions displayOptions) {
        this.viewModel = Objects.requireNonNull(viewModel, "viewModel");
        this.displayOptions = Objects.requireNonNull(displayOptions, "displayOptions");
        geometry = viewModel.geometry();
        mapWidth = geometry.pixels().x();
        mapHeight = geometry.pixels().y();
        mapContent.setMinSize(mapWidth, mapHeight);
        mapContent.setPrefSize(mapWidth, mapHeight);
        mapContent.setMaxSize(mapWidth, mapHeight);
        mapContent.setStyle("-fx-background-color: #303030;");
        backgroundImage.setMouseTransparent(true);
        mapImage.setMouseTransparent(false);
        mapImage.setPickOnBounds(true);
        cityLabels.setMouseTransparent(true);
        stationLabels.setMouseTransparent(true);
        mapContent.getChildren().setAll(backgroundImage, mapImage, cityLabels, stationLabels);
        scrollPane.setContent(mapContent);
        scrollPane.setPannable(false);
        scrollPane.setFitToWidth(false);
        scrollPane.setFitToHeight(false);
        scrollPane.setFocusTraversable(true);
        scrollPane.setStyle("-fx-background: #202020; -fx-background-color: #202020;");

        overviewPane.setMinSize(200, 200);
        overviewPane.setPrefSize(200, 200);
        overviewPane.setMaxSize(200, 200);
        overviewImage.setPreserveRatio(false);
        overviewViewport.setFill(Color.TRANSPARENT);
        overviewViewport.setStroke(Color.WHITE);
        overviewViewport.setStrokeWidth(1);
        overviewPane.getChildren().setAll(overviewImage, overviewViewport);

        scrollPane.hvalueProperty().addListener((observable, oldValue, newValue) -> captureViewport());
        scrollPane.vvalueProperty().addListener((observable, oldValue, newValue) -> captureViewport());
        scrollPane.viewportBoundsProperty().addListener((observable, oldValue, newValue) -> captureViewport());
        scrollPane.addEventFilter(KeyEvent.KEY_PRESSED, this::handleKeyPressed);
        mapImage.setOnMousePressed(this::handleMousePressed);
        mapImage.setOnMouseDragged(this::handleMouseDragged);
        mapImage.setOnMouseReleased(this::handleMouseReleased);
        overviewPane.setOnMouseClicked(event -> centerOnTile(new IntPoint2D(
                (int) (event.getX() / geometry.overviewScale()), (int) (event.getY() / geometry.overviewScale()))));

        viewModel.setCenterHandler(this::centerOnTile);
        viewModel.currentFrameProperty().addListener((observable, oldValue, newValue) -> publish(newValue));
        viewModel.labelsProperty().addListener((observable, oldValue, newValue) -> showLabels(newValue));
        stationNamesListener = (observable, oldValue, newValue) -> stationLabels.setVisible(newValue);
        displayOptions.showStationNamesProperty().addListener(stationNamesListener);
        stationLabels.setVisible(displayOptions.showStationNamesProperty().get());
        showLabels(viewModel.labelsProperty().get());
        animation = new Timeline(new KeyFrame(Duration.millis(40), event -> viewModel.requestFrame(viewport)));
        animation.setCycleCount(Timeline.INDEFINITE);
        animation.play();
        captureViewport();
    }

    /**
     * Returns the detailed map's scroll pane.
     *
     * @return the scroll pane
     */
    public Node getMainView() {
        return scrollPane;
    }

    /**
     * Returns the overview map with the visible area marked.
     *
     * @return the overview map
     */
    public Node getOverviewView() {
        return overviewPane;
    }

    /**
     * Centers the detailed map on a tile.
     *
     * @param tile the tile
     */
    private void centerOnTile(IntPoint2D tile) {
        Bounds bounds = scrollPane.getViewportBounds();
        double maxX = Math.max(0, mapWidth - bounds.getWidth());
        double maxY = Math.max(0, mapHeight - bounds.getHeight());
        double x = tile.x() * geometry.scale() - bounds.getWidth() / 2;
        double y = tile.y() * geometry.scale() - bounds.getHeight() / 2;
        scrollPane.setHvalue(maxX == 0 ? 0 : Math.clamp(x / maxX, 0, 1));
        scrollPane.setVvalue(maxY == 0 ? 0 : Math.clamp(y / maxY, 0, 1));
    }

    /**
     * Stops asking for frames.
     */
    @Override
    public void close() {
        animation.stop();
        displayOptions.showStationNamesProperty().removeListener(stationNamesListener);
    }

    /**
     * Takes the scroll position and moves the shown images along until the next frame arrives.
     */
    private void captureViewport() {
        Bounds bounds = scrollPane.getViewportBounds();
        double width = Math.max(1, bounds.getWidth());
        double height = Math.max(1, bounds.getHeight());
        double horizontalValue = scrollPane.getHvalue();
        double verticalValue = scrollPane.getVvalue();
        viewport = new MapViewport(width, height, horizontalValue, verticalValue);
        int visibleWidth = (int) Math.ceil(width);
        int visibleHeight = (int) Math.ceil(height);
        visibleX = Math.clamp(Math.round(horizontalValue * Math.max(0, mapWidth - width)), 0,
                Math.max(0, mapWidth - visibleWidth));
        visibleY = Math.clamp(Math.round(verticalValue * Math.max(0, mapHeight - height)), 0,
                Math.max(0, mapHeight - visibleHeight));
        retainDisplayedFrame(visibleX, visibleY);
        viewModel.requestFrame(viewport);
    }

    /**
     * Moves the shown images so that they stay where they are on the map while it scrolls.
     *
     * @param x the left edge of the visible part
     * @param y the top edge of the visible part
     */
    private void retainDisplayedFrame(double x, double y) {
        double deltaX = x - retainedViewportX;
        double deltaY = y - retainedViewportY;
        for (Node node : new Node[]{backgroundImage, mapImage, cityLabels, stationLabels}) {
            node.setTranslateX(node.getTranslateX() + deltaX);
            node.setTranslateY(node.getTranslateY() + deltaY);
        }
        retainedViewportX = x;
        retainedViewportY = y;
    }

    /**
     * Shows the names of the cities and stations as text of the scene graph.
     *
     * @param labels the names, or {@code null} before they are read
     */
    private void showLabels(MapLabels labels) {
        if (labels == null) {
            return;
        }
        List<Node> cities = new ArrayList<>();
        for (MapLabels.Label city : labels.cities()) {
            IntPoint2D tileOrigin = TileGeometry.tileOrigin(city.location());
            Text label = new Text(city.name());
            label.setFont(Font.font("Arial", 20));
            label.setFill(Color.WHITE);
            label.setX(tileOrigin.x());
            label.setY(tileOrigin.y() + 10);
            cities.add(label);
        }
        List<Node> stations = new ArrayList<>();
        for (MapLabels.Label station : labels.stations()) {
            IntPoint2D tileOrigin = TileGeometry.tileOrigin(station.location());
            int fontSize = 12;
            Text measurement = new Text(station.name());
            measurement.setFont(Font.font("Arial", fontSize));
            double textWidth = measurement.getLayoutBounds().getWidth();
            double positionX = tileOrigin.x() + TileGeometry.TILE_PIXEL_SIZE / 2.0;
            double positionY = tileOrigin.y() + TileGeometry.TILE_PIXEL_SIZE;
            javafx.scene.shape.Rectangle background = new javafx.scene.shape.Rectangle(
                    positionX - textWidth * 0.6, positionY, textWidth * 1.2, fontSize * 1.5);
            background.setFill(Color.BLACK);
            background.setStroke(Color.WHITE);

            Text label = new Text(station.name());
            label.setFont(Font.font("Arial", fontSize));
            label.setFill(Color.WHITE);
            label.setX(positionX - textWidth / 2);
            label.setY(positionY + fontSize + 1);
            Group stationLabel = new Group(background, label);
            stationLabel.setManaged(false);
            stations.add(stationLabel);
        }
        cityLabels.getChildren().setAll(cities);
        stationLabels.getChildren().setAll(stations);
    }

    /**
     * Shows a rendered frame.
     *
     * @param frame the frame
     */
    private void publish(RenderedFrame frame) {
        if (frame == null) {
            return;
        }
        boolean currentViewport = frame.x() == visibleX && frame.y() == visibleY;
        boolean backgroundCoversViewport = frame.backgroundPixels() != null
                && new Rectangle2D(frame.backgroundX(), frame.backgroundY(), frame.backgroundWidth(),
                frame.backgroundHeight()).contains((int) visibleX, (int) visibleY,
                (int) Math.ceil(viewport.width()), (int) Math.ceil(viewport.height()));
        if (backgroundCoversViewport) {
            backgroundImage.setImage(image(frame.backgroundWidth(), frame.backgroundHeight(), frame.backgroundPixels()));
            backgroundImage.relocate(frame.backgroundX(), frame.backgroundY());
            resetTranslation();
        }
        if (frame.overviewPixels() != null) {
            overviewImage.setImage(image(frame.overviewWidth(), frame.overviewHeight(), frame.overviewPixels()));
            overviewImage.relocate(0, 0);
        }
        if (currentViewport) {
            resetTranslation();
            mapImage.setImage(image(frame.width(), frame.height(), frame.dynamicPixels()));
            mapImage.relocate(frame.x(), frame.y());
            mapImage.setTranslateX(0);
            mapImage.setTranslateY(0);
            overviewViewport.setX(frame.viewportX());
            overviewViewport.setY(frame.viewportY());
            overviewViewport.setWidth(frame.viewportWidth());
            overviewViewport.setHeight(frame.viewportHeight());
            retainedViewportX = frame.x();
            retainedViewportY = frame.y();
        }
    }

    /**
     * Moves the background and the names back to where they belong on the map.
     */
    private void resetTranslation() {
        for (Node node : new Node[]{backgroundImage, cityLabels, stationLabels}) {
            node.setTranslateX(0);
            node.setTranslateY(0);
        }
    }

    /**
     * Converts ARGB pixels to an image.
     *
     * @param width the width
     * @param height the height
     * @param pixels the pixels
     * @return the image
     */
    private static WritableImage image(int width, int height, int[] pixels) {
        WritableImage image = new WritableImage(width, height);
        image.getPixelWriter().setPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), pixels, 0, width);
        return image;
    }

    /**
     * Passes the map keys on: cursor moves go to the view model (see {@link MapKeyBindings} for
     * the keys that move the cursor and those that may build track); C centers the map on the
     * cursor and Esc drops the planned track.
     *
     * @param event the key event
     */
    private void handleKeyPressed(KeyEvent event) {
        var move = MapKeyBindings.cursorMove(event.getCode(), event.isControlDown());
        if (move.isPresent()) {
            viewModel.keyMove(move.get().direction(), move.get().mayBuildTrack());
            event.consume();
        } else if (event.getCode() == KeyCode.C) {
            viewModel.centerOnCursor();
            event.consume();
        } else if (event.getCode() == KeyCode.ESCAPE) {
            viewModel.cancel();
            event.consume();
        }
    }

    /**
     * Selects a tile with the primary button, or starts panning with the secondary button.
     *
     * @param event the mouse event
     */
    private void handleMousePressed(MouseEvent event) {
        scrollPane.requestFocus();
        if (event.getButton() == MouseButton.PRIMARY) {
            viewModel.pressPrimary(mapPoint(event.getX(), event.getY()));
        } else if (event.getButton() == MouseButton.SECONDARY) {
            viewModel.pressSecondary();
            panning = true;
            panStartScreenX = event.getScreenX();
            panStartScreenY = event.getScreenY();
            panStartHorizontalValue = scrollPane.getHvalue();
            panStartVerticalValue = scrollPane.getVvalue();
        }
    }

    /**
     * Pans the map, or plans track to the tile under the mouse.
     *
     * @param event the mouse event
     */
    private void handleMouseDragged(MouseEvent event) {
        if (event.isSecondaryButtonDown() && panning) {
            double maxX = Math.max(0, mapWidth - viewport.width());
            double maxY = Math.max(0, mapHeight - viewport.height());
            double deltaX = event.getScreenX() - panStartScreenX;
            double deltaY = event.getScreenY() - panStartScreenY;
            scrollPane.setHvalue(maxX == 0 ? 0 : Math.clamp(panStartHorizontalValue - deltaX / maxX, 0, 1));
            scrollPane.setVvalue(maxY == 0 ? 0 : Math.clamp(panStartVerticalValue - deltaY / maxY, 0, 1));
            event.consume();
        } else if (event.isPrimaryButtonDown()) {
            viewModel.drag(mapPoint(event.getX(), event.getY()));
        }
    }

    /**
     * Ends panning, or builds what the drag planned.
     *
     * @param event the mouse event
     */
    private void handleMouseReleased(MouseEvent event) {
        if (event.getButton() == MouseButton.SECONDARY) {
            panning = false;
        } else if (event.getButton() == MouseButton.PRIMARY) {
            viewModel.release(mapPoint(event.getX(), event.getY()));
        }
    }

    /**
     * Converts a mouse position on the detailed map image to a tile.
     *
     * @param x the horizontal position on the image
     * @param y the vertical position on the image
     * @return the tile
     */
    private IntPoint2D mapPoint(double x, double y) {
        return mapPointToTile(visibleX, visibleY, x, y, geometry.scale());
    }

    /**
     * Converts a position in the viewport to a tile.
     *
     * @param visibleX the horizontal map offset in pixels
     * @param visibleY the vertical map offset in pixels
     * @param x the horizontal position in the viewport
     * @param y the vertical position in the viewport
     * @param tileSize the size of a tile in pixels
     * @return the tile under the position
     * @throws IllegalArgumentException if the tile size is not positive and finite
     */
    static IntPoint2D mapPointToTile(double visibleX, double visibleY, double x, double y, double tileSize) {
        if (!Double.isFinite(tileSize) || tileSize <= 0) {
            throw new IllegalArgumentException("Tile size must be positive and finite.");
        }
        return new IntPoint2D((int) ((visibleX + x) / tileSize), (int) ((visibleY + y) / tileSize));
    }
}
