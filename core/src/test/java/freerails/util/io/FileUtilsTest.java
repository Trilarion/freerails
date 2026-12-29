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

package freerails.util.io;

import freerails.util.TestUtils;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.Assert.assertEquals;

/**
 * Tests writing files safely with {@link FileUtils}.
 */
public class FileUtilsTest {

    /** Holds the files of a test. */
    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    /** Writing creates missing folders, replaces the old file, and leaves no temporary file. */
    @Test
    public void replacesTheFile() throws IOException {
        Path file = folder.getRoot().toPath().resolve("sub").resolve("file.txt");

        FileUtils.writeReplacing(file, temporary -> Files.writeString(temporary, "old"));
        FileUtils.writeReplacing(file, temporary -> Files.writeString(temporary, "new"));

        assertEquals("new", Files.readString(file));
        assertOnlyFile(file);
    }

    /** A write that fails halfway keeps the old file and leaves no temporary file. */
    @Test
    public void keepsTheOldFileIfWritingFails() throws IOException {
        Path file = folder.getRoot().toPath().resolve("file.txt");
        Files.writeString(file, "old");

        TestUtils.assertThrows(IOException.class, () -> FileUtils.writeReplacing(file, temporary -> {
            Files.writeString(temporary, "ha");
            throw new IOException("Expected by the test");
        }));

        assertEquals("old", Files.readString(file));
        assertOnlyFile(file);
    }

    /**
     * Checks that a file is the only one in its folder.
     *
     * @param file the file
     * @throws IOException if the folder cannot be read
     */
    private static void assertOnlyFile(Path file) throws IOException {
        try (Stream<Path> files = Files.list(file.getParent())) {
            assertEquals(List.of(file), files.toList());
        }
    }
}
