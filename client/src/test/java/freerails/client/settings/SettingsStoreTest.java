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

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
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
        Path file = folder.getRoot().toPath().resolve("sub").resolve("settings.json");
        ClientSettings settings = new ClientSettings("Player", true, true, "example.org", 1234, true, MapStyle.VINTAGE,
                Language.GERMAN);

        SettingsStore.save(file, settings);

        assertEquals(settings, SettingsStore.load(file));
    }

    /** A missing file gives the defaults. */
    @Test
    public void missingFileGivesDefaults() {
        Path file = folder.getRoot().toPath().resolve("missing.json");

        assertEquals(ClientSettings.defaults(), SettingsStore.load(file));
    }

    /**
     * The file has exactly these keys. If this test fails, check whether files of the version before are
     * still read correctly; if not, {@code SettingsStore.FORMAT_VERSION} has to be increased.
     */
    @Test
    public void savesTheVersionAndTheKeys() throws Exception {
        Path file = folder.getRoot().toPath().resolve("settings.json");

        SettingsStore.save(file, new ClientSettings("Player", false, false, "example.org", 1234, false,
                MapStyle.NATURAL, Language.SYSTEM));

        JsonObject json = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
        assertEquals(1, json.get("VERSION").getAsInt());
        assertEquals(Set.of("VERSION", "NAME", "MAINWINDOW_FULLSCREEN", "PLAY_SOUNDS", "IP", "PORT",
                "JOIN_OTHER_SERVER", "MAP_STYLE", "LANGUAGE"), json.keySet());
    }

    /**
     * Settings that a file lacks or sets to null keep their defaults.
     */
    @Test
    public void loadsAFileThatLacksSettings() throws Exception {
        Path file = folder.getRoot().toPath().resolve("settings.json");
        Files.writeString(file,
                "{\n  \"VERSION\": 1,\n  \"NAME\": \"Old\",\n  \"MAINWINDOW_FULLSCREEN\": true,\n  \"IP\": null,\n  \"PORT\": 4000\n}",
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

    /** At the start, a usable file and a missing one are no problem. */
    @Test
    public void startsWithoutAProblem() {
        Path file = folder.getRoot().toPath().resolve("settings.json");
        assertEquals(new SettingsStore.Loaded(ClientSettings.defaults(), SettingsStore.Problem.NONE, null),
                SettingsStore.loadOrDefaults(file));

        ClientSettings settings = ClientSettings.defaults().withPlayerName("Anna");
        SettingsStore.save(file, settings);
        SettingsStore.Loaded loaded = SettingsStore.loadOrDefaults(file);
        assertEquals(settings, loaded.settings());
        assertTrue(loaded.canSave());
    }

    /**
     * Damaged files of every kind give the defaults and are kept under new names, so that none replaces
     * an earlier one.
     */
    @Test
    public void keepsDamagedFiles() throws Exception {
        Path file = folder.getRoot().toPath().resolve("settings.json");
        // Broken syntax, an empty file, no object, a wrong type, a port out of range, and no version.
        String[] contents = {"{ \"NAME\": broken", "", "[1]", "{\"VERSION\": 1, \"PORT\": \"many\"}",
                "{\"VERSION\": 1, \"PORT\": 99999}", "{\"PORT\": 4000}"};
        for (int i = 0; i < contents.length; i++) {
            Files.writeString(file, contents[i], StandardCharsets.UTF_8);

            SettingsStore.Loaded loaded = SettingsStore.loadOrDefaults(file);

            assertEquals(ClientSettings.defaults(), loaded.settings());
            assertEquals(SettingsStore.Problem.DAMAGED, loaded.problem());
            assertTrue(loaded.canSave());
            assertEquals("settings.json.damaged" + (i == 0 ? "" : i + 1), loaded.keptAs());
            assertFalse(Files.exists(file));
        }
        for (int i = 0; i < contents.length; i++) {
            Path kept = file.resolveSibling("settings.json.damaged" + (i == 0 ? "" : i + 1));
            assertEquals(contents[i], Files.readString(kept, StandardCharsets.UTF_8));
        }
    }

    /** A file that cannot be read, here a folder, stays where it is and must not be overwritten. */
    @Test
    public void leavesAnUnreadableFileAlone() throws Exception {
        Path file = folder.newFolder("settings.json").toPath();

        SettingsStore.Loaded loaded = SettingsStore.loadOrDefaults(file);

        assertEquals(new SettingsStore.Loaded(ClientSettings.defaults(), SettingsStore.Problem.UNUSABLE, null), loaded);
        assertFalse(loaded.canSave());
        assertTrue(Files.isDirectory(file));
    }

    /** A file with a later version of the format stays as it is and must not be overwritten. */
    @Test
    public void leavesALaterFormatAlone() throws Exception {
        Path file = folder.getRoot().toPath().resolve("settings.json");
        String content = "{\"VERSION\": 2, \"NAME\": \"Later\"}";
        Files.writeString(file, content, StandardCharsets.UTF_8);

        SettingsStore.Loaded loaded = SettingsStore.loadOrDefaults(file);

        assertEquals(new SettingsStore.Loaded(ClientSettings.defaults(), SettingsStore.Problem.UNUSABLE, null), loaded);
        assertFalse(loaded.canSave());
        assertEquals(content, Files.readString(file, StandardCharsets.UTF_8));
    }

    /** A map style that this version does not know gives the natural one instead of an error. */
    @Test
    public void loadsAnUnknownMapStyle() throws Exception {
        Path file = folder.getRoot().toPath().resolve("settings.json");
        Files.writeString(file, "{\"VERSION\": 1, \"NAME\": \"New\", \"MAP_STYLE\": \"CUBIST\"}", StandardCharsets.UTF_8);

        ClientSettings settings = SettingsStore.load(file);

        assertEquals("New", settings.playerName());
        assertEquals(MapStyle.NATURAL, settings.mapStyle());
    }

    /** A language that this version does not know gives that of the system instead of an error. */
    @Test
    public void loadsAnUnknownLanguage() throws Exception {
        Path file = folder.getRoot().toPath().resolve("settings.json");
        Files.writeString(file, "{\"VERSION\": 1, \"NAME\": \"New\", \"LANGUAGE\": \"KLINGON\"}", StandardCharsets.UTF_8);

        ClientSettings settings = SettingsStore.load(file);

        assertEquals("New", settings.playerName());
        assertEquals(Language.SYSTEM, settings.language());
    }
}
