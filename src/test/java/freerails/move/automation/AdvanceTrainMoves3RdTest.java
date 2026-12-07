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
package freerails.move.automation;

import freerails.client.service.construction.TrackBuilder;
import freerails.client.service.construction.StationBuilder;
import freerails.client.service.construction.BuildSettings;
import freerails.client.session.MoveExecutor;
import freerails.move.MoveStatus;
import freerails.client.session.SimpleMoveExecutor;
import freerails.model.MapFixtureFactory2;
import freerails.util.geometry.IntPoint2D;
import freerails.model.map.TilePosition;
import freerails.model.map.TileTransition;
import freerails.model.world.World;
import freerails.model.world.TerrainTile;
import freerails.model.routing.TrackRouting;
import junit.framework.TestCase;

/**
 * Unit test for AdvanceTrainMoves, tests path finding.
 */
public class AdvanceTrainMoves3RdTest extends TestCase {

    private final TileTransition[] line1 = {TileTransition.EAST, TileTransition.NORTH_EAST, TileTransition.EAST, TileTransition.NORTH_EAST, TileTransition.NORTH};
    private final TileTransition[] line2 = {TileTransition.WEST, TileTransition.WEST, TileTransition.SOUTH_WEST, TileTransition.SOUTH, TileTransition.SOUTH_EAST, TileTransition.EAST};
    private final TileTransition[] line3 = {TileTransition.NORTH_WEST, TileTransition.NORTH_WEST, TileTransition.NORTH, TileTransition.NORTH, TileTransition.NORTH_EAST};
    private World world;

    /**
     * Initializes the fixture before each test.
     * @throws Exception if the set up operation fails.
     */
    @Override
    protected void setUp() throws Exception {
        super.setUp();
        world = MapFixtureFactory2.getCopy();
        MoveExecutor moveExecutor = new SimpleMoveExecutor(world, world.getPlayer(0));
        BuildSettings settings = BuildSettings.forWorld(world);
        TrackBuilder trackBuilder = new TrackBuilder(moveExecutor, settings);
        StationBuilder stationBuilder = new StationBuilder(moveExecutor);

        // Build track.
        stationBuilder.setStationType(stationBuilder.getTrackTypeID("terminal"));

        IntPoint2D stationA = new IntPoint2D(10, 10);
        MoveStatus status = trackBuilder.buildTrack(stationA, line1);
        assertTrue(status.isSuccess());
        status = trackBuilder.buildTrack(stationA, line2);
        assertTrue(status.isSuccess());
        status = trackBuilder.buildTrack(stationA, line3);
        assertTrue(status.isSuccess());
    }

    /**
     * Tests finding path behavior.
     */
    public void testFindingPath() {
        findPath2Target(new IntPoint2D(14, 7), line1);
        findPath2Target(new IntPoint2D(9, 13), line2);
        findPath2Target(new IntPoint2D(9, 13), line2);
    }

    /**
     * Finds path2 target.
     * @param target1 the target1 to use in the test.
     * @param expectedPath the expected path to use in the test.
     */
    private void findPath2Target(IntPoint2D target1, TileTransition[] expectedPath) {
        TerrainTile tile = world.getTile(target1);
        assertTrue(tile.hasTrack());
        TilePosition tilePosition = new TilePosition(new IntPoint2D(10, 10), TileTransition.EAST.getOpposite());
        for (int i = 0; i < expectedPath.length; i++) {
            TileTransition expected = expectedPath[i];
            TileTransition actual = TrackRouting.findNextStep(world, tilePosition, target1);
            assertEquals(String.valueOf(i), expected, actual);
            tilePosition.move(expected);
        }
    }

}
