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

import javafx.scene.control.ChoiceDialog;
import javafx.stage.Stage;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * Lets the player choose one of several items in a dialog.
 */
public final class Choices {

    private Choices() {
    }

    /**
     * Shows a choice dialog.
     *
     * @param owner the owner window
     * @param title the dialog's title
     * @param header the dialog's heading
     * @param content the text before the choice, or {@code null}
     * @param items the items, at least one
     * @param label describes an item
     * @param <T> the item type
     * @return the chosen item, or empty if the dialog was cancelled
     */
    public static <T> Optional<T> choose(Stage owner, String title, String header, String content, List<T> items,
                                  Function<T, String> label) {
        List<String> labels = items.stream().map(label).toList();
        ChoiceDialog<String> dialog = new ChoiceDialog<>(labels.getFirst(), labels);
        dialog.initOwner(owner);
        dialog.setTitle(title);
        dialog.setHeaderText(header);
        if (content != null) {
            dialog.setContentText(content);
        }
        return dialog.showAndWait().map(labels::indexOf).filter(index -> index >= 0).map(items::get);
    }
}
