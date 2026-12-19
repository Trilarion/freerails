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
import freerails.client.service.construction.BuildMode;
import freerails.client.service.construction.ConstructionService;
import freerails.client.service.game.GameActions;
import freerails.client.service.game.GameQueries;
import freerails.client.viewmodel.UiResults;
import freerails.client.viewmodel.map.MapViewModel;
import freerails.client.viewmodel.report.BrokerViewModel;
import freerails.client.viewmodel.report.ReportViewModel;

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
    private final TileInfoViewModel tileInfo = new TileInfoViewModel();
    private final ConstructionDialogsViewModel constructionDialogs;
    private final BuildTrainViewModel buildTrain;
    private final BrokerViewModel broker;
    private final ReportViewModel reports;
    private TrainOrdersViewModel openOrders;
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
        broker = new BrokerViewModel(actions, queries, ui, errors);
        reports = new ReportViewModel(queries, ui, errors);
        map.cursorProperty().addListener((observable, oldValue, newValue) -> refreshTileInfo());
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
     * Returns the terrain and station texts.
     *
     * @return the tile info view model
     */
    public TileInfoViewModel tileInfo() {
        return tileInfo;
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
     * Shows the orders of the selected train, or tells the player to select one. The orders are
     * kept up to date until {@code show} returns.
     *
     * @param show shows the orders and returns when they are closed
     */
    public void showOrdersOfSelectedTrain(Consumer<TrainOrdersViewModel> show) {
        Integer selected = trains.selectedTrainProperty().get();
        if (selected == null) {
            errors.accept("Select a train to view its orders.");
            return;
        }
        openOrders = new TrainOrdersViewModel(selected, actions, queries, ui, errors);
        try {
            show.accept(openOrders);
        } finally {
            openOrders = null;
        }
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
     * Reads the description of the tile under the cursor again.
     */
    public void refreshTileInfo() {
        UiResults.handle(queries.tileInfo(map.cursorProperty().get()), ui, tileInfo::show, errors);
    }

    /**
     * Reads the trains, the description of the tile under the cursor, and open train orders again,
     * and less often the broker and the reports, if they are shown.
     */
    void refresh() {
        UiResults.handle(queries.trainIds(), ui, trains::show, errors);
        refreshTileInfo();
        if (openOrders != null) {
            openOrders.refresh();
        }
        if (++refreshes % REFRESHES_PER_REPORT == 0) {
            broker.refresh();
            reports.refresh();
        }
    }
}
