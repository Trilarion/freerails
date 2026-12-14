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

import freerails.app.ServerRunner;
import freerails.client.service.host.LocalServer;
import org.tinylog.Logger;

import java.io.IOException;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Lets the desktop application start the server it embeds. The application only starts and stops it,
 * on a virtual thread so the caller never waits for it; the server itself is run by the
 * {@link ServerRunner}, the same way as the headless server. Everything else goes through clients.
 */
final class EmbeddedLocalServer implements LocalServer {

    /** How long the application waits for its server to stop before it ends anyway, in seconds. */
    private static final long CLOSE_TIMEOUT_SECONDS = 10;

    private final ServerRunner runner;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    /**
     * Creates the local server, which does nothing until it is started.
     *
     * @param runner the runner that starts and stops the server
     */
    EmbeddedLocalServer(ServerRunner runner) {
        this.runner = Objects.requireNonNull(runner, "runner");
    }

    /**
     * Starts a server with a new host token and lets it listen on the requested port, replacing
     * a server started before.
     *
     * @param port the requested listening port, or zero to choose an available port
     * @param openToNetwork whether other computers may connect
     * @return the port actually bound and the host token
     */
    @Override
    public CompletableFuture<Started> start(int port, boolean openToNetwork) {
        CompletableFuture<Started> result = new CompletableFuture<>();
        executor.execute(() -> {
            try {
                ServerRunner.Started started = runner.start(port, openToNetwork);
                result.complete(new Started(started.port(), started.hostToken()));
            } catch (IOException | RuntimeException | Error exception) {
                result.completeExceptionally(exception);
            }
        });
        return result;
    }

    /**
     * Stops the server, which disconnects its clients, and removes the file about it.
     *
     * @return a future that completes when the server is stopped
     */
    @Override
    public CompletableFuture<Void> stop() {
        return CompletableFuture.runAsync(runner::stop, executor);
    }

    /**
     * Stops the server for good and waits until it is stopped, at most
     * {@link #CLOSE_TIMEOUT_SECONDS}. No server can be started afterwards.
     *
     * @return whether the server is stopped
     */
    boolean close() {
        try {
            CompletableFuture.runAsync(runner::close, executor).get(CLOSE_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            return true;
        } catch (TimeoutException e) {
            Logger.tag("Start").warn("The server did not stop in time.");
        } catch (ExecutionException e) {
            Logger.tag("Start").error(e.getCause(), "The server could not be stopped.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return false;
    }
}
