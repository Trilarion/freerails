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

package freerails.client.viewmodel.game;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests where the player manual is looked for.
 */
public class ManualTest {

    private Path folder;
    private Path page;

    /** Creates an installation with a manual, in a folder whose name has a space. */
    @BeforeEach
    protected void setUp() throws Exception {
        folder = Files.createTempDirectory("free rails");
        page = Files.createDirectory(folder.resolve("manual")).resolve("index.html");
        Files.writeString(page, "<html></html>");
    }

    /** Deletes the installation. */
    @AfterEach
    protected void tearDown() throws Exception {
        Files.deleteIfExists(page);
        Files.deleteIfExists(folder.resolve("manual"));
        Files.deleteIfExists(folder);
    }

    /** Tests that the manual is found next to the jar, as a valid address. */
    @Test
    public void testManualNextToTheJar() {
        Optional<URI> found = Manual.find(null, folder.resolve("client.jar"));
        assertEquals(Optional.of(page.toUri()), found);
        assertTrue(found.get().toString().contains("free%20rails"));
    }

    /** Tests that the given folder is used instead of the one next to the jar. */
    @Test
    public void testGivenFolder() {
        assertEquals(Optional.of(page.toUri()), Manual.find(folder.resolve("manual").toString(), null));
        assertEquals(Optional.empty(), Manual.find(folder.toString(), folder.resolve("client.jar")));
    }

    /** Tests that a missing manual is not found. */
    @Test
    public void testMissingManual() throws Exception {
        Files.delete(page);
        assertEquals(Optional.empty(), Manual.find(null, folder.resolve("client.jar")));
        assertEquals(Optional.empty(), Manual.find(null, null));
    }
}
