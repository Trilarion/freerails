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

import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;

import java.util.List;

/**
 * The window-wide keyboard shortcuts of the gameplay window, in one table. The window
 * installs its accelerators from it, and button tooltips, menu items, and the controls
 * reference read their keys from it.
 *
 * <p>The scheme: function keys open sidebar tabs, select map modes, and start build
 * actions, in the keyboard's blocks of four (F1-F4 look, F5-F8 map mode, F9-F12
 * business); Shift gives a related variant. Control and a letter handle the game itself.
 * F11 switches full screen, as in other programs, and F10 (menu bar) stays free. Plain letters are only used inside a
 * context, such as the map view or the train report (see {@link freerails.client.view.map.MapKeyBindings}).
 */
final class Shortcuts {

    /**
     * A command of the gameplay window that has a shortcut.
     */
    enum Command {
        /** Shows the keyboard reference. */
        CONTROLS,
        /** Selects the terrain info tab. */
        TERRAIN_INFO,
        /** Shows the cargo chart. */
        CARGO_CHART,
        /** Selects the station info tab. */
        STATION_INFO,
        /** Selects the train list tab. */
        TRAIN_LIST,
        /** Shows the report of the selected train. */
        TRAIN_REPORT,
        /** Selects the build track mode. */
        BUILD_TRACK,
        /** Selects the upgrade track mode. */
        UPGRADE_TRACK,
        /** Selects the build station mode. */
        BUILD_STATION,
        /** Builds an industry on the cursor tile. */
        BUILD_INDUSTRY,
        /** Selects the bulldoze mode. */
        REMOVE_TRACK,
        /** Selects the inspect mode. */
        INSPECT,
        /** Builds a train. */
        BUILD_TRAIN,
        /** Builds an engine shop. */
        BUILD_ENGINE_SHOP,
        /** Selects the broker tab. */
        BROKER,
        /** Selects the reports tab. */
        REPORTS,
        /** Starts a new game. */
        NEW_GAME,
        /** Saves the game. */
        SAVE_GAME,
        /** Loads a saved game. */
        LOAD_GAME,
        /** Switches between full screen and a window. */
        FULL_SCREEN,
        /** Pauses or resumes the game. */
        PAUSE,
        /** Exits the game. */
        EXIT_GAME
    }

    /**
     * A shortcut of a command.
     *
     * @param command the command
     * @param keys the key combination
     * @param description what the command does, for the controls reference
     */
    record Shortcut(Command command, KeyCodeCombination keys, String description) {
    }

    /** All shortcuts, in the order the controls reference lists them. */
    static final List<Shortcut> SHORTCUTS = List.of(
            shortcut(Command.CONTROLS, KeyCode.F1, "Show this keyboard reference"),
            shortcut(Command.TERRAIN_INFO, KeyCode.F2, "Terrain info tab"),
            shift(Command.CARGO_CHART, KeyCode.F2, "Cargo chart"),
            shortcut(Command.STATION_INFO, KeyCode.F3, "Station info tab"),
            shortcut(Command.TRAIN_LIST, KeyCode.F4, "Train list tab"),
            shift(Command.TRAIN_REPORT, KeyCode.F4, "Report of the selected train"),
            shortcut(Command.BUILD_TRACK, KeyCode.F5, "Build track mode"),
            shift(Command.UPGRADE_TRACK, KeyCode.F5, "Upgrade track mode"),
            shortcut(Command.BUILD_STATION, KeyCode.F6, "Build station mode"),
            shift(Command.BUILD_INDUSTRY, KeyCode.F6, "Build an industry on the cursor tile"),
            shortcut(Command.REMOVE_TRACK, KeyCode.F7, "Bulldoze mode"),
            shortcut(Command.INSPECT, KeyCode.F8, "Inspect mode"),
            shortcut(Command.BUILD_TRAIN, KeyCode.F9, "Build a train"),
            shift(Command.BUILD_ENGINE_SHOP, KeyCode.F9, "Build an engine shop"),
            shortcut(Command.FULL_SCREEN, KeyCode.F11, "Switch full screen on or off"),
            shortcut(Command.BROKER, KeyCode.F12, "Broker tab"),
            shift(Command.REPORTS, KeyCode.F12, "Reports tab"),
            control(Command.NEW_GAME, KeyCode.N, "New game"),
            control(Command.SAVE_GAME, KeyCode.S, "Save game"),
            control(Command.LOAD_GAME, KeyCode.L, "Load game"),
            control(Command.PAUSE, KeyCode.P, "Pause or resume the game (host only)"),
            control(Command.EXIT_GAME, KeyCode.Q, "Exit game"));

