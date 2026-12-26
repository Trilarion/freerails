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
import freerails.client.render.asset.ZoomLevel;
import freerails.client.viewmodel.map.MapGeometry;
import freerails.client.viewmodel.map.MapViewModel;
import freerails.util.geometry.IntPoint2D;
import freerails.client.render.frame.RenderedFrame;
import freerails.client.service.game.MapLabels;
import freerails.client.viewmodel.map.GameOptions;
import freerails.client.viewmodel.map.MapViewport;
import freerails.util.geometry.IntRectangle;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.value.ChangeListener;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.geometry.VPos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelBuffer;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.util.Duration;

import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The detailed map in a scroll pane and the overview map. It shows the frames of the
 * {@link MapViewModel}, asks it for a new frame every 25 ms and whenever the map scrolls, pans
 * the map with the secondary mouse button, zooms it with the mouse wheel and the keys, and passes the mouse and the keys to the view model.
 * <p>
 * What a frame shows is placed where it belongs on the map and scrolls with it, so the map follows
 * the mouse without waiting for the next frame. Only the messages to the player stay in place.
 */
public final class MapView implements AutoCloseable {

    /** How far the mouse moves, in pixels, before a right drag counts as panning. */
    private static final double PAN_THRESHOLD = 3;
    /** How far the mouse wheel turns, in pixels of scrolling, before the map zooms: one notch. */
    private static final double ZOOM_THRESHOLD = 40;

    private final MapViewModel viewModel;
    private final GameOptions gameOptions;
    private final ScrollPane scrollPane = new ScrollPane();
    private final Pane mapContent = new Pane();
    private final ImageView backgroundImage = new ImageView();
    private final ImageView mapImage = new ImageView();
    private final Pane cityLabels = new Pane();
    private final Pane stationLabels = new Pane();
    /** The quick message at the top left of the visible part, one line under the other. */
    private final Text quickMessage = new Text();
    /** The permanent message in the middle of the visible part. */
    private final Text permanentMessage = new Text();
    private final Pane overviewPane = new Pane();
    private final ImageView overviewImage = new ImageView();
    private final javafx.scene.shape.Rectangle overviewViewport = new javafx.scene.shape.Rectangle();
    private final javafx.scene.shape.Rectangle overviewViewportOutline = new javafx.scene.shape.Rectangle();
    private final javafx.scene.shape.Rectangle overviewBorder = new javafx.scene.shape.Rectangle();
    private final Timeline animation;
    private final ChangeListener<Boolean> stationNamesListener;
    /** The visible pixels of the map. */
    private IntRectangle visibleArea = new IntRectangle(0, 0, 1, 1);
    /**
     * Whether the old picture stays in place on the screen, because the view jumped to a part of the
     * map that is not rendered yet.
     */
    private boolean holding;
    private double panStartScreenX;
    private double panStartScreenY;
    private MapViewport panStart;
    private boolean panning;
    /** Whether the map was panned since the secondary button was pressed. */
    private boolean panned;
    /** How far the mouse wheel turned with control since the last zoom. */
    private double wheelDelta;
    /** Whether the view is being moved or zoomed, while the scroll pane reports positions that do not count. */
    private boolean positioning;
    /** Whether the map was centered on the cursor once the view had a size. */
    private boolean centeredOnStart;
    private MapViewport viewport = new MapViewport(1, 1, 0, 0);

