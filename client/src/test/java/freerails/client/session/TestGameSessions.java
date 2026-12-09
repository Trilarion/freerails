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

package freerails.client.session;

import freerails.model.player.Player;
import freerails.model.world.World;
import freerails.network.message.CommandToServer;

import java.util.ArrayList;
import java.util.List;

/**
 * Creates game sessions for tests that apply moves directly to a local world and keep the
 * commands for the server.
 */
public final class TestGameSessions {

    private TestGameSessions() {
    }

    /**
     * Creates a game session for a world and player.
     *
     * @param world the world that moves are applied to
     * @param player the local player
     * @return the game session
     */
    public static LocalGameSession create(World world, Player player) {
        return new LocalGameSession(world, player);
    }

    /**
     * A game session that applies applicable moves directly to a world and keeps the commands.
     */
    public static final class LocalGameSession extends SimpleMoveExecutor implements GameSession {

        private final List<CommandToServer> commands = new ArrayList<>();

        /**
         * Creates the session.
         *
         * @param world the world that moves are applied to
         * @param player the local player
         */
        LocalGameSession(World world, Player player) {
            super(world, player);
        }

        /**
         * Keeps the command.
         *
         * @param message the command
         */
        @Override
        public void sendCommand(CommandToServer message) {
            commands.add(message);
        }

        /**
         * Returns that the local user is the host, so tests of the host's actions need no server.
         *
         * @return true
         */
        @Override
        public boolean isHost() {
            return true;
        }

        /**
         * Returns the commands sent so far.
         *
         * @return the commands
         */
        public List<CommandToServer> commands() {
            return commands;
        }
    }
}
