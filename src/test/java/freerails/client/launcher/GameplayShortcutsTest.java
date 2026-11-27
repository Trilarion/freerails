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

package freerails.client.launcher;

import freerails.client.launcher.GameplayShortcuts.Command;
import freerails.client.launcher.GameplayShortcuts.Shortcut;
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
public class GameplayShortcutsTest extends TestCase {

    /**
     * Tests that every command has exactly one shortcut.
     */
    public void testEveryCommandHasOneShortcut() {
        Set<Command> commands = EnumSet.noneOf(Command.class);
        for (Shortcut shortcut : GameplayShortcuts.SHORTCUTS) {
            assertTrue(shortcut.command().toString(), commands.add(shortcut.command()));
        }
        assertEquals(EnumSet.allOf(Command.class), commands);
    }

    /**
     * Tests that no two commands share a key combination.
     */
    public void testKeysAreUnique() {
        Set<KeyCodeCombination> keys = new HashSet<>();
        for (Shortcut shortcut : GameplayShortcuts.SHORTCUTS) {
            assertTrue(shortcut.keys().toString(), keys.add(shortcut.keys()));
        }
    }

    /**
     * Tests the scheme: function keys alone or with Shift, letters only with Control,
     * and F10 and F11 left free.
     */
    public void testSchemeRules() {
        for (Shortcut shortcut : GameplayShortcuts.SHORTCUTS) {
            KeyCodeCombination keys = shortcut.keys();
            boolean control = keys.getControl() == KeyCombination.ModifierValue.DOWN;
            assertNotSame(KeyCode.F10, keys.getCode());
            assertNotSame(KeyCode.F11, keys.getCode());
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
        assertEquals("F1", GameplayShortcuts.keyName(Command.CONTROLS));
        assertEquals("Shift+F5", GameplayShortcuts.keyName(Command.UPGRADE_TRACK));
        assertEquals("Ctrl+S", GameplayShortcuts.keyName(Command.SAVE_GAME));
        assertEquals("Build train... (F9)", GameplayShortcuts.withKey("Build train...", Command.BUILD_TRAIN));
    }

    /**
     * Tests that the controls reference lists every shortcut.
     */
    public void testReferenceListsEveryShortcut() {
        String reference = GameplayShortcuts.reference();
        for (Shortcut shortcut : GameplayShortcuts.SHORTCUTS) {
            assertTrue(shortcut.description(), reference.contains(shortcut.description()));
            assertTrue(shortcut.description(), reference.contains(GameplayShortcuts.keyName(shortcut.keys())));
        }
        for (String line : GameplayShortcuts.MAP_VIEW_KEYS) {
            assertTrue(line, reference.contains(line));
        }
    }
}
