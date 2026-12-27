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
import freerails.client.render.map.overview.OverviewMapRenderer;
import freerails.client.view.game.Shortcuts.Command;
import freerails.client.viewmodel.game.TrainListViewModel;
import freerails.client.viewmodel.game.TrainRow;
import freerails.client.viewmodel.game.GameViewModelSet;
import javafx.beans.value.ChangeListener;
import javafx.collections.FXCollections;
import javafx.collections.MapChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.materialdesign2.MaterialDesignB;
import org.kordamp.ikonli.materialdesign2.MaterialDesignC;
import org.kordamp.ikonli.materialdesign2.MaterialDesignH;
import org.kordamp.ikonli.materialdesign2.MaterialDesignT;

/**
 * The side panel of the game window: the overview map and the tabs with the terrain text, the
 * station list and report, the build tab, the train list, the broker, and the reports. It binds to the
 * {@link GameViewModelSet} of the current game.
 */
final class SidePanel {

    /** The height of a train's picture in the train list, in pixels. */
    private static final double TRAIN_PICTURE_HEIGHT = 22;

    private final StackPane overviewHolder = new StackPane();
    private final TabPane tabs = new TabPane();
    private final TextArea terrainInfo = readOnlyTextArea();
    private final StationReportPanel stationReport = new StationReportPanel();
    private final StationTable stationTable = new StationTable();
    private final ListView<Integer> trainList = new ListView<>();
    private final BuildPanel buildPanel;
    private final BrokerPanel brokerPanel = new BrokerPanel();
    private final ReportsPanel reportsPanel = new ReportsPanel();
    private final Tab terrainTab;
    private final Tab stationTab;
    private final Tab buildTab;
    private final Tab trainTab;
    private final Tab brokerTab;
    private final Tab reportsTab;
    private final VBox content;
    private final ChangeListener<Integer> selectedTrainListener = (observable, oldValue, newValue) -> {
        if (newValue == null) {
            trainList.getSelectionModel().clearSelection();
        } else {
            trainList.getSelectionModel().select(newValue);
        }
    };
    private GameViewModelSet viewModels;
    /** Draws the trains of the current game in the list. */
    private ConsistView consistView = new ConsistView(null);
    /** Draws the list again when what it shows of a train changes. */
    private final MapChangeListener<Integer, TrainRow> rowsListener = change -> trainList.refresh();

