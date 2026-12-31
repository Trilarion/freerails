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

/*
 * ChangeTrackPieceMoveTest.java
 * JUnit based test
 *
 */
package freerails.move.map;

import freerails.io.scenario.ScenarioJson;
import freerails.util.TestUtils;
import freerails.model.terrain.Terrain;
import freerails.model.track.TrackType;
import freerails.move.AbstractMoveTestCase;
import freerails.move.Move;
import freerails.move.MoveStatus;
import freerails.util.geometry.IntPoint2D;
import freerails.util.geometry.IntRectangle;
import freerails.model.world.World;
import freerails.model.game.Rules;
import freerails.model.track.TrackConfiguration;
import freerails.model.track.TrackPiece;
import freerails.model.WorldGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.SortedSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests change track piece move behavior.
 */
public class ChangeTrackPieceMoveTest extends AbstractMoveTestCase {

    /**
     * Initializes the fixture before each test.
     * @throws Exception if the set up operation fails.
     */
    @BeforeEach
    @Override
    protected void setUp() throws Exception {
        super.setUp();
        setHasSetupBeenCalled(true);
        // load terrain types
        SortedSet<Terrain> terrainTypes = TestUtils.loadResource("/freerails/data/scenario/terrain_types.json",
                in -> ScenarioJson.loadSet(in, Terrain.class));

        // generate track types
        SortedSet<TrackType> trackTypes = WorldGenerator.testTrackTypes();

        // load rules
        Rules rules = TestUtils.loadResource("/rules.without_restrictions.json",
                in -> ScenarioJson.load(in, Rules.class));

        setWorld(new World.Builder().setMapSize(new IntPoint2D(10, 10)).setTerrainTypes(terrainTypes).setTrackTypes(trackTypes).setRules(rules).build());
    }

    /**
     * Tests try do move behavior.
     */
    @Test
    public void testTryDoMove() {
        TrackPiece oldTrackPiece;
        TrackPiece newTrackPiece;
        TrackConfiguration newConfig;
        MapUpdateMove move;
        MoveStatus status;

        // Try building the simplest piece of track.
        newConfig = TrackConfiguration.getFlatInstance("00010000");
        oldTrackPiece = getWorld().getTile(IntPoint2D.ZERO).trackPiece();

        final int trackRuleID = 0;
        TrackType trackType = getWorld().getTrackType(trackRuleID);

        newTrackPiece = new TrackPiece(newConfig, trackType, 0);
        move = new ChangeTrackPieceMove(WorldGenerator.TEST_PLAYER, oldTrackPiece, newTrackPiece, IntPoint2D.ZERO);
        status = move.applicable(getWorld());
        assertNotNull(status);
        assertTrue(status.isSuccess());

        // As above but with newTrackPiece and oldTrackPiece in the wrong order,
        // should fail.
        move = new ChangeTrackPieceMove(WorldGenerator.TEST_PLAYER, newTrackPiece, oldTrackPiece, IntPoint2D.ZERO);
        status = move.applicable(getWorld());
        assertNotNull(status);
        assertFalse(status.isSuccess());

        // Try a move that does nothing, i.e. oldTrackPiece==newTrackPiece, should fail.
        move = new ChangeTrackPieceMove(WorldGenerator.TEST_PLAYER, oldTrackPiece, oldTrackPiece, IntPoint2D.ZERO);
        status = move.applicable(getWorld());
        assertNotNull(status);
        assertFalse(status.isSuccess());

        // Try to build track outside the map.
        move = new ChangeTrackPieceMove(WorldGenerator.TEST_PLAYER, newTrackPiece, oldTrackPiece, new IntPoint2D(100, 0));
        status = move.applicable(getWorld());
        assertNotNull(status);
        assertFalse(status.isSuccess());

        // Try building an illegal track configuration.
        newConfig = TrackConfiguration.getFlatInstance("00111100");

        newTrackPiece = new TrackPiece(newConfig, trackType,0);
        move = new ChangeTrackPieceMove(WorldGenerator.TEST_PLAYER, oldTrackPiece, newTrackPiece, IntPoint2D.ZERO);
        status = move.applicable(getWorld());
        assertFalse(status.isSuccess());
    }

    /**
     * Tests that the map is redrawn around the tile, and around the whole service area if a station is
     * built or removed.
     */
    @Test
    public void testUpdatedTiles() {
        IntPoint2D location = new IntPoint2D(5, 6);
        TrackConfiguration configuration = TrackConfiguration.getFlatInstance("00010000");
        TrackPiece track = new TrackPiece(configuration, getWorld().getTrackType(0), 0);
        assertEquals(new IntRectangle(3, 4, 5, 5),
                new ChangeTrackPieceMove(WorldGenerator.TEST_PLAYER, null, track, location).getUpdatedTiles());

        TrackType stationType = WorldGenerator.defaultWorld().getTrackTypes().stream()
                .filter(type -> type.isStation() && type.getStationRadius() == 3).findFirst().orElseThrow();
        TrackPiece station = new TrackPiece(configuration, stationType, 0);
        IntRectangle area = new IntRectangle(1, 2, 9, 9);
        assertEquals(area,
                new ChangeTrackPieceMove(WorldGenerator.TEST_PLAYER, track, station, location).getUpdatedTiles());
        assertEquals(area,
                new ChangeTrackPieceMove(WorldGenerator.TEST_PLAYER, station, null, location).getUpdatedTiles());
    }

    /**
     * Verifies that applying a track-piece move replaces the tile's track configuration.
     */
    @Test
    public void testDoMove() {
        TrackPiece oldTrackPiece;
        TrackPiece newTrackPiece;
        TrackConfiguration newConfig;

        // Try building the simplest piece of track.
        newConfig = TrackConfiguration.getFlatInstance("00010000");
        oldTrackPiece = getWorld().getTile(IntPoint2D.ZERO).trackPiece();

        TrackType trackType = getWorld().getTrackType(0);
        newTrackPiece = new TrackPiece(newConfig, trackType, 0);

        assertMoveDoMoveIsOk(oldTrackPiece, newTrackPiece);
    }

    /**
     * Asserts move do move is ok.
     * @param oldTrackPiece the old track piece to use in the test.
     * @param newTrackPiece the new track piece to use in the test.
     */
    private void assertMoveDoMoveIsOk(TrackPiece oldTrackPiece, TrackPiece newTrackPiece) {
        MapUpdateMove move;
        MoveStatus status;

        move = new ChangeTrackPieceMove(WorldGenerator.TEST_PLAYER, oldTrackPiece, newTrackPiece, IntPoint2D.ZERO);
        status = move.applicable(getWorld());
        assertTrue(status.isSuccess());
        move.apply(getWorld());
        TrackConfiguration actual = getWorld().getTile(IntPoint2D.ZERO)
                .trackPiece().trackConfiguration();
        assertEquals(newTrackPiece.trackConfiguration(), actual);
    }

    /**
     * Tests move behavior.
     */
    @Test
    public void testMove() {
        TrackPiece oldTrackPiece = getWorld().getTile(IntPoint2D.ZERO).trackPiece();

        TrackConfiguration newConfig = TrackConfiguration.getFlatInstance("00010000");
        TrackType trackType = getWorld().getTrackType(0);
        TrackPiece newTrackPiece = new TrackPiece(newConfig, trackType,0);

        Move move = new ChangeTrackPieceMove(WorldGenerator.TEST_PLAYER, oldTrackPiece, newTrackPiece, IntPoint2D.ZERO);

        assertSurvivesSerialisation(move);

        assertOkButNotRepeatable(move);
    }
}