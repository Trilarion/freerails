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

package freerails.client.service.construction;

import freerails.util.graph.PathFinderStatus;
import freerails.model.construction.TrackPathFinder;
import freerails.model.construction.BuildTrackStrategy;
import freerails.client.session.MoveExecutor;
import freerails.move.MoveStatus;
import freerails.model.MapFixtureFactory2;
import freerails.client.session.SimpleMoveExecutor;
import freerails.util.geometry.IntPoint2D;
import freerails.model.world.TerrainTile;
import freerails.model.map.TileTransition;
import freerails.model.world.World;
import freerails.model.player.Player;
import freerails.model.track.TrackPiece;
import freerails.move.TestConstruction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests track building behavior.
 */
public class TrackBuildingTest {

    private World world;
    private TrackBuilder producer;
    private TrackPathFinder pathFinder;
    private StationBuilder stationBuilder;
    private BuildTrackStrategy bts;
    private BuildSettings settings;

    /**
     * Initializes the fixture before each test.
     * @throws Exception if the set up operation fails.
     */
    @BeforeEach
    protected void setUp() throws Exception {
        world = MapFixtureFactory2.getCopy();
        MoveExecutor moveExecutor = new SimpleMoveExecutor(world, world.getPlayer(0));
        settings = BuildSettings.forWorld(world);
        producer = new TrackBuilder(moveExecutor, settings);
        Player player = world.getPlayer(0);
        pathFinder = new TrackPathFinder(world, player);
        stationBuilder = new StationBuilder(moveExecutor, settings, message -> { });
        bts = BuildTrackStrategy.getDefault(world);
    }

    /**
     * Tests building track from 5,5 to 10,5
     */
    @Test
    public void testBuildingStraight() {

        IntPoint2D from = new IntPoint2D(5, 5);
        IntPoint2D to = new IntPoint2D(10, 5);
        // Check there is no track before we build it.
        for (int x = 5; x <= 10; x++) {
            TrackPiece trackPiece = world.getTile(new IntPoint2D(x, 5)).trackPiece();
            assertNull(trackPiece);
        }
        pathFinder.setupSearch(from, to, bts);
        pathFinder.search(-1);
        assertEquals(PathFinderStatus.PATH_FOUND, pathFinder.getStatus());
        TileTransition[] path = pathFinder.pathAsVectors();
        assertEquals(5, path.length);
        for (int i = 0; i < 5; i++) {
            assertEquals(TileTransition.EAST, path[i]);
        }
        MoveStatus status = producer.buildTrack(from, path);
        assertTrue(status.isSuccess(), status.getMessage());
        // Check track has been built.
        for (int x = 5; x <= 10; x++) {
            TrackPiece tp = world.getTile(new IntPoint2D(x, 5)).trackPiece();
            assertEquals(0, tp.trackType().getId());
        }
    }

    /**
     * Tests building track from 5,5 to 6,5
     */
    @Test
    public void testBuildingOneTrackPiece() {

        IntPoint2D from = new IntPoint2D(5, 5);
        IntPoint2D to = new IntPoint2D(6, 5);
        // Check there is no track before we build it.

        TrackPiece tp1 = world.getTile(new IntPoint2D(5, 5)).trackPiece();
        assertNull(tp1);

        TrackPiece tp2 = world.getTile(new IntPoint2D(6, 5)).trackPiece();
        assertNull(tp2);

        pathFinder.setupSearch(from, to, bts);
        pathFinder.search(-1);
        assertEquals(PathFinderStatus.PATH_FOUND, pathFinder.getStatus());
        TileTransition[] path = pathFinder.pathAsVectors();
        assertEquals(1, path.length);

        assertEquals(TileTransition.EAST, path[0]);

        MoveStatus status = producer.buildTrack(from, path);
        assertTrue(status.isSuccess(), status.getMessage());
        // Check track has been built.
        tp1 = world.getTile(new IntPoint2D(5, 5)).trackPiece();
        assertEquals(0, tp1.trackType().getId());

        tp2 = world.getTile(new IntPoint2D(6, 5)).trackPiece();
        assertEquals(0, tp2.trackType().getId());
    }

