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
import junit.framework.TestCase;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

/**
 * Tests the gameplay shortcut table and the rules of its scheme.
 */
public class ShortcutsTest extends TestCase {

    /**
     * Tests that every command has exactly one shortcut.
     */
    public void testEveryCommandHasOneShortcut() {
        Set<Command> commands = EnumSet.noneOf(Command.class);
        for (Shortcut shortcut : Shortcuts.SHORTCUTS) {
            assertTrue(shortcut.command().toString(), commands.add(shortcut.command()));
        }
        assertEquals(EnumSet.allOf(Command.class), commands);
    }

    /**
     * Tests that no two commands share a key combination.
     */
    public void testKeysAreUnique() {
        Set<KeyCodeCombination> keys = new HashSet<>();
        for (Shortcut shortcut : Shortcuts.SHORTCUTS) {
            assertTrue(shortcut.keys().toString(), keys.add(shortcut.keys()));
        }
    }

    /**
     * Tests the scheme: function keys alone or with Shift, letters only with Control,
     * F10 left free, and F11 for full screen only.
     */
    public void testSchemeRules() {
        for (Shortcut shortcut : Shortcuts.SHORTCUTS) {
            KeyCodeCombination keys = shortcut.keys();
            boolean control = keys.getControl() == KeyCombination.ModifierValue.DOWN;
            assertNotSame(KeyCode.F10, keys.getCode());
            assertEquals(keys.toString(), keys.getCode() == KeyCode.F11, shortcut.command() == Command.FULL_SCREEN);
            assertEquals(keys.toString(), keys.getCode().isFunctionKey(), !control);
            assertEquals(keys.toString(), keys.getCode().isLetterKey(), control);
            assertEquals(keys.toString(), KeyCombination.ModifierValue.UP, keys.getAlt());
            assertEquals(keys.toString(), KeyCombination.ModifierValue.UP, keys.getMeta());
        }
    }

    /**
     * Tests the readable key names.
     */
    public void testKeyNames() {
        assertEquals("F1", Shortcuts.keyName(Command.CONTROLS));
        assertEquals("Shift+F5", Shortcuts.keyName(Command.UPGRADE_TRACK));
        assertEquals("Ctrl+S", Shortcuts.keyName(Command.SAVE_GAME));
        assertEquals("Build train... (F9)", Shortcuts.withKey("Build train...", Command.BUILD_TRAIN));
    }

    /**
     * Tests that the controls reference lists every shortcut.
     */
    public void testReferenceListsEveryShortcut() {
        String reference = Shortcuts.reference();
        for (Shortcut shortcut : Shortcuts.SHORTCUTS) {
            assertTrue(shortcut.description(), reference.contains(shortcut.description()));
            assertTrue(shortcut.description(), reference.contains(Shortcuts.keyName(shortcut.keys())));
        }
        for (String line : Shortcuts.mapViewKeys()) {
            assertTrue(line, reference.contains(line));
        }
        assertTrue(reference.contains(Messages.text("controls.focus")));
    }
}
