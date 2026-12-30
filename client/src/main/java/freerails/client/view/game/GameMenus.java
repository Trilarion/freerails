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
import freerails.client.settings.Language;
import freerails.client.settings.MapStyle;
import freerails.client.view.game.Shortcuts.Command;
import freerails.client.viewmodel.LanguageLabels;
import freerails.client.viewmodel.game.GameViewModel;
import freerails.client.viewmodel.map.GameOptions;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.scene.control.CheckMenuItem;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.ToggleGroup;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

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
     * @param game the game, whose options the menus show
     * @param actions the action of each command
     * @param renameRailroad opens the dialog that renames the player's railroad
     * @param serverConsole shows the server console
     * @param manual opens the player manual
     * @param about shows the dialog about the program
     * @return the menu bar
     */
    static MenuBar create(GameViewModel game, Map<Command, Runnable> actions, Runnable renameRailroad,
                          Runnable serverConsole, Runnable manual, Runnable about) {
        MenuBar menuBar = new MenuBar();
        menuBar.getMenus().setAll(gameMenu(game, actions, renameRailroad, serverConsole),
                helpMenu(actions, manual, about));
        return menuBar;
    }

    /**
     * Creates the game menu.
     *
     * @param game the game
     * @param actions the actions
     * @param renameRailroad opens the dialog that renames the player's railroad
     * @param serverConsole shows the server console, where every user joins or leaves the game and
     *                      the host manages the seats
     * @return the menu
     */
    private static Menu gameMenu(GameViewModel game, Map<Command, Runnable> actions, Runnable renameRailroad,
                                 Runnable serverConsole) {
        Menu menu = new Menu(Messages.text("menu.game"));
        // The game speed is chosen in the status bar (SpeedControls).
        MenuItem newGame = item(Messages.text("menu.new_game"), Command.NEW_GAME, actions);
        MenuItem loadGame = item(Messages.text("menu.load_game"), Command.LOAD_GAME, actions);
        MenuItem saveGame = item(Messages.text("menu.save_game"), Command.SAVE_GAME, actions);
        // Only the host may start, load, and save games.
        for (MenuItem hostOnly : List.of(newGame, loadGame, saveGame)) {
            hostOnly.disableProperty().bind(game.hostProperty().not());
        }
        MenuItem rename = new MenuItem(Messages.text("menu.rename_railroad"));
        rename.setOnAction(event -> renameRailroad.run());
        rename.disableProperty().bind(game.viewModelsProperty().isNull());
        MenuItem console = new MenuItem(Messages.text("menu.server_console"));
        console.setOnAction(event -> serverConsole.run());
        menu.getItems().setAll(newGame, loadGame, saveGame,
                new SeparatorMenuItem(),
                rename,
                console,
                optionsMenu(game.gameOptions()),
                new SeparatorMenuItem(),
                item(Messages.text("menu.exit_game"), Command.EXIT_GAME, actions));
        return menu;
    }

    /**
     * Creates the menu of the options: what the map shows and how it looks, the diagnostics, the sounds,
     * full screen, and the language.
     *
     * @param options the options
     * @return the menu
     */
    private static Menu optionsMenu(GameOptions options) {
        Menu menu = new Menu(Messages.text("menu.options"));
        CheckMenuItem fullScreen = toggle(Messages.text("menu.full_screen"), options.fullScreenProperty());
        fullScreen.setAccelerator(Shortcuts.keys(Command.FULL_SCREEN));
        menu.getItems().setAll(
                mapStyleMenu(options.mapStyleProperty()),
                toggle(Messages.text("menu.show_cargo"), options.showCargoAtStationsProperty()),
                toggle(Messages.text("menu.show_station_names"), options.showStationNamesProperty()),
                toggle(Messages.text("menu.show_station_influence"), options.showStationBordersProperty()),
                toggle(Messages.text("menu.show_diagnostics"), options.showDiagnosticsProperty()),
                toggle(Messages.text("menu.play_sounds"), options.playSoundsProperty()),
                fullScreen,
                languageMenu(options.languageProperty()));
        return menu;
    }

    /**
     * Creates the menu of the looks of the map, of which one is selected.
     *
     * @param option the option
     * @return the menu
     */
    private static Menu mapStyleMenu(ObjectProperty<MapStyle> option) {
        Menu menu = new Menu(Messages.text("menu.map_style"));
        menu.getItems().setAll(choices(option, MapStyle.values(), style -> switch (style) {
            case NATURAL -> Messages.text("menu.map_style.natural");
            case VINTAGE -> Messages.text("menu.map_style.vintage");
        }));
        return menu;
    }

    /**
     * Creates the menu of the languages, of which one is selected. The names are those of the languages
     * themselves, so that a user who chose a wrong one finds the way back.
     *
     * @param option the option
     * @return the menu
     */
    private static Menu languageMenu(ObjectProperty<Language> option) {
        Menu menu = new Menu(Messages.text("menu.language"));
        menu.getItems().setAll(choices(option, Language.values(), LanguageLabels::of));
        MenuItem note = new MenuItem(Messages.text("language.restart"));
        note.setDisable(true);
        menu.getItems().addAll(new SeparatorMenuItem(), note);
        return menu;
    }

    /**
     * Creates an item for each value of an option, of which the one of the current value is selected.
     *
     * @param option the option
     * @param values the values
     * @param label describes a value
     * @param <T> the type of the values
     * @return the items
     */
    private static <T> List<MenuItem> choices(ObjectProperty<T> option, T[] values, Function<T, String> label) {
        List<MenuItem> items = new ArrayList<>();
        ToggleGroup group = new ToggleGroup();
        for (T value : values) {
            RadioMenuItem item = new RadioMenuItem(label.apply(value));
            item.setToggleGroup(group);
            item.setSelected(option.get() == value);
            item.setOnAction(event -> option.set(value));
            option.addListener((observable, oldValue, newValue) -> item.setSelected(newValue == value));
            items.add(item);
        }
        return items;
    }

    /**
     * Creates the help menu.
     *
     * @param actions the actions
     * @param manual opens the player manual
     * @param about shows the dialog about the program
     * @return the menu
     */
    private static Menu helpMenu(Map<Command, Runnable> actions, Runnable manual, Runnable about) {
        Menu menu = new Menu(Messages.text("menu.help"));
        MenuItem manualItem = new MenuItem(Messages.text("menu.manual"));
        manualItem.setOnAction(event -> manual.run());
        MenuItem aboutItem = new MenuItem(Messages.text("menu.about"));
        aboutItem.setOnAction(event -> about.run());
        menu.getItems().setAll(manualItem,
                item(Messages.text("menu.controls"), Command.CONTROLS, actions),
                item(Messages.text("menu.cargo_chart"), Command.CARGO_CHART, actions),
                new SeparatorMenuItem(),
                aboutItem);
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
