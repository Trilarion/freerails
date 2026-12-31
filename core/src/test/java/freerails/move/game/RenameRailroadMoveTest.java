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
import freerails.model.scenario.RailroadNames;
import freerails.move.AbstractMoveTestCase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the move that renames a player's railroad.
 */
public class RenameRailroadMoveTest extends AbstractMoveTestCase {

    /** Tests that the move survives serialisation, renames the railroad, and keeps the player's name. */
    @Test
    public void testRenamesTheRailroad() {
        Player player = world.getPlayer(0);
        RenameRailroadMove move = new RenameRailroadMove(player, " Erie Railroad ");

        assertSurvivesSerialisation(move);
        assertTrue(move.applicable(world).isSuccess());
        move.apply(world);
        assertEquals("Erie Railroad", world.getRailroadName(player));
        assertEquals(player.getName(), world.getPlayer(0).getName());
    }

    /** Tests that names that are blank, too long, or taken by another railroad are refused. */
    @Test
    public void testRefusesWrongNames() {
        Player player = world.getPlayer(0);
        Player other = new Player(world.getPlayers().size(), "Somebody");
        world.addPlayer(other);
        world.setRailroadName(other, "Erie Railroad");

        assertFalse(new RenameRailroadMove(player, "  ").applicable(world).isSuccess());
        assertFalse(new RenameRailroadMove(player, "a\nb").applicable(world).isSuccess());
        assertFalse(new RenameRailroadMove(player, "x".repeat(RailroadNames.MAX_LENGTH + 1)).applicable(world).isSuccess());
        assertTrue(new RenameRailroadMove(player, "x".repeat(RailroadNames.MAX_LENGTH)).applicable(world).isSuccess());
        assertFalse(new RenameRailroadMove(player, "ERIE railroad").applicable(world).isSuccess());
        assertTrue(new RenameRailroadMove(other, "ERIE railroad").applicable(world).isSuccess(),
                "A player may change the case of the own name.");
    }

    /** Tests that the server makes the move act for its sender. */
    @Test
    public void testActsForTheSender() {
        Player sender = new Player(5, "Sender");
        assertEquals(sender, new RenameRailroadMove(world.getPlayer(0), "Name").withPlayer(sender).player());
    }
}
