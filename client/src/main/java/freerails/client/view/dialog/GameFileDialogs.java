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

import freerails.client.i18n.Messages;
import freerails.client.viewmodel.game.GameFilesViewModel;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.TextInputDialog;
import javafx.stage.Stage;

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
        dialog.setTitle(Messages.text("save_game.title"));
        dialog.setHeaderText(Messages.text("save_game.header"));
        dialog.setContentText(Messages.text("save_game.name"));
        dialog.showAndWait().ifPresent(files::save);
    }

    /**
     * Lets the player choose a scenario and asks the server to start a new game with it.
     *
     * @param owner the game window
     * @param files the game files
     */
    public static void showNewGame(Stage owner, GameFilesViewModel files) {
        if (!files.requireScenarios()) {
            return;
        }
        ChoiceDialog<String> dialog = new ChoiceDialog<>(files.scenarios().getFirst(), files.scenarios());
        dialog.initOwner(owner);
        dialog.setTitle(Messages.text("new_game.title"));
        dialog.setHeaderText(Messages.text("new_game.header"));
        dialog.showAndWait().ifPresent(files::newGame);
    }
}
