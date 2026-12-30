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

import freerails.io.game.FileGameStore;
import freerails.network.LogOnRequest;
import freerails.network.LogOnResponse;
import freerails.network.NetworkLimits;
import freerails.network.message.ShutdownCommandToServer;
import freerails.util.net.Connection;
import org.tinylog.Logger;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;

/**
 * Starts a game server without any user interface, as for a dedicated server. It needs no JavaFX.
 * The server is open to the network unless {@code --local-only} is given. Like every server it is
 * controlled by a host client, which logs on with the host token; the token is written to a file
 * in the user's folder (see {@link RunningServerFile}).
 *
 * <p>The server runs until the host asks it to shut down (the server console, or {@code --stop} on
 * the same computer) or the program is stopped, for example with Ctrl+C.
 */
public final class ServerMain {

    /**
     * The settings read from the command line.
     *
     * @param port the port to listen on, or zero to choose a free one
     * @param openToNetwork whether other computers may connect
     * @param stop whether to ask the running server to shut down instead of starting one
     * @param debug whether to log debug messages, too
     * @param dataFolder the folder for all files, or {@code null} for the standard folders
     */
    record Options(int port, boolean openToNetwork, boolean stop, boolean debug, Path dataFolder) {
    }

    /** Prevents construction of this application entry point. */
    private ServerMain() {}

    /**
     * Runs the server until the program is stopped.
     *
     * @param args the command-line arguments, see {@link #usage()}
     * @throws InterruptedException if the waiting thread is interrupted
     */
    public static void main(String[] args) throws InterruptedException {
        Options options;
        try {
            options = parse(args);
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.exit(2);
            return;
        }
        UserFolders folders = UserFolders.choose(options.dataFolder());
        if (options.stop()) {
            System.exit(requestShutdown(folders.state()));
            return;
        }
        try {
            folders.create();
        } catch (IllegalStateException e) {
            System.err.println(e.getMessage());
            System.exit(1);
            return;
        }
        ApplicationLog.start(folders.logFile(), options.debug());
        InstanceLock lock = ServerRunner.acquireServerLock(folders.serverLockFile(),
                "Stop it first, or choose another folder with --data-folder.");
        ServerRunner runner = new ServerRunner(
                new FileGameStore(folders.games(), Version.VERSION + " (" + Version.GIT_REVISION + ")"),
                folders.state(), false);
        CountDownLatch shutdownRequested = new CountDownLatch(1);
        runner.setShutdownHandler(shutdownRequested::countDown);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> ApplicationLog.closeAfter(() -> {
            runner.close();
            try {
                lock.close();
            } catch (IOException e) {
                Logger.tag("Server").warn(e, "Could not release the server lock.");
            }
            Logger.tag("Server").info("Server stopped.");
        }), "FreeRails shutdown"));
        ServerRunner.Started started;
        try {
            started = runner.start(options.port(), options.openToNetwork());
        } catch (IOException e) {
            System.err.println("Could not start the server: " + e.getMessage());
            System.exit(1);
            return;
        }
        String message = "FreeRails server listening on port " + started.port()
                + (options.openToNetwork() ? " (open to the network)" : " (this computer only)")
                + ". The host token is in " + RunningServerFile.fileIn(folders.state()) + ".";
        Logger.tag("Server").info(message);
        System.out.println(message);
        shutdownRequested.await();
        // The shutdown hook stops the server, removes the file about it, and releases the lock.
        System.exit(0);
    }

    /**
     * Asks the running server of this user to shut down, as its host: the port and the host token
     * are in the file the server wrote.
     *
     * @param folder the folder of that file
     * @return the exit status: 0 if the server stopped, 1 if it could not be asked
     */
    private static int requestShutdown(Path folder) {
        Optional<RunningServerFile.Content> running = RunningServerFile.read(folder);
        if (running.isEmpty()) {
            System.err.println("No server of this user runs (there is no file "
                    + RunningServerFile.fileIn(folder) + ").");
            return 1;
        }
        if (running.get().insideApplication()) {
            System.err.println("The server runs inside a FreeRails window. Close that window to stop it.");
            return 1;
        }
        int port = running.get().port();
        try (Connection connection = Connection.make(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), port), NetworkLimits.MESSAGE_FILTER)) {
            connection.sendObject(new LogOnRequest("Shutdown", null, running.get().hostToken()));
            if (!(connection.receiveObject() instanceof LogOnResponse response)) {
                System.err.println("The server did not answer the log-on.");
                return 1;
            }
            if (!response.success()) {
                System.err.println("The server refused the log-on: " + response.message());
                return 1;
            }
            connection.sendObject(new ShutdownCommandToServer());
            long deadline = System.currentTimeMillis() + 10_000;
            while (connection.isOpen() && System.currentTimeMillis() < deadline) {
                Thread.sleep(50);
            }
            System.out.println(connection.isOpen() ? "The server did not stop in time." : "The server stopped.");
            return connection.isOpen() ? 1 : 0;
        } catch (IOException e) {
            System.err.println("Could not reach the server on port " + port + ": " + e.getMessage());
            return 1;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return 1;
        }
    }

    /**
     * Parses the command-line arguments.
     *
     * @param args the arguments
     * @return the options
     * @throws NullPointerException if {@code args} is null
     * @throws IllegalArgumentException if an argument is unknown or a value is missing or invalid
     */
    static Options parse(String[] args) {
        Objects.requireNonNull(args, "args");
        int port = NetworkLimits.DEFAULT_PORT;
        boolean open = true;
        boolean stop = false;
        boolean debug = false;
        boolean portGiven = false;
        Path dataFolder = null;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--port" -> {
                    if (i + 1 >= args.length) {
                        throw new IllegalArgumentException(usage());
                    }
                    try {
                        port = Integer.parseInt(args[++i]);
                    } catch (NumberFormatException e) {
                        throw new IllegalArgumentException(usage(), e);
                    }
                    if (port < 0 || port > 65535) {
                        throw new IllegalArgumentException(usage());
                    }
                    portGiven = true;
                }
                case "--local-only" -> open = false;
                case "--stop" -> stop = true;
                case "--debug" -> debug = true;
                case "--data-folder" -> {
                    if (i + 1 >= args.length) {
                        throw new IllegalArgumentException(usage());
                    }
                    try {
                        dataFolder = UserFolders.parseDataFolder(args[++i]);
                    } catch (IllegalArgumentException e) {
                        throw new IllegalArgumentException(usage(), e);
                    }
                }
                default -> throw new IllegalArgumentException(usage());
            }
        }
        if (stop && (!open || portGiven || debug)) {
            throw new IllegalArgumentException(usage());
        }
        return new Options(port, open, stop, debug, dataFolder);
    }

    /** Returns the command-line usage string. */
    static String usage() {
        return "Usage: freerails-server [--port <0-65535>] [--local-only] [--debug]\n"
                + "                        [--data-folder <folder>]\n"
                + "       freerails-server --stop [--data-folder <folder>]";
    }
}