    /**
     * Creates the side panel.
     *
     * @param buildPanel the build tab
     * @param showTrainReport opens the report of the selected train
     */
    SidePanel(BuildPanel buildPanel, Runnable showTrainReport) {
        this.buildPanel = buildPanel;
        // The overview map is rendered to fit this space and centered in it.
        overviewHolder.setMinSize(OverviewMapRenderer.SPACE.x(), OverviewMapRenderer.SPACE.y());
        overviewHolder.setPrefSize(OverviewMapRenderer.SPACE.x(), OverviewMapRenderer.SPACE.y());
        overviewHolder.setMaxSize(OverviewMapRenderer.SPACE.x(), OverviewMapRenderer.SPACE.y());
        trainList.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(Integer trainId, boolean empty) {
                super.updateItem(trainId, empty);
                TrainRow train = empty || trainId == null || viewModels == null ? null
                        : viewModels.trains().rows().get(trainId);
                setGraphic(train == null ? null : trainCell(train));
            }
        });
        trainList.getSelectionModel().selectedItemProperty().addListener((observable, oldValue, newValue) -> {
            if (viewModels != null) {
                viewModels.trains().selectedTrainProperty().set(newValue);
            }
        });
        trainList.setOnMouseClicked(event -> {
            if (viewModels == null || event.getButton() != MouseButton.PRIMARY
                    || !isOnTrain(event.getPickResult().getIntersectedNode())) {
                return;
            }
            viewModels.centerOnSelectedTrain();
            if (event.getClickCount() == 2) {
                showTrainReport.run();
            }
        });
        trainList.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER) {
                showTrainReport.run();
                event.consume();
            }
        });
        Button trainReport = new Button(Messages.text("trains.report"));
        trainReport.setGraphic(Icons.icon(MaterialDesignT.TIMETABLE, Icons.BUTTON_SIZE));
        trainReport.setTooltip(new Tooltip(Shortcuts.withKey(Messages.text("trains.report.hint"),
                Command.TRAIN_REPORT)));
        trainReport.setMaxWidth(Double.MAX_VALUE);
        trainReport.setOnAction(event -> showTrainReport.run());
        VBox trainContent = new VBox(6, trainList, trainReport);
        VBox.setVgrow(trainList, Priority.ALWAYS);
        terrainTab = tab(Messages.text("tab.terrain"), Icons.icon(MaterialDesignT.TERRAIN, Icons.TAB_SIZE), terrainInfo,
                Command.TERRAIN_INFO);
        // The icon font has no railway station, so the tab has the station icon of our own.
        // The station list above the report of the station under the cursor.
        VBox stationContent = new VBox(6, stationTable.content(), stationReport.content());
        VBox.setVgrow(stationTable.content(), Priority.ALWAYS);
        VBox.setVgrow(stationReport.content(), Priority.ALWAYS);
        stationTab = tab(Messages.text("tab.station"), Icons.drawn("build_station", Icons.TAB_SIZE), stationContent,
                Command.STATION_INFO);
        // The build tab has no shortcut of its own; the build modes show it.
        buildTab = new Tab(Messages.text("tab.build"), buildPanel.content());
        buildTab.setGraphic(Icons.icon(MaterialDesignH.HAMMER_WRENCH, Icons.TAB_SIZE));
        trainTab = tab(Messages.text("tab.trains"), Icons.icon(MaterialDesignT.TRAIN, Icons.TAB_SIZE), trainContent,
                Command.TRAIN_LIST);
        brokerTab = tab(Messages.text("tab.broker"), Icons.icon(MaterialDesignB.BANK, Icons.TAB_SIZE),
                brokerPanel.content(),
                Command.BROKER);
        reportsTab = tab(Messages.text("tab.reports"), Icons.icon(MaterialDesignC.CHART_BAR, Icons.TAB_SIZE),
                reportsPanel.content(),
                Command.REPORTS);
        tabs.getTabs().setAll(terrainTab, stationTab, buildTab, trainTab, brokerTab, reportsTab);
        tabs.getTabs().forEach(tab -> tab.setClosable(false));
        tabs.getSelectionModel().selectedItemProperty().addListener((observable, oldValue, newValue) -> updateShown());

        content = new VBox(8, overviewHolder, tabs);
        content.setPadding(new Insets(8));
        content.setMinWidth(500);
        content.setPrefWidth(500);
        VBox.setVgrow(tabs, Priority.ALWAYS);
    }

    /**
     * Returns the content of the side panel.
     *
     * @return the content
     */
    Node content() {
        return content;
    }

    /**
     * Returns what draws the trains of the current game, for the train report too.
     *
     * @return the pictures
     */
    ConsistView consistView() {
        return consistView;
    }

    /**
     * Returns the content of the selected tab.
     *
     * @return the content, or null if no tab is selected
     */
    Node selectedContent() {
        Tab selected = tabs.getSelectionModel().getSelectedItem();
        return selected == null ? null : selected.getContent();
    }

    /**
     * Binds the side panel to a new game.
     *
     * @param newViewModels the view models of the game
     * @param overview the overview map
     */
    void bind(GameViewModelSet newViewModels, Node overview) {
        if (viewModels != null) {
            viewModels.trains().selectedTrainProperty().removeListener(selectedTrainListener);
            viewModels.trains().rows().removeListener(rowsListener);
        }
        viewModels = newViewModels;
        consistView = new ConsistView(newViewModels.sideOnImages());
        newViewModels.trains().rows().addListener(rowsListener);
        buildPanel.content().setDisable(false);
        overviewHolder.getChildren().setAll(overview);
        terrainInfo.textProperty().bind(newViewModels.tileInfo().terrainTextProperty());
        stationReport.bind(newViewModels, consistView);
        stationTable.bind(newViewModels);
        TrainListViewModel trains = newViewModels.trains();
        trainList.setItems(trains.trains());
        trains.selectedTrainProperty().addListener(selectedTrainListener);
        buildPanel.bind(newViewModels.buildPanel());
        brokerPanel.bind(newViewModels.broker());
        reportsPanel.bind(newViewModels.reports());
        updateShown();
    }

    /**
     * Lays out a train of the train list: its picture, and below it the destination and the speed.
     *
     * @param train the train
     * @return the content of the cell
     */
    private Node trainCell(TrainRow train) {
        HBox texts = new HBox(8, new Label(train.title()));
        texts.setAlignment(Pos.CENTER_LEFT);
        if (train.priority()) {
            Label priority = new Label(Messages.text("trains.priority"));
            priority.setStyle("-fx-font-weight: bold;");
            texts.getChildren().add(priority);
        }
        if (train.standing().isEmpty()) {
            ProgressBar speed = new ProgressBar(train.speed());
            speed.setPrefSize(60, 12);
            speed.setMinWidth(60);
            Tooltip.install(speed, new Tooltip(Messages.text("trains.speed", Math.round(train.speed() * 100))));
            texts.getChildren().add(speed);
        } else {
            texts.getChildren().add(new Label(Messages.text("trains.standing", train.standing())));
        }
        return new VBox(2, consistView.pictureWithLoads(train, TRAIN_PICTURE_HEIGHT), texts);
    }

    /**
     * Returns whether a node belongs to a train of the train list, not to its empty part.
     *
     * @param node the node under the mouse, or {@code null}
     * @return true if there is a train
     */
    private static boolean isOnTrain(Node node) {
        for (Node current = node; current != null; current = current.getParent()) {
            if (current instanceof ListCell<?> cell) {
                return !cell.isEmpty();
            }
        }
        return false;
    }

    /** Tells the broker and the reports whether their tab is shown: they are only read while it is. */
    private void updateShown() {
        if (viewModels != null) {
            Tab selected = tabs.getSelectionModel().getSelectedItem();
            viewModels.broker().setShown(selected == brokerTab);
            viewModels.reports().setShown(selected == reportsTab);
        }
    }

    /**
     * Empties the side panel when there is no game to show.
     */
    void unbind() {
        if (viewModels != null) {
            viewModels.trains().selectedTrainProperty().removeListener(selectedTrainListener);
            viewModels.trains().rows().removeListener(rowsListener);
        }
        viewModels = null;
        overviewHolder.getChildren().clear();
        terrainInfo.textProperty().unbind();
        terrainInfo.setText("");
        stationReport.unbind();
        stationTable.unbind();
        trainList.setItems(FXCollections.observableArrayList());
        buildPanel.content().setDisable(true);
        brokerPanel.unbind();
        reportsPanel.unbind();
    }

    /**
     * Shows a tab.
     *
     * @param command the command of the tab: terrain info, station info, train list, broker, or
     *                reports; any other command shows the build tab
     */
    void show(Command command) {
        tabs.getSelectionModel().select(switch (command) {
            case TERRAIN_INFO -> terrainTab;
            case STATION_INFO -> stationTab;
            case TRAIN_LIST -> trainTab;
            case BROKER -> brokerTab;
            case REPORTS -> reportsTab;
            default -> buildTab;
        });
    }

    /**
     * Creates a tab with an icon, whose tooltip names its shortcut.
     *
     * @param title the title
     * @param icon the icon beside the title
     * @param tabContent the content
     * @param command the command that shows the tab
     * @return the tab
     */
    private static Tab tab(String title, Node icon, Node tabContent, Command command) {
        Tab tab = new Tab(title, tabContent);
        tab.setGraphic(icon);
        tab.setTooltip(new Tooltip(Shortcuts.keyName(command)));
        return tab;
    }

    /**
     * Creates a read-only, wrapping text area.
     *
     * @return the text area
     */
    private static TextArea readOnlyTextArea() {
        TextArea textArea = new TextArea();
        textArea.setEditable(false);
        textArea.setWrapText(true);
        return textArea;
    }
}
