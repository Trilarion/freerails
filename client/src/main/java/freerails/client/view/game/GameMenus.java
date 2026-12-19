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

import freerails.client.view.game.Shortcuts.Command;
import freerails.client.viewmodel.game.GameViewModel;
import freerails.model.simulation.Speed;
import freerails.client.viewmodel.map.GameOptions;
import javafx.beans.property.BooleanProperty;
import javafx.scene.control.CheckMenuItem;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.ToggleGroup;

import java.util.List;
import java.util.Map;

/**
 * The menu bar of the game window. Its items run the same actions as the shortcuts; the
 * toggles are bound to the game options in both directions.
 */
final class GameMenus {

    private GameMenus() {
    }

    /**
     * Creates the menu bar.
     *
     * @param game the game, whose speed and options the menus show
     * @param actions the action of each command
     * @param serverConsole shows the server console
     * @return the menu bar
     */
    static MenuBar create(GameViewModel game, Map<Command, Runnable> actions, Runnable serverConsole) {
        MenuBar menuBar = new MenuBar();
        menuBar.getMenus().setAll(gameMenu(game, actions, serverConsole), helpMenu(actions));
        return menuBar;
    }

    /**
     * Creates the game menu.
     *
     * @param game the game
     * @param actions the actions
     * @param serverConsole shows the server console, where every user joins or leaves the game and
     *                      the host manages the seats
     * @return the menu
     */
    private static Menu gameMenu(GameViewModel game, Map<Command, Runnable> actions, Runnable serverConsole) {
        Menu menu = new Menu("Game");
        Menu speedMenu = new Menu("Game speed");
        speedMenu.setOnShowing(event -> populateSpeedMenu(speedMenu, game));
        // A menu without items does not open.
        speedMenu.getItems().add(new MenuItem());
        MenuItem newGame = item("New Game...", Command.NEW_GAME, actions);
        MenuItem loadGame = item("Load Game...", Command.LOAD_GAME, actions);
        MenuItem saveGame = item("Save Game...", Command.SAVE_GAME, actions);
        // Only the host may start, load, and save games.
        for (MenuItem hostOnly : List.of(newGame, loadGame, saveGame)) {
            hostOnly.disableProperty().bind(game.hostProperty().not());
        }
        MenuItem console = new MenuItem("Server console...");
        console.setOnAction(event -> serverConsole.run());
        menu.getItems().setAll(newGame, loadGame, saveGame,
                new SeparatorMenuItem(),
                speedMenu,
                item("Pause / Resume", Command.PAUSE, actions),
                new SeparatorMenuItem(),
                console,
                optionsMenu(game.gameOptions()),
                new SeparatorMenuItem(),
                item("Exit Game...", Command.EXIT_GAME, actions));
        return menu;
    }

    /**
     * Shows the game speeds; only the host may choose one.
     *
     * @param speedMenu the menu
     * @param game the game
     */
    private static void populateSpeedMenu(Menu speedMenu, GameViewModel game) {
        speedMenu.getItems().clear();
        if (game.viewModelsProperty().get() == null) {
            return;
        }
        ToggleGroup group = new ToggleGroup();
        for (Speed speed : Speed.values()) {
            RadioMenuItem item = new RadioMenuItem(switch (speed) {
                case PAUSE -> "Paused";
                case SLOW -> "Slow";
                case MODERATE -> "Moderate";
                case FAST -> "Fast";
            });
            item.setToggleGroup(group);
            item.setSelected(speed == game.speedProperty().get());
            item.setDisable(!game.hostProperty().get());
            item.setOnAction(event -> game.setSpeed(speed));
            speedMenu.getItems().add(item);
        }
    }

    /**
     * Creates the menu of the options: what the map shows, the sounds, and full screen.
     *
     * @param options the options
     * @return the menu
     */
    private static Menu optionsMenu(GameOptions options) {
        Menu menu = new Menu("Options");
        CheckMenuItem fullScreen = toggle("Full screen", options.fullScreenProperty());
        fullScreen.setAccelerator(Shortcuts.keys(Command.FULL_SCREEN));
        menu.getItems().setAll(
                toggle("Show cargo at stations", options.showCargoAtStationsProperty()),
                toggle("Show station names", options.showStationNamesProperty()),
                toggle("Show station influence", options.showStationBordersProperty()),
                toggle("Play sounds", options.playSoundsProperty()),
                fullScreen);
        return menu;
    }

    /**
     * Creates the help menu.
     *
     * @param actions the actions
     * @return the menu
     */
    private static Menu helpMenu(Map<Command, Runnable> actions) {
        Menu menu = new Menu("Help");
        menu.getItems().add(item("Controls", Command.CONTROLS, actions));
        return menu;
    }

    /**
     * Creates an item that runs a command and shows its shortcut.
     *
     * @param text the text
     * @param command the command
     * @param actions the actions
     * @return the item
     */
    private static MenuItem item(String text, Command command, Map<Command, Runnable> actions) {
        MenuItem item = new MenuItem(text);
        item.setAccelerator(Shortcuts.keys(command));
        item.setOnAction(event -> actions.get(command).run());
        return item;
    }

    /**
     * Creates a toggle bound to an option.
     *
     * @param text the text
     * @param option the option
     * @return the toggle
     */
    private static CheckMenuItem toggle(String text, BooleanProperty option) {
        CheckMenuItem item = new CheckMenuItem(text);
        item.selectedProperty().bindBidirectional(option);
        return item;
    }
}
