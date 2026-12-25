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

import javafx.geometry.HPos;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

/**
 * Tables of labels with figures: the first column takes the remaining width, and the others are
 * aligned to the right.
 */
final class FigureTable {

    private FigureTable() {
    }

    /**
     * Creates an empty table.
     *
     * @param figureColumns the number of columns with figures
     * @return the table
     */
    static GridPane create(int figureColumns) {
        GridPane table = new GridPane(16, 4);
        ColumnConstraints labels = new ColumnConstraints();
        labels.setHgrow(Priority.ALWAYS);
        table.getColumnConstraints().add(labels);
        for (int i = 0; i < figureColumns; i++) {
            ColumnConstraints figures = new ColumnConstraints();
            figures.setMinWidth(Region.USE_PREF_SIZE);
            figures.setHalignment(HPos.RIGHT);
            table.getColumnConstraints().add(figures);
        }
        return table;
    }

    /**
     * Adds a row.
     *
     * @param table the table
     * @param emphasized whether the row is bold
     * @param texts the texts of the row, one for each column
     * @return the labels of the row
     */
    static Label[] addRow(GridPane table, boolean emphasized, String... texts) {
        Label[] labels = new Label[texts.length];
        for (int i = 0; i < texts.length; i++) {
            labels[i] = new Label(texts[i]);
            if (emphasized) {
                labels[i].setStyle("-fx-font-weight: bold;");
            }
        }
        table.addRow(table.getRowCount(), labels);
        return labels;
    }
}
