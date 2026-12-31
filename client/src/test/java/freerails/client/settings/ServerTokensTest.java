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

import org.junit.jupiter.api.Test;


import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the store of server tokens.
 */
public class ServerTokensTest {

    /** Tests that tokens are kept per server address. */
    @Test
    public void testTokensArePerServer() {
        ServerTokens tokens = ServerTokens.inMemory();
        assertEquals(Optional.empty(), tokens.get("example.org", 55000));

        tokens.put("example.org", 55000, "a");
        tokens.put("example.org", 55001, "b");
        assertEquals(Optional.of("a"), tokens.get("example.org", 55000));
        assertEquals(Optional.of("b"), tokens.get("example.org", 55001));
        assertEquals(Optional.empty(), tokens.get("other.org", 55000));
    }

    /**
     * Tests that tokens are written to the file and read again, that a broken file gives none, and
     * that a file with a later version of the format is not changed.
     * @throws IOException if the temporary file fails
     */
    @Test
    public void testTokensSurviveARestart() throws IOException {
        Path folder = Files.createTempDirectory("tokens");
        Path file = folder.resolve("sub").resolve("server-tokens.json");
        try {
            ServerTokens.load(file).put("localhost", 1234, "secret");
            assertEquals(Optional.of("secret"), ServerTokens.load(file).get("localhost", 1234));

            assertTrue(Files.readString(file).contains("\"version\": 1"));

            for (String broken : new String[] {"{ not json", "", "{\"localhost:1234\": \"secret\"}"}) {
                Files.writeString(file, broken);
                assertEquals(Optional.empty(), ServerTokens.load(file).get("localhost", 1234));
            }

            String later = "{\"version\": 2, \"tokens\": {\"localhost:1234\": \"secret\"}}";
            Files.writeString(file, later);
            ServerTokens tokens = ServerTokens.load(file);
            assertEquals(Optional.empty(), tokens.get("localhost", 1234));
            tokens.put("localhost", 1234, "new");
            assertEquals(later, Files.readString(file));
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(file.getParent());
            Files.deleteIfExists(folder);
        }
    }

    /**
     * Tests that only the owner can read the file, where the file system has such permissions.
     * @throws IOException if the temporary file fails
     */
    @Test
    public void testOnlyTheOwnerCanReadTheFile() throws IOException {
        Path folder = Files.createTempDirectory("tokens");
        Path file = folder.resolve("server-tokens.json");
        try {
            ServerTokens.load(file).put("localhost", 1234, "secret");
            if (file.getFileSystem().supportedFileAttributeViews().contains("posix")) {
                assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(file)));
            }
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(folder);
        }
    }
}
