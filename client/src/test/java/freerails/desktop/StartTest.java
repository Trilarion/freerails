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

package freerails.desktop;

import org.junit.jupiter.api.Test;


import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Tests parsing of application roles from command-line arguments. */
public class StartTest {

    /** Checks that an omitted role and {@code --both} select both application roles. */
    @Test
    public void defaultsToBothRoles() {
        assertEquals(Start.Role.BOTH, Start.parse(new String[0]).role());
        assertEquals(Start.Role.BOTH, Start.parse(new String[]{"--both"}).role());
    }

    /** Checks that the client-only and server-only arguments select their respective roles. */
    @Test
    public void parsesSingleRoleArguments() {
        assertEquals(Start.Role.CLIENT, Start.parse(new String[]{"--client"}).role());
        assertEquals(Start.Role.SERVER, Start.parse(new String[]{"--server"}).role());
    }

    /** Checks that the default and explicit role arguments are supported. */
    @Test
    public void parsesSupportedRoleArguments() {
        assertEquals(Start.Role.BOTH, Start.parse(new String[0]).role());
        assertEquals(Start.Role.BOTH, Start.parse(new String[]{"--both"}).role());
        assertEquals(Start.Role.CLIENT, Start.parse(new String[]{"--client"}).role());
        assertEquals(Start.Role.SERVER, Start.parse(new String[]{"--server"}).role());
    }

    /** Checks that debug messages are only logged if the user asks for them, with any role. */
    @Test
    public void parsesTheDebugOption() {
        assertFalse(Start.parse(new String[]{"--client"}).debug());
        assertEquals(new Start.Options(Start.Role.BOTH, true, null), Start.parse(new String[]{"--debug"}));
        assertEquals(new Start.Options(Start.Role.CLIENT, true, null), Start.parse(new String[]{"--debug", "--client"}));
    }

    /** Checks that the user can choose a folder for all files, and that the option needs a value. */
    @Test
    public void parsesTheDataFolder() {
        assertEquals(new Start.Options(Start.Role.CLIENT, false, Path.of("data").toAbsolutePath()),
                Start.parse(new String[]{"--data-folder", "data", "--client"}));
        for (String[] args : new String[][]{{"--data-folder"}, {"--data-folder", "--client"}}) {
            assertThrows(IllegalArgumentException.class, () -> Start.parse(args));
        }
    }

    /** Checks that only a user who wanted both roles becomes a client when a server runs. */
    @Test
    public void becomesAClientWithoutTheServerLock() {
        assertEquals(Start.Role.CLIENT, Start.effectiveRole(Start.Role.BOTH, false));
        assertEquals(Start.Role.BOTH, Start.effectiveRole(Start.Role.BOTH, true));
        assertEquals(Start.Role.CLIENT, Start.effectiveRole(Start.Role.CLIENT, false));
        assertEquals(Start.Role.SERVER, Start.effectiveRole(Start.Role.SERVER, true));
    }

    /** Checks that the server is stopped after the client has ended, and only once. */
    @Test
    public void stopsTheServerAfterTheClient() {
        List<String> events = new ArrayList<>();
        Runnable stopServer = Start.once(() -> events.add("server stopped"));
        assertEquals(0, Start.runThenStop(() -> events.add("client ended"), stopServer));
        // As the shutdown hook does.
        stopServer.run();
        assertEquals(List.of("client ended", "server stopped"), events);
    }

    /** Checks that the server is also stopped if the client fails. */
    @Test
    public void stopsTheServerIfTheClientFails() {
        List<String> events = new ArrayList<>();
        int status = Start.runThenStop(() -> {
            throw new IllegalStateException("Expected by the test");
        }, () -> events.add("server stopped"));
        assertEquals(1, status);
        assertEquals(List.of("server stopped"), events);
    }

    /** Checks that an unsupported argument is rejected. */
    @Test
    public void rejectsUnknownArguments() {
        assertThrows(IllegalArgumentException.class, () -> Start.parse(new String[]{"--unknown"}));
    }

    /** Checks that multiple role arguments are rejected. */
    @Test
    public void rejectsConflictingRoles() {
        assertThrows(IllegalArgumentException.class, () -> Start.parse(new String[]{"--client", "--server"}));
    }

    /** Checks that the removed JavaFX selection option is rejected. */
    @Test
    public void rejectsRemovedUiSelection() {
        assertThrows(IllegalArgumentException.class, () -> Start.parse(new String[]{"--javafx"}));
    }
}
