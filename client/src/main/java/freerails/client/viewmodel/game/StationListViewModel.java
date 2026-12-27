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

import freerails.client.format.MoneyFormatter;
import freerails.client.i18n.ScenarioNames;
import freerails.client.service.game.StationSummary;
import freerails.util.geometry.IntPoint2D;
import java.util.stream.Collectors;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The player's stations in the station list, with their type, waiting cargo, and revenue this
 * year, and the selected station. Confined to the user interface thread.
 */
public final class StationListViewModel {

    private final ObservableList<StationSummary> stations = FXCollections.observableArrayList();
    private final ObjectProperty<Integer> selectedStation = new SimpleObjectProperty<>(this, "selectedStation");

    /** Creates an empty list. */
    public StationListViewModel() {}

    /**
     * Returns the player's stations, in the world's order.
     *
     * @return the stations
     */
    public ObservableList<StationSummary> stations() {
        return stations;
    }

    /**
     * Returns the id of the selected station, or {@code null}.
     *
     * @return the property
     */
    public ObjectProperty<Integer> selectedStationProperty() {
        return selectedStation;
    }

    /**
     * Shows the player's stations. The selected station stays selected if it still exists.
     *
     * @param summaries the stations
     */
    public void show(List<StationSummary> summaries) {
        Objects.requireNonNull(summaries, "summaries");
        if (stations.equals(summaries)) {
            return;
        }
        Integer selected = selectedStation.get();
        stations.setAll(summaries);
        // A list view clears its selection when the items change, so the selection is set again.
        selectedStation.set(selected != null && find(selected).isPresent() ? selected : null);
    }

    /**
     * Returns how the station list shows the revenue of the cargo delivered to a station.
     *
     * @param station the station
     * @return the revenue this year, as money
     */
    public static String deliveredText(StationSummary station) {
        return MoneyFormatter.format(station.revenue().delivered());
    }

    /**
     * Returns how the station list shows the revenue of the cargo picked up at a station.
     *
     * @param station the station
     * @return the revenue this year, as money
     */
    public static String pickedUpText(StationSummary station) {
        return MoneyFormatter.format(station.revenue().pickedUp());
    }

    /**
     * Returns how the station list shows the type of a station.
     *
     * @param station the station
     * @return the type, or an empty text if it has none
     */
    public static String typeText(StationSummary station) {
        return ScenarioNames.station(station.type());
    }

    /**
     * Returns how the station list shows the cargo waiting at a station.
     *
     * @param station the station
     * @return the full car loads of each cargo type, for example "Mail 3, Coal 5", or an empty text
     */
    public static String waitingText(StationSummary station) {
        return station.waiting().stream().map(cargo -> ScenarioNames.cargo(cargo.cargo()) + " " + cargo.carLoads())
                .collect(Collectors.joining(", "));
    }

    /**
     * Returns the tile of the selected station.
     *
     * @return the tile, or empty if no station is selected
     */
    public Optional<IntPoint2D> selectedLocation() {
        Integer selected = selectedStation.get();
        return selected == null ? Optional.empty() : find(selected).map(StationSummary::location);
    }

    /**
     * Selects the station on a tile, if there is one; otherwise the selection stays.
     *
     * @param tile the tile
     */
    public void selectAt(IntPoint2D tile) {
        if (tile == null) {
            return;
        }
        for (StationSummary station : stations) {
            if (station.location().equals(tile)) {
                selectedStation.set(station.id());
                return;
            }
        }
    }

    /**
     * Finds a station.
     *
     * @param stationId the station's id
     * @return the station, or empty if the list does not have it
     */
    private Optional<StationSummary> find(int stationId) {
        return stations.stream().filter(station -> station.id() == stationId).findFirst();
    }
}
