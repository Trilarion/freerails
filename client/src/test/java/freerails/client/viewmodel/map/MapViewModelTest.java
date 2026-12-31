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

package freerails.client.viewmodel.map;

import freerails.client.render.asset.ZoomLevel;
import freerails.client.concurrent.GameExecutor;
import freerails.client.concurrent.UiExecutor;
import freerails.client.service.construction.BuildMode;
import freerails.client.service.construction.ConstructionService;
import freerails.client.service.construction.TrackChange;
import freerails.client.session.TestGameSessions;
import freerails.model.MapFixtureFactory2;
import freerails.model.map.TileTransition;
import freerails.model.track.TrackPiece;
import freerails.model.track.TrackType;
import freerails.model.world.World;
import freerails.util.geometry.IntPoint2D;
import freerails.client.render.frame.MapFrameRequest;
import freerails.client.render.frame.RenderedFrame;
import freerails.client.service.game.MapLabels;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the map view model: keyboard cursor moves, where only number pad moves in the build
 * track mode build track; building along a dragged route and building stations; and the
 * coalescing of frame requests.
 */
public class MapViewModelTest {

    private static final IntPoint2D START = new IntPoint2D(10, 10);
    private static final IntPoint2D EAST = new IntPoint2D(11, 10);
    private static final UiExecutor UI = Runnable::run;

    /** Game tasks that wait while {@link #deferGameTasks} is set. */
    private final List<Runnable> gameTasks = new ArrayList<>();
    private boolean deferGameTasks;
    private World world;
    private ConstructionService construction;
    private MapViewModel map;
    private final List<String> errors = new ArrayList<>();
    private final List<TrackChange> trackChanges = new ArrayList<>();
    private final List<MapFrameRequest> requests = new ArrayList<>();
    private final List<CompletableFuture<RenderedFrame>> frames = new ArrayList<>();

    /**
     * Creates the map of a fixture world with the cursor at {@link #START}.
     *
     * @throws Exception if the set up fails
     */
    @BeforeEach
    protected void setUp() throws Exception {

        world = MapFixtureFactory2.getCopy();
        var session = TestGameSessions.create(world, world.getPlayer(0));
        GameExecutor game = task -> {
            if (deferGameTasks) {
                gameTasks.add(task);
            } else {
                task.run();
            }
        };
        construction = ConstructionService.create(session, game, message -> map.cursorMessageProperty().set(message),
                trackChanges::add);
        map = new MapViewModel(new MapGeometry(world.getMapSize(), ZoomLevel.CLOSE, 1), construction,
                request -> {
                    requests.add(request);
                    CompletableFuture<RenderedFrame> frame = new CompletableFuture<>();
                    frames.add(frame);
                    return frame;
                },
                () -> CompletableFuture.completedFuture(new MapLabels(List.of(), List.of())),
                new GameOptions(), UI, errors::add);
        map.cursorProperty().set(START);
    }

    /** Tests that a move that may build track builds it in the build track mode. */
    @Test
    public void testNumberPadMoveBuildsTrack() {
        assertTrue(map.keyMove(TileTransition.EAST, true));

        assertEquals(EAST, map.cursorProperty().get());
        assertTrue(world.getTile(START).trackPiece().trackConfiguration().contains(TileTransition.EAST));
        assertTrue(world.getTile(EAST).trackPiece().trackConfiguration().contains(TileTransition.WEST));
        assertNull(map.cursorMessageProperty().get());
    }

    /** Tests that a move that may not build track only moves the cursor. */
    @Test
    public void testControlArrowMoveOnlyMovesTheCursor() {
        assertTrue(map.keyMove(TileTransition.EAST, false));

        assertEquals(EAST, map.cursorProperty().get());
        assertFalse(world.getTile(START).hasTrack());
        assertFalse(world.getTile(EAST).hasTrack());
    }

    /** Tests that in the other modes a number pad move leaves the track unchanged. */
    @Test
    public void testOtherModesOnlyMoveTheCursor() {
        assertTrue(map.keyMove(TileTransition.EAST, true));
        TrackPiece startTrack = world.getTile(START).trackPiece();
        TrackPiece eastTrack = world.getTile(EAST).trackPiece();

        for (BuildMode mode : new BuildMode[]{BuildMode.UPGRADE_TRACK, BuildMode.REMOVE_TRACK, BuildMode.INSPECT}) {
            construction.selectMode(mode, null).join();
            map.cursorProperty().set(START);

            assertTrue(map.keyMove(TileTransition.EAST, true));

            assertEquals(EAST, map.cursorProperty().get(), mode.toString());
            assertEquals(startTrack, world.getTile(START).trackPiece(), mode.toString());
            assertEquals(eastTrack, world.getTile(EAST).trackPiece(), mode.toString());
        }
    }

    /** Tests that a move off the map changes neither the cursor nor the track. */
    @Test
    public void testMoveOffTheMapChangesNothing() {
        map.cursorProperty().set(IntPoint2D.ZERO);

        assertFalse(map.keyMove(TileTransition.NORTH, true));

        assertEquals(IntPoint2D.ZERO, map.cursorProperty().get());
        assertFalse(world.getTile(IntPoint2D.ZERO).hasTrack());
    }

    /** Tests that a failed build still moves the cursor and shows the reason. */
    @Test
    public void testFailedBuildShowsTheReason() {
        // Track that is already there cannot be built again.
        assertTrue(map.keyMove(TileTransition.EAST, true));
        map.cursorProperty().set(START);

        assertTrue(map.keyMove(TileTransition.EAST, true));

        assertEquals(EAST, map.cursorProperty().get());
        assertNotNull(map.cursorMessageProperty().get());
    }

