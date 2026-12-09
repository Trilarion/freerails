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

import freerails.app.InstanceLock;
import freerails.app.ServerRunner;
import freerails.app.UserDataFolder;
import freerails.app.Version;
import freerails.client.ClientApplication;
import freerails.client.viewmodel.launcher.LaunchMode;
import freerails.io.savegame.FileSavedGameStore;
import freerails.io.scenario.ClasspathScenarioSource;
import freerails.server.storage.SavedGameStore;
import freerails.server.storage.ScenarioSource;
import org.tinylog.Logger;

import java.io.IOException;
import java.util.Objects;

/**
 * Composes the desktop client and optional local game server. This is the application's
 * composition root: it alone creates the I/O implementations and hands them to the server
 * and the launcher.
 */
public final class Start {

    /** Selects which application roles are started. */
    enum Role {
        BOTH,
        CLIENT,
        SERVER
    }

    /** Prevents construction of this application entry point. */
    private Start() {}

    /**
     * Starts the selected application roles and displays the JavaFX launcher.
     *
     * @param args command-line role selection
     */
    public static void main(String[] args) {
        Role role = parseRole(args);
        UserDataFolder.create();
        System.setProperty("tinylog.writerFile.file", UserDataFolder.LOG_FILE.toAbsolutePath().toString());
        // Only one server may run for the user: it owns the port and the host token file. Clients
        // are not limited, so a client can join a server on the same computer.
        InstanceLock serverLock = null;
        if (role != Role.CLIENT) {
            serverLock = ServerRunner.acquireServerLock(
                    "Close it first, or start this one with --client to join it.");
        }
        ScenarioSource scenarios = new ClasspathScenarioSource();
        SavedGameStore saveGames = new FileSavedGameStore(
                UserDataFolder.FOLDER, Version.VERSION + " (" + Version.GIT_REVISION + ")");
        EmbeddedLocalServer localServer = null;
        if (role != Role.CLIENT) {
            localServer = new EmbeddedLocalServer(new ServerRunner(scenarios, saveGames, UserDataFolder.FOLDER));
        }
        EmbeddedLocalServer embedded = localServer;
        InstanceLock heldLock = serverLock;
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            if (embedded != null) {
                embedded.stop();
            }
            if (heldLock != null) {
                try {
                    heldLock.close();
                } catch (IOException e) {
                    Logger.tag("Start").warn(e, "Could not release the server lock.");
                }
            }
            if (role != Role.CLIENT) {
                Logger.tag("Start").info("Server stopped.");
            }
            if (role != Role.SERVER) {
                Logger.tag("Start").info("Client stopped.");
            }
        }, "FreeRails shutdown logger"));

        LaunchMode forcedMode = switch (role) {
            case BOTH -> null;
            case CLIENT -> LaunchMode.JOIN_GAME;
            case SERVER -> LaunchMode.SERVER_ONLY;
        };
        ClientApplication.launch(localServer, forcedMode, role == Role.SERVER,
                UserDataFolder.SETTINGS_FILE);
    }

    /**
     * Parses the command-line application role.
     *
     * @param args command-line arguments
     * @return the selected application role
     * @throws NullPointerException if {@code args} is null
     * @throws IllegalArgumentException if an argument is unknown or roles conflict
     */
    static Role parseRole(String[] args) {
        Objects.requireNonNull(args, "args");
        Role role = null;
        for (String arg : args) {
            Role requestedRole = switch (arg) {
                case "--both" -> Role.BOTH;
                case "--client" -> Role.CLIENT;
                case "--server" -> Role.SERVER;
                default -> throw new IllegalArgumentException(usage());
            };
            if (role != null) {
                throw new IllegalArgumentException(usage());
            }
            role = requestedRole;
        }
        return role == null ? Role.BOTH : role;
    }

    /** Returns the command-line usage string. */
    private static String usage() {
        return "Usage: freerails [--both|--client|--server]";
    }
}
