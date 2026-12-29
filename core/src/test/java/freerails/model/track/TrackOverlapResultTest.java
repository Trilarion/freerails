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

package freerails.model.track;

import freerails.util.TestUtils;
import junit.framework.TestCase;

/**
 * Tests track overlap result behavior.
 */
public class TrackOverlapResultTest extends TestCase {

    /**
     * Tests success has no message behavior.
     */
    public void testSuccessHasNoMessage() {
        TrackOverlapResult result = TrackOverlapResult.success();

        assertTrue(result.isSuccess());
        assertNull(result.message());
    }

    /**
     * Tests failure retains explanation behavior.
     */
    public void testFailureRetainsExplanation() {
        TrackOverlapResult result = TrackOverlapResult.failure("Too close to Station A");

        assertFalse(result.isSuccess());
        assertEquals("Too close to Station A", result.message());
    }

    /**
     * Tests rejects inconsistent results behavior.
     */
    public void testRejectsInconsistentResults() {
        TestUtils.assertThrows(IllegalArgumentException.class,
                () -> new TrackOverlapResult(true, "unexpected message"));
        TestUtils.assertThrows(NullPointerException.class, () -> TrackOverlapResult.failure(null));
    }
}