    /** Tests that dragging plans track that releasing builds, moving the cursor to its end. */
    @Test
    public void testDragAndReleaseBuildsTrack() {
        IntPoint2D end = new IntPoint2D(20, 10);
        map.pressPrimary(START);
        map.drag(end);
        while (construction.isSearching()) {
            construction.step();
        }
        assertFalse(construction.proposedTrack().isEmpty());

        map.release(end);

        assertEquals(end, map.cursorProperty().get());
        assertTrue(world.getTile(START).hasTrack());
        assertTrue(world.getTile(end).hasTrack());
        assertEquals(List.of(TrackChange.BUILT), trackChanges);
        assertTrue(construction.proposedTrack().isEmpty());
    }

    /** Tests that the secondary button drops the planned track. */
    @Test
    public void testSecondaryButtonDropsThePlan() {
        map.pressPrimary(START);
        map.drag(new IntPoint2D(20, 10));
        map.pressSecondary();

        assertTrue(construction.proposedTrack().isEmpty());
        map.release(new IntPoint2D(20, 10));
        assertFalse(world.getTile(START).hasTrack());
    }

    /** Tests that a click in the station mode builds a station and keeps the station type. */
    @Test
    public void testClickInStationModeBuildsStation() {
        assertTrue(map.keyMove(TileTransition.EAST, true));
        int stationType = TrackType.stationTypes(world.getTrackTypes()).getFirst().getId();
        construction.selectMode(BuildMode.BUILD_STATION, stationType).join();

        map.pressPrimary(START);
        map.release(START);

        assertEquals(1, world.getStations(world.getPlayer(0)).size());
        assertEquals(stationType, construction.settings().stationType().getAsInt());
    }

    /**
     * Tests that releasing decides what to build on the game executor, so a mode change that is
     * still waiting there counts.
     */
    @Test
    public void testReleaseUsesTheBuildModeOfTheGameThread() {
        assertTrue(map.keyMove(TileTransition.EAST, true));
        int stationType = TrackType.stationTypes(world.getTrackTypes()).getFirst().getId();
        deferGameTasks = true;
        construction.selectMode(BuildMode.BUILD_STATION, stationType);

        map.pressPrimary(START);
        map.release(START);
        gameTasks.forEach(Runnable::run);

        assertEquals(1, world.getStations(world.getPlayer(0)).size());
    }

    /** Tests that frames are rendered one at a time and only the last waiting request is kept. */
    @Test
    public void testFrameRequestsAreCoalesced() {
        map.requestFrame(new MapViewport(100, 100, 0, 0));
        map.requestFrame(new MapViewport(200, 100, 0, 0));
        map.requestFrame(new MapViewport(300, 100, 0, 0));
        assertEquals(1, requests.size());

        RenderedFrame frame = new RenderedFrame(ZoomLevel.CLOSE, 0, 0, 1, 1, 0, 0, 0, 0, null, new int[1], 1, 1, null, 0, 0, 1, 1,
                null, null);
        frames.getFirst().complete(frame);

        assertSame(frame, map.currentFrameProperty().get());
        assertEquals(2, requests.size());
        assertEquals(300, requests.get(1).visibleArea().width());
        assertEquals(START, requests.get(1).cursor());
    }

    /** Tests that zooming changes the sizes of the map and the level of the next frame. */
    @Test
    public void testZoom() {
        assertTrue(map.zoomTo(ZoomLevel.FAR));
        assertFalse(map.zoomTo(ZoomLevel.FAR));

        map.requestFrame(new MapViewport(100, 100, 0, 0));

        assertEquals(12, map.geometry().scale());
        assertEquals(ZoomLevel.FAR, requests.getFirst().zoom());
        assertEquals(ZoomLevel.FAR, map.zoomProperty().get());
    }

    /** Tests that the zoom level stays while the primary button is pressed. */
    @Test
    public void testDoesNotZoomDuringDrag() {
        map.pressPrimary(START);
        assertFalse(map.zoomTo(ZoomLevel.MEDIUM));
        assertEquals(ZoomLevel.CLOSE, map.zoomProperty().get());

        map.release(START);
        assertTrue(map.zoomTo(ZoomLevel.MEDIUM));
    }

    /** Tests that a failed frame is reported once and that rendering goes on after it. */
    @Test
    public void testRenderingGoesOnAfterAFailedFrame() {
        map.requestFrame(new MapViewport(100, 100, 0, 0));
        map.requestFrame(new MapViewport(200, 100, 0, 0));
        frames.getFirst().completeExceptionally(new IllegalStateException("broken"));

        assertEquals(List.of("Could not draw the map: broken"), errors);
        assertEquals(2, requests.size(), "the waiting request is rendered");
        frames.get(1).completeExceptionally(new IllegalStateException("broken"));
        assertEquals(1, errors.size(), "a lasting failure is reported once");

        map.requestFrame(new MapViewport(100, 100, 0, 0));
        RenderedFrame frame = new RenderedFrame(ZoomLevel.CLOSE, 0, 0, 1, 1, 0, 0, 0, 0, null, new int[1], 1, 1, null, 0, 0, 1, 1,
                null, null);
        frames.get(2).complete(frame);
        assertSame(frame, map.currentFrameProperty().get());

        map.requestFrame(new MapViewport(100, 100, 0, 0));
        frames.get(3).completeExceptionally(new IllegalStateException("broken"));
        assertEquals(2, errors.size(), "a new failure is reported again");
    }

    /** Tests that centering goes to the handler of the view. */
    @Test
    public void testCenterOnCursor() {
        List<IntPoint2D> centered = new ArrayList<>();
        map.setCenterHandler(centered::add);

        map.centerOnCursor();

        assertEquals(List.of(START), centered);
    }
}