    /** The keys of the map view, for the controls reference (see {@link freerails.client.view.map.MapKeyBindings}). */
    static final List<String> MAP_VIEW_KEYS = List.of(
            "Number pad: move the cursor and build track",
            "Ctrl+Arrow keys: move the cursor",
            "C: center the map on the cursor",
            "+ and -: zoom in and out around the cursor",
            "Ctrl+Mouse wheel: zoom in and out around the mouse pointer",
            "Esc: cancel the track preview");

    /** What Tab does, for the controls reference (see {@link FocusCycle}). */
    static final String FOCUS_KEYS =
            "move the focus between the map view and the selected tab (Shift+Tab: backwards)";

    private Shortcuts() {
    }

    /**
     * Returns the key combination of a command.
     *
     * @param command the command
     * @return its key combination
     * @throws IllegalArgumentException if the command has no shortcut
     */
    static KeyCodeCombination keys(Command command) {
        return SHORTCUTS.stream().filter(shortcut -> shortcut.command() == command)
                .findFirst().map(Shortcut::keys)
                .orElseThrow(() -> new IllegalArgumentException("No shortcut for " + command));
    }

    /**
     * Returns the readable name of a key combination, such as "Shift+F5" or "Ctrl+S".
     *
     * @param keys the key combination
     * @return its readable name
     */
    static String keyName(KeyCodeCombination keys) {
        StringBuilder name = new StringBuilder();
        if (keys.getControl() == KeyCombination.ModifierValue.DOWN) {
            name.append("Ctrl+");
        }
        if (keys.getShift() == KeyCombination.ModifierValue.DOWN) {
            name.append("Shift+");
        }
        return name.append(keys.getCode().getName()).toString();
    }

    /**
     * Returns the readable name of a command's shortcut.
     *
     * @param command the command
     * @return its readable key name
     */
    static String keyName(Command command) {
        return keyName(keys(command));
    }

    /**
     * Returns a text with its command's shortcut appended in parentheses.
     *
     * @param text label or tooltip text
     * @param command the command
     * @return the text with its key name
     */
    static String withKey(String text, Command command) {
        return text + " (" + keyName(command) + ')';
    }

    /**
     * Returns the keyboard reference shown by {@link Command#CONTROLS}.
     *
     * @return the keyboard reference text
     */
    static String reference() {
        StringBuilder text = new StringBuilder("Anywhere in the game window\n\n");
        for (Shortcut shortcut : SHORTCUTS) {
            text.append(String.format("%-10s %s%n", keyName(shortcut.keys()), shortcut.description()));
        }
        text.append(String.format("%-10s %s%n", "Tab", FOCUS_KEYS));
        text.append("\nOn the map view\n\n");
        MAP_VIEW_KEYS.forEach(line -> text.append(line).append('\n'));
        return text.toString();
    }

    /**
     * Creates a shortcut of a key without modifiers.
     *
     * @param command the command
     * @param code the key
     * @param description what the command does
     * @return the shortcut
     */
    private static Shortcut shortcut(Command command, KeyCode code, String description) {
        return new Shortcut(command, new KeyCodeCombination(code), description);
    }

    /**
     * Creates a shortcut of Shift and a key.
     *
     * @param command the command
     * @param code the key
     * @param description what the command does
     * @return the shortcut
     */
    private static Shortcut shift(Command command, KeyCode code, String description) {
        return new Shortcut(command, new KeyCodeCombination(code, KeyCombination.SHIFT_DOWN), description);
    }

    /**
     * Creates a shortcut of Control and a key.
     *
     * @param command the command
     * @param code the key
     * @param description what the command does
     * @return the shortcut
     */
    private static Shortcut control(Command command, KeyCode code, String description) {
        return new Shortcut(command, new KeyCodeCombination(code, KeyCombination.CONTROL_DOWN), description);
    }
}
