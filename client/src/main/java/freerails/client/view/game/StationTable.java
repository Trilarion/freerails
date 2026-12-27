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
import freerails.client.service.game.StationSummary;
import freerails.model.economy.Money;
import freerails.model.operations.StationRevenue;
import freerails.client.viewmodel.game.GameViewModelSet;
import freerails.client.viewmodel.game.StationListViewModel;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.value.ChangeListener;
import javafx.collections.FXCollections;
import javafx.collections.transformation.SortedList;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;

import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/**
 * The station list on the station tab: a table of the player's stations with their type, the
 * cargo waiting there, and the revenue this year of the cargo delivered to and picked up at it. Clicking a column header sorts the table; at
 * first it is sorted by name. Clicking a station, or Enter, moves the cursor to it.
 */
final class StationTable {

    private final TableView<StationSummary> table = new TableView<>();
    private final TableColumn<StationSummary, String> nameColumn;
    private final ChangeListener<Integer> selectedStationListener = (observable, oldValue, newValue) -> select(newValue);
    private GameViewModelSet viewModels;
    private SortedList<StationSummary> sorted;
    /** Whether the table's selection is being set from the view model. */
    private boolean selecting;

    /** Creates an empty table. */
    StationTable() {
        nameColumn = textColumn(Messages.text("stations.name"), StationSummary::name);
        TableColumn<StationSummary, String> typeColumn = textColumn(Messages.text("stations.type"),
                StationListViewModel::typeText);
        TableColumn<StationSummary, StationSummary> waitingColumn = column(Messages.text("stations.waiting"),
                StationListViewModel::waitingText,
                Comparator.comparingInt(StationSummary::waitingCarLoads));
        TableColumn<StationSummary, StationSummary> deliveredColumn = revenueColumn(Messages.text("stations.delivered"),
                Messages.text("stations.delivered.hint"),
                StationListViewModel::deliveredText, StationRevenue::delivered);
        TableColumn<StationSummary, StationSummary> pickedUpColumn = revenueColumn(Messages.text("stations.picked_up"),
                Messages.text("stations.picked_up.hint"),
                StationListViewModel::pickedUpText, StationRevenue::pickedUp);
        nameColumn.setPrefWidth(120);
        typeColumn.setPrefWidth(88);
        waitingColumn.setPrefWidth(102);
        table.getColumns().setAll(List.of(nameColumn, typeColumn, waitingColumn, deliveredColumn, pickedUpColumn));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label(Messages.text("stations.none")));
        table.getSelectionModel().selectedItemProperty().addListener((observable, oldValue, newValue) -> {
            if (viewModels != null && !selecting) {
                viewModels.stations().selectedStationProperty().set(newValue == null ? null : newValue.id());
            }
        });
        // Only a click on a station moves the cursor, not one on a column header.
        table.setRowFactory(tableView -> {
            TableRow<StationSummary> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (!row.isEmpty()) {
                    showSelected();
                }
            });
            return row;
        });
        table.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER) {
                showSelected();
                event.consume();
            }
        });
    }

    /**
     * Returns the table.
     *
     * @return the content
     */
    Node content() {
        return table;
    }

    /**
     * Shows the stations of a new game.
     *
     * @param newViewModels the view models of the game
     */
    void bind(GameViewModelSet newViewModels) {
        unbind();
        viewModels = newViewModels;
        StationListViewModel stations = newViewModels.stations();
        sorted = new SortedList<>(stations.stations());
        sorted.comparatorProperty().bind(table.comparatorProperty());
        table.setItems(sorted);
        table.getSortOrder().setAll(List.of(nameColumn));
        stations.selectedStationProperty().addListener(selectedStationListener);
        select(stations.selectedStationProperty().get());
    }

    /** Empties the table when there is no game to show. */
    void unbind() {
        if (viewModels != null) {
            viewModels.stations().selectedStationProperty().removeListener(selectedStationListener);
        }
        if (sorted != null) {
            sorted.comparatorProperty().unbind();
            sorted = null;
        }
        viewModels = null;
        table.setItems(FXCollections.observableArrayList());
    }

    /** Moves the cursor to the selected station. */
    private void showSelected() {
        if (viewModels != null) {
            viewModels.showSelectedStation();
        }
    }

    /**
     * Selects a station in the table, as the view model selected it.
     *
     * @param stationId the station, or {@code null} for none
     */
    private void select(Integer stationId) {
        selecting = true;
        try {
            StationSummary row = stationId == null ? null : table.getItems().stream()
                    .filter(station -> station.id() == stationId).findFirst().orElse(null);
            if (row == null) {
                table.getSelectionModel().clearSelection();
            } else {
                table.getSelectionModel().select(row);
                table.scrollTo(row);
            }
        } finally {
            selecting = false;
        }
    }

    /**
     * Creates a column of text, sorted by the text.
     *
     * @param title the column header
     * @param text the text of a station
     * @return the column
     */
    private static TableColumn<StationSummary, String> textColumn(String title, Function<StationSummary, String> text) {
        TableColumn<StationSummary, String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(text.apply(cell.getValue())));
        column.setComparator(String.CASE_INSENSITIVE_ORDER);
        return column;
    }

    /**
     * Creates a column of revenue, sorted by the amount. Its header explains itself in a tooltip.
     *
     * @param title the column header
     * @param explanation the tooltip of the header
     * @param text the text of a station
     * @param amount the amount to sort by
     * @return the column
     */
    private static TableColumn<StationSummary, StationSummary> revenueColumn(String title, String explanation,
            Function<StationSummary, String> text, Function<StationRevenue, Money> amount) {
        TableColumn<StationSummary, StationSummary> column = column("", text,
                Comparator.comparing(station -> amount.apply(station.revenue())));
        // Only a node can have a tooltip, not the text of a column header.
        Label header = new Label(title);
        header.setTooltip(new Tooltip(explanation));
        column.setGraphic(header);
        column.setStyle("-fx-alignment: CENTER-RIGHT;");
        column.setPrefWidth(85);
        return column;
    }

    /**
     * Creates a column that shows a text but sorts by something else, such as a number.
     *
     * @param title the column header
     * @param text the text of a station
     * @param order the order of the stations
     * @return the column
     */
    private static TableColumn<StationSummary, StationSummary> column(String title,
            Function<StationSummary, String> text, Comparator<StationSummary> order) {
        TableColumn<StationSummary, StationSummary> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue()));
        column.setCellFactory(tableColumn -> new TableCell<>() {
            @Override
            protected void updateItem(StationSummary station, boolean empty) {
                super.updateItem(station, empty);
                setText(empty || station == null ? null : text.apply(station));
            }
        });
        column.setComparator(order);
        return column;
    }
}
