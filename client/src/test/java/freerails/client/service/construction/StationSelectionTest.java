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

import freerails.client.session.GameSession;
import freerails.client.session.TestGameSessions;
import freerails.model.MapFixtureFactory2;
import freerails.model.track.TrackType;
import freerails.model.world.World;
import freerails.move.MoveStatus;
import freerails.util.geometry.IntPoint2D;
import freerails.util.TestUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests toolkit-independent station selection and placement state. */
public class StationSelectionTest {

    private StationBuilder stationBuilder;
    private World world;

    /** Creates the build model with the standard world fixture. */
    @BeforeEach
    protected void setUp() {
        world = MapFixtureFactory2.getCopy();
        GameSession gameSession = TestGameSessions.create(world, world.getPlayer(0));
        stationBuilder = new StationBuilder(gameSession, BuildSettings.forWorld(world), message -> {
        });
    }

    /** Requires a valid station type before enabling placement. */
    @Test
    public void testSelectingAStationType() {
        assertFalse(stationBuilder.isStationTypeSelected());

        int stationTypeId = getStationTypeId();
        stationBuilder.chooseStationType(stationTypeId);
        assertTrue(stationBuilder.isStationTypeSelected());
    }

    /** Rejects a track type that is not a station. */
    @Test
    public void testRejectsUnknownStationType() {
        IllegalArgumentException exception = TestUtils.assertThrows(IllegalArgumentException.class,
                () -> stationBuilder.chooseStationType(-1));
        assertEquals("Unknown station track type: -1", exception.getMessage());
    }

    /** Reports a failed build when no station type has been selected. */
    @Test
    public void testBuildRequiresSelectedStationType() {
        MoveStatus status = stationBuilder.buildStation(new IntPoint2D(0, 0));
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
