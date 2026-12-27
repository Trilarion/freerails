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
import freerails.client.viewmodel.game.GameViewModelSet;
import freerails.client.viewmodel.game.StationReportViewModel;
import freerails.client.viewmodel.game.StationReportViewModel.Amount;
import freerails.client.viewmodel.game.StationReportViewModel.CargoRow;
import freerails.client.viewmodel.game.StationReportViewModel.StopRow;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Function;

/**
 * The station report on the station tab: the name of the station under the cursor and three tabs
 * with its cargo, the trains that stop there, and its improvements.
 */
final class StationReportPanel {

    /** The height of a wagon icon, in pixels. Ten of them fit beside the texts of a row. */
    private static final double ICON_HEIGHT = 12;
    /** The width of the cargo names, in pixels. */
    private static final double NAME_WIDTH = 100;

    private final Label title = new Label();
    private final ListView<CargoRow> cargos = new ListView<>();
    private final TableView<StopRow> stops = new TableView<>();
    private final Label engineShopBuilt = new Label(Messages.text("station.engine_shop.built"));
    private final Button buildEngineShop = new Button();
    private final TabPane tabs;
    private final VBox content;
    private GameViewModelSet viewModels;
    private ConsistView consistView = new ConsistView(null);

    /** Creates the report without a game. */
    StationReportPanel() {
        title.setStyle("-fx-font-weight: bold;");
        title.setWrapText(true);
        cargos.setPlaceholder(new Label(Messages.text("station.no_cargo")));
        cargos.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(CargoRow cargo, boolean empty) {
                super.updateItem(cargo, empty);
                setGraphic(empty || cargo == null ? null : cargoCell(cargo));
            }
        });

        stops.getColumns().setAll(List.of(column(Messages.text("station.train"), 60, StopRow::train),
                column(Messages.text("station.coming_from"), 125, StopRow::comingFrom),
                column(Messages.text("station.delivers"), 85, StopRow::delivers),
                column(Messages.text("station.picks_up"), 85, StopRow::picksUp),
                column(Messages.text("station.going_to"), 125, StopRow::goingTo)));
        stops.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        stops.setPlaceholder(new Label(Messages.text("station.no_trains")));
        stops.setRowFactory(tableView -> {
            TableRow<StopRow> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (!row.isEmpty() && event.getButton() == MouseButton.PRIMARY && event.getClickCount() == 2) {
                    showTrain(row.getItem());
                }
            });
            return row;
        });
        stops.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER) {
                showTrain(stops.getSelectionModel().getSelectedItem());
                event.consume();
            }
        });

        buildEngineShop.setTooltip(new Tooltip(Messages.text("station.engine_shop.hint")));
        buildEngineShop.setOnAction(event -> {
            if (viewModels != null) {
                viewModels.stationReport().buildEngineShop();
            }
        });
        engineShopBuilt.managedProperty().bind(engineShopBuilt.visibleProperty());
        buildEngineShop.managedProperty().bind(buildEngineShop.visibleProperty());
        HBox engineShop = new HBox(8, new Label(Messages.text("station.engine_shop")), engineShopBuilt,
                buildEngineShop);
        engineShop.setAlignment(Pos.CENTER_LEFT);
        engineShop.setPadding(new Insets(8));

        tabs = new TabPane(new Tab(Messages.text("station.tab.cargo"), cargos),
                new Tab(Messages.text("station.tab.trains"), stops),
                new Tab(Messages.text("station.tab.improvements"), new VBox(engineShop)));
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        content = new VBox(4, title, tabs);
        VBox.setVgrow(tabs, Priority.ALWAYS);
        tabs.setVisible(false);
    }

    /**
     * Returns the report.
     *
     * @return the content
     */
    Node content() {
        return content;
    }

    /**
     * Shows the reports of a new game.
     *
     * @param newViewModels the view models of the game
     * @param newConsistView draws the wagons of the game
     */
    void bind(GameViewModelSet newViewModels, ConsistView newConsistView) {
        viewModels = newViewModels;
        consistView = newConsistView;
        StationReportViewModel report = newViewModels.stationReport();
        title.textProperty().bind(report.titleProperty());
        tabs.visibleProperty().bind(report.stationShownProperty());
        cargos.setItems(report.cargos());
        stops.setItems(report.stops());
        engineShopBuilt.visibleProperty().bind(report.engineShopBuiltProperty());
        buildEngineShop.visibleProperty().bind(report.engineShopBuiltProperty().not());
        buildEngineShop.setText(report.buildEngineShopText());
    }

    /** Empties the report when there is no game to show. */
    void unbind() {
        viewModels = null;
        title.textProperty().unbind();
        title.setText("");
        tabs.visibleProperty().unbind();
        tabs.setVisible(false);
        cargos.setItems(FXCollections.observableArrayList());
        stops.setItems(FXCollections.observableArrayList());
        engineShopBuilt.visibleProperty().unbind();
        buildEngineShop.visibleProperty().unbind();
    }

    /**
     * Opens the report of the train of a stop.
     *
     * @param stop the stop, or {@code null} for none
     */
    private void showTrain(StopRow stop) {
        if (viewModels != null && stop != null) {
            viewModels.showReportOfTrain(stop.trainId());
        }
    }

    /**
     * Lays out a cargo type: its name and demand, and beside them its supply and waiting cargo.
     *
     * @param cargo the cargo type
     * @return the content of the cell
     */
    private Node cargoCell(CargoRow cargo) {
        Label name = new Label(cargo.name());
        name.setStyle("-fx-font-weight: bold;");
        name.setMinWidth(NAME_WIDTH);
        name.setMaxWidth(NAME_WIDTH);
        GridPane grid = new GridPane(8, 0);
        grid.addRow(0, name, new Label(Messages.text("station.supply")), amount(cargo.cargoId(), cargo.supply()));
        grid.addRow(1, new Label(cargo.demand()), new Label(Messages.text("station.waiting")),
                amount(cargo.cargoId(), cargo.waiting()));
        return grid;
    }

    /**
     * Lays out an amount of cargo as wagon icons and the number of car loads.
     *
     * @param cargoId the cargo type
     * @param amount the amount
     * @return the row
     */
    private Node amount(int cargoId, Amount amount) {
        HBox row = new HBox(4, consistView.equalWagons(cargoId, amount.icons(), ICON_HEIGHT), new Label(amount.text()));
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    /**
     * Creates a column of text. The cells have their text as a tooltip, too, as the panel is narrow.
     *
     * @param title the column header
     * @param width the width in pixels at first
     * @param text the text of a stop
     * @return the column
     */
    private static TableColumn<StopRow, String> column(String title, double width, Function<StopRow, String> text) {
        TableColumn<StopRow, String> column = new TableColumn<>(title);
        column.setPrefWidth(width);
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(text.apply(cell.getValue())));
        column.setCellFactory(tableColumn -> new TableCell<>() {
            @Override
            protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty ? null : value);
                setTooltip(empty || value == null ? null : new Tooltip(value));
            }
        });
        return column;
    }
}
