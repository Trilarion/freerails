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
package freerails.model.routing;

import freerails.util.graph.PathFinderStatus;
import freerails.util.graph.PathNotFoundException;
import freerails.model.MapFixtureFactory2;
import freerails.util.geometry.IntPoint2D;
import freerails.model.map.TileTransition;
import freerails.model.world.World;
import freerails.move.TestConstruction;
import freerails.util.TestUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Tests path on track finder behavior.
 */
public class PathOnTrackFinderTest {

    private World world;
    private PathOnTrackFinder pathFinder;

    /**
     * Initializes the fixture before each test.
     * @throws Exception if the set up operation fails.
     */
    @BeforeEach
    protected void setUp() throws Exception {
        world = MapFixtureFactory2.getCopy();
        pathFinder = new PathOnTrackFinder(world);
    }

    /**
     * Tests path as vectors1 behavior.
     */
    @Test
    public void testPathAsVectors1() {
        TileTransition[] path = {TileTransition.EAST, TileTransition.EAST, TileTransition.SOUTH_EAST};
        IntPoint2D start = new IntPoint2D(5, 5);
        IntPoint2D end = TileTransition.move(start, path);
        TestConstruction.buildTrack(world, world.getPlayer(0), start, path);
        try {
            pathFinder.setupSearch(start, end);
            pathFinder.search(-1);
            assertEquals(PathFinderStatus.PATH_FOUND, pathFinder.getStatus());
            TileTransition[] pathFound = pathFinder.pathAsVectors();
            assertArrayEquals(path, pathFound);
        } catch (PathNotFoundException e) {
            fail();
        }
    }

    /**
     * Tests path as vectors2 behavior.
     */
    @Test
    public void testPathAsVectors2() {
        TileTransition[] path = {TileTransition.EAST, TileTransition.EAST, TileTransition.SOUTH_EAST, TileTransition.EAST, TileTransition.EAST, TileTransition.NORTH_EAST};
        IntPoint2D start = new IntPoint2D(5, 5);
        IntPoint2D end = TileTransition.move(start, path);
        TestConstruction.buildTrack(world, world.getPlayer(0), start, path);
        try {
            pathFinder.setupSearch(start, end);
            pathFinder.search(-1);
            assertEquals(PathFinderStatus.PATH_FOUND, pathFinder.getStatus());
            TileTransition[] pathFound = pathFinder.pathAsVectors();
            assertArrayEquals(path, pathFound);
        } catch (PathNotFoundException e) {
            fail();
        }
    }

    /**
     * Tests setup search behavior.
     */
    @Test
    public void testSetupSearch() {
        TileTransition[] path = {TileTransition.EAST, TileTransition.EAST, TileTransition.SOUTH_EAST};
        IntPoint2D start = new IntPoint2D(5, 5);
        IntPoint2D end = TileTransition.move(start, path);
        TestConstruction.buildTrack(world, world.getPlayer(0), start, path);
        try {
            pathFinder.setupSearch(start, end);
        } catch (PathNotFoundException e) {
            fail("Track at both of the points so no exception should be thrown");
        }
        // Without track at one of the points there is nothing to search.
        TestUtils.assertThrows(PathNotFoundException.class,
                () -> pathFinder.setupSearch(start, new IntPoint2D(10, 10)));
        TestUtils.assertThrows(PathNotFoundException.class,
                () -> pathFinder.setupSearch(new IntPoint2D(10, 10), end));
    }
}
