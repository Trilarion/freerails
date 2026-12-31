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

import freerails.client.i18n.Messages;
import freerails.client.render.asset.ZoomLevel;
import freerails.client.service.construction.BuildMode;
import freerails.move.game.AdvanceClockMove;
import freerails.move.automation.TrainDispatch;
import freerails.model.train.schedule.ScheduleState;
import freerails.model.train.Train;
import freerails.model.simulation.Time;
import freerails.model.player.Player;
import freerails.model.operations.TrainLookup;
import freerails.model.cargo.CargoBatchBundle;
import freerails.model.cargo.CargoBatch;
import freerails.client.service.construction.ConstructionService;
import freerails.client.viewmodel.TestGame;
import freerails.client.viewmodel.map.GameOptions;
import freerails.client.viewmodel.map.MapGeometry;
import freerails.client.viewmodel.map.MapViewModel;
import freerails.client.service.game.MapLabels;
import freerails.model.map.TileTransition;
import freerails.model.track.TrackCategory;
import freerails.move.MoveStatus;
import freerails.util.geometry.IntPoint2D;
import freerails.client.service.game.TrackChoice;
import freerails.client.format.GameDateFormatter;
import freerails.client.format.MoneyFormatter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.OptionalInt;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the view models of the side panel and the status bar: the build panel, the tile texts,
 * the train list, and the date and cash.
 */
public class GameViewModelsTest {

    private TestGame game;

    /**
     * Builds the game.
     *
     * @throws Exception if the set up fails
     */
    @BeforeEach
    protected void setUp() throws Exception {

        game = new TestGame();
    }

    /** Tests that the build panel fills in the track types and selects the build settings. */
    @Test
    public void testBuildPanel() {
        ConstructionService construction = ConstructionService.create(game.session, TestGame.GAME, message -> {},
                change -> {});
        BuildPanelViewModel panel = new BuildPanelViewModel(construction, TestGame.UI, game.errors::add);
        List<TrackChoice> types = game.queries.trackTypes().join();

        panel.load(types);

        assertFalse(panel.trackTypes().isEmpty());
        assertFalse(panel.stationTypes().isEmpty());
        assertTrue(panel.trackTypes().stream().allMatch(type -> type.category() == TrackCategory.TRACK));
        assertEquals(panel.trackTypes().getFirst(), panel.selectedTrackProperty().get());
        assertEquals(BuildMode.BUILD_TRACK, construction.settings().mode());
        assertTrue(panel.trackTypesShownBinding().get());
        assertTrue(panel.tunnelTypesShownBinding().get());
        assertFalse(panel.stationTypesShownBinding().get());

        panel.buildModeProperty().set(BuildMode.UPGRADE_TRACK);
        assertTrue(panel.trackTypesShownBinding().get());
        assertFalse(panel.tunnelTypesShownBinding().get());

        panel.buildModeProperty().set(BuildMode.BUILD_STATION);
        assertEquals(BuildMode.BUILD_STATION, construction.settings().mode());
        assertEquals(panel.selectedStationProperty().get().id(), construction.settings().stationType().getAsInt());
        assertFalse(panel.trackTypesShownBinding().get());
        assertFalse(panel.tunnelTypesShownBinding().get());
        assertTrue(panel.stationTypesShownBinding().get());

        panel.buildModeProperty().set(BuildMode.INSPECT);
        assertEquals(BuildMode.INSPECT, construction.settings().mode());
        assertTrue(construction.settings().stationType().isEmpty());
        assertTrue(game.errors.isEmpty());
    }

