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

import freerails.client.i18n.Messages;
import freerails.client.i18n.ScenarioNames;
import freerails.client.service.game.StationChoice;
import freerails.client.service.game.StationMap;
import freerails.model.map.TileTransition;
import freerails.model.operations.StationCargoSummary;
import freerails.util.geometry.IntPoint2D;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * The choice of a station for a stop of a schedule, on a simplified map with the stop numbers and
 * the route. The numbers and the route show the schedule as it would be with the selected station.
 * Confined to the user interface thread.
 */
public final class SelectStationViewModel {

    /** The width of the map in pixels. */
    public static final double MAP_WIDTH = 560;
    /** The height of the map in pixels. */
    public static final double MAP_HEIGHT = 420;

    /** What the player chooses the station for. */
    enum Edit {
        /** Another station for a stop of the schedule. */
        CHANGE,
        /** A new stop at the end of the schedule. */
        ADD,
        /** An urgent stop before the one the train heads for. */
        URGENT
    }

    private final StationMap map;
    private final StationMapGeometry geometry;
    /** The stations of the stops, with any station at the edited stop. */
    private final List<Integer> stops;
    private final int editedStop;
    private final Edit edit;
    private final Consumer<StationChoice> accept;
    private final ReadOnlyObjectWrapper<StationMap.Station> selected = new ReadOnlyObjectWrapper<>(this, "selected");

    /**
     * Creates the choice. It starts with the station of the stop that is changed; for a new stop,
     * with a station that the train does not visit yet, if there is one.
     *
     * @param map the player's stations, at least one, and track
     * @param stationIds the stations of the stops of the schedule
     * @param index the position of the changed stop, or that of the new stop once it is added
     * @param edit what the station is for
     * @param accept receives the accepted station
     */
    SelectStationViewModel(StationMap map, List<Integer> stationIds, int index, Edit edit,
                           Consumer<StationChoice> accept) {
        this.map = Objects.requireNonNull(map, "map");
        this.edit = Objects.requireNonNull(edit, "edit");
        this.accept = Objects.requireNonNull(accept, "accept");
        editedStop = index;
        geometry = StationMapGeometry.fit(map.stations().stream().map(station -> station.choice().location()).toList(),
                MAP_WIDTH, MAP_HEIGHT);
        StationMap.Station first = map.stations().stream()
                .filter(station -> edit == Edit.CHANGE ? station.choice().id() == stationIds.get(index)
                        : !stationIds.contains(station.choice().id()))
                .findFirst().orElse(map.stations().getFirst());
        stops = new ArrayList<>(stationIds);
        if (edit != Edit.CHANGE) {
            stops.add(index, first.choice().id());
        }
        selected.set(first);
    }

    /**
     * Names the edited stop.
     *
     * @return the title, for example "Stop 3" or "Stop 4 (new)"
     */
    public String title() {
        return switch (edit) {
            case CHANGE -> Messages.text("select_station.stop", editedStop + 1);
            case ADD -> Messages.text("select_station.stop.new", editedStop + 1);
            case URGENT -> Messages.text("select_station.stop.urgent", editedStop + 1);
        };
    }

    /**
     * Returns the stations and the track.
     *
     * @return the map
     */
    public StationMap map() {
        return map;
    }

    /**
     * Returns where the tiles are on the map.
     *
     * @return the geometry
     */
    public StationMapGeometry geometry() {
        return geometry;
    }

    /**
     * Returns the selected station.
     *
     * @return the property, never {@code null} inside
     */
    public ReadOnlyObjectProperty<StationMap.Station> selectedProperty() {
        return selected.getReadOnlyProperty();
    }

    /**
     * Returns the numbers of the stops at each station, with the edited stop at the selected one.
     *
     * @return the numbers by station id, for example "2, 3", without the stations that have none
     */
    public Map<Integer, String> stopNumbers() {
        Map<Integer, String> numbers = new LinkedHashMap<>();
        List<Integer> route = currentStops();
        for (int i = 0; i < route.size(); i++) {
            numbers.merge(route.get(i), String.valueOf(i + 1), (before, number) -> before + ", " + number);
        }
        return numbers;
    }

