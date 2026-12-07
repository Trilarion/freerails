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

import freerails.client.session.GameSessionImpl;
import freerails.client.session.TestGameSessions;
import freerails.model.MapFixtureFactory2;
import freerails.model.track.TrackType;
import freerails.model.world.World;
import freerails.move.MoveStatus;
import freerails.util.geometry.IntPoint2D;
import freerails.util.TestUtils;
import junit.framework.TestCase;

/** Tests toolkit-independent station selection and placement state. */
public class StationPlacementTest extends TestCase {

    private StationPlacement stationPlacement;
    private World world;

    /** Creates the build model with the standard world fixture. */
    @Override
    protected void setUp() {
        world = MapFixtureFactory2.getCopy();
        GameSessionImpl gameSession = TestGameSessions.create(world, world.getPlayer(0));
        stationPlacement = new StationPlacement(new StationBuilder(gameSession), gameSession,
                BuildSettings.forWorld(world), message -> {
                });
    }

    /** Requires a valid station type before enabling placement. */
    public void testSelectingAndCancellingStationType() {
        assertFalse(stationPlacement.isStationTypeSelected());

        int stationTypeId = getStationTypeId();
        stationPlacement.chooseStationType(stationTypeId);
        assertTrue(stationPlacement.isStationTypeSelected());

        stationPlacement.cancelStationPlacement();
        assertFalse(stationPlacement.isStationTypeSelected());
    }

    /** Rejects a track type that is not a station. */
    public void testRejectsUnknownStationType() {
        IllegalArgumentException exception = TestUtils.assertThrows(IllegalArgumentException.class,
                () -> stationPlacement.chooseStationType(-1));
        assertEquals("Unknown station track type: -1", exception.getMessage());
    }

    /** Reports a failed build when no station type has been selected. */
    public void testBuildRequiresSelectedStationType() {
        MoveStatus status = stationPlacement.buildStationAt(new IntPoint2D(0, 0));
        assertFalse(status.isSuccess());
        assertEquals("Select a station type before building a station.", status.getMessage());
    }

    /** Returns the first station track-type identifier in the fixture. */
    private int getStationTypeId() {
        for (TrackType trackType : world.getTrackTypes()) {
            if (trackType.isStation()) {
                return trackType.getId();
            }
        }
        throw new AssertionError("Fixture has no station track type.");
    }

}