    /**
     * Tests the place station mode on the map: the cursor follows the mouse, a failed station
     * stays in the mode, and a built station, Esc, and a right click return to the mode before.
     */
    @Test
    public void testPlaceStationMode() {
        ConstructionService construction = ConstructionService.create(game.session, TestGame.GAME, message -> {},
                change -> {});
        MapViewModel map = new MapViewModel(
                new MapGeometry(game.world.getMapSize(), ZoomLevel.CLOSE, 1), construction,
                request -> new CompletableFuture<>(),
                () -> CompletableFuture.completedFuture(new MapLabels(List.of(), List.of())),
                new GameOptions(), TestGame.UI, game.errors::add);
        GameViewModelSet viewModels = new GameViewModelSet(map, construction, game.actions, game.queries,
                TestGame.UI, game.errors::add);
        BuildPanelViewModel panel = viewModels.buildPanel();
        panel.load(game.queries.trackTypes().join());
        // New track has to connect to the track of the test game, which ends at its last terminal.
        IntPoint2D track = new IntPoint2D(30, 10);
        for (int i = 0; i < 12; i++) {
            MoveStatus built = construction.moveCursorBuilding(track, TileTransition.EAST).join().orElseThrow();
            assertTrue(built.isSuccess(), built.getMessage());
            track = new IntPoint2D(track.x() + 1, track.y());
        }
        IntPoint2D empty = new IntPoint2D(track.x(), 2);

        panel.buildModeProperty().set(BuildMode.UPGRADE_TRACK);
        map.hover(empty);
        assertNotEquals(empty, map.cursorProperty().get(), "The cursor follows the mouse only in the station mode.");
        panel.buildModeProperty().set(BuildMode.BUILD_STATION);
        map.hover(empty);
        assertEquals(empty, map.cursorProperty().get());

        map.pressPrimary(empty);
        map.release(empty);
        assertEquals(BuildMode.BUILD_STATION, panel.buildModeProperty().get());

        map.pressPrimary(track);
        map.release(track);
        assertEquals(BuildMode.UPGRADE_TRACK, panel.buildModeProperty().get());

        panel.buildModeProperty().set(BuildMode.BUILD_STATION);
        map.cancel();
        assertEquals(BuildMode.UPGRADE_TRACK, panel.buildModeProperty().get());

        panel.buildModeProperty().set(BuildMode.INSPECT);
        panel.buildModeProperty().set(BuildMode.BUILD_STATION);
        map.clickSecondary();
        assertEquals(BuildMode.INSPECT, panel.buildModeProperty().get());
        assertTrue(game.errors.isEmpty(), game.errors.toString());
    }

    /** Tests that choosing no bridges and no tunnels builds track without them. */
    @Test
    public void testBuildPanelChoosesNone() {
        ConstructionService construction = ConstructionService.create(game.session, TestGame.GAME, message -> {},
                change -> {});
        BuildPanelViewModel panel = new BuildPanelViewModel(construction, TestGame.UI, game.errors::add);
        panel.load(game.queries.trackTypes().join());
        assertTrue(builds(construction, TrackCategory.BRIDGE));
        assertTrue(builds(construction, TrackCategory.TUNNEL));

        panel.selectedBridgeProperty().set(null);
        panel.selectedTunnelProperty().set(null);

        assertFalse(builds(construction, TrackCategory.BRIDGE));
        assertFalse(builds(construction, TrackCategory.TUNNEL));
        assertTrue(builds(construction, TrackCategory.TRACK));
        assertTrue(game.errors.isEmpty());
    }

    /**
     * Returns whether building track builds track of a category on some terrain.
     *
     * @param construction the construction services
     * @param category the category
     * @return whether it does
     */
    private boolean builds(ConstructionService construction, TrackCategory category) {
        return game.world.getTerrains().stream()
                .mapToInt(terrain -> construction.settings().trackStrategy().getRule(terrain.getId()))
                .filter(rule -> rule >= 0)
                .anyMatch(rule -> game.world.getTrackType(rule).getCategory() == category);
    }

