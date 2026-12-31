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

package freerails.client.view.map;

import freerails.client.view.map.MapKeyBindings.CursorKeyMove;
import freerails.model.map.TileTransition;
import javafx.scene.input.KeyCode;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests which keys move the map cursor and which of them may build track.
 */
public class MapKeyBindingsTest {

    /**
     * Tests that the number pad moves the cursor in its eight directions and may
     * build track, with or without control.
     */
    @Test
    public void testNumberPadMovesAndMayBuildTrack() {
        Map<KeyCode, TileTransition> numberPad = Map.of(
                KeyCode.NUMPAD1, TileTransition.SOUTH_WEST,
                KeyCode.NUMPAD2, TileTransition.SOUTH,
                KeyCode.NUMPAD3, TileTransition.SOUTH_EAST,
                KeyCode.NUMPAD4, TileTransition.WEST,
                KeyCode.NUMPAD6, TileTransition.EAST,
                KeyCode.NUMPAD7, TileTransition.NORTH_WEST,
                KeyCode.NUMPAD8, TileTransition.NORTH,
                KeyCode.NUMPAD9, TileTransition.NORTH_EAST);

        for (Map.Entry<KeyCode, TileTransition> key : numberPad.entrySet()) {
            for (boolean controlDown : new boolean[]{false, true}) {
                assertEquals(Optional.of(new CursorKeyMove(key.getValue(), true)),
                        MapKeyBindings.cursorMove(key.getKey(), controlDown), key.getKey().toString());
            }
        }
    }

    /**
     * Tests that control and the arrow keys only move the cursor.
     */
    @Test
    public void testControlArrowsOnlyMoveTheCursor() {
        Map<KeyCode, TileTransition> arrows = Map.of(
                KeyCode.UP, TileTransition.NORTH,
                KeyCode.DOWN, TileTransition.SOUTH,
                KeyCode.LEFT, TileTransition.WEST,
                KeyCode.RIGHT, TileTransition.EAST);

        for (Map.Entry<KeyCode, TileTransition> key : arrows.entrySet()) {
            assertEquals(Optional.of(new CursorKeyMove(key.getValue(), false)),
                    MapKeyBindings.cursorMove(key.getKey(), true), key.getKey().toString());
            assertEquals(Optional.empty(), MapKeyBindings.cursorMove(key.getKey(), false), key.getKey().toString());
        }
    }

    /**
     * Tests that other keys do not move the cursor.
     */
    @Test
    public void testOtherKeysDoNotMoveTheCursor() {
        for (KeyCode key : new KeyCode[]{KeyCode.NUMPAD5, KeyCode.NUMPAD0, KeyCode.C, KeyCode.ESCAPE, KeyCode.SPACE}) {
            assertEquals(Optional.empty(), MapKeyBindings.cursorMove(key, false), key.toString());
            assertEquals(Optional.empty(), MapKeyBindings.cursorMove(key, true), key.toString());
        }
    }

    /** Tests the keys that zoom, on the main keys and the number pad. */
    @Test
    public void testZoomKeys() {
        for (KeyCode key : new KeyCode[]{KeyCode.PLUS, KeyCode.EQUALS, KeyCode.ADD}) {
            assertEquals(1, MapKeyBindings.zoomStep(key), key.toString());
        }
        for (KeyCode key : new KeyCode[]{KeyCode.MINUS, KeyCode.SUBTRACT}) {
            assertEquals(-1, MapKeyBindings.zoomStep(key), key.toString());
        }
        assertEquals(0, MapKeyBindings.zoomStep(KeyCode.C));
    }
}
