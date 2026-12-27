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

package freerails.client.viewmodel.game;

import freerails.client.concurrent.UiExecutor;
import freerails.client.i18n.Messages;
import freerails.client.render.SideOnImages;
import freerails.client.service.construction.BuildMode;
import freerails.client.service.construction.ConstructionService;
import freerails.client.service.game.GameActions;
import freerails.client.service.game.GameQueries;
import freerails.client.service.game.StationSummary;
import freerails.client.viewmodel.UiResults;
import freerails.client.viewmodel.map.MapViewModel;
import freerails.client.viewmodel.report.BrokerViewModel;
import freerails.client.viewmodel.report.ReportViewModel;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * The view models of one game: the map, the side panel, and the dialogs. A new game gets a new
 * screen. Confined to the user interface thread.
 */
public final class GameViewModelSet {

    /**
     * The broker and the reports are read once in this many refreshes, about every two seconds,
     * because they are calculated from all transactions.
     */
    static final int REFRESHES_PER_REPORT = 8;

    private final GameActions actions;
    private final GameQueries queries;
    private final UiExecutor ui;
    private final Consumer<String> errors;
    private final MapViewModel map;
    private final BuildPanelViewModel buildPanel;
    private final StatusBarViewModel statusBar = new StatusBarViewModel();
    private final TrainListViewModel trains = new TrainListViewModel();
    private final StationListViewModel stations = new StationListViewModel();
    private final TileInfoViewModel tileInfo = new TileInfoViewModel();
    private final StationReportViewModel stationReport;
    private final ConstructionDialogsViewModel constructionDialogs;
    private final BuildTrainViewModel buildTrain;
    private final RailroadNameViewModel railroadName;
    private final CargoChartViewModel cargoChart;
    private final BrokerViewModel broker;
    private final ReportViewModel reports;
    private TrainReportViewModel openOrders;
    /** Shows the report of the selected train. */
    private Runnable showTrainReport = () -> {};
    private SideOnImages sideOnImages;
    private int refreshes;

    /**
     * Creates the view models of a game.
     *
     * @param map the map
     * @param construction the construction services of the game
     * @param actions changes the game
     * @param queries reads the game
     * @param ui the user interface thread
     * @param errors shows an error to the player
     */
    public GameViewModelSet(MapViewModel map, ConstructionService construction, GameActions actions, GameQueries queries,
                      UiExecutor ui, Consumer<String> errors) {
        this.map = Objects.requireNonNull(map, "map");
        this.actions = Objects.requireNonNull(actions, "actions");
        this.queries = Objects.requireNonNull(queries, "queries");
        this.ui = Objects.requireNonNull(ui, "ui");
        this.errors = Objects.requireNonNull(errors, "errors");
        buildPanel = new BuildPanelViewModel(construction, ui, errors);
        constructionDialogs = new ConstructionDialogsViewModel(actions, queries, () -> map.cursorProperty().get(),
                ui, errors);
        buildTrain = new BuildTrainViewModel(actions, queries, ui, errors);
        cargoChart = new CargoChartViewModel(queries, ui, errors);
        railroadName = new RailroadNameViewModel(actions, queries, ui, errors);
        stationReport = new StationReportViewModel(actions, queries, () -> map.cursorProperty().get(), ui, errors);
        broker = new BrokerViewModel(actions, queries, ui, errors);
        reports = new ReportViewModel(queries, ui, errors);
        map.cursorProperty().addListener((observable, oldValue, newValue) -> {
            refreshTileInfo();
            stationReport.refresh();
            stations.selectAt(newValue);
        });
        map.setStationMode(() -> buildPanel.buildModeProperty().get() == BuildMode.BUILD_STATION,
                buildPanel::leaveStationMode);
    }

    /**
     * Returns the map.
     *
     * @return the map view model
     */
    public MapViewModel map() {
        return map;
    }

    /**
     * Returns the build tab.
     *
     * @return the build panel view model
     */
    public BuildPanelViewModel buildPanel() {
        return buildPanel;
    }

    /**
     * Returns the date and cash.
     *
     * @return the status bar view model
     */
    public StatusBarViewModel statusBar() {
        return statusBar;
    }

    /**
     * Returns the train list.
     *
     * @return the train list view model
     */
    public TrainListViewModel trains() {
        return trains;
    }

    /**
     * Returns the station list.
     *
     * @return the station list view model
     */
    public StationListViewModel stations() {
        return stations;
    }

    /**
     * Returns the terrain text.
     *
     * @return the tile info view model
     */
    public TileInfoViewModel tileInfo() {
        return tileInfo;
    }

    /**
     * Returns the report of the station under the cursor.
     *
     * @return the station report view model
     */
    public StationReportViewModel stationReport() {
        return stationReport;
    }

