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

package freerails.model.routing;

import freerails.io.scenario.ScenarioJson;
import freerails.util.TestUtils;
import freerails.model.player.Player;
import freerails.model.terrain.Terrain;
import freerails.model.track.TrackType;
import freerails.move.generator.TrackMoves;
import freerails.move.CompositeMove;
import freerails.move.MoveStatus;
import freerails.util.geometry.IntPoint2D;
import freerails.model.game.Rules;
import freerails.model.map.TileTransition;
import freerails.model.track.NoTrackException;
import freerails.model.map.TilePosition;
import freerails.model.world.World;
import freerails.model.WorldGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


import java.util.HashSet;
import java.util.SortedSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Test for FlatTrackExplorer.
 */
public class FlatTrackExplorerTest {

    private final Player testPlayer = WorldGenerator.TEST_PLAYER;
    private World world;

    /**
     * Initializes the fixture before each test.
     * @throws Exception if the set up operation fails.
     */
    @BeforeEach
    protected void setUp() throws Exception {

        // load terrain types
        SortedSet<Terrain> terrainTypes = TestUtils.loadResource("/freerails/data/scenario/terrain_types.json",
                in -> ScenarioJson.loadSet(in, Terrain.class));

        // load rules
        Rules rules = TestUtils.loadResource("/rules.without_restrictions.json",
                in -> ScenarioJson.load(in, Rules.class));

        // generate track types
        SortedSet<TrackType> trackTypes = WorldGenerator.testTrackTypes();

        world = new World.Builder().setMapSize(new IntPoint2D(20, 20)).setTerrainTypes(terrainTypes).setTrackTypes(trackTypes).setRules(rules).build();
        world.addPlayer(testPlayer);

        TrackType trackType = world.getTrackType(0);

        TileTransition[] vectors = {TileTransition.WEST, TileTransition.EAST, TileTransition.NORTH_EAST};
        IntPoint2D p = new IntPoint2D(10, 10);
        IntPoint2D[] points = {p, p, p};

        for (int i = 0; i < points.length; i++) {
            CompositeMove move = TrackMoves
                    .buildTrack(points[i], vectors[i], trackType, trackType, world, WorldGenerator.TEST_PLAYER);
            MoveStatus status = move.applicable(world);
            assertTrue(status.isSuccess());
            move.apply(world);
        }
    }

    /**
     * Tests that the first step goes 45 degrees clockwise from the way back, or the next
     * connection clockwise from there.
     */
    @Test
    public void testFirstStep() {
        TilePosition p = new TilePosition(new IntPoint2D(10, 10), TileTransition.SOUTH_WEST);
        assertEquals(TileTransition.EAST, FlatTrackExplorer.firstStep(world, p).getComingFrom());
    }

    /**
     * Tests the edges and their order at a junction.
     */
    @Test
    public void testEdgesInClockwiseOrder() {
        EdgeCursor edges = new EdgeCursor(new FlatTrackExplorer(world));
        TilePosition p = new TilePosition(new IntPoint2D(10, 10), TileTransition.SOUTH_WEST);
        edges.setPosition(p.toInt());

        // There should be 3 branches.
        assertTrue(edges.hasNextEdge());
        edges.nextEdge();
        p.setValuesFromInt(edges.getVertexConnectedByEdge());
        assertEquals(TileTransition.EAST, p.getComingFrom());

        assertTrue(edges.hasNextEdge());
        edges.nextEdge();
        p.setValuesFromInt(edges.getVertexConnectedByEdge());
        assertEquals(TileTransition.WEST, p.getComingFrom());

        assertTrue(edges.hasNextEdge());
        edges.nextEdge();
        p.setValuesFromInt(edges.getVertexConnectedByEdge());
        assertEquals(TileTransition.NORTH_EAST, p.getComingFrom());
        assertFalse(edges.hasNextEdge());
    }

