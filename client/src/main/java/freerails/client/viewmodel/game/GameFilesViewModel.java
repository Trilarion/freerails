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

package freerails.client.viewmodel.game;

import freerails.client.concurrent.UiExecutor;
import freerails.client.i18n.Messages;
import freerails.client.viewmodel.UiResults;
import freerails.client.service.notification.MapMessages;
import freerails.client.service.game.ServerCommands;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * The scenarios and saved games of the server, and saving, loading, and starting games.
 * Confined to the user interface thread.
 */
public final class GameFilesViewModel {

    private final ServerCommands commands;
    private final MapMessages messages;
    private final UiExecutor ui;
    private final Consumer<String> errors;
    private final ObservableList<String> scenarios = FXCollections.observableArrayList();
    private final ObservableList<String> savedGames = FXCollections.observableArrayList();
    private final IntegerProperty extraSeats = new SimpleIntegerProperty(this, "extraSeats", 0);
    private final IntegerProperty computerRailroads = new SimpleIntegerProperty(this, "computerRailroads", 0);

    /**
     * Creates the view model.
     *
     * @param commands sends the commands to the server
     * @param messages shows that a game is saved
     * @param ui the user interface thread
     * @param errors shows an error to the player
     */
    public GameFilesViewModel(ServerCommands commands, MapMessages messages, UiExecutor ui, Consumer<String> errors) {
        this.commands = Objects.requireNonNull(commands, "actions");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.ui = Objects.requireNonNull(ui, "ui");
        this.errors = Objects.requireNonNull(errors, "errors");
    }

    /**
     * Returns the server's scenarios.
     *
     * @return the scenario names
     */
    public ObservableList<String> scenarios() {
        return scenarios;
    }

    /**
     * Returns the server's saved games.
     *
     * @return the saved-game names
     */
    public ObservableList<String> savedGames() {
        return savedGames;
    }

    /**
     * Shows the lists the server sent.
     *
     * @param scenarioNames the scenario names
     * @param savedGameNames the saved-game names
     */
    public void gameListsChanged(List<String> scenarioNames, List<String> savedGameNames) {
        scenarios.setAll(scenarioNames);
        savedGames.setAll(savedGameNames);
    }

    /**
     * Asks the server for its lists.
     */
    public void refresh() {
        UiResults.handle(commands.refreshGameLists(), ui, ignored -> {}, errors);
    }

    /**
     * Asks the server to save the game.
     *
     * @param name the name of the saved game
     */
    public void save(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) {
            errors.accept(Messages.text("save_game.no_name"));
            return;
        }
        messages.showQuickMessage(Messages.text("save_game.saving", trimmed));
        UiResults.handle(commands.saveGame(trimmed), ui, ignored -> {}, errors);
    }

    /**
     * Asks the server to load a saved game.
     *
     * @param name the saved game, or {@code null} if none is selected
     */
    public void load(String name) {
        if (name == null) {
            errors.accept(Messages.text("load_game.none_selected"));
            return;
        }
        UiResults.handle(commands.loadGame(name), ui, ignored -> {}, errors);
    }

    /**
     * Returns whether there are scenarios to start a new game from, and tells the player if not.
     *
     * @return whether there is a scenario
     */
    public boolean requireScenarios() {
        if (scenarios.isEmpty()) {
            errors.accept(Messages.text("new_game.no_scenarios"));
            return false;
        }
        return true;
    }

    /**
     * Asks the server to start a new game.
     *
     * @param scenario the scenario
     */
    public void newGame(String scenario) {
        UiResults.handle(commands.newGame(Objects.requireNonNull(scenario, "scenario"), extraSeats.get(),
                computerRailroads.get()), ui, ignored -> {}, errors);
    }

    /**
     * Returns the number of open seats a new game gets besides those of the users who joined,
     * which latecomers can take. Only the host starts games.
     *
     * @return the property
     */
    public IntegerProperty extraSeatsProperty() {
        return extraSeats;
    }

    /**
     * Returns the number of computer-controlled railroads that are added to a new game.
     *
     * @return the property
     */
    public IntegerProperty computerRailroadsProperty() {
        return computerRailroads;
    }
}
