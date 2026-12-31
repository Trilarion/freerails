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

import freerails.move.MoveStatus;
import freerails.model.MapFixtureFactory2;
import freerails.util.geometry.IntPoint2D;
import freerails.model.map.TilePosition;
import freerails.model.map.TileTransition;
import freerails.model.world.World;
import freerails.model.world.TerrainTile;
import freerails.model.routing.TrackRouting;
import freerails.move.TestConstruction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit test for AdvanceTrainMoves, tests path finding.
 */
public class AdvanceTrainMoves3RdTest {

    private final TileTransition[] line1 = {TileTransition.EAST, TileTransition.NORTH_EAST, TileTransition.EAST, TileTransition.NORTH_EAST, TileTransition.NORTH};
    private final TileTransition[] line2 = {TileTransition.WEST, TileTransition.WEST, TileTransition.SOUTH_WEST, TileTransition.SOUTH, TileTransition.SOUTH_EAST, TileTransition.EAST};
    private final TileTransition[] line3 = {TileTransition.NORTH_WEST, TileTransition.NORTH_WEST, TileTransition.NORTH, TileTransition.NORTH, TileTransition.NORTH_EAST};
    private World world;

    /**
     * Initializes the fixture before each test.
     * @throws Exception if the set up operation fails.
     */
    @BeforeEach
    protected void setUp() throws Exception {

        world = MapFixtureFactory2.getCopy();

        // Build track.

        IntPoint2D stationA = new IntPoint2D(10, 10);
        MoveStatus status = TestConstruction.buildTrack(world, world.getPlayer(0), stationA, line1);
        assertTrue(status.isSuccess());
        status = TestConstruction.buildTrack(world, world.getPlayer(0), stationA, line2);
        assertTrue(status.isSuccess());
        status = TestConstruction.buildTrack(world, world.getPlayer(0), stationA, line3);
        assertTrue(status.isSuccess());
    }

    /**
     * Tests finding path behavior.
     */
    @Test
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
            assertEquals(expected, actual, String.valueOf(i));
            tilePosition.move(expected);
        }
    }

}
