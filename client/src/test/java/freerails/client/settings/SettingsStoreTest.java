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

package freerails.client.settings;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Tests loading and saving {@link ClientSettings} with {@link SettingsStore}.
 */
public class SettingsStoreTest {

    /** Holds the settings files of a test. */
    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    /** Saved settings load back unchanged. */
    @Test
    public void savedSettingsLoadBackUnchanged() {
        Path file = folder.getRoot().toPath().resolve("sub").resolve("settings.options");
        ClientSettings settings = new ClientSettings("Player", true, true, "example.org", 1234, true, MapStyle.VINTAGE,
                Language.GERMAN);

        SettingsStore.save(file, settings);

        assertEquals(settings, SettingsStore.load(file));
    }

    /** A missing file gives the defaults. */
    @Test
    public void missingFileGivesDefaults() {
        Path file = folder.getRoot().toPath().resolve("missing.options");

        assertEquals(ClientSettings.defaults(), SettingsStore.load(file));
    }

    /** The file is written with the keys that older versions use. */
    @Test
    public void savesTheOldKeys() throws Exception {
        Path file = folder.getRoot().toPath().resolve("settings.options");

        SettingsStore.save(file, new ClientSettings("Player", false, false, "example.org", 1234, false,
                MapStyle.NATURAL, Language.SYSTEM));

        String json = Files.readString(file, StandardCharsets.UTF_8);
        for (String key : new String[]{"NAME", "MAINWINDOW_FULLSCREEN", "PLAY_SOUNDS", "IP", "PORT", "MAP_STYLE",
                "LANGUAGE"}) {
            assertTrue(key, json.contains('"' + key + '"'));
        }
    }

    /**
     * A file written by an older version loads, and settings that it lacks or sets to null
     * keep their defaults.
     */
    @Test
    public void loadsAnOlderSettingsFile() throws Exception {
        Path file = folder.getRoot().toPath().resolve("settings.options");
        Files.writeString(file,
                "{\n  \"NAME\": \"Old\",\n  \"MAINWINDOW_FULLSCREEN\": true,\n  \"IP\": null,\n  \"PORT\": 4000\n}",
                StandardCharsets.UTF_8);

        ClientSettings settings = SettingsStore.load(file);

        assertEquals("Old", settings.playerName());
        assertTrue(settings.fullScreen());
        assertFalse(settings.playSounds());
        assertEquals(ClientSettings.defaults().serverHost(), settings.serverHost());
        assertEquals(4000, settings.serverPort());
        assertFalse(settings.joinsOtherServer());
        assertEquals(MapStyle.NATURAL, settings.mapStyle());
        assertEquals(Language.SYSTEM, settings.language());
    }

    /** A map style that this version does not know gives the natural one instead of an error. */
    @Test
    public void loadsAnUnknownMapStyle() throws Exception {
        Path file = folder.getRoot().toPath().resolve("settings.options");
        Files.writeString(file, "{\"NAME\": \"New\", \"MAP_STYLE\": \"CUBIST\"}", StandardCharsets.UTF_8);

        ClientSettings settings = SettingsStore.load(file);

        assertEquals("New", settings.playerName());
        assertEquals(MapStyle.NATURAL, settings.mapStyle());
    }

    /** A language that this version does not know gives that of the system instead of an error. */
    @Test
    public void loadsAnUnknownLanguage() throws Exception {
        Path file = folder.getRoot().toPath().resolve("settings.options");
        Files.writeString(file, "{\"NAME\": \"New\", \"LANGUAGE\": \"KLINGON\"}", StandardCharsets.UTF_8);

        ClientSettings settings = SettingsStore.load(file);

        assertEquals("New", settings.playerName());
        assertEquals(Language.SYSTEM, settings.language());
    }
}
