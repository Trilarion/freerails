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
import java.util.Optional;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

/**
 * Tests the host token and the file that hands it to other processes of the user.
 */
public class HostTokenFileTest {

    /** Holds the token files of a test. */
    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    /** Tokens are long, hexadecimal, and different every time. */
    @Test
    public void generatesNewLongTokens() {
        String first = HostTokenFile.generate();
        String second = HostTokenFile.generate();

        assertEquals(64, first.length());
        assertTrue(first.matches("[0-9a-f]+"));
        assertNotEquals(first, second);
    }

    /** A written token reads back, and a new server replaces the old token of its port. */
    @Test
    public void writesReadsAndReplaces() throws Exception {
        Path root = folder.getRoot().toPath();
        assertEquals(Optional.empty(), HostTokenFile.read(root, 55000));

        HostTokenFile.write(root, 55000, "one");
        assertEquals(Optional.of("one"), HostTokenFile.read(root, 55000));
        HostTokenFile.write(root, 55000, "two");
        assertEquals(Optional.of("two"), HostTokenFile.read(root, 55000));
        assertEquals("No other port is touched.", Optional.empty(), HostTokenFile.read(root, 55001));
        try (var files = Files.list(root)) {
            assertEquals("No temporary file is left.", 1, files.count());
        }
    }

    /** A deleted token file is gone, and deleting a missing one is harmless. */
    @Test
    public void deletes() throws Exception {
        Path root = folder.getRoot().toPath();
        HostTokenFile.write(root, 1234, "token");

        HostTokenFile.delete(root, 1234);
        HostTokenFile.delete(root, 1234);

        assertFalse(Files.exists(HostTokenFile.fileFor(root, 1234)));
    }

    /** Only the owner may access the file. */
    @Test
    public void onlyTheOwnerMayAccessTheFile() throws Exception {
        Path root = folder.getRoot().toPath();
        HostTokenFile.write(root, 1234, "token");
        Path file = HostTokenFile.fileFor(root, 1234);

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
