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

import freerails.client.service.game.TrainSummary;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.ObservableMap;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The player's trains in the train list, one row for each, and the selected train.
 * Confined to the user interface thread.
 */
public final class TrainListViewModel {

    private final ObservableList<Integer> trains = FXCollections.observableArrayList();
    private final ObservableMap<Integer, TrainRow> rows = FXCollections.observableHashMap();
    private final ObjectProperty<Integer> selectedTrain = new SimpleObjectProperty<>(this, "selectedTrain");

    /**
     * Returns the row of each train, by train id.
     *
     * @return the rows
     */
    public ObservableMap<Integer, TrainRow> rows() {
        return rows;
    }

    /**
     * Shows the player's trains with their loads, speeds, and destinations. The selected train
     * stays selected if it still exists.
     *
     * @param summaries the player's trains, in their order
     */
    public void showTrains(List<TrainSummary> summaries) {
        Map<Integer, TrainRow> byId = new LinkedHashMap<>();
        for (TrainSummary train : summaries) {
            byId.put(train.consist().trainId(), TrainRow.of(train));
        }
        if (!rows.equals(byId)) {
            rows.keySet().retainAll(byId.keySet());
            rows.putAll(byId);
        }
        show(List.copyOf(byId.keySet()));
    }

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
