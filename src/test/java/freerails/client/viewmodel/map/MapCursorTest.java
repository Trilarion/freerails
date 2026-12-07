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

package freerails.client.viewmodel.map;

import freerails.util.concurrent.DirectExecutor;
import freerails.util.geometry.IntPoint2D;
import org.junit.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

/**
 * Tests {@link MapCursor}.
 */
public class MapCursorTest {

    /** The cursor starts at the map origin without a message. */
    @Test
    public void startsAtTheOrigin() {
        MapCursor cursor = new MapCursor();

        assertEquals(IntPoint2D.ZERO, cursor.position());
        assertNull(cursor.message());
    }

    /** Listeners hear of changes only, and an empty message counts as none. */
    @Test
    public void notifiesChangesOnly() {
        MapCursor cursor = new MapCursor();
        AtomicInteger changes = new AtomicInteger();
        cursor.subscribe(changes::incrementAndGet, DirectExecutor.INSTANCE);

        cursor.setPosition(new IntPoint2D(3, 4));
        cursor.setPosition(new IntPoint2D(3, 4));
        cursor.setMessage("Path not found.");
        cursor.setMessage("Path not found.");
        cursor.setMessage("");

        assertEquals(new IntPoint2D(3, 4), cursor.position());
        assertNull(cursor.message());
        assertEquals(3, changes.get());
    }
}
