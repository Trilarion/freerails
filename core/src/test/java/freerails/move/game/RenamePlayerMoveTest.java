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

package freerails.move.game;

import freerails.model.player.Player;
import freerails.move.AbstractMoveTestCase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the move that renames a player.
 */
public class RenamePlayerMoveTest extends AbstractMoveTestCase {

    /** Tests that the move survives serialisation and renames the player. */
    @Test
    public void testRenamesThePlayer() {
        RenamePlayerMove move = new RenamePlayerMove(0, "Renamed");

        assertSurvivesSerialisation(move);
        assertTrue(move.applicable(world).isSuccess());
        move.apply(world);
        assertEquals("Renamed", world.getPlayer(0).getName());
    }

    /** Tests that an unknown player, a blank name, and the name of another player are refused. */
    @Test
    public void testRefusesWrongNames() {
        String other = world.getPlayer(0).getName();
        world.addPlayer(new Player(world.getPlayers().size(), "Somebody"));

        assertFalse(new RenamePlayerMove(99, "Name").applicable(world).isSuccess());
        assertFalse(new RenamePlayerMove(0, "  ").applicable(world).isSuccess());
        assertFalse(new RenamePlayerMove(world.getPlayers().size() - 1, other.toUpperCase()).applicable(world).isSuccess());
        assertTrue(new RenamePlayerMove(0, other.toUpperCase()).applicable(world).isSuccess(),
                "A player may change the case of their own name.");
    }
}
