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
 *
 */
package freerails.model.construction;

import freerails.io.GsonManager;
import freerails.model.terrain.*;
import freerails.model.track.TrackPiece;
import freerails.model.track.TrackType;
import freerails.move.generator.TrackMoveGenerator;
import freerails.move.mapupdatemove.ChangeTrackPieceCompositeMove;
import freerails.move.Status;
import freerails.util.geometry.IntPoint2D;
import freerails.model.game.Rules;
import freerails.model.player.Player;
import freerails.model.map.PositionOnTrack;
import freerails.model.world.World;
import freerails.model.WorldGenerator;
import freerails.model.map.TileTransition;
import freerails.model.world.TerrainTile;
import freerails.model.routing.EdgeCursor;
import freerails.model.routing.EdgeRecorder;
import freerails.model.routing.EstimateAssertions;
import junit.framework.TestCase;

import java.io.File;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.SortedSet;

/**
 * Test for BuildTrackExplorer.
 */
public class BuildTrackExplorerTest extends TestCase {

    private final Player testPlayer = WorldGenerator.TEST_PLAYER;
    private World world;
    private Player player;

    /**
     * Initializes the fixture before each test.
     * @throws Exception if the set up operation fails.
     */
    @Override
    protected void setUp() throws Exception {
        super.setUp();
        // load rules
        URL url = BuildTrackExplorerTest.class.getResource("/rules.without_restrictions.json");
        File file = new File(url.toURI());
        Rules rules = GsonManager.load(file, Rules.class);

        createWorld(rules);
        player = testPlayer;
    }

    /**
     * Creates the empty test world with the supplied rules.
     * @param rules the game rules
     * @throws Exception if the terrain types cannot be loaded
     */
    private void createWorld(Rules rules) throws Exception {
        // load terrain types
        URL url = BuildTrackExplorerTest.class.getResource("/freerails/data/scenario/terrain_types.json");
        File file = new File(url.toURI());
        SortedSet<Terrain> terrainTypes = GsonManager.loadTerrainTypes(file);

        // generate track types
        SortedSet<TrackType> trackTypes = WorldGenerator.testTrackTypes();

        world = new World.Builder().setMapSize(new IntPoint2D(20, 20)).setTerrainTypes(terrainTypes).setTrackTypes(trackTypes).setRules(rules).build();
        world.addPlayer(testPlayer);
    }

    /**
     * On a blank map, we should be able to build track in any direction as long
     * as it does not go off the map.
     */
    public void test1() {
        PositionOnTrack start;

        // Test starting in the middle of the map.
        start = new PositionOnTrack(new IntPoint2D(10, 10), TileTransition.NORTH);

        EdgeCursor explorer = new EdgeCursor(new BuildTrackExplorer(world, player));
        explorer.setPosition(start.toInt());
        assertNextVertexIs(TileTransition.NORTH, 10, 9, explorer);
        assertNextVertexIs(TileTransition.NORTH_EAST, 11, 9, explorer);
        assertNextVertexIs(TileTransition.EAST, 11, 10, explorer);
        // We miss out SW, S, and SE since we don't want to double back on
        // ourselves.
        assertNextVertexIs(TileTransition.WEST, 9, 10, explorer);
        assertNextVertexIs(TileTransition.NORTH_WEST, 9, 9, explorer);
        assertFalse(explorer.hasNextEdge());

        // Test starting in the top left of the map.
        start = new PositionOnTrack(IntPoint2D.ZERO, TileTransition.SOUTH_EAST);
        explorer.setPosition(start.toInt());
        assertNextVertexIs(TileTransition.EAST, 1, 0, explorer);
        assertNextVertexIs(TileTransition.SOUTH_EAST, 1, 1, explorer);
        assertNextVertexIs(TileTransition.SOUTH, 0, 1, explorer);
        assertFalse(explorer.hasNextEdge());

        // Test starting in the bottom right of the map.
        start = new PositionOnTrack(new IntPoint2D(19, 19), TileTransition.NORTH_WEST);
        explorer.setPosition(start.toInt());
        assertNextVertexIs(TileTransition.NORTH, 19, 18, explorer);
        assertNextVertexIs(TileTransition.WEST, 18, 19, explorer);
        assertNextVertexIs(TileTransition.NORTH_WEST, 18, 18, explorer);
        assertFalse(explorer.hasNextEdge());
    }

