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
import freerails.model.track.TrackType;
import freerails.model.world.World;
import freerails.util.geometry.IntPoint2D;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests {@link ConstructionService}.
 */
public class ConstructionServiceTest {

    /** Tests that building with the cursor reports the track as built, as the sounds need. */
    @Test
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

    /**
     * Tests that the station preview shows the station type's radius and whether a station can
     * be built at the cursor, and that building one is reported.
     */
    @Test
    public void testStationPreview() {
        World world = MapFixtureFactory2.getCopy();
        ConstructionService construction = ConstructionService.create(
                TestGameSessions.create(world, world.getPlayer(0)), Runnable::run, message -> { }, change -> { });
        IntPoint2D track = new IntPoint2D(5, 5);
        construction.selectMode(BuildMode.BUILD_TRACK, null).join();
        assertTrue(construction.moveCursorBuilding(track, TileTransition.EAST).join().orElseThrow().isSuccess());
        assertNull(construction.stationPreview(track));

        TrackType station = TrackType.stationTypes(world.getTrackTypes()).getFirst();
        construction.selectMode(BuildMode.BUILD_STATION, station.getId()).join();

        StationPreview onTrack = construction.stationPreview(track);
        assertEquals(station.getStationRadius(), onTrack.radius());
        assertTrue(onTrack.buildable());
        assertFalse(construction.stationPreview(new IntPoint2D(20, 20)).buildable());

        assertTrue(construction.finishDrag(track, track).join().stationBuilt());
        assertFalse(construction.finishDrag(track, new IntPoint2D(20, 20)).join().stationBuilt());
    }
}
