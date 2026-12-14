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

package freerails.client.service.host;

import java.util.concurrent.CompletableFuture;

/**
 * The lifecycle of a server that runs inside the application. It is deliberately small: a local
 * server is treated exactly like a remote one, so the application may only start and stop it, with the
 * same configuration a remote server has. Everything else, such as choosing and starting games or
 * seeing who is logged on, is done by a client through the protocol. The operation may block, so
 * it runs away from the calling thread and returns a future, which completes on another thread.
 */
public interface LocalServer {

    /**
     * Starts the server with a new host token and lets it listen for clients on the selected port;
     * a server that already runs is replaced by a new one.
     *
     * @param port the port to listen on
     * @param openToNetwork whether other computers may connect; otherwise only this one may
     * @return the port actually bound, which may differ when {@code port} is zero, and the host
     *         token that makes a client the host; fails with an {@link java.io.IOException} if
     *         the server cannot listen on the port
     */
    CompletableFuture<Started> start(int port, boolean openToNetwork);

    /**
     * Stops the server, which disconnects everybody and ends its game. Without a running server it
     * does nothing.
     *
     * @return a future that completes when the server is stopped
     */
    CompletableFuture<Void> stop();

    /**
     * What a started server tells the application.
     *
     * @param port the port the server listens on
     * @param hostToken the secret that makes a user the server's host
     */
    record Started(int port, String hostToken) {

        /**
         * Prints the port only, so that the token does not reach a log.
         *
         * @return the text
         */
        @Override
        public String toString() {
            return "Started[port=" + port + ']';
        }
    }
}
