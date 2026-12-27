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
import freerails.client.viewmodel.game.RailroadNameViewModel;
import javafx.event.ActionEvent;
import javafx.scene.Node;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * The dialog that renames the player's railroad. It stays open when the name is refused.
 */
public final class RenameRailroadDialog {

    private RenameRailroadDialog() {
    }

    /**
     * Opens the dialog once the current name is read.
     *
     * @param owner the game window
     * @param viewModel the railroad's name
     */
    public static void show(Stage owner, RailroadNameViewModel viewModel) {
        viewModel.open(() -> showDialog(owner, viewModel));
    }

    private static void showDialog(Stage owner, RailroadNameViewModel viewModel) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle(Messages.text("rename_railroad.title"));
        dialog.setHeaderText(Messages.text("rename_railroad.header"));
        TextField name = new TextField();
        name.setPrefColumnCount(24);
        name.textProperty().bindBidirectional(viewModel.nameProperty());
        Label problem = new Label();
        problem.textProperty().bind(viewModel.problemProperty());
        dialog.getDialogPane().setContent(new VBox(8, name, problem));
        dialog.getDialogPane().getButtonTypes().setAll(ButtonType.OK, ButtonType.CANCEL);
        Node ok = dialog.getDialogPane().lookupButton(ButtonType.OK);
        ok.addEventFilter(ActionEvent.ACTION, event -> {
            // The dialog closes only when the railroad has the name.
            event.consume();
            viewModel.rename(dialog::close);
        });
        dialog.setOnShown(event -> name.requestFocus());
        dialog.showAndWait();
        name.textProperty().unbindBidirectional(viewModel.nameProperty());
    }
}
