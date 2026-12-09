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

package freerails.client.viewmodel.launcher;

import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;

import java.util.List;

/**
 * The choice of the game to play: a scenario or a saved game, never both. Confined to the user
 * interface thread.
 */
public final class GameChoice {

    private final ObservableList<String> scenarios = FXCollections.observableArrayList();
    private final ObservableList<String> savedGames = FXCollections.observableArrayList();
    private final StringProperty selectedScenario = new SimpleStringProperty(this, "selectedScenario");
    private final StringProperty selectedSavedGame = new SimpleStringProperty(this, "selectedSavedGame");

    /** Creates a choice with nothing to choose yet. */
    GameChoice() {
        selectedScenario.addListener((observable, oldValue, newValue) -> {
            if (newValue != null) {
                selectedSavedGame.set(null);
            }
        });
        selectedSavedGame.addListener((observable, oldValue, newValue) -> {
            if (newValue != null) {
                selectedScenario.set(null);
            }
        });
    }

    /**
     * Returns the scenarios: on the lobby page those of the server, in the server-only role those
     * of the local server.
     *
     * @return the scenario names
     */
    public ObservableList<String> scenarios() {
        return scenarios;
    }

    /**
     * Returns the saved games, from the same place as the scenarios.
     *
     * @return the saved-game names
     */
    public ObservableList<String> savedGames() {
        return savedGames;
    }

    /**
     * Returns the selected scenario; selecting one clears the selected saved game.
     *
     * @return the property
     */
    public StringProperty selectedScenarioProperty() {
        return selectedScenario;
    }

    /**
     * Returns the selected saved game; selecting one clears the selected scenario.
     *
     * @return the property
     */
    public StringProperty selectedSavedGameProperty() {
        return selectedSavedGame;
    }

    /**
     * Returns whether a scenario or a saved game is selected.
     *
     * @return whether a game is selected
     */
    boolean isMade() {
        return selectedScenario.get() != null || selectedSavedGame.get() != null;
    }

    /** Selects nothing. */
    void clear() {
        selectedScenario.set(null);
        selectedSavedGame.set(null);
    }

    /**
     * Shows the games of a server and selects the first scenario, or the first saved game without
     * scenarios, unless something is selected.
     *
     * @param scenarioNames the scenarios
     * @param savedGameNames the saved games
     */
    void show(List<String> scenarioNames, List<String> savedGameNames) {
        scenarios.setAll(scenarioNames);
        savedGames.setAll(savedGameNames);
        if (isMade()) {
            return;
        }
        if (!scenarios.isEmpty()) {
            selectedScenario.set(scenarios.getFirst());
        } else if (!savedGames.isEmpty()) {
            selectedSavedGame.set(savedGames.getFirst());
        }
    }

    /**
     * Keeps the games equal to those of a server's lists.
     *
     * @param sourceScenarios the scenarios to follow
     * @param sourceSavedGames the saved games to follow
     * @param changed runs after each change
     */
    void follow(ObservableList<String> sourceScenarios, ObservableList<String> sourceSavedGames, Runnable changed) {
        keepEqual(scenarios, sourceScenarios, changed);
        keepEqual(savedGames, sourceSavedGames, changed);
    }

    /**
     * Keeps a list equal to a source list.
     *
     * @param target the list to fill
     * @param source the list to follow
     * @param changed runs after each change
     */
    private static void keepEqual(ObservableList<String> target, ObservableList<String> source, Runnable changed) {
        target.setAll(source);
        source.addListener((ListChangeListener<String>) change -> {
            target.setAll(source);
            changed.run();
        });
    }
}
