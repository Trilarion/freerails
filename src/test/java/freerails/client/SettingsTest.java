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

package freerails.client;

import junit.framework.TestCase;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * Tests saving and loading {@link Settings}.
 */
public class SettingsTest extends TestCase {

    /** Restores the default settings so other tests are not affected. */
    @Override
    protected void tearDown() {
        Settings.reset();
    }

    /**
     * Tests that saved settings are loaded back unchanged.
     *
     * @throws Exception if the temporary file cannot be used
     */
    public void testSaveAndLoadRoundTrip() throws Exception {
        File file = File.createTempFile("settings", ".options");
        file.deleteOnExit();
        Settings.name = "Player";
        Settings.fullScreen = true;
        Settings.soundtrackMute = true;
        Settings.ip = "example.org";
        Settings.port = 1234;
        Settings.save(file);

        Settings.reset();
        Settings.load(file);

        assertEquals("Player", Settings.name);
        assertTrue(Settings.fullScreen);
        assertTrue(Settings.soundtrackMute);
        assertEquals("example.org", Settings.ip);
        assertEquals(1234, Settings.port);
    }

    /**
     * Tests that a settings file written by older versions loads, and that settings missing from
     * it keep their current values.
     *
     * @throws Exception if the temporary file cannot be used
     */
    public void testLoadsOlderSettingsFile() throws Exception {
        File file = File.createTempFile("settings", ".options");
        file.deleteOnExit();
        Files.writeString(file.toPath(),
                "{\n  \"NAME\": \"Old\",\n  \"MAINWINDOW_FULLSCREEN\": true,\n  \"IP\": null,\n  \"PORT\": 4000\n}",
                StandardCharsets.UTF_8);
        Settings.ip = "kept.example.org";

        Settings.load(file);

        assertEquals("Old", Settings.name);
        assertTrue(Settings.fullScreen);
        assertFalse(Settings.soundtrackMute);
        assertEquals("kept.example.org", Settings.ip);
        assertEquals(4000, Settings.port);
    }
}
