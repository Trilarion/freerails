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

package freerails.client.view.game;

import freerails.client.i18n.Messages;
import freerails.client.view.game.Shortcuts.Command;
import freerails.client.view.game.Shortcuts.Shortcut;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import org.junit.jupiter.api.Test;


import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the gameplay shortcut table and the rules of its scheme.
 */
public class ShortcutsTest {

    /**
     * Tests that every command has exactly one shortcut.
     */
    @Test
    public void testEveryCommandHasOneShortcut() {
        Set<Command> commands = EnumSet.noneOf(Command.class);
        for (Shortcut shortcut : Shortcuts.SHORTCUTS) {
            assertTrue(commands.add(shortcut.command()), shortcut.command().toString());
        }
        assertEquals(EnumSet.allOf(Command.class), commands);
    }

    /**
     * Tests that no two commands share a key combination.
     */
    @Test
    public void testKeysAreUnique() {
        Set<KeyCodeCombination> keys = new HashSet<>();
        for (Shortcut shortcut : Shortcuts.SHORTCUTS) {
            assertTrue(keys.add(shortcut.keys()), shortcut.keys().toString());
        }
    }

    /**
     * Tests the scheme: function keys alone or with Shift, letters only with Control,
     * F10 left free, and F11 for full screen only.
     */
    @Test
    public void testSchemeRules() {
        for (Shortcut shortcut : Shortcuts.SHORTCUTS) {
            KeyCodeCombination keys = shortcut.keys();
            boolean control = keys.getControl() == KeyCombination.ModifierValue.DOWN;
            assertNotSame(KeyCode.F10, keys.getCode());
            assertEquals(keys.getCode() == KeyCode.F11, shortcut.command() == Command.FULL_SCREEN, keys.toString());
            assertEquals(keys.getCode().isFunctionKey(), !control, keys.toString());
            assertEquals(keys.getCode().isLetterKey(), control, keys.toString());
            assertEquals(KeyCombination.ModifierValue.UP, keys.getAlt(), keys.toString());
            assertEquals(KeyCombination.ModifierValue.UP, keys.getMeta(), keys.toString());
        }
    }

    /**
     * Tests the readable key names.
     */
    @Test
    public void testKeyNames() {
        assertEquals("F1", Shortcuts.keyName(Command.CONTROLS));
        assertEquals("Shift+F5", Shortcuts.keyName(Command.UPGRADE_TRACK));
        assertEquals("Ctrl+S", Shortcuts.keyName(Command.SAVE_GAME));
        assertEquals("Build train... (F9)", Shortcuts.withKey("Build train...", Command.BUILD_TRAIN));
    }

    /**
     * Tests that the controls reference lists every shortcut.
     */
    @Test
    public void testReferenceListsEveryShortcut() {
        String reference = Shortcuts.reference();
        for (Shortcut shortcut : Shortcuts.SHORTCUTS) {
            assertTrue(reference.contains(shortcut.description()), shortcut.description());
            assertTrue(reference.contains(Shortcuts.keyName(shortcut.keys())), shortcut.description());
        }
        for (String line : Shortcuts.mapViewKeys()) {
            assertTrue(reference.contains(line), line);
        }
        assertTrue(reference.contains(Messages.text("controls.focus")));
    }
}
