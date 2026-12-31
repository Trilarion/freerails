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

/*
 *
 */
package freerails.move.game;

import freerails.util.serialization.SerializationUtils;
import freerails.model.player.Player;
import freerails.move.AbstractMoveTestCase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests add player move behavior.
 */
public class AddPlayerMoveTest extends AbstractMoveTestCase {

    /**
     * Tests move behavior.
     */
    @Test
    public void testMove() {
        Player newPlayer = new Player(0, "New Player");
        assertTrue(SerializationUtils.equalsBySerialization(newPlayer, newPlayer),
                "Check reflexivity of Player.equals(.)");
        // add a new player
        AddPlayerMove move = new AddPlayerMove(newPlayer);
        assertSurvivesSerialisation(move);
    }

    /**
     * Tests move2 behavior.
     */
    @Test
    public void testMove2() {
        Player newPlayer = new Player(1, "New Player");

        // add a new player
        AddPlayerMove move = new AddPlayerMove(newPlayer);
        assertOkButNotRepeatable(move);
    }

}
