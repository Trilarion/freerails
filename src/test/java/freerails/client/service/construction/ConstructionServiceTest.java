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

import freerails.client.session.TestGameSessions;
import freerails.model.MapFixtureFactory2;
import freerails.model.map.TileTransition;
import freerails.model.world.World;
import freerails.util.geometry.IntPoint2D;
import junit.framework.TestCase;

import java.util.ArrayList;
import java.util.List;

/**
 * Tests {@link ConstructionService}.
 */
public class ConstructionServiceTest extends TestCase {

    /** Tests that building with the cursor reports the track as built, as the sounds need. */
    public void testMovingTheCursorReportsBuiltTrack() {
        World world = MapFixtureFactory2.getCopy();
        List<TrackChange> changes = new ArrayList<>();
        ConstructionService construction = ConstructionService.create(
                TestGameSessions.create(world, world.getPlayer(0)), Runnable::run, message -> { }, changes::add);
        construction.selectMode(BuildMode.BUILD_TRACK, null).join();

        assertTrue(construction.moveCursorBuilding(new IntPoint2D(5, 5), TileTransition.EAST)
                .join().orElseThrow().isSuccess());

        assertEquals(List.of(TrackChange.BUILT), changes);
    }
}