    /**
     * Tests terrain construction cost is included in edge estimate behavior.
     */
    public void testTerrainConstructionCostIsIncludedInEdgeEstimate() {
        world.setTile(new IntPoint2D(10, 10), new TerrainTile(3));
        assertEquals(1000, world.getTerrain(3).getTrackConstructionCostPerMile().amount());
        assertEquals(600000, world.getTerrain(3).getIndustryBuildCost().amount());
        PositionOnTrack start = new PositionOnTrack(new IntPoint2D(10, 10), TileTransition.NORTH);

        EdgeCursor explorer = new EdgeCursor(new BuildTrackExplorer(world, player));
        explorer.setPosition(start.toInt());
        assertTrue(explorer.hasNextEdge());
        explorer.nextEdge();

        assertEquals(1_030_000, explorer.getEdgeCost());
    }

    /**
     * Test when we cannot build on some terrain types.
     */
    public void test2() {
        // Check the the Ocean type is where we think it is.
        int occeanTypeNumber = 7;
        Terrain ocean = world.getTerrain(occeanTypeNumber);
        assertEquals(TerrainCategory.OCEAN, ocean.getCategory());

        // Check that track cannot be built on ocean.
        for (TrackType trackType: world.getTrackTypes()) {
            assertFalse(trackType.canBuildOnThisTerrainType(ocean.getCategory()));
        }

        // Place some ocean.
        TerrainTile tile = new TerrainTile(occeanTypeNumber);
        world.setTile(new IntPoint2D(10, 9), tile);
        world.setTile(new IntPoint2D(11, 10), tile);

        PositionOnTrack start;

        // Test starting in the middle of the map.
        start = new PositionOnTrack(new IntPoint2D(10, 10), TileTransition.NORTH);

        EdgeCursor explorer = new EdgeCursor(new BuildTrackExplorer(world, player));
        explorer.setPosition(start.toInt());
        assertNextVertexIs(TileTransition.NORTH_EAST, 11, 9, explorer);
        // We miss out SW, S, and SE since we don't want to double back on ourselves.
        assertNextVertexIs(TileTransition.WEST, 9, 10, explorer);
        assertNextVertexIs(TileTransition.NORTH_WEST, 9, 9, explorer);
        assertFalse(explorer.hasNextEdge());
    }

    /**
     * Test for illegal track configurations.
     */
    public void test3() {
        // Build some track, from 10, 10 diagonally SE.
        int y = 10;
        int x = 10;

        for (int i = 0; i < 4; i++) {
            TileTransition tileTransition = TileTransition.SOUTH_EAST;
            buildTrack(x, y, tileTransition);
            x += tileTransition.deltaX;
            y += tileTransition.deltaY;
        }

        // If we enter 10, 10 from the south, the legal build directions currently
        // returned by the explorer are east, south-east, south, south-west, and west.
        PositionOnTrack start = new PositionOnTrack(new IntPoint2D(10, 10), TileTransition.SOUTH);
        EdgeCursor explorer = new EdgeCursor(new BuildTrackExplorer(world, player));
        explorer.setPosition(start.toInt());
        assertNextVertexIs(TileTransition.EAST, 11, 10, explorer);
        assertNextVertexIs(TileTransition.SOUTH_EAST, 11, 11, explorer);
        assertNextVertexIs(TileTransition.SOUTH, 10, 11, explorer);
        assertNextVertexIs(TileTransition.SOUTH_WEST, 9, 11, explorer);
        assertNextVertexIs(TileTransition.WEST, 9, 10, explorer);
        assertFalse(explorer.hasNextEdge());

        // If we enter 10, 11 from the north, the current edge ordering exposes
        // north, north-east, east, west, and north-west.
        start = new PositionOnTrack(new IntPoint2D(10, 11), TileTransition.NORTH);
        explorer.setPosition(start.toInt());
        assertNextVertexIs(TileTransition.NORTH, 10, 10, explorer);
        assertNextVertexIs(TileTransition.NORTH_EAST, 11, 10, explorer);
        assertNextVertexIs(TileTransition.EAST, 11, 11, explorer);
        assertNextVertexIs(TileTransition.WEST, 9, 11, explorer);
        assertNextVertexIs(TileTransition.NORTH_WEST, 9, 10, explorer);
        assertFalse(explorer.hasNextEdge());

        // If we enter 10, 12 from the north, the same legal-edge set is returned.
        start = new PositionOnTrack(new IntPoint2D(10, 12), TileTransition.NORTH);
        explorer.setPosition(start.toInt());
        assertNextVertexIs(TileTransition.NORTH, 10, 11, explorer);
        assertNextVertexIs(TileTransition.NORTH_EAST, 11, 11, explorer);
        assertNextVertexIs(TileTransition.EAST, 11, 12, explorer);
        assertNextVertexIs(TileTransition.WEST, 9, 12, explorer);
        assertNextVertexIs(TileTransition.NORTH_WEST, 9, 11, explorer);
        assertFalse(explorer.hasNextEdge());
    }