    /**
     * Returns the engine shop and industry dialogs.
     *
     * @return the view model
     */
    public ConstructionDialogsViewModel constructionDialogs() {
        return constructionDialogs;
    }

    /**
     * Returns the build train dialog.
     *
     * @return the view model
     */
    public BuildTrainViewModel buildTrain() {
        return buildTrain;
    }

    /**
     * Returns the dialog that renames the player's railroad.
     *
     * @return the railroad name view model
     */
    public RailroadNameViewModel railroadName() {
        return railroadName;
    }

    /**
     * Returns the cargo chart.
     *
     * @return the cargo chart view model
     */
    public CargoChartViewModel cargoChart() {
        return cargoChart;
    }

    /**
     * Returns the broker.
     *
     * @return the view model
     */
    public BrokerViewModel broker() {
        return broker;
    }

    /**
     * Returns the reports.
     *
     * @return the view model
     */
    public ReportViewModel reports() {
        return reports;
    }

    /**
     * Returns the side-on pictures of the engines and wagons.
     *
     * @return the pictures, or {@code null} if the game has none
     */
    public SideOnImages sideOnImages() {
        return sideOnImages;
    }

    /**
     * Sets the side-on pictures of the engines and wagons of the game.
     *
     * @param images the pictures
     */
    public void setSideOnImages(SideOnImages images) {
        sideOnImages = images;
    }

    /**
     * Shows the report of the selected train, or tells the player to select one. The report is
     * kept up to date until {@code show} returns; the train it shows stays selected in the list.
     *
     * @param show shows the report and returns when it is closed
     */
    public void showReportOfSelectedTrain(Consumer<TrainReportViewModel> show) {
        Integer selected = trains.selectedTrainProperty().get();
        if (selected == null) {
            errors.accept(Messages.text("game.no_train_selected"));
            return;
        }
        openOrders = new TrainReportViewModel(selected, actions, queries, ui, errors);
        openOrders.trainIdProperty().addListener((observable, oldValue, newValue) ->
                trains.selectedTrainProperty().set(newValue.intValue()));
        try {
            show.accept(openOrders);
        } finally {
            openOrders = null;
        }
    }

    /**
     * Sets what shows the report of the selected train. A double-click on one of the player's
     * trains on the map selects the train and runs it.
     *
     * @param showReport shows the report of the selected train
     */
    public void setTrainReportHandler(Runnable showReport) {
        showTrainReport = Objects.requireNonNull(showReport, "showReport");
        map.setDoubleClickHandler(tile -> UiResults.handle(queries.trainAt(tile), ui,
                train -> train.ifPresent(this::showReportOfTrain), errors));
    }

    /**
     * Selects a train and shows its report.
     *
     * @param trainId the train
     */
    public void showReportOfTrain(int trainId) {
        trains.selectedTrainProperty().set(trainId);
        showTrainReport.run();
    }

    /**
     * Centers the map on the selected train.
     */
    public void centerOnSelectedTrain() {
        Integer selected = trains.selectedTrainProperty().get();
        if (selected != null) {
            UiResults.handle(queries.trainLocation(selected), ui, location -> location.ifPresent(map::centerOn),
                    errors);
        }
    }

    /**
     * Moves the cursor to the selected station and centers the map on it, so that the station
     * report shows it.
     */
    public void showSelectedStation() {
        stations.selectedLocation().ifPresent(location -> {
            map.cursorProperty().set(location);
            map.centerOn(location);
        });
    }

    /**
     * Reads the description of the tile under the cursor again.
     */
    public void refreshTileInfo() {
        UiResults.handle(queries.tileInfo(map.cursorProperty().get()), ui, tileInfo::show, errors);
    }

    /**
     * Reads the trains, the stations, the description of the tile under the cursor, the station
     * report, and an open train report again, and less often the broker and the reports, if they are shown.
     */
    void refresh() {
        UiResults.handle(queries.trainSummaries(), ui, trains::showTrains, errors);
        UiResults.handle(queries.stationSummaries(), ui, this::showStations, errors);
        refreshTileInfo();
        stationReport.refresh();
        if (openOrders != null) {
            openOrders.refresh();
        }
        if (++refreshes % REFRESHES_PER_REPORT == 0) {
            broker.refresh();
            reports.refresh();
        }
    }

    /**
     * Shows the player's stations. Without a selection, the station under the cursor is selected.
     *
     * @param summaries the stations
     */
    private void showStations(List<StationSummary> summaries) {
        stations.show(summaries);
        if (stations.selectedStationProperty().get() == null) {
            stations.selectAt(map.cursorProperty().get());
        }
    }
}
