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

package freerails.client.render.map;

import freerails.client.service.construction.BuildMode;
import freerails.model.track.TrackPiece;
import freerails.util.geometry.IntPoint2D;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests {@link MapOverlay}: the train time between ticks and the copy of the planned track.
 */
public class MapOverlayTest {

    private static final double DELTA = 1e-9;

    /** A paused game draws the trains at the clock's ticks. */
    @Test
    public void pausedGameAddsNothing() {
        assertEquals(42.0, MapOverlay.interpolatedTime(42, 0, 1_000, 1_900), DELTA);
    }

    /** The elapsed seconds are multiplied by the ticks per second. */
    @Test
    public void addsTheElapsedPartOfATick() {
        // 10 ticks per second: 50 ms are half a tick.
        assertEquals(42.5, MapOverlay.interpolatedTime(42, 10, 1_000, 1_050), DELTA);
        // 1 tick per second: 250 ms are a quarter of a tick.
        assertEquals(42.25, MapOverlay.interpolatedTime(42, 1, 1_000, 1_250), DELTA);
    }

    /** Trains never run more than one tick ahead, nor behind the clock. */
    @Test
    public void staysWithinOneTick() {
        assertEquals(43.0, MapOverlay.interpolatedTime(42, 10, 1_000, 5_000), DELTA);
        assertEquals(42.0, MapOverlay.interpolatedTime(42, 10, 1_000, 900), DELTA);
    }

    /** The planned track is copied, keeps removed pieces as null, and cannot be changed. */
    @Test
    public void copiesThePlannedTrack() {
        Map<IntPoint2D, TrackPiece> planned = new HashMap<>();
        IntPoint2D removed = new IntPoint2D(1, 2);
        planned.put(removed, null);

        MapOverlay overlay = new MapOverlay(IntPoint2D.ZERO, null, BuildMode.REMOVE_TRACK, planned, null, null,
                true, true, null, null, 0);
        planned.clear();

        assertTrue(overlay.proposedTrack().containsKey(removed));
        assertNull(overlay.proposedTrack().get(removed));
        assertThrows(UnsupportedOperationException.class, () -> overlay.proposedTrack().clear());
    }
}