    /**
     * Tests that the explorer proposes adding connections to another player's
     * track, on the next tile and on the start tile, only if the rules allow
     * connecting to it.
     */
    public void testOtherPlayersTrackFollowsConnectRule() throws Exception {
        IntPoint2D start = new IntPoint2D(10, 10);
        IntPoint2D north = new IntPoint2D(10, 9);
        for (boolean canConnect : new boolean[]{false, true}) {
            // Another player's track on the next tile.
            createWorld(new Rules(canConnect, false));
            setOthersTrack(north, TileTransition.NORTH);
            assertEquals(canConnect, nextVertices(start).contains(
                    new PositionOnTrack(north, TileTransition.NORTH)));
            world.setTile(north, new TerrainTile(world.getTile(north).terrainTypeId()));

            // Another player's track on the start tile.
            setOthersTrack(start, TileTransition.SOUTH);
            assertEquals(canConnect, !nextVertices(start).isEmpty());
            world.setTile(start, new TerrainTile(world.getTile(start).terrainTypeId()));
        }
    }

    /**
     * Tests that following another player's existing connection is proposed even
     * when connecting to their track is not allowed, because it changes no track.
     */
    public void testFollowingOtherPlayersExistingTrackIsProposed() throws Exception {
        createWorld(new Rules(false, false));
        IntPoint2D start = new IntPoint2D(10, 10);
        IntPoint2D north = new IntPoint2D(10, 9);
        setOthersTrack(start, TileTransition.NORTH);
        setOthersTrack(north, TileTransition.SOUTH);

        assertTrue(nextVertices(start).contains(new PositionOnTrack(north, TileTransition.NORTH)));
    }

    /**
     * Places a track piece with one connection, owned by another player.
     */
    private void setOthersTrack(IntPoint2D location, TileTransition connection) {
        world.setTile(location, new TerrainTile(world.getTile(location).terrainTypeId(),
                TrackPiece.create(connection, world.getTrackType(0), 999)));
    }

    /**
     * Returns the positions the explorer proposes from a start tile, heading north.
     */
    private List<PositionOnTrack> nextVertices(IntPoint2D start) {
        EdgeCursor explorer = new EdgeCursor(new BuildTrackExplorer(world, player));
        explorer.setPosition(new PositionOnTrack(start, TileTransition.NORTH).toInt());
        List<PositionOnTrack> vertices = new ArrayList<>();
        while (explorer.hasNextEdge()) {
            explorer.nextEdge();
            vertices.add(new PositionOnTrack(explorer.getVertexConnectedByEdge()));
        }
        return vertices;
    }

    /**
     * Asserts next vertex is.
     * @param oneTileMoveVector the one tile move vector to use in the test.
     * @param x the x to use in the test.
     * @param y the y to use in the test.
     * @param explorer the explorer to use in the test.
     */
    private void assertNextVertexIs(TileTransition oneTileMoveVector, int x, int y, EdgeCursor explorer) {
        assertTrue(explorer.hasNextEdge());
        explorer.nextEdge();
        PositionOnTrack pos = new PositionOnTrack(explorer.getVertexConnectedByEdge());
        PositionOnTrack pos2 = new PositionOnTrack(new IntPoint2D(x, y), oneTileMoveVector);
        assertEquals(pos2, pos);
    }

