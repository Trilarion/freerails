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

import freerails.util.TestUtils;
import org.junit.jupiter.api.Test;


import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests where the user's files are, for all operating systems. */
public class UserFoldersTest {

    private static final Path HOME = Path.of("home").toAbsolutePath();
    private static final Path OTHER = Path.of("other").toAbsolutePath();

    /** On Windows, everything is in one folder, which is not the one of the installed program, FreeRails. */
    @Test
    public void testWindows() {
        Path folder = OTHER.resolve("FreeRails User Data");
        assertEquals(new UserFolders(folder, folder, folder, folder),
                UserFolders.standard("Windows 11", Map.of("LOCALAPPDATA", OTHER.toString()), HOME));
        assertEquals(HOME.resolve("AppData/Local/FreeRails User Data"),
                UserFolders.standard("Windows 11", Map.of(), HOME).settings());
    }

    /** On macOS, only the log is somewhere else. */
    @Test
    public void testMac() {
        Path folder = HOME.resolve("Library/Application Support/FreeRails");
        assertEquals(new UserFolders(folder, folder, folder, HOME.resolve("Library/Logs/FreeRails")),
                UserFolders.standard("Mac OS X", Map.of(), HOME));
    }

    /** On Linux, the folders follow the XDG specification. */
    @Test
    public void testLinux() {
        Path state = HOME.resolve(".local/state/freerails");
        assertEquals(new UserFolders(HOME.resolve(".config/freerails"), HOME.resolve(".local/share/freerails"),
                state, state), UserFolders.standard("Linux", Map.of(), HOME));
        assertEquals(new UserFolders(OTHER.resolve("c/freerails"), OTHER.resolve("d/freerails"),
                OTHER.resolve("s/freerails"), OTHER.resolve("s/freerails")),
                UserFolders.standard("Linux", Map.of("XDG_CONFIG_HOME", OTHER.resolve("c").toString(),
                        "XDG_DATA_HOME", OTHER.resolve("d").toString(),
                        "XDG_STATE_HOME", OTHER.resolve("s").toString()), HOME));
        assertEquals(HOME.resolve(".config/freerails"),
                UserFolders.standard("Linux", Map.of("XDG_CONFIG_HOME", "relative", "XDG_DATA_HOME", ""), HOME)
                        .settings(), "Empty and relative paths are ignored.");
    }

    /**
     * A chosen folder holds everything.
     * @throws Exception if the temporary folder fails
     */
    @Test
    public void testChosenFolder() throws Exception {
        Path parent = Files.createTempDirectory("folders");
        Path folder = parent.resolve("data");
        try {
            UserFolders folders = UserFolders.choose(folder);
            folders.create();
            assertTrue(Files.isDirectory(folder));
            for (Path file : new Path[] {folders.settingsFile(), folders.serverTokensFile(), folders.serverLockFile(),
                    folders.logFile()}) {
                assertEquals(folder, file.getParent());
            }
            assertEquals(folder, folders.games());
        } finally {
            Files.deleteIfExists(folder);
            Files.deleteIfExists(parent);
        }
    }

    /** The value of the option has to be a folder and becomes absolute. */
    @Test
    public void testParseDataFolder() {
        assertEquals(OTHER, UserFolders.parseDataFolder("other"));
        for (String wrong : new String[] {"", " ", "--debug", "a\0b"}) {
            TestUtils.assertThrows(IllegalArgumentException.class, () -> UserFolders.parseDataFolder(wrong));
        }
    }
}
