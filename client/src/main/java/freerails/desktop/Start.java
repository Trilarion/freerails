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

import freerails.app.ApplicationLog;
import freerails.app.InstanceLock;
import freerails.app.RunningServerFile;
import freerails.app.ServerRunner;
import freerails.app.UserFolders;
import freerails.app.Version;
import freerails.client.ClientApplication;
import freerails.client.service.host.RunningServer;
import freerails.client.viewmodel.ProgramInfo;
import freerails.io.game.FileGameStore;
import freerails.server.storage.GameStore;
import org.tinylog.Logger;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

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

    /**
     * The settings read from the command line.
     *
     * @param role the application roles to start
     * @param debug whether to log debug messages, too
     * @param dataFolder the folder for all files, or {@code null} for the standard folders
     */
    record Options(Role role, boolean debug, Path dataFolder) {
    }

    /** Prevents construction of this application entry point. */
    private Start() {}

    /**
     * Starts the selected application roles and displays the JavaFX launcher.
     *
     * @param args the command-line arguments: see {@link #usage()}
     */
    public static void main(String[] args) {
        Options options = parse(args);
        Role requestedRole = options.role();
        UserFolders folders = UserFolders.choose(options.dataFolder());
        folders.create();
        ApplicationLog.start(folders.logFile(), options.debug());
        // Only one server may run for the user: it owns the port and the file about the running
        // server. Clients are not limited, so a client can join a server on the same computer.
        InstanceLock serverLock = switch (requestedRole) {
            case CLIENT -> null;
            case SERVER -> ServerRunner.acquireServerLock(folders.serverLockFile(),
                    "Close it first, or start this one without --server to join it.");
            case BOTH -> ServerRunner.tryAcquireServerLock(folders.serverLockFile()).orElse(null);
        };
        Role role = effectiveRole(requestedRole, serverLock != null);
        // A user who asked for a client has a server in mind; one who did not is shown the server
        // that is in the way.
        Supplier<Optional<RunningServer>> runningServer = null;
        if (role != requestedRole) {
            Logger.tag("Start").info("Another server of this user is running; starting as a client.");
            runningServer = () -> findRunningServer(folders.state());
        }
        GameStore games = new FileGameStore(
                folders.games(), Version.VERSION + " (" + Version.GIT_REVISION + ")");
        EmbeddedLocalServer localServer = null;
        if (role != Role.CLIENT) {
            localServer = new EmbeddedLocalServer(new ServerRunner(games, folders.state(), true));
        }
        EmbeddedLocalServer embedded = localServer;
        Supplier<Optional<RunningServer>> lookup = runningServer;
        Runnable stopServer = once(() -> stopServer(embedded, serverLock));
        // Stops the server of a program that is stopped from outside, for example with Ctrl+C, and always
        // closes the log at the very end.
        Runtime.getRuntime().addShutdownHook(
                new Thread(() -> ApplicationLog.closeAfter(stopServer), "FreeRails shutdown"));

        int status = runThenStop(() -> {
            ClientApplication.launch(embedded, lookup, role == Role.SERVER, folders.settingsFile(),
                    folders.serverTokensFile(),
                    new ProgramInfo(Version.VERSION, Version.GIT_REVISION, folders.logFile()));
            Logger.tag("Start").info("Client stopped.");
        }, stopServer);
        // Ends the program even if a thread of the client hangs.
        System.exit(status);
    }

    /**
     * Runs the client and stops the server when the client has ended, also if it failed.
     *
     * @param client runs the client and returns when it has ended
     * @param stopServer stops the server and returns when it is stopped
     * @return the exit status of the program: 0, or 1 if the client failed
     */
    static int runThenStop(Runnable client, Runnable stopServer) {
        int status = 0;
        try {
            client.run();
        } catch (RuntimeException | Error e) {
            Logger.tag("Start").error(e, "The client failed.");
            status = 1;
        }
        stopServer.run();
        return status;
    }

    /**
     * Makes a task run only once. Another call waits until the task has ended.
     *
     * @param task the task
     * @return the task that runs once
     */
    static Runnable once(Runnable task) {
        return new Runnable() {
            private boolean done;

            @Override
            public synchronized void run() {
                if (!done) {
                    done = true;
                    task.run();
                }
            }
        };
    }

    /**
     * Stops the server of this process and then lets another process run one.
     *
     * @param server the server, or {@code null} if this process may not run one
     * @param lock the server lock, or {@code null} if this process does not hold it
     */
    private static void stopServer(EmbeddedLocalServer server, InstanceLock lock) {
        if (server != null && server.close()) {
            Logger.tag("Start").info("Server stopped.");
        }
        if (lock != null) {
            try {
                lock.close();
            } catch (IOException e) {
                Logger.tag("Start").warn(e, "Could not release the server lock.");
            }
        }
    }

    /**
     * Returns the role the application takes: without the server lock there can be no server, so a
     * user who wanted both gets the client, which can join the server that runs.
     *
     * @param requested the role the user asked for
     * @param hasServerLock whether this process holds the server lock
     * @return the role
     */
    static Role effectiveRole(Role requested, boolean hasServerLock) {
        return requested == Role.BOTH && !hasServerLock ? Role.CLIENT : requested;
    }

    /**
     * Looks up the server another process of the user runs.
     *
     * @param folder the folder of the file about that server
     * @return the server, or empty if that process does not run one yet
     */
    private static Optional<RunningServer> findRunningServer(Path folder) {
        return RunningServerFile.read(folder).map(content ->
                new RunningServer(content.port(), content.hostToken(), content.insideApplication()));
    }

    /**
     * Parses the command line.
     *
     * @param args command-line arguments
     * @return the settings
     * @throws NullPointerException if {@code args} is null
     * @throws IllegalArgumentException if an argument is unknown or roles conflict
     */
    static Options parse(String[] args) {
        Objects.requireNonNull(args, "args");
        Role role = null;
        boolean debug = false;
        Path dataFolder = null;
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if (arg.equals("--debug")) {
                debug = true;
                continue;
            }
            if (arg.equals("--data-folder")) {
                if (i + 1 >= args.length) {
                    throw new IllegalArgumentException(usage());
                }
                try {
                    dataFolder = UserFolders.parseDataFolder(args[++i]);
                } catch (IllegalArgumentException e) {
                    throw new IllegalArgumentException(usage(), e);
                }
                continue;
            }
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
        return new Options(role == null ? Role.BOTH : role, debug, dataFolder);
    }

    /** Returns the command-line usage string. */
    private static String usage() {
        return "Usage: freerails [--both|--client|--server] [--debug] [--data-folder <folder>]";
    }
}
