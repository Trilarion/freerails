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
     * @param descriptionKey the key of the text that says what the command does
     */
    record Shortcut(Command command, KeyCodeCombination keys, String descriptionKey) {

        /**
         * Returns what the command does, for the controls reference.
         *
         * @return the text
         */
        String description() {
            return Messages.text(descriptionKey);
        }
    }

    /** All shortcuts, in the order the controls reference lists them. */
    static final List<Shortcut> SHORTCUTS = List.of(
            shortcut(Command.CONTROLS, KeyCode.F1, "shortcut.controls"),
            shortcut(Command.TERRAIN_INFO, KeyCode.F2, "shortcut.terrain_info"),
            shift(Command.CARGO_CHART, KeyCode.F2, "shortcut.cargo_chart"),
            shortcut(Command.STATION_INFO, KeyCode.F3, "shortcut.station_info"),
            shortcut(Command.TRAIN_LIST, KeyCode.F4, "shortcut.train_list"),
            shift(Command.TRAIN_REPORT, KeyCode.F4, "shortcut.train_report"),
            shortcut(Command.BUILD_TRACK, KeyCode.F5, "shortcut.build_track"),
            shift(Command.UPGRADE_TRACK, KeyCode.F5, "shortcut.upgrade_track"),
            shortcut(Command.BUILD_STATION, KeyCode.F6, "shortcut.build_station"),
            shift(Command.BUILD_INDUSTRY, KeyCode.F6, "shortcut.build_industry"),
            shortcut(Command.REMOVE_TRACK, KeyCode.F7, "shortcut.remove_track"),
            shortcut(Command.INSPECT, KeyCode.F8, "shortcut.inspect"),
            shortcut(Command.BUILD_TRAIN, KeyCode.F9, "shortcut.build_train"),
            shift(Command.BUILD_ENGINE_SHOP, KeyCode.F9, "shortcut.build_engine_shop"),
            shortcut(Command.FULL_SCREEN, KeyCode.F11, "shortcut.full_screen"),
            shortcut(Command.BROKER, KeyCode.F12, "shortcut.broker"),
            shift(Command.REPORTS, KeyCode.F12, "shortcut.reports"),
            control(Command.NEW_GAME, KeyCode.N, "shortcut.new_game"),
            control(Command.SAVE_GAME, KeyCode.S, "shortcut.save_game"),
            control(Command.LOAD_GAME, KeyCode.L, "shortcut.load_game"),
            control(Command.PAUSE, KeyCode.P, "shortcut.pause"),
            control(Command.EXIT_GAME, KeyCode.Q, "shortcut.exit_game"));

    private Shortcuts() {
    }

    /**
     * Returns the keys of the map view, for the controls reference (see
     * {@link freerails.client.view.map.MapKeyBindings}).
     *
     * @return a line for each key
     */
    static List<String> mapViewKeys() {
        return List.of(Messages.text("controls.map.number_pad"), Messages.text("controls.map.arrows"),
                Messages.text("controls.map.center"), Messages.text("controls.map.zoom"),
                Messages.text("controls.map.wheel"), Messages.text("controls.map.escape"));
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
            name.append(Messages.text("key.control")).append('+');
        }
        if (keys.getShift() == KeyCombination.ModifierValue.DOWN) {
            name.append(Messages.text("key.shift")).append('+');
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
        // The names of the keys differ in length between the languages.
        int width = SHORTCUTS.stream().mapToInt(shortcut -> keyName(shortcut.keys()).length()).max().orElse(1);
        String line = "%-" + width + "s  %s%n";
        StringBuilder text = new StringBuilder(Messages.text("controls.window")).append("\n\n");
        for (Shortcut shortcut : SHORTCUTS) {
            text.append(String.format(line, keyName(shortcut.keys()), shortcut.description()));
        }
        // What Tab does, see FocusCycle.
        text.append(String.format(line, "Tab", Messages.text("controls.focus")));
        text.append('\n').append(Messages.text("controls.map")).append("\n\n");
        mapViewKeys().forEach(keys -> text.append(keys).append('\n'));
        return text.toString();
    }

    /**
     * Creates a shortcut of a key without modifiers.
     *
     * @param command the command
     * @param code the key
     * @param descriptionKey the key of the text that says what the command does
     * @return the shortcut
     */
    private static Shortcut shortcut(Command command, KeyCode code, String descriptionKey) {
        return new Shortcut(command, new KeyCodeCombination(code), descriptionKey);
    }

    /**
     * Creates a shortcut of Shift and a key.
     *
     * @param command the command
     * @param code the key
     * @param descriptionKey the key of the text that says what the command does
     * @return the shortcut
     */
    private static Shortcut shift(Command command, KeyCode code, String descriptionKey) {
        return new Shortcut(command, new KeyCodeCombination(code, KeyCombination.SHIFT_DOWN), descriptionKey);
    }

    /**
     * Creates a shortcut of Control and a key.
     *
     * @param command the command
     * @param code the key
     * @param descriptionKey the key of the text that says what the command does
     * @return the shortcut
     */
    private static Shortcut control(Command command, KeyCode code, String descriptionKey) {
        return new Shortcut(command, new KeyCodeCombination(code, KeyCombination.CONTROL_DOWN), descriptionKey);
    }
}
