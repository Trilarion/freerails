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

package freerails.client.view.game;

import freerails.io.scenario.ClasspathScenarioSource;
import freerails.model.track.TrackType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Tests that our own icons can be read.
 */
public class IconsTest {

    /**
     * Tests that each of our own icons has path data.
     */
    @Test
    public void testOwnIconsHavePathData() {
        for (String name : new String[] {"build_track", "upgrade_track", "build_station", "no_bridges",
                "no_tunnels"}) {
            assertTrue(Icons.pathData(name).startsWith("M"), name);
        }
    }

    /**
     * Tests that every track type of every scenario has an icon, named after the type with
     * underscores for the spaces.
     * @throws Exception if a scenario cannot be read.
     */
    @Test
    public void testEveryTrackTypeHasAnIcon() throws Exception {
        ClasspathScenarioSource scenarios = new ClasspathScenarioSource();
        for (String scenario : scenarios.names()) {
            for (TrackType trackType : scenarios.load(scenario).trackTypes()) {
                String name = trackType.getName().replace(' ', '_');
                assertTrue(Icons.pathData(name).startsWith("M"), scenario + ": " + name);
            }
        }
    }

    /**
     * Tests that a missing icon is reported by its name.
     */
    @Test
    public void testMissingIconIsReported() {
        try {
            Icons.pathData("no_such_icon");
            fail("The icon does not exist.");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("no_such_icon"));
        }
    }
}
