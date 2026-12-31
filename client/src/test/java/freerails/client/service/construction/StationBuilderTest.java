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
package freerails.client.service.construction;

import freerails.client.session.MoveExecutor;
import freerails.move.MoveStatus;
import freerails.model.MapFixtureFactory2;
import freerails.client.session.SimpleMoveExecutor;
import freerails.util.geometry.IntPoint2D;
import freerails.model.map.TileTransition;
import freerails.model.world.World;
import freerails.move.TestConstruction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A Junit test.
 */
public class StationBuilderTest {

    private World world;
    private TrackBuilder trackBuilder;
    private StationBuilder stationBuilder;

    /**
     * Initializes the fixture before each test.
     * @throws Exception if the set up operation fails.
     */
    @BeforeEach
    protected void setUp() throws Exception {

        world = MapFixtureFactory2.getCopy();
        MoveExecutor moveExecutor = new SimpleMoveExecutor(world, world.getPlayer(0));
        BuildSettings settings = BuildSettings.forWorld(world);
        trackBuilder = new TrackBuilder(moveExecutor, settings);
        stationBuilder = new StationBuilder(moveExecutor, settings, message -> { });
    }

    /**
     * Tests build station behavior.
     */
    @Test
    public void testBuildStation() {
        stationBuilder.chooseStationType(TestConstruction.trackTypeId(world, "terminal"));
        TileTransition[] track = {TileTransition.EAST, TileTransition.EAST, TileTransition.EAST};

        MoveStatus status = trackBuilder.buildTrack(new IntPoint2D(10, 10), track);
        assertTrue(status.isSuccess());
        assertTrue(stationBuilder.tryBuildingStation(new IntPoint2D(10, 10)).isSuccess());
        assertTrue(stationBuilder.tryBuildingStation(new IntPoint2D(13, 10)).isSuccess());

        status = stationBuilder.buildStation(new IntPoint2D(10, 10));
        assertTrue(status.isSuccess());

        assertFalse(stationBuilder.tryBuildingStation(new IntPoint2D(13, 10)).isSuccess());
    }

    /**
     * Tests that a station on one of the same type, on a tile without track, or off
     * the map is refused with a reason instead of an exception.
     */
    @Test
    public void testImpossibleStationsAreRefused() {
        stationBuilder.chooseStationType(TestConstruction.trackTypeId(world, "terminal"));
        assertTrue(trackBuilder.buildTrack(new IntPoint2D(10, 10), TileTransition.EAST).isSuccess());
        assertTrue(stationBuilder.buildStation(new IntPoint2D(10, 10)).isSuccess());

        assertEquals("A station can only be upgraded to a larger one.",
                stationBuilder.buildStation(new IntPoint2D(10, 10)).getMessage());
        assertEquals("A station must be placed on existing connected track.",
                stationBuilder.buildStation(new IntPoint2D(3, 3)).getMessage());
        assertEquals("A station must be built on the map.",
                stationBuilder.buildStation(new IntPoint2D(-1, 0)).getMessage());
    }

}
