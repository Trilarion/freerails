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

package freerails.client.viewmodel.game;

import freerails.client.i18n.Messages;
import freerails.client.service.game.ServerCommands;
import freerails.client.service.notification.MapMessages;
import freerails.client.viewmodel.TestGame;
import freerails.network.message.LoadGameCommandToServer;
import freerails.network.message.SaveGameCommandToServer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests what the dialogs for saving and loading refuse and send. */
public class GameFilesViewModelTest {

    private TestGame game;
    private GameFilesViewModel files;

    /** Creates the view model. */
    @BeforeEach
    protected void setUp() {
        game = new TestGame();
        files = new GameFilesViewModel(new ServerCommands(game.session, TestGame.GAME), new MapMessages(),
                TestGame.UI, game.errors::add);
    }

    /** A saved game needs a name, which is trimmed. */
    @Test
    public void testSaves() {
        files.save(" My game ");
        assertEquals(List.of(new SaveGameCommandToServer("My game")), game.session.commands);
        assertEquals(List.of(), game.errors);

        files.save(null);
        files.save("  ");
        String noName = Messages.text("save_game.no_name");
        assertEquals(List.of(noName, noName), game.errors);
        assertEquals(1, game.session.commands.size());
    }

    /** Loading needs a selected game. */
    @Test
    public void testLoads() {
        files.load(null);
        assertEquals(List.of(Messages.text("load_game.none_selected")), game.errors);
        assertEquals(List.of(), game.session.commands);
        files.load("My game");
        assertEquals(List.of(new LoadGameCommandToServer("My game")), game.session.commands);
    }

    /** A new game needs a scenario of the server. */
    @Test
    public void testNeedsScenarios() {
        assertFalse(files.requireScenarios());
        assertEquals(List.of(Messages.text("new_game.no_scenarios")), game.errors);
        game.errors.clear();
        files.gameListsChanged(List.of("Scenario"), List.of());
        assertTrue(files.requireScenarios());
        assertEquals(List.of(), game.errors);
    }
}
