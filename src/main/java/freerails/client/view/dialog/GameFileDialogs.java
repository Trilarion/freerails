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

package freerails.client.view.dialog;

import freerails.client.viewmodel.game.GameFilesViewModel;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.TextInputDialog;
import javafx.stage.Stage;

import java.util.function.Consumer;

/**
 * The dialogs that save a game and start a new one.
 */
public final class GameFileDialogs {

    private GameFileDialogs() {
    }

    /**
     * Asks for the name of the saved game and asks the server to save the game.
     *
     * @param owner the game window
     * @param files the game files
     * @param defaultName the name proposed
     */
    public static void showSaveGame(Stage owner, GameFilesViewModel files, String defaultName) {
        TextInputDialog dialog = new TextInputDialog(defaultName);
        dialog.initOwner(owner);
        dialog.setTitle("Save Game");
        dialog.setHeaderText("Save the current game");
        dialog.setContentText("Save game name:");
        dialog.showAndWait().ifPresent(files::save);
    }

    /**
     * Lets the player choose a scenario and asks the server to start a new game with it.
     *
     * @param owner the game window
     * @param files the game files
     * @param errors shows an error to the player
     */
    public static void showNewGame(Stage owner, GameFilesViewModel files, Consumer<String> errors) {
        if (files.scenarios().isEmpty()) {
            errors.accept("No scenarios are available.");
            return;
        }
        ChoiceDialog<String> dialog = new ChoiceDialog<>(files.scenarios().getFirst(), files.scenarios());
        dialog.initOwner(owner);
        dialog.setTitle("New Game");
        dialog.setHeaderText("Choose a scenario for the new game");
        dialog.showAndWait().ifPresent(files::newGame);
    }
}