    /**
     * Builds track.
     * @param x the x used by this test.
     * @param y the y used by this test.
     * @param direction the direction used by this test.
     */
    private void buildTrack(int x, int y, TileTransition direction) {
        TrackType trackType = world.getTrackType(0);
        ChangeTrackPieceCompositeMove move = TrackMoveGenerator.generateBuildTrackMove(new IntPoint2D(x, y), direction, trackType, trackType, world, WorldGenerator.TEST_PLAYER);
        Status status = move.applicable(world);
        assertTrue(status.isSuccess());
        move.apply(world);
    }

    /**
     * Tests that the estimate is zero at the target and consistent along every edge of the map.
     */
    public void testEstimateIsConsistent() {
        BuildTrackExplorer explorer = new BuildTrackExplorer(world, player);
        java.util.List<Integer> positions = new ArrayList<>();
        for (int x = 0; x < 20; x++) {
            for (int y = 0; y < 20; y++) {
                for (TileTransition direction : TileTransition.getTransitions()) {
                    positions.add(new PositionOnTrack(new IntPoint2D(x, y), direction).toInt());
                }
            }
        }
        int target = new PositionOnTrack(new IntPoint2D(15, 12), TileTransition.NORTH).toInt();
        assertTrue(EstimateAssertions.assertConsistent(explorer, positions, target) > 1000);
    }

    /**
     * Tests that an edge onto a tile without track is costed as new track even if the edge
     * before it followed existing track.
     */
    public void testNewTrackEdgeAfterExistingTrackEdgeIncludesBuildCosts() {
        TrackType trackType = world.getTrackType(0);
        ChangeTrackPieceCompositeMove move = TrackMoveGenerator.generateBuildTrackMove(new IntPoint2D(10, 10),
                TileTransition.EAST, trackType, trackType, world, player);
        assertTrue(move.applicable(world).isSuccess());
        move.apply(world);
        world.setTile(new IntPoint2D(9, 10), new TerrainTile(3));

        EdgeCursor explorer = new EdgeCursor(new BuildTrackExplorer(world, player));
        explorer.setPosition(new PositionOnTrack(new IntPoint2D(10, 10), TileTransition.NORTH).toInt());
        java.util.Map<Integer, Integer> costs = new java.util.HashMap<>();
        while (explorer.hasNextEdge()) {
            explorer.nextEdge();
            costs.put(explorer.getVertexConnectedByEdge(), explorer.getEdgeCost());
        }
        int east = new PositionOnTrack(new IntPoint2D(11, 10), TileTransition.EAST).toInt();
        int west = new PositionOnTrack(new IntPoint2D(9, 10), TileTransition.WEST).toInt();
        assertEquals(Integer.valueOf(1_000_000), costs.get(east));
        assertEquals(Integer.valueOf(1_030_000), costs.get(west));
    }

    /**
     * Tests that the edges of every position on a varied map stay the same: order, targets, and
     * costs. The fingerprint was recorded from the explorer before its cursor interface was
     * replaced.
     */
    public void testEdgeFingerprint() {
        TrackType trackType = world.getTrackType(0);
        IntPoint2D[] from = {new IntPoint2D(5, 5), new IntPoint2D(6, 5), new IntPoint2D(7, 5), new IntPoint2D(7, 6)};
        TileTransition[] directions = {TileTransition.EAST, TileTransition.EAST, TileTransition.SOUTH, TileTransition.SOUTH_EAST};
        for (int i = 0; i < from.length; i++) {
            ChangeTrackPieceCompositeMove move = TrackMoveGenerator.generateBuildTrackMove(from[i], directions[i],
                    trackType, trackType, world, player);
            assertTrue(move.applicable(world).isSuccess());
            move.apply(world);
        }
        world.setTile(new IntPoint2D(10, 9), new TerrainTile(7));
        world.setTile(new IntPoint2D(11, 10), new TerrainTile(7));
        world.setTile(new IntPoint2D(4, 4), new TerrainTile(3));
        world.setTile(new IntPoint2D(8, 8), new TerrainTile(3));

        java.util.List<Integer> positions = new ArrayList<>();
        for (int x = 0; x < 20; x++) {
            for (int y = 0; y < 20; y++) {
                for (TileTransition direction : TileTransition.getTransitions()) {
                    positions.add(new PositionOnTrack(new IntPoint2D(x, y), direction).toInt());
                }
            }
        }
        java.util.List<String> edges = EdgeRecorder.edges(new BuildTrackExplorer(world, player), positions);
        assertEquals("14644/839335070", EdgeRecorder.fingerprint(edges));
    }
}
