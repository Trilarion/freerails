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
import freerails.client.viewmodel.ProgramInfo;
import javafx.scene.control.Alert;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.function.Consumer;

/**
 * The dialog about the program: its version, license, address, and log file.
 */
public final class AboutDialog {

    private AboutDialog() {
    }

    /**
     * Shows the dialog and returns when it is closed.
     *
     * @param owner the owner window
     * @param program the program
     * @param browser shows the page with an address in the system browser
     */
    public static void show(Stage owner, ProgramInfo program, Consumer<String> browser) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.initOwner(owner);
        alert.setTitle(Messages.text("about.title"));
        alert.setHeaderText(program.detailedVersionText());
        Hyperlink address = new Hyperlink(ProgramInfo.PROJECT_ADDRESS);
        address.setOnAction(event -> browser.accept(ProgramInfo.PROJECT_ADDRESS));
        // A text field, so that the user can copy the path.
        TextField logFile = new TextField(program.logFile().toString());
        logFile.setEditable(false);
        logFile.setPrefColumnCount(40);
        alert.getDialogPane().setContent(new VBox(8,
                new Label(Messages.text("about.license")), address,
                new Label(Messages.text("about.log_file")), logFile));
        alert.showAndWait();
    }
}
