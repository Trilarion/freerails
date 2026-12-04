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

package freerails.network.command;

import freerails.model.world.World;
import junit.framework.TestCase;

import java.util.ArrayList;
import java.util.List;

/**
 * Tests the command that shows a server message to a player.
 */
public class ShowMessageCommandToClientTest extends TestCase {

    /**
     * Tests that executing the command shows the message on the client.
     */
    public void testShowsMessageOnClient() {
        List<String> shown = new ArrayList<>();
        ClientCommandTarget client = new ClientCommandTarget() {
            @Override
            public void setWorld(World world) {
                fail("The world must not change.");
            }

            @Override
            public void setGameLists(List<String> scenarioNames, List<String> savedGameNames) {
                fail("No game list must change.");
            }

            @Override
            public void setConnectedPlayers(List<String> playerNames) {
                fail("No player list must change.");
            }

            @Override
            public void showMessage(String message) {
                shown.add(message);
            }
        };

        new ShowMessageCommandToClient("Not built").execute(client);

        assertEquals(List.of("Not built"), shown);
    }
}
