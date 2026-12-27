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

package freerails.app;

import freerails.app.RunningServerFile.Content;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

/**
 * Tests the host token and the file that tells other processes of the user about the server.
 */
public class RunningServerFileTest {

    /** Holds the file of a test. */
    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    /** Tokens are long, hexadecimal, and different every time. */
    @Test
    public void generatesNewLongTokens() {
        String first = RunningServerFile.generateToken();
        String second = RunningServerFile.generateToken();

        assertEquals(64, first.length());
        assertTrue(first.matches("[0-9a-f]+"));
        assertNotEquals(first, second);
    }

    /** What is written reads back, and a new server replaces the file of the old one. */
    @Test
    public void writesReadsAndReplaces() throws Exception {
        Path root = folder.getRoot().toPath();
        assertEquals(Optional.empty(), RunningServerFile.read(root));

        for (Content content : List.of(new Content(55000, "one", false), new Content(55001, "two", true))) {
            RunningServerFile.write(root, content);
            assertEquals(Optional.of(content), RunningServerFile.read(root));
        }
        try (var files = Files.list(root)) {
            assertEquals("No temporary file is left.", 1, files.count());
        }
    }

    /** A damaged file says nothing. */
    @Test
    public void ignoresADamagedFile() throws Exception {
        Path root = folder.getRoot().toPath();
        for (String text : List.of("", "port=55000", "port=x\nhostToken=a", "port=0\nhostToken=a",
                "port=1\nhostToken=\\uZZZZ")) {
            Files.writeString(RunningServerFile.fileIn(root), text);
            assertEquals(text, Optional.empty(), RunningServerFile.read(root));
        }
    }

    /** The token is not printed. */
    @Test
    public void doesNotPrintTheToken() {
        assertFalse(new Content(1234, "secret", false).toString().contains("secret"));
    }

    /** A deleted file is gone, and deleting a missing one is harmless. */
    @Test
    public void deletes() throws Exception {
        Path root = folder.getRoot().toPath();
        RunningServerFile.write(root, new Content(1234, "token", false));

        RunningServerFile.delete(root);
        RunningServerFile.delete(root);

        assertFalse(Files.exists(RunningServerFile.fileIn(root)));
    }

    /** Only the owner may access the file. */
    @Test
    public void onlyTheOwnerMayAccessTheFile() throws Exception {
        Path root = folder.getRoot().toPath();
        RunningServerFile.write(root, new Content(1234, "token", false));
        Path file = RunningServerFile.fileIn(root);

        Set<String> views = file.getFileSystem().supportedFileAttributeViews();
        if (views.contains("posix")) {
            Set<PosixFilePermission> permissions = Files.getPosixFilePermissions(file);
            assertEquals(PosixFilePermissions.fromString("rw-------"), new HashSet<>(permissions));
        } else {
            AclFileAttributeView view = Files.getFileAttributeView(file, AclFileAttributeView.class);
            for (AclEntry entry : view.getAcl()) {
                assertEquals(Files.getOwner(file), entry.principal());
            }
        }
    }
}
