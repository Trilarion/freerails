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
import javafx.beans.binding.Bindings;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.ListView;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * The dialog that loads a saved game of the server. Its list follows the server's saved games.
 */
public final class LoadGameDialog {

    private LoadGameDialog() {
    }

    /**
     * Shows the server's saved games and asks the server to load the chosen one.
     *
     * @param owner the game window
     * @param files the game files
     */
    public static void show(Stage owner, GameFilesViewModel files) {
        ButtonType load = new ButtonType(Messages.text("load_game.load"), ButtonBar.ButtonData.OK_DONE);
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle(Messages.text("load_game.title"));
        dialog.setHeaderText(Messages.text("load_game.header"));
        dialog.getDialogPane().getButtonTypes().setAll(load, ButtonType.CANCEL);

        ListView<String> savedGames = new ListView<>(files.savedGames());
        savedGames.setPrefSize(360, 240);
        Button refresh = new Button(Messages.text("load_game.refresh"));
        refresh.setOnAction(event -> files.refresh());
        VBox content = new VBox(8, savedGames, refresh);
        VBox.setVgrow(savedGames, Priority.ALWAYS);
        dialog.getDialogPane().setContent(content);
        Node loadButton = dialog.getDialogPane().lookupButton(load);
        loadButton.disableProperty().bind(Bindings.isNull(savedGames.getSelectionModel().selectedItemProperty()));
        files.refresh();

        dialog.showAndWait().filter(button -> button == load)
                .ifPresent(button -> files.load(savedGames.getSelectionModel().getSelectedItem()));
        savedGames.setItems(null);
    }
}