    /** Tests the texts of a tile and of no tile. */
    @Test
    public void testTileInfo() {
        TileInfoViewModel tileInfo = new TileInfoViewModel();
        IntPoint2D tile = new IntPoint2D(5, 5);
        tileInfo.show(game.queries.tileInfo(tile).join());
        assertTrue(tileInfo.terrainTextProperty().get().contains(" at " + tile));

        assertEquals(Optional.empty(), game.queries.tileInfo(new IntPoint2D(-1, 0)).join());
        tileInfo.show(Optional.empty());
        assertEquals(Messages.text("terrain.no_tile"), tileInfo.terrainTextProperty().get());
    }

    /** Tests that the train list keeps the selected train while it exists. */
    @Test
    public void testTrainList() {
        TrainListViewModel trains = new TrainListViewModel();
        trains.show(game.queries.trainIds().join());
        assertEquals(List.of(0), trains.trains());

        trains.selectedTrainProperty().set(0);
        trains.show(List.of(1, 0));
        assertEquals(Integer.valueOf(0), trains.selectedTrainProperty().get());

        trains.show(List.of(1));
        assertNull(trains.selectedTrainProperty().get());
    }

    /** Tests that the train list shows the consist, load, and destination of a standing train. */
    @Test
    public void testTrainListRows() {
        TrainListViewModel trains = new TrainListViewModel();
        Train train = game.world.getTrain(game.player, 0);
        CargoBatchBundle cargo = new CargoBatchBundle();
        cargo.addCargo(new CargoBatch(0, IntPoint2D.ZERO, Time.ZERO, 0), 50);
        train.setCargoBatchBundle(cargo);
        trains.showTrains(game.queries.trainSummaries().join());

        assertEquals(List.of(0), trains.trains());
        TrainRow row = trains.rows().get(0);
        assertEquals(List.of(0, 0), row.consist().wagons());
        assertEquals(train.getEngine(), row.consist().engineId());
        String name = game.world.getCargo(0).getName();
        assertEquals(List.of(new TrainRow.Wagon(1, name + ": 40 of 40"), new TrainRow.Wagon(0.25, name + ": 10 of 40")),
                row.wagons());
        int target = train.getSchedule().getNextStationId();
        assertEquals("Train 0 → " + game.world.getStation(game.player, target).getStationName(), row.title());
        assertEquals("stopped", row.standing());

        assertFalse(row.priority());

        train.setSchedule(new ScheduleState().withPriority(true));
        trains.showTrains(game.queries.trainSummaries().join());
        assertTrue(trains.rows().get(0).priority());
        assertEquals("Train 0 (no destination)", trains.rows().get(0).title());

        trains.showTrains(List.of());
        assertTrue(trains.trains().isEmpty());
        assertTrue(trains.rows().isEmpty());
    }

    /** Tests that a running train has a speed, which never passes the top speed. */
    @Test
    public void testTrainListSpeed() {
        TrainListViewModel trains = new TrainListViewModel();
        double fastest = 0;
        for (int tick = 0; tick < 100; tick++) {
            new AdvanceClockMove(Player.AUTHORITATIVE).apply(game.world);
            TrainDispatch.advanceTrains(game.world, move -> {
                if (move.applicable(game.world).isSuccess()) {
                    move.apply(game.world);
                }
            });
            trains.showTrains(game.queries.trainSummaries().join());
            TrainRow row = trains.rows().get(0);
            assertTrue(row.speed() >= 0 && row.speed() <= 1);
            assertTrue(row.standing().isEmpty() || row.speed() == 0);
            fastest = Math.max(fastest, row.speed());
        }
        assertEquals(1.0, fastest, "The train reaches its top speed.");
    }

