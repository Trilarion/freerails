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

package freerails.client.controller;

import freerails.client.service.construction.BuildMode;
import freerails.client.service.construction.TrackBuilder;
import freerails.client.session.GameSessionImpl;
import freerails.client.session.TestGameSessions;
import freerails.client.service.construction.BuildSettings;
import freerails.client.viewmodel.map.MapCursor;
import freerails.model.MapFixtureFactory2;
import freerails.model.player.Player;
import freerails.model.world.TerrainTile;
import freerails.model.map.TileTransition;
import freerails.model.track.TrackPiece;
import freerails.model.world.World;
import freerails.client.session.SimpleMoveExecutor;
import freerails.util.geometry.IntPoint2D;
import junit.framework.TestCase;

/**
 * Tests keyboard cursor moves: only number pad moves in build track mode build
 * track, and a cursor move never upgrades or removes track.
 */
public class CursorControllerTest extends TestCase {

    private static final IntPoint2D START = new IntPoint2D(10, 10);
    private static final IntPoint2D EAST = new IntPoint2D(11, 10);

    private World world;
    private GameSessionImpl gameSession;
    private TrackBuilder producer;
    private CursorController cursorController;
    private MapCursor cursor;

    /**
     * Initializes the fixture before each test.
     * @throws Exception if the set up operation fails.
     */
    @Override
    protected void setUp() throws Exception {
        super.setUp();
        world = MapFixtureFactory2.getCopy();
        Player player = world.getPlayer(0);
        gameSession = TestGameSessions.create(world, player);
        producer = new TrackBuilder(new SimpleMoveExecutor(world, player), BuildSettings.forWorld(world));
        cursor = new MapCursor();
        cursorController = new CursorController(gameSession, cursor);
        cursor.setPosition(START);
    }

    /**
     * Tests that a move that may build track builds it in build track mode.
     */
    public void testNumberPadMoveBuildsTrack() {
        producer.setTrackBuilderMode(BuildMode.BUILD_TRACK);

        assertTrue(cursorController.moveCursor(TileTransition.EAST, true, producer));

        assertEquals(EAST, cursor.position());
        assertTrue(world.getTile(START).trackPiece().trackConfiguration().contains(TileTransition.EAST));
        assertTrue(world.getTile(EAST).trackPiece().trackConfiguration().contains(TileTransition.WEST));
        assertNull(cursor.message());
    }

    /**
     * Tests that a move that may not build track only moves the cursor.
     */
    public void testControlArrowMoveOnlyMovesTheCursor() {
        producer.setTrackBuilderMode(BuildMode.BUILD_TRACK);

        assertTrue(cursorController.moveCursor(TileTransition.EAST, false, producer));

        assertEquals(EAST, cursor.position());
        assertFalse(world.getTile(START).hasTrack());
        assertFalse(world.getTile(EAST).hasTrack());
    }

    /**
     * Tests that in the other modes a number pad move leaves track unchanged.
     */
    public void testOtherModesOnlyMoveTheCursor() {
        producer.setTrackBuilderMode(BuildMode.BUILD_TRACK);
        assertTrue(cursorController.moveCursor(TileTransition.EAST, true, producer));
        TrackPiece startTrack = world.getTile(START).trackPiece();
        TrackPiece eastTrack = world.getTile(EAST).trackPiece();

        for (BuildMode mode : new BuildMode[]{BuildMode.UPGRADE_TRACK, BuildMode.REMOVE_TRACK, BuildMode.INSPECT}) {
            producer.setTrackBuilderMode(mode);
            cursor.setPosition(START);

            assertTrue(cursorController.moveCursor(TileTransition.EAST, true, producer));

            assertEquals(mode.toString(), EAST, cursor.position());
            assertEquals(mode.toString(), startTrack, world.getTile(START).trackPiece());
            assertEquals(mode.toString(), eastTrack, world.getTile(EAST).trackPiece());
        }
    }

    /**
     * Tests that a move off the map changes neither the cursor nor the track.
     */
    public void testMoveOffTheMapChangesNothing() {
        producer.setTrackBuilderMode(BuildMode.BUILD_TRACK);
        cursor.setPosition(IntPoint2D.ZERO);

        assertFalse(cursorController.moveCursor(TileTransition.NORTH, true, producer));

        assertEquals(IntPoint2D.ZERO, cursor.position());
        assertFalse(world.getTile(IntPoint2D.ZERO).hasTrack());
    }

    /**
     * Tests that a failed build still moves the cursor and shows the reason.
     */
    public void testFailedBuildShowsTheReason() {
        producer.setTrackBuilderMode(BuildMode.BUILD_TRACK);
        // Track that is already there cannot be built again.
        assertTrue(cursorController.moveCursor(TileTransition.EAST, true, producer));
        cursor.setPosition(START);

        assertTrue(cursorController.moveCursor(TileTransition.EAST, true, producer));

        assertEquals(EAST, cursor.position());
        assertNotNull(cursor.message());
    }

    /**
     * Tests that the cursor moves when there is no track builder yet.
     */
    public void testMoveWithoutTrackBuilder() {
        assertTrue(cursorController.moveCursor(TileTransition.EAST, true, null));

        assertEquals(EAST, cursor.position());
        assertFalse(world.getTile(START).hasTrack());
    }
}
