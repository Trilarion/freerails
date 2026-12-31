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

package freerails.util.json;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import freerails.util.TestUtils;
import org.junit.jupiter.api.Test;


import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests loading values with defaults in {@link JsonFiles}.
 */
public class JsonFilesTest {

    private static final Gson GSON = new Gson();
    private static final Options DEFAULTS = new Options("player", false, 55000);

    /**
     * Options for the test.
     *
     * @param name a text
     * @param fullScreen a flag
     * @param port a number
     */
    record Options(String name, boolean fullScreen, int port) {
    }

    /**
     * Tests that properties the JSON lacks keep their defaults.
     */
    @Test
    public void testMissingPropertiesKeepDefaults() throws IOException {
        assertEquals(new Options("other", false, 55000), load("{\"name\":\"other\"}"));
        assertEquals(DEFAULTS, load("{}"));
    }

    /**
     * Tests that null properties keep their defaults.
     */
    @Test
    public void testNullPropertiesKeepDefaults() throws IOException {
        assertEquals(new Options("player", true, 55000), load("{\"name\":null,\"fullScreen\":true}"));
    }

    /**
     * Tests that properties the type does not have are ignored.
     */
    @Test
    public void testUnknownPropertiesAreIgnored() throws IOException {
        assertEquals(new Options("player", false, 1234), load("{\"port\":1234,\"retired\":\"x\"}"));
    }

    /**
     * Tests that JSON other than an object is rejected.
     */
    @Test
    public void testRejectsNonObject() {
        TestUtils.assertThrows(JsonParseException.class, () -> load("[1, 2]"));
        TestUtils.assertThrows(JsonParseException.class, () -> load("{\"port\":\"many\"}"));
    }

    /**
     * Tests that a saved value loads unchanged from its file.
     */
    @Test
    public void testFileRoundTrip() throws IOException {
        File file = Files.createTempFile("options", ".json").toFile();
        try {
            Options options = new Options("saved", true, 4242);
            JsonFiles.save(GSON, file, options);
            assertEquals(options, JsonFiles.loadWithDefaults(GSON, file, DEFAULTS));
        } finally {
            Files.deleteIfExists(file.toPath());
        }
    }

    /**
     * Loads options from JSON text.
     *
     * @param json the JSON
     * @return the options
     * @throws IOException if the text cannot be read
     */
    private static Options load(String json) throws IOException {
        try (InputStream in = new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8))) {
            return JsonFiles.loadWithDefaults(GSON, in, DEFAULTS);
        }
    }
}