    /**
     * Tests that upgrading a stretch of track upgrades the player's own track and
     * skips another player's track, which keeps its type and owner.
     */
    @Test
    public void testUpgradeSkipsOtherPlayersTrack() {
        IntPoint2D own = new IntPoint2D(5, 5);
        IntPoint2D others = new IntPoint2D(6, 5);
        settings.setMode(BuildMode.BUILD_TRACK);
        MoveStatus status = producer.buildTrack(own, TileTransition.EAST);
        assertTrue(status.isSuccess(), status.getMessage());
        TrackPiece othersPiece = world.getTile(others).trackPiece();
        world.setTile(others, new TerrainTile(world.getTile(others).terrainTypeId(),
                new TrackPiece(othersPiece.trackConfiguration(), othersPiece.trackType(), 999)));

        settings.setTrackStrategy(BuildTrackStrategy.getSingleRuleInstance(1, world));
        settings.setMode(BuildMode.UPGRADE_TRACK);
        status = producer.buildTrack(own, TileTransition.EAST);

        assertTrue(status.isSuccess(), status.getMessage());
        assertEquals(1, world.getTile(own).trackPiece().trackType().getId());
        assertEquals(0, world.getTile(others).trackPiece().trackType().getId());
        assertEquals(999, world.getTile(others).trackPiece().playerId());
    }

    /**
     * There is a bug where if a section of track has a terminal on the end, you
     * cannot extend the track through the terminal. Instead, the track path
     * finder finds a route that misses out the terminal.
     */
    @Test
    public void testTerminalProblem() {
        IntPoint2D from = new IntPoint2D(5, 5);
        TileTransition[] path = {TileTransition.EAST, TileTransition.EAST, TileTransition.EAST};
        MoveStatus status = producer.buildTrack(from, path);
        assertTrue(status.isSuccess());
        int terminalStationType = TestConstruction.trackTypeId(world, "terminal");
        stationBuilder.chooseStationType(terminalStationType);
        status = stationBuilder.buildStation(new IntPoint2D(8, 5));
        assertTrue(status.isSuccess());
        pathFinder.setupSearch(new IntPoint2D(7, 5), new IntPoint2D(9, 5), bts);
        pathFinder.search(-1);
        path = pathFinder.pathAsVectors();
        assertEquals(2, path.length);
        TileTransition[] expectedPath = {TileTransition.EAST, TileTransition.EAST};
        assertArrayEquals(expectedPath, path);
    }

    /**
     * There is a bug where if you build a straight section of double track
     * going E, then move the cursor to the end and attempt to build more double
     * track going SE, the track path finder builds a loop rather than just
     * building track going SE
     */
    @Test
    public void testDoubleTrackProblem() {

        int trackTypeID = TestConstruction.trackTypeId(world, "double track");
        bts = BuildTrackStrategy.getSingleRuleInstance(trackTypeID, world);
        settings.setTrackStrategy(bts);
        IntPoint2D a = new IntPoint2D(5, 5);
        IntPoint2D b = new IntPoint2D(6, 5);
        IntPoint2D c = new IntPoint2D(7, 6);

        pathFinder.setupSearch(a, b, bts);
        pathFinder.search(-1);
        TileTransition[] path = pathFinder.pathAsVectors();
        TileTransition[] expectedPath = {TileTransition.EAST};
        assertArrayEquals(expectedPath, path);
        MoveStatus status = producer.buildTrack(a, path);
        assertTrue(status.isSuccess());

        TrackPiece tp = world.getTile(b).trackPiece();
        assertEquals(trackTypeID, tp.trackType().getId(), "We just build double track here.");

        pathFinder.setupSearch(b, c, bts);
        pathFinder.search(-1);
        path = pathFinder.pathAsVectors();
        assertEquals(1, path.length);

        expectedPath = new TileTransition[]{TileTransition.SOUTH_EAST};
        assertArrayEquals(expectedPath, path);
    }

    /**
     * There is a bug where if you try to start building track on a 90 degree
     * bend, no track path is found even when one should exist.
     */
    @Test
    public void testStartSearchOnSharpCurve() {
        IntPoint2D from = new IntPoint2D(5, 5);
        TileTransition[] path = {TileTransition.EAST, TileTransition.SOUTH};
        MoveStatus status = producer.buildTrack(from, path);
        assertTrue(status.isSuccess());
        pathFinder.setupSearch(new IntPoint2D(6, 5), new IntPoint2D(6, 7), bts);
        pathFinder.search(-1);
        path = pathFinder.pathAsVectors();
        assertEquals(2, path.length);
        assertEquals(TileTransition.SOUTH, path[0]);
        assertEquals(TileTransition.SOUTH, path[1]);
    }

}