    /**
     * Creates the controls of the detailed and the overview map.
     *
     * @param viewModel the map
     * @param gameOptions what the map shows
     */
    public MapView(MapViewModel viewModel, GameOptions gameOptions) {
        this.viewModel = Objects.requireNonNull(viewModel, "viewModel");
        this.gameOptions = Objects.requireNonNull(gameOptions, "gameOptions");
        sizeMapContent();
        mapContent.setStyle("-fx-background-color: #303030;");
        backgroundImage.setMouseTransparent(true);
        mapImage.setMouseTransparent(true);
        cityLabels.setMouseTransparent(true);
        stationLabels.setMouseTransparent(true);
        quickMessage.setFont(Font.font("Arial", 12));
        quickMessage.setFill(Color.WHITE);
        quickMessage.setLineSpacing(6);
        permanentMessage.setFont(Font.font("Arial", 24));
        permanentMessage.setFill(Color.LIGHTGRAY);
        for (Text message : new Text[]{quickMessage, permanentMessage}) {
            message.setTextOrigin(VPos.TOP);
            message.setMouseTransparent(true);
        }
        mapContent.getChildren().setAll(backgroundImage, mapImage, cityLabels, stationLabels,
                quickMessage, permanentMessage);
        // The holder fills the view, so that it centers a map that is smaller.
        scrollPane.setContent(new StackPane(mapContent));
        scrollPane.setPannable(false);
        scrollPane.setFitToWidth(true);
        scrollPane.setFitToHeight(true);
        scrollPane.setFocusTraversable(true);
        scrollPane.setStyle("-fx-background: #202020; -fx-background-color: #202020;");

        // The pane takes the size of the overview image, so clicks beside the map select no tile.
        sizeOverview(0, 0);
        overviewImage.setPreserveRatio(false);
        overviewViewport.setFill(Color.TRANSPARENT);
        overviewViewport.setStroke(Color.WHITE);
        overviewViewport.setStrokeWidth(1);
        // A dark line around the white rectangle, so that it shows on light land, too.
        overviewViewportOutline.setFill(Color.TRANSPARENT);
        overviewViewportOutline.setStroke(Color.rgb(0x22, 0x22, 0x22, 0.7));
        overviewViewportOutline.setStrokeWidth(3);
        overviewViewportOutline.xProperty().bind(overviewViewport.xProperty());
        overviewViewportOutline.yProperty().bind(overviewViewport.yProperty());
        overviewViewportOutline.widthProperty().bind(overviewViewport.widthProperty());
        overviewViewportOutline.heightProperty().bind(overviewViewport.heightProperty());
        // A thin border shows the edges of the map on the light background of the side panel.
        overviewBorder.setFill(Color.TRANSPARENT);
        overviewBorder.setStroke(Color.web("#222222"));
        overviewBorder.setStrokeType(javafx.scene.shape.StrokeType.INSIDE);
        overviewBorder.setMouseTransparent(true);
        overviewViewportOutline.setMouseTransparent(true);
        overviewViewport.setMouseTransparent(true);
        overviewPane.getChildren().setAll(overviewImage, overviewBorder, overviewViewportOutline, overviewViewport);

        scrollPane.hvalueProperty().addListener((observable, oldValue, newValue) -> captureViewport());
        scrollPane.vvalueProperty().addListener((observable, oldValue, newValue) -> captureViewport());
        scrollPane.viewportBoundsProperty().addListener((observable, oldValue, newValue) -> {
            // A new game starts with the view centered on the cursor, once the view has a size.
            if (!centeredOnStart && newValue.getWidth() > 0 && newValue.getHeight() > 0) {
                centeredOnStart = true;
                centerOnTile(viewModel.cursorProperty().get());
            }
            captureViewport();
        });
        scrollPane.addEventFilter(KeyEvent.KEY_PRESSED, this::handleKeyPressed);
        scrollPane.addEventFilter(ScrollEvent.SCROLL, this::handleScroll);
        mapContent.setOnMousePressed(this::handleMousePressed);
        mapContent.setOnMouseDragged(this::handleMouseDragged);
        mapContent.setOnMouseReleased(this::handleMouseReleased);
        // The click follows the release, so that the second click is over when a dialog opens.
        mapContent.setOnMouseClicked(event -> {
            if (event.getButton() == MouseButton.PRIMARY && event.getClickCount() == 2 && event.isStillSincePress()) {
                viewModel.doubleClick(mapPoint(event.getX(), event.getY()));
            }
        });
        mapContent.setOnMouseMoved(event -> viewModel.hover(mapPoint(event.getX(), event.getY())));
        overviewPane.setOnMouseClicked(event -> centerOnTile(viewModel.geometry().tileOnOverview(event.getX(), event.getY())));

        viewModel.setCenterHandler(this::centerOnTile);
        viewModel.currentFrameProperty().addListener((observable, oldValue, newValue) -> publish(newValue));
        viewModel.labelsProperty().addListener((observable, oldValue, newValue) -> showLabels(newValue));
        stationNamesListener = (observable, oldValue, newValue) -> stationLabels.setVisible(newValue);
        gameOptions.showStationNamesProperty().addListener(stationNamesListener);
        stationLabels.setVisible(gameOptions.showStationNamesProperty().get());
        showLabels(viewModel.labelsProperty().get());
        animation = new Timeline(new KeyFrame(Duration.millis(25), event -> viewModel.requestFrame(viewport)));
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
     * Gives the overview pane a fixed size.
     *
     * @param width the width in pixels
     * @param height the height in pixels
     */
    private void sizeOverview(double width, double height) {
        overviewPane.setMinSize(width, height);
        overviewPane.setPrefSize(width, height);
        overviewPane.setMaxSize(width, height);
        overviewBorder.setWidth(width);
        overviewBorder.setHeight(height);
    }

    /**
     * Centers the detailed map on a tile.
     *
     * @param tile the tile
     */
    private void centerOnTile(IntPoint2D tile) {
        MapGeometry geometry = viewModel.geometry();
        Bounds bounds = scrollPane.getViewportBounds();
        scrollTo(new MapViewport(bounds.getWidth(), bounds.getHeight(), 0, 0)
                .centeredOn(tile.x() * geometry.scale(), tile.y() * geometry.scale(), geometry.pixels()));
    }

    /**
     * Scrolls the detailed map to the position of a viewport.
     *
     * @param target the viewport
     */
    private void scrollTo(MapViewport target) {
        boolean partOfChange = positioning;
        positioning = true;
        try {
            scrollPane.setHvalue(target.horizontalValue());
            scrollPane.setVvalue(target.verticalValue());
        } finally {
            positioning = partOfChange;
        }
        // Both directions count as one step, so that no frame is rendered for a place in between.
        captureViewport();
    }

    /**
     * Gives the map content the size of the map at the current zoom level.
     */
    private void sizeMapContent() {
        IntPoint2D pixels = viewModel.geometry().pixels();
        mapContent.setMinSize(pixels.x(), pixels.y());
        mapContent.setPrefSize(pixels.x(), pixels.y());
        mapContent.setMaxSize(pixels.x(), pixels.y());
    }

    /**
     * Zooms by one level around the middle of the visible part of the map.
     *
     * @param step 1 to zoom in, -1 to zoom out
     */
    public void zoomAtCenter(int step) {
        zoomAround(step, visibleArea.x() + visibleArea.width() / 2.0, visibleArea.y() + visibleArea.height() / 2.0);
    }

    /**
     * Zooms by one level around the middle of the cursor tile, or centers the view on it if it is
     * not visible.
     *
     * @param step 1 to zoom in, -1 to zoom out
     */
    private void zoomAtCursor(int step) {
        MapGeometry geometry = viewModel.geometry();
        IntPoint2D cursor = viewModel.cursorProperty().get();
        double x = (cursor.x() + 0.5) * geometry.scale();
        double y = (cursor.y() + 0.5) * geometry.scale();
        boolean visible = x >= visibleArea.x() && x < visibleArea.x() + visibleArea.width()
                && y >= visibleArea.y() && y < visibleArea.y() + visibleArea.height();
        if (zoomAround(step, x, y) && !visible) {
            centerOnTile(cursor);
        }
    }

    /**
     * Zooms by one level and keeps a point of the map where it is in the view. The shown images are
     * scaled until the first frame at the new level arrives.
     *
     * @param step 1 to zoom in, -1 to zoom out
     * @param x the horizontal position of the point in pixels of the map
     * @param y the vertical position of the point in pixels of the map
     * @return whether the zoom level changed
     */
    private boolean zoomAround(int step, double x, double y) {
        MapGeometry old = viewModel.geometry();
        if (panning || !viewModel.zoomTo(step > 0 ? old.zoom().in() : old.zoom().out())) {
            return false;
        }
        MapGeometry geometry = viewModel.geometry();
        MapViewport target = viewport.zoomedAround(x, y, old.pixels(), geometry.pixels());
        positioning = true;
        try {
            sizeMapContent();
            // The scroll pane moves the content when its size changes, so scroll after the layout.
            scrollPane.layout();
            scrollTo(target);
        } finally {
            positioning = false;
        }
        double ratio = geometry.scale() / (double) old.scale();
        for (ImageView view : new ImageView[]{backgroundImage, mapImage}) {
            Bounds bounds = view.getBoundsInParent();
            fitTo(view, bounds.getWidth() * ratio, bounds.getHeight() * ratio);
            view.relocate(bounds.getMinX() * ratio, bounds.getMinY() * ratio);
        }
        holdPicture(0, 0);
        holding = false;
        showLabels(viewModel.labelsProperty().get());
        Bounds bounds = scrollPane.getViewportBounds();
        visibleArea = new MapViewport(bounds.getWidth(), bounds.getHeight(), target.horizontalValue(),
                target.verticalValue()).visibleArea(geometry.pixels());
        captureViewport();
        return true;
    }

    /**
     * Scales the image of a view to a size.
     *
     * @param view the view
     * @param width the width in pixels, or 0 for the width of the image
     * @param height the height in pixels, or 0 for the height of the image
     */
    private static void fitTo(ImageView view, double width, double height) {
        view.setFitWidth(width);
        view.setFitHeight(height);
    }

    /**
     * Stops asking for frames.
     */
    @Override
    public void close() {
        animation.stop();
        gameOptions.showStationNamesProperty().removeListener(stationNamesListener);
    }

    /**
     * Takes the scroll position and asks for a frame of it. If the view jumped to a part of the map that is
     * not rendered yet, the old picture stays in place until that frame arrives.
     */
    private void captureViewport() {
        if (positioning) {
            return;
        }
        Bounds bounds = scrollPane.getViewportBounds();
        double width = Math.max(1, bounds.getWidth());
        double height = Math.max(1, bounds.getHeight());
        viewport = new MapViewport(width, height, scrollPane.getHvalue(), scrollPane.getVvalue());
        IntRectangle old = visibleArea;
        visibleArea = viewport.visibleArea(viewModel.geometry().pixels());
        int deltaX = visibleArea.x() - old.x();
        int deltaY = visibleArea.y() - old.y();
        boolean jumped = Math.abs(deltaX) > visibleArea.width() / 2 || Math.abs(deltaY) > visibleArea.height() / 2;
        holding = !backgroundCoversView() && (holding || jumped);
        if (holding) {
            holdPicture(backgroundImage.getTranslateX() + deltaX, backgroundImage.getTranslateY() + deltaY);
        } else {
            holdPicture(0, 0);
        }
        placeMessages();
        viewModel.requestFrame(viewport);
    }

    /**
     * Returns whether the shown background covers the visible part of the map.
     *
     * @return whether no part of the view is without background
     */
    private boolean backgroundCoversView() {
        Bounds size = backgroundImage.getLayoutBounds();
        double x = backgroundImage.getLayoutX();
        double y = backgroundImage.getLayoutY();
        return x <= visibleArea.x() && y <= visibleArea.y()
                && x + size.getWidth() >= visibleArea.x() + visibleArea.width()
                && y + size.getHeight() >= visibleArea.y() + visibleArea.height();
    }

    /**
     * Moves the shown images and names away from their place on the map.
     *
     * @param x how far to the right, in pixels; 0 for their place
     * @param y how far down, in pixels; 0 for their place
     */
    private void holdPicture(double x, double y) {
        for (Node node : new Node[]{backgroundImage, mapImage, cityLabels, stationLabels}) {
            node.setTranslateX(x);
            node.setTranslateY(y);
        }
    }

    /**
     * Places the messages to the player in the visible part of the map.
     */
    private void placeMessages() {
        quickMessage.relocate(visibleArea.x() + 50, visibleArea.y() + 39);
        Bounds size = permanentMessage.getLayoutBounds();
        permanentMessage.relocate(Math.round(visibleArea.x() + (visibleArea.width() - size.getWidth()) / 2),
                Math.round(visibleArea.y() + visibleArea.height() / 2.0 - size.getHeight()));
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
        ZoomLevel zoom = viewModel.geometry().zoom();
        TileGeometry tiles = zoom.geometry();
        int cityFontSize = zoom == ZoomLevel.FAR ? 12 : 20;
        List<Node> cities = new ArrayList<>();
        for (MapLabels.Label city : labels.cities()) {
            IntPoint2D tileOrigin = tiles.tileOrigin(city.location());
            Text label = new Text(city.name());
            label.setFont(Font.font("Arial", cityFontSize));
            label.setFill(Color.WHITE);
            label.setX(tileOrigin.x());
            label.setY(tileOrigin.y() + 10);
            cities.add(label);
        }
        List<Node> stations = new ArrayList<>();
        for (MapLabels.Label station : labels.stations()) {
            IntPoint2D tileOrigin = tiles.tileOrigin(station.location());
            int fontSize = 12;
            Text measurement = new Text(station.name());
            measurement.setFont(Font.font("Arial", fontSize));
            double textWidth = measurement.getLayoutBounds().getWidth();
            double positionX = tileOrigin.x() + tiles.tileSize() / 2.0;
            double positionY = tileOrigin.y() + tiles.tileSize();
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
        // The overview map is sent only when it changed, so it counts even if the zoom level changed since.
        if (frame.overviewPixels() != null) {
            overviewImage.setImage(image(frame.overviewWidth(), frame.overviewHeight(), frame.overviewPixels()));
            overviewImage.relocate(0, 0);
            sizeOverview(frame.overviewWidth(), frame.overviewHeight());
        }
        if (frame.zoom() != viewModel.geometry().zoom()) {
            return;
        }
        // The view may have scrolled on since the request, but the frame still belongs to its place on the map.
        if (frame.backgroundPixels() != null) {
            fitTo(backgroundImage, 0, 0);
            backgroundImage.setImage(image(frame.backgroundWidth(), frame.backgroundHeight(), frame.backgroundPixels()));
            backgroundImage.relocate(frame.backgroundX(), frame.backgroundY());
        }
        fitTo(mapImage, 0, 0);
        mapImage.setImage(image(frame.width(), frame.height(), frame.dynamicPixels()));
        mapImage.relocate(frame.x(), frame.y());
        holding = holding && !backgroundCoversView();
        if (holding) {
            // The frame was requested before the jump, so it is shown as if the view were still there.
            IntPoint2D pixels = viewModel.geometry().pixels();
            holdPicture(visibleArea.x() - Math.round(frame.viewportX() * pixels.x() / frame.overviewWidth()),
                    visibleArea.y() - Math.round(frame.viewportY() * pixels.y() / frame.overviewHeight()));
        } else {
            holdPicture(0, 0);
        }
        overviewViewport.setX(frame.viewportX());
        overviewViewport.setY(frame.viewportY());
        overviewViewport.setWidth(frame.viewportWidth());
        overviewViewport.setHeight(frame.viewportHeight());
        quickMessage.setText(Objects.requireNonNullElse(frame.quickMessage(), ""));
        permanentMessage.setText(Objects.requireNonNullElse(frame.permanentMessage(), ""));
        placeMessages();
    }

    /**
     * Returns an image that shows pixels without copying them.
     *
     * @param width the width
     * @param height the height
     * @param pixels the premultiplied ARGB pixels, which must not change any more
     * @return the image
     */
    private static WritableImage image(int width, int height, int[] pixels) {
        return new WritableImage(new PixelBuffer<>(width, height, IntBuffer.wrap(pixels), PixelFormat.getIntArgbPreInstance()));
    }

    /**
     * Zooms around the mouse pointer when the wheel turns with control. Small steps, as of a
     * touchpad, are added up, and one event zooms by at most one level.
     *
     * @param event the scroll event
     */
    private void handleScroll(ScrollEvent event) {
        if (!event.isControlDown()) {
            wheelDelta = 0;
            return;
        }
        event.consume();
        // What a touchpad scrolls on after it is released does not zoom.
        if (event.isInertia()) {
            return;
        }
        if (wheelDelta * event.getDeltaY() < 0) {
            wheelDelta = 0;
        }
        wheelDelta += event.getDeltaY();
        if (Math.abs(wheelDelta) >= ZOOM_THRESHOLD) {
            Point2D point = mapContent.sceneToLocal(event.getSceneX(), event.getSceneY());
            zoomAround(wheelDelta > 0 ? 1 : -1, point.getX(), point.getY());
            wheelDelta = 0;
        }
    }

    /**
     * Passes the map keys on: cursor moves go to the view model (see {@link MapKeyBindings} for
     * the keys that move the cursor and those that may build track); plus and minus
     * zoom the map, C centers it on the cursor, and Esc drops the planned track.
     *
     * @param event the key event
     */
    private void handleKeyPressed(KeyEvent event) {
        var move = MapKeyBindings.cursorMove(event.getCode(), event.isControlDown());
        int zoomStep = event.isAltDown() ? 0 : MapKeyBindings.zoomStep(event.getCode());
        if (move.isPresent()) {
            viewModel.keyMove(move.get().direction(), move.get().mayBuildTrack());
            event.consume();
        } else if (zoomStep != 0) {
            zoomAtCursor(zoomStep);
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
            panned = false;
            panStartScreenX = event.getScreenX();
            panStartScreenY = event.getScreenY();
            panStart = viewport;
        }
    }

    /**
     * Pans the map, or plans track to the tile under the mouse.
     *
     * @param event the mouse event
     */
    private void handleMouseDragged(MouseEvent event) {
        if (event.isSecondaryButtonDown() && panning) {
            double dx = event.getScreenX() - panStartScreenX;
            double dy = event.getScreenY() - panStartScreenY;
            panned |= Math.abs(dx) > PAN_THRESHOLD || Math.abs(dy) > PAN_THRESHOLD;
            scrollTo(panStart.draggedBy(dx, dy, viewModel.geometry().pixels()));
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
            // A right click without panning cancels the place station mode.
            if (!panned) {
                viewModel.clickSecondary();
            }
        } else if (event.getButton() == MouseButton.PRIMARY) {
            viewModel.release(mapPoint(event.getX(), event.getY()));
        }
    }

    /**
     * Converts a mouse position on the detailed map to a tile.
     *
     * @param x the horizontal position in map pixels
     * @param y the vertical position in map pixels
     * @return the tile
     */
    private IntPoint2D mapPoint(double x, double y) {
        return viewModel.geometry().tileAt(x, y);
    }
}
