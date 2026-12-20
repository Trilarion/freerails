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

import freerails.client.service.construction.BuildMode;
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
import junit.framework.TestCase;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Tests the view models of the side panel and the status bar: the build panel, the tile texts,
 * the train list, and the date and cash.
 */
public class GameViewModelsTest extends TestCase {

    private TestGame game;

    /**
     * Builds the game.
     *
     * @throws Exception if the set up fails
     */
    @Override
    protected void setUp() throws Exception {
        super.setUp();
        game = new TestGame();
    }

    /** Tests that the build panel fills in the track types and selects the build settings. */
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
    public void testPlaceStationMode() {
        ConstructionService construction = ConstructionService.create(game.session, TestGame.GAME, message -> {},
                change -> {});
        MapViewModel map = new MapViewModel(
                new MapGeometry(game.world.getMapSize(), new IntPoint2D(1000, 1000), 30, 1), construction,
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
            assertTrue(built.getMessage(), built.isSuccess());
            track = new IntPoint2D(track.x() + 1, track.y());
        }
        IntPoint2D empty = new IntPoint2D(track.x(), 2);

        panel.buildModeProperty().set(BuildMode.UPGRADE_TRACK);
        map.hover(empty);
        assertFalse("The cursor follows the mouse only in the station mode.", empty.equals(map.cursorProperty().get()));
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
        assertTrue(game.errors.toString(), game.errors.isEmpty());
    }

    /** Tests that choosing no bridges and no tunnels builds track without them. */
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

    /** Tests the texts of a tile with a station, of a tile without one, and of no tile. */
    public void testTileInfo() {
        TileInfoViewModel tileInfo = new TileInfoViewModel();
        IntPoint2D station = new IntPoint2D(10, 10);

        tileInfo.show(game.queries.tileInfo(station).join());
        assertTrue(tileInfo.terrainTextProperty().get().contains(" at " + station));
        assertTrue(tileInfo.stationTextProperty().get().startsWith(
                game.world.getStation(game.player, 0).getStationName() + " at " + station));

        IntPoint2D empty = new IntPoint2D(5, 5);
        tileInfo.show(game.queries.tileInfo(empty).join());
        assertEquals("No station at " + empty + '.', tileInfo.stationTextProperty().get());

        assertEquals(Optional.empty(), game.queries.tileInfo(new IntPoint2D(-1, 0)).join());
        tileInfo.show(Optional.empty());
        assertEquals(TileInfoViewModel.NO_TERRAIN, tileInfo.terrainTextProperty().get());
        assertEquals(TileInfoViewModel.NO_STATION, tileInfo.stationTextProperty().get());
    }

    /** Tests that the train list keeps the selected train while it exists. */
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

    /** Tests that the train list gets the engine and wagons of each train. */
    public void testTrainListConsists() {
        TrainListViewModel trains = new TrainListViewModel();
        trains.showConsists(game.queries.trainConsists().join());

        assertEquals(List.of(0), trains.trains());
        assertEquals(List.of(0, 0), trains.consists().get(0).wagons());
        assertEquals(game.world.getTrain(game.player, 0).getEngine(), trains.consists().get(0).engineId());

        trains.showConsists(List.of());
        assertTrue(trains.trains().isEmpty());
        assertTrue(trains.consists().isEmpty());
    }

    /** Tests that the broker is read again after some refreshes, but only while it is shown. */
    public void testRefreshesTheShownBroker() {
        ConstructionService construction = ConstructionService.create(game.session, TestGame.GAME, message -> {},
                change -> {});
        MapViewModel map = new MapViewModel(
                new MapGeometry(game.world.getMapSize(), new IntPoint2D(1000, 1000), 30, 1), construction,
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
        assertTrue(game.errors.toString(), game.errors.isEmpty());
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
    public void testStatusBar() {
        StatusBarViewModel statusBar = new StatusBarViewModel();

        statusBar.show(game.queries.statusSnapshot().join());

        assertEquals(GameDateFormatter.format(game.world.getClock()), statusBar.dateProperty().get());
        assertEquals(MoneyFormatter.format(game.world.getCurrentBalance(game.player)), statusBar.cashProperty().get());
    }
}