    /** Tests that a double-click on the player's train selects it and shows its report. */
    @Test
    public void testDoubleClickOnATrainOnTheMap() {
        ConstructionService construction = ConstructionService.create(game.session, TestGame.GAME, message -> {},
                change -> {});
        MapViewModel map = new MapViewModel(
                new MapGeometry(game.world.getMapSize(), ZoomLevel.CLOSE, 1), construction,
                request -> new CompletableFuture<>(),
                () -> CompletableFuture.completedFuture(new MapLabels(List.of(), List.of())),
                new GameOptions(), TestGame.UI, game.errors::add);
        GameViewModelSet viewModels = new GameViewModelSet(map, construction, game.actions, game.queries,
                TestGame.UI, game.errors::add);
        viewModels.refresh();
        AtomicInteger reports = new AtomicInteger();
        viewModels.setTrainReportHandler(reports::incrementAndGet);
        IntPoint2D train = game.queries.trainLocation(0).join().orElseThrow();

        map.doubleClick(new IntPoint2D(train.x(), train.y() + 5));
        assertEquals(0, reports.get(), "No train is there.");
        assertNull(viewModels.trains().selectedTrainProperty().get());

        map.doubleClick(new IntPoint2D(train.x(), train.y() + 1));
        assertEquals(1, reports.get(), "A tile next to the train counts.");
        assertEquals(Integer.valueOf(0), viewModels.trains().selectedTrainProperty().get());

        // The first click was in the place station mode, which it may have ended.
        boolean[] stationMode = {true};
        map.setStationMode(() -> stationMode[0], () -> {});
        map.pressPrimary(train);
        stationMode[0] = false;
        map.pressPrimary(train);
        map.doubleClick(train);
        assertEquals(1, reports.get());
        map.pressPrimary(train);
        map.doubleClick(train);
        assertEquals(2, reports.get());
        viewModels.trains().selectedTrainProperty().set(null);
        viewModels.showReportOfTrain(0);
        assertEquals(3, reports.get(), "The station report opens the report the same way.");
        assertEquals(Integer.valueOf(0), viewModels.trains().selectedTrainProperty().get());
        assertEquals(OptionalInt.empty(),
                TrainLookup.nearestTrain(game.world, game.world.getPlayer(1), train),
                "Trains of other players are not found.");
    }

    /** Tests that the broker is read again after some refreshes, but only while it is shown. */
    @Test
    public void testRefreshesTheShownBroker() {
        ConstructionService construction = ConstructionService.create(game.session, TestGame.GAME, message -> {},
                change -> {});
        MapViewModel map = new MapViewModel(
                new MapGeometry(game.world.getMapSize(), ZoomLevel.CLOSE, 1), construction,
                request -> new CompletableFuture<>(),
                () -> CompletableFuture.completedFuture(new MapLabels(List.of(), List.of())),
                new GameOptions(), TestGame.UI, game.errors::add);
        GameViewModelSet viewModels = new GameViewModelSet(map, construction, game.actions, game.queries,
                TestGame.UI, game.errors::add);
        viewModels.broker().setShown(true);
        int bonds = viewModels.broker().ownProperty().get().bonds();
        game.actions.issueBond();

        refresh(viewModels);
        assertEquals(bonds + 1, viewModels.broker().ownProperty().get().bonds());

        viewModels.broker().setShown(false);
        game.actions.repayBond();
        refresh(viewModels);
        assertEquals(bonds + 1, viewModels.broker().ownProperty().get().bonds());

        viewModels.broker().setShown(true);
        assertEquals(bonds, viewModels.broker().ownProperty().get().bonds());
        assertTrue(game.errors.isEmpty(), game.errors.toString());
    }

    /**
     * Refreshes the view models until the broker and the reports were due.
     *
     * @param viewModels the view models
     */
    private static void refresh(GameViewModelSet viewModels) {
        for (int i = 0; i < GameViewModelSet.REFRESHES_PER_REPORT; i++) {
            viewModels.refresh();
        }
    }

    /** Tests the date and cash of the status bar. */
    @Test
    public void testStatusBar() {
        StatusBarViewModel statusBar = new StatusBarViewModel();

        statusBar.show(game.queries.statusSnapshot().join());

        assertEquals(GameDateFormatter.format(game.world.getClock()), statusBar.dateProperty().get());
        assertEquals(MoneyFormatter.format(game.world.getCurrentBalance(game.player)), statusBar.cashProperty().get());
    }
}