    /**
     * Tests moving along the track and back.
     */
    @Test
    public void testMoveAlongTrack() {
        TilePosition start = new TilePosition(new IntPoint2D(10, 10), TileTransition.EAST);

        TilePosition next = FlatTrackExplorer.firstStep(world, start);
        assertEquals(TileTransition.NORTH_EAST, next.getComingFrom());
        assertEquals(new IntPoint2D(11, 9), next.getLocation());

        // At the end of the track the only edge leads back.
        EdgeCursor edges = new EdgeCursor(new FlatTrackExplorer(world));
        edges.setPosition(next.toInt());
        assertTrue(edges.hasNextEdge());
        edges.nextEdge();
        TilePosition back = new TilePosition(edges.getVertexConnectedByEdge());
        assertEquals(TileTransition.SOUTH_WEST, back.getComingFrom());
        assertEquals(new IntPoint2D(10, 10), back.getLocation());
        assertFalse(edges.hasNextEdge());
    }

    /**
     * Tests that a position on track has edges and one without track has none.
     */
    @Test
    public void testEdgesWithAndWithoutTrack() {
        EdgeCursor edges = new EdgeCursor(new FlatTrackExplorer(world));
        edges.setPosition(new TilePosition(new IntPoint2D(10, 10), TileTransition.EAST).toInt());
        assertTrue(edges.hasNextEdge());
        edges.setPosition(new TilePosition(new IntPoint2D(4, 7), TileTransition.EAST).toInt());
        assertFalse(edges.hasNextEdge());
    }

    /**
     * Tests that the first step from a position without track is refused.
     */
    @Test
    public void testNoTrack() {
        try {
            FlatTrackExplorer.firstStep(world, new TilePosition(new IntPoint2D(4, 7), TileTransition.EAST));
            fail("Expected an Exception");
        } catch (NoTrackException e) {
            // ignore
        }
    }

    /**
     * Tests get possible positions behavior.
     */
    @Test
    public void testGetPossiblePositions() {
        TilePosition[] positions = FlatTrackExplorer.getPossiblePositions(world, new IntPoint2D(10, 10));
        assertNotNull(positions);
        assertEquals(3, positions.length);

        HashSet<TileTransition> directions = new HashSet<>();
        directions.add(TileTransition.WEST);
        directions.add(TileTransition.EAST);
        directions.add(TileTransition.SOUTH_WEST);

        HashSet<TileTransition> directions2 = new HashSet<>();

        for (TilePosition position : positions) {
            directions2.add(position.getComingFrom());
        }

        assertEquals(directions, directions2);
    }

    /**
     * Tests that the estimate is zero at the target and consistent along every edge of the track.
     * @throws NoTrackException if there is no track at the start
     */
    @Test
    public void testEstimateIsConsistent() throws NoTrackException {
        java.util.List<Integer> positions = new java.util.ArrayList<>();
        for (IntPoint2D tile : new IntPoint2D[]{new IntPoint2D(9, 10), new IntPoint2D(10, 10),
                new IntPoint2D(11, 10), new IntPoint2D(11, 9)}) {
            for (TilePosition position : FlatTrackExplorer.getPossiblePositions(world, tile)) {
                positions.add(position.toInt());
            }
        }
        FlatTrackExplorer explorer = new FlatTrackExplorer(world);
        int target = positions.getLast();
        assertTrue(EstimateAssertions.assertConsistent(explorer, positions, target) > 0);
    }

    /**
     * Tests that the edges of every position on the track stay the same: order, targets, and
     * costs. The fingerprint was recorded from the explorer before its cursor interface was
     * replaced.
     * @throws NoTrackException if there is no track at a position
     */
    @Test
    public void testEdgeFingerprint() throws NoTrackException {
        java.util.List<Integer> positions = new java.util.ArrayList<>();
        for (int x = 0; x < 20; x++) {
            for (int y = 0; y < 20; y++) {
                if (world.getTile(new IntPoint2D(x, y)).hasTrack()) {
                    for (TilePosition position : FlatTrackExplorer.getPossiblePositions(world, new IntPoint2D(x, y))) {
                        positions.add(position.toInt());
                    }
                }
            }
        }
        FlatTrackExplorer explorer = new FlatTrackExplorer(world);
        java.util.List<String> edges = EdgeRecorder.edges(explorer, positions);
        assertEquals("12/1308197814", EdgeRecorder.fingerprint(edges));
    }
}
