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

import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.util.List;
import java.util.Objects;

/**
 * The player's trains in the train list and the selected one. Confined to the user interface
 * thread.
 */
public final class TrainListViewModel {

    private final ObservableList<Integer> trains = FXCollections.observableArrayList();
    private final ObjectProperty<Integer> selectedTrain = new SimpleObjectProperty<>(this, "selectedTrain");

    /** Creates an empty list. */
    public TrainListViewModel() {}

    /**
     * Returns the ids of the player's trains.
     *
     * @return the train ids
     */
    public ObservableList<Integer> trains() {
        return trains;
    }

    /**
     * Returns the id of the selected train, or {@code null}.
     *
     * @return the property
     */
    public ObjectProperty<Integer> selectedTrainProperty() {
        return selectedTrain;
    }

    /**
     * Shows the player's trains. The selected train stays selected if it still exists.
     *
     * @param trainIds the ids of the player's trains
     */
    public void show(List<Integer> trainIds) {
        Objects.requireNonNull(trainIds, "trainIds");
        if (trains.equals(trainIds)) {
            return;
        }
        Integer selected = selectedTrain.get();
        trains.setAll(trainIds);
        selectedTrain.set(selected != null && trainIds.contains(selected) ? selected : null);
    }
}