    /**
     * Returns the lines from stop to stop and back to the first, with the edited stop at the
     * selected station. A line that the train takes several times is contained once.
     *
     * @return the lines
     */
    public List<StationMap.Line> route() {
        Map<Integer, IntPoint2D> locations = map.stations().stream()
                .collect(Collectors.toMap(station -> station.choice().id(), station -> station.choice().location()));
        List<IntPoint2D> tiles = currentStops().stream().map(locations::get).filter(Objects::nonNull).toList();
        List<StationMap.Line> lines = new ArrayList<>();
        Set<Set<IntPoint2D>> drawn = new HashSet<>();
        for (int i = 0; i < tiles.size(); i++) {
            IntPoint2D from = tiles.get(i);
            IntPoint2D to = tiles.get((i + 1) % tiles.size());
            if (!from.equals(to) && drawn.add(Set.of(from, to))) {
                lines.add(new StationMap.Line(from, to));
            }
        }
        return lines;
    }

    /**
     * Returns the stations of the stops, with the selected one at the edited stop.
     *
     * @return the station ids
     */
    private List<Integer> currentStops() {
        List<Integer> current = new ArrayList<>(stops);
        current.set(editedStop, selected.get().choice().id());
        return current;
    }

    /**
     * Lists the cargo waiting at the selected station.
     *
     * @return one line for each cargo type with its car loads, or "nothing"
     */
    public String waitingText() {
        return lines(selected.get().cargos().stream().filter(line -> line.waiting() > 0)
                .map(line -> ScenarioNames.cargo(line.cargo().getName()) + ": "
                        + (line.waitingCarLoads() == 0 ? Messages.text("cargo.less_than_one")
                        : line.waitingCarLoads())).toList());
    }

    /**
     * Lists the cargo the selected station demands.
     *
     * @return one line for each cargo type, or "nothing"
     */
    public String demandText() {
        return lines(selected.get().cargos().stream().filter(StationCargoSummary.CargoLine::demanded)
                .map(line -> ScenarioNames.cargo(line.cargo().getName())).toList());
    }

    /**
     * Joins lines.
     *
     * @param lines the lines
     * @return the text, or "nothing" without lines
     */
    private static String lines(List<String> lines) {
        return lines.isEmpty() ? Messages.text("select_station.nothing") : String.join("\n", lines);
    }

    /**
     * Selects the station nearest to a point of the map.
     *
     * @param x the horizontal position in pixels
     * @param y the vertical position in pixels
     */
    public void selectNearest(double x, double y) {
        StationMap.Station nearest = null;
        double nearestDistance = Double.POSITIVE_INFINITY;
        for (StationMap.Station station : map.stations()) {
            double distance = geometry.position(station.choice().location()).distance(x, y);
            if (distance < nearestDistance) {
                nearest = station;
                nearestDistance = distance;
            }
        }
        selected.set(nearest);
    }

    /**
     * Selects the next station in a direction: a near one, and rather one that lies exactly in the
     * direction. It is at most 45 degrees off, so that the four main directions cover the whole map.
     * Without such a station, the selection stays.
     *
     * @param direction the direction
     */
    public void move(TileTransition direction) {
        IntPoint2D from = selected.get().choice().location();
        StationMap.Station best = null;
        double bestScore = Double.POSITIVE_INFINITY;
        for (StationMap.Station station : map.stations()) {
            long dx = station.choice().location().x() - from.x();
            long dy = station.choice().location().y() - from.y();
            long distance = dx * dx + dy * dy;
            long along = dx * direction.deltaX + dy * direction.deltaY;
            long directionLength = (long) direction.deltaX * direction.deltaX + (long) direction.deltaY * direction.deltaY;
            // The squared cosine of the angle is at least one half; whole numbers keep 45 degrees exact.
            if (along <= 0 || 2 * along * along < distance * directionLength) {
                continue;
            }
            // The distance divided by the squared cosine: at 45 degrees a station counts as twice as far.
            double score = Math.sqrt(distance) * distance * directionLength / (along * along);
            if (score < bestScore) {
                best = station;
                bestScore = score;
            }
        }
        if (best != null) {
            selected.set(best);
        }
    }

    /** Uses the selected station for the stop. */
    public void accept() {
        accept.accept(selected.get().choice());
    }
}
