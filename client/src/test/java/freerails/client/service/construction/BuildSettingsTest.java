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

import freerails.model.MapFixtureFactory2;
import freerails.model.world.World;
import freerails.util.concurrent.DirectExecutor;
import org.junit.jupiter.api.Test;


import java.util.OptionalInt;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Tests {@link BuildSettings}.
 */
public class BuildSettingsTest {

    /** New settings build track with the world's default track types and no station type. */
    @Test
    public void startsBuildingTrack() {
        World world = MapFixtureFactory2.getCopy();

        BuildSettings settings = BuildSettings.forWorld(world);

        assertEquals(BuildMode.BUILD_TRACK, settings.mode());
        assertNotNull(settings.trackStrategy());
        assertEquals(OptionalInt.empty(), settings.stationType());
    }

    /** Listeners hear of changes only. */
    @Test
    public void notifiesChangesOnly() {
        BuildSettings settings = BuildSettings.forWorld(MapFixtureFactory2.getCopy());
        AtomicInteger changes = new AtomicInteger();
        settings.subscribe(changes::incrementAndGet, DirectExecutor.INSTANCE);

        settings.setMode(BuildMode.BUILD_TRACK);
        settings.setMode(BuildMode.REMOVE_TRACK);
        settings.setStationType(OptionalInt.of(3));
        settings.setStationType(OptionalInt.of(3));

        assertEquals(BuildMode.REMOVE_TRACK, settings.mode());
        assertEquals(OptionalInt.of(3), settings.stationType());
        assertEquals(2, changes.get());
    }
}
