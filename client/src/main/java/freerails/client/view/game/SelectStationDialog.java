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

import freerails.client.i18n.Messages;
import freerails.client.service.game.StationMap;
import freerails.client.view.map.MapKeyBindings;
import freerails.client.viewmodel.game.SelectStationViewModel;
import freerails.client.viewmodel.game.StationMapGeometry.Position;
import javafx.geometry.Insets;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeLineCap;
import javafx.stage.Stage;

import java.util.Map;

/**
 * The dialog that selects the station of a stop: a simplified map with the stations, the track,
 * the stop numbers, and the route, and beside it the cargo of the selected station. The mouse,
 * the number pad, and the arrow keys select a station; a click or Enter accepts it.
 */
final class SelectStationDialog {

    /** The width and height of a station on the map, in pixels. */
    private static final double STATION_SIZE = 10;
    private static final Color SELECTED = Color.web("#e07000");
    private static final Color ROUTE = Color.web("#1f5fbf");

    private SelectStationDialog() {
    }

    /**
     * Shows the dialog and returns when it is closed.
     *
     * @param owner the owner window
     * @param viewModel the choice
     */
    static void show(Stage owner, SelectStationViewModel viewModel) {
        Dialog<ButtonType> dialog = create(viewModel);
        dialog.initOwner(owner);
        if (dialog.showAndWait().filter(result -> result.getButtonData() == ButtonBar.ButtonData.OK_DONE).isPresent()) {
            viewModel.accept();
        }
    }

    /**
     * Creates the dialog.
     *
     * @param viewModel the choice
     * @return the dialog, whose result is the button "Select" if the station is accepted
     */
    static Dialog<ButtonType> create(SelectStationViewModel viewModel) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(Messages.text("select_station.title"));
        dialog.setHeaderText(viewModel.title());
        ButtonType select = new ButtonType(Messages.text("select_station.select"), ButtonBar.ButtonData.OK_DONE);

        Pane map = new Pane();
        map.setMinSize(SelectStationViewModel.MAP_WIDTH, SelectStationViewModel.MAP_HEIGHT);
        map.setMaxSize(SelectStationViewModel.MAP_WIDTH, SelectStationViewModel.MAP_HEIGHT);
        map.setStyle("-fx-background-color: #f4f1e6; -fx-border-color: #888888;");
        // Track may lead beyond the outermost stations.
        map.setClip(new Rectangle(SelectStationViewModel.MAP_WIDTH, SelectStationViewModel.MAP_HEIGHT));
        map.setOnMouseMoved(event -> viewModel.selectNearest(event.getX(), event.getY()));
        map.setOnMouseClicked(event -> {
            if (event.getButton() == MouseButton.PRIMARY) {
                viewModel.selectNearest(event.getX(), event.getY());
                dialog.setResult(select);
                dialog.close();
            }
        });

        Label name = new Label();
        name.setStyle("-fx-font-weight: bold;");
        name.setWrapText(true);
        Label waiting = new Label();
        Label demand = new Label();
        VBox side = new VBox(4, name, heading(Messages.text("select_station.waiting")), waiting,
                heading(Messages.text("select_station.demands")), demand);
        side.setPrefWidth(190);
        side.setMinWidth(190);

        // The track stays the same; the route, the stations, and the numbers follow the selection.
        Pane track = new Pane();
        viewModel.map().track().forEach(line -> track.getChildren().add(line(viewModel, line, Color.GRAY)));
        Pane stops = new Pane();
        map.getChildren().setAll(track, stops);
        Runnable update = () -> {
            drawStops(stops, viewModel);
            name.setText(viewModel.selectedProperty().get().choice().name());
            waiting.setText(viewModel.waitingText());
            demand.setText(viewModel.demandText());
        };
        viewModel.selectedProperty().addListener((observable, oldValue, newValue) -> update.run());
        update.run();

        dialog.getDialogPane().setContent(new HBox(12, map, side));
        dialog.getDialogPane().getButtonTypes().setAll(select, ButtonType.CANCEL);
        // Before the buttons, which would move the focus with the arrow keys.
        dialog.getDialogPane().addEventFilter(KeyEvent.KEY_PRESSED, event ->
                MapKeyBindings.direction(event.getCode()).ifPresent(direction -> {
                    viewModel.move(direction);
                    event.consume();
                }));
        return dialog;
    }

    /**
     * Creates a heading of the side panel.
     *
     * @param text the text
     * @return the heading
     */
    private static Label heading(String text) {
        Label heading = new Label(text);
        heading.setPadding(new Insets(8, 0, 0, 0));
        heading.setStyle("-fx-text-fill: #555555;");
        return heading;
    }

    /**
     * Draws the route, the stations, and the stop numbers.
     *
     * @param pane replaces its content
     * @param viewModel the choice
     */
    private static void drawStops(Pane pane, SelectStationViewModel viewModel) {
        pane.getChildren().clear();
        for (StationMap.Line part : viewModel.route()) {
            Line line = line(viewModel, part, ROUTE);
            line.setStrokeWidth(3);
            line.setStrokeLineCap(StrokeLineCap.ROUND);
            line.getStrokeDashArray().setAll(0.0, 7.0);
            pane.getChildren().add(line);
        }
        Map<Integer, String> numbers = viewModel.stopNumbers();
        for (StationMap.Station station : viewModel.map().stations()) {
            Position position = viewModel.geometry().position(station.choice().location());
            boolean selected = station.equals(viewModel.selectedProperty().get());
            double size = selected ? STATION_SIZE + 4 : STATION_SIZE;
            Rectangle square = new Rectangle(position.x() - size / 2, position.y() - size / 2, size, size);
            square.setFill(selected ? SELECTED : Color.WHITE);
            square.setStroke(Color.BLACK);
            pane.getChildren().add(square);
            String number = numbers.get(station.choice().id());
            if (number != null) {
                Label label = new Label(number);
                label.setStyle("-fx-font-weight: bold;");
                label.relocate(position.x() + STATION_SIZE, position.y() - 2 * STATION_SIZE);
                pane.getChildren().add(label);
            }
        }
    }

    /**
     * Creates a line on the map.
     *
     * @param viewModel the choice, which places the tiles
     * @param line the tiles
     * @param color the color
     * @return the line
     */
    private static Line line(SelectStationViewModel viewModel, StationMap.Line line, Color color) {
        Position from = viewModel.geometry().position(line.from());
        Position to = viewModel.geometry().position(line.to());
        Line shape = new Line(from.x(), from.y(), to.x(), to.y());
        shape.setStroke(color);
        return shape;
    }
}
