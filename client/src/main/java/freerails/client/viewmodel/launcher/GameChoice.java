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
    // Stops following the lists of the current server.
    private Runnable unfollow = () -> {};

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
     * Returns the scenarios of the connected server.
     *
     * @return the scenario names
     */
    public ObservableList<String> scenarios() {
        return scenarios;
    }

    /**
     * Returns the saved games of the connected server.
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
    public void clear() {
        selectedScenario.set(null);
        selectedSavedGame.set(null);
    }

    /**
     * Keeps the games equal to those of a server's lists, instead of those of a server followed
     * before, and selects the first scenario once there is one, unless something is selected.
     *
     * @param sourceScenarios the scenarios to follow
     * @param sourceSavedGames the saved games to follow
     * @param changed runs after each change
     */
    void follow(ObservableList<String> sourceScenarios, ObservableList<String> sourceSavedGames, Runnable changed) {
        unfollow.run();
        clear();
        ListChangeListener<String> listener = change -> {
            update(sourceScenarios, sourceSavedGames);
            changed.run();
        };
        sourceScenarios.addListener(listener);
        sourceSavedGames.addListener(listener);
        unfollow = () -> {
            sourceScenarios.removeListener(listener);
            sourceSavedGames.removeListener(listener);
        };
        update(sourceScenarios, sourceSavedGames);
    }

    /**
     * Takes over changed lists; a selected game that is gone is no longer selected.
     *
     * @param newScenarios the scenarios
     * @param newSavedGames the saved games
     */
    private void update(List<String> newScenarios, List<String> newSavedGames) {
        if (!scenarios.equals(newScenarios)) {
            scenarios.setAll(newScenarios);
        }
        if (!savedGames.equals(newSavedGames)) {
            savedGames.setAll(newSavedGames);
        }
        if (selectedScenario.get() != null && !scenarios.contains(selectedScenario.get())) {
            selectedScenario.set(null);
        }
        if (selectedSavedGame.get() != null && !savedGames.contains(selectedSavedGame.get())) {
            selectedSavedGame.set(null);
        }
        if (!isMade() && !scenarios.isEmpty()) {
            selectedScenario.set(scenarios.getFirst());
        }
    }
}
