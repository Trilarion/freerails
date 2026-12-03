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
import freerails.model.simulation.Speed;
import junit.framework.TestCase;

/**
 * Tests change game speed move behavior.
 */
public class ChangeGameSpeedMoveTest extends TestCase {

    /**
     * Tests string representation includes selected speed behavior.
     */
    public void testStringRepresentationIncludesSelectedSpeed() {
        assertEquals("ChangeGameSpeedMove: => " + Speed.SLOW,
                new ChangeGameSpeedMove(new Player(Player.HOST_ID, "host"), Speed.SLOW).toString());
    }
}
