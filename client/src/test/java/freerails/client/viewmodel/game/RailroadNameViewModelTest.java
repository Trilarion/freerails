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

import freerails.client.viewmodel.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

/** Tests the dialog that renames the player's railroad. */
public class RailroadNameViewModelTest {

    private TestGame game;
    private RailroadNameViewModel viewModel;

    /** Builds the game. */
    @BeforeEach
    protected void setUp() {
        game = new TestGame();
        viewModel = new RailroadNameViewModel(game.actions, game.queries, TestGame.UI, game.errors::add);
    }

    /** Tests that the dialog opens with the current name and renames the railroad. */
    @Test
    public void testRenames() {
        AtomicInteger shown = new AtomicInteger();
        AtomicInteger done = new AtomicInteger();
        viewModel.open(shown::incrementAndGet);
        assertEquals(1, shown.get());
        assertEquals(game.world.getRailroadName(game.player), viewModel.nameProperty().get());

        viewModel.nameProperty().set("Condor Line");
        viewModel.rename(done::incrementAndGet);

        assertEquals(1, done.get());
        assertEquals("Condor Line", game.world.getRailroadName(game.player));
    }

    /** Tests that a refused name keeps the dialog open and says why, until the player edits it. */
    @Test
    public void testShowsWhyANameIsRefused() {
        viewModel.nameProperty().set(game.world.getRailroadName(game.world.getPlayer(1)));

        viewModel.rename(() -> fail("The name is taken."));

        assertEquals("There is already a railroad with the same name.", viewModel.problemProperty().get());
        viewModel.nameProperty().set("Other");
        assertEquals("", viewModel.problemProperty().get());
    }
}
