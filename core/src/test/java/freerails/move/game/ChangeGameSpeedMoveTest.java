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
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests change game speed move behavior.
 */
public class ChangeGameSpeedMoveTest {

    /**
     * Tests string representation includes selected speed behavior.
     */
    @Test
    public void testStringRepresentationIncludesSelectedSpeed() {
        assertEquals("ChangeGameSpeedMove: => " + Speed.SLOW,
                new ChangeGameSpeedMove(new Player(0, "host"), Speed.SLOW).toString());
    }
}
