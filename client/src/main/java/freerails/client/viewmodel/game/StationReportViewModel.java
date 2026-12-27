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

import freerails.client.concurrent.UiExecutor;
import freerails.client.format.MoneyFormatter;
import freerails.client.i18n.Messages;
import freerails.client.i18n.ScenarioNames;
import freerails.client.service.game.GameActions;
import freerails.client.service.game.GameQueries;
import freerails.client.service.game.StationReport;
import freerails.client.viewmodel.UiResults;
import freerails.model.cargo.WagonLoad;
import freerails.model.economy.EconomyConstants;
import freerails.model.operations.StationCargoSummary;
import freerails.model.operations.StationStops;
import freerails.model.train.schedule.TrainOrder;
import freerails.util.geometry.IntPoint2D;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * The report of the player's station under the map cursor: its cargo, the trains that stop there,
 * and its improvements. Confined to the user interface thread.
 */
public final class StationReportViewModel {

    /** The most wagon icons in a row. */
    static final int MAXIMUM_ICONS = 10;

    private final GameActions actions;
    private final GameQueries queries;
    private final Supplier<IntPoint2D> cursor;
    private final UiExecutor ui;
    private final Consumer<String> errors;
    private final ReadOnlyStringWrapper title = new ReadOnlyStringWrapper(this, "title",
            Messages.text("station.no_station"));
    private final ReadOnlyBooleanWrapper stationShown = new ReadOnlyBooleanWrapper(this, "stationShown");
    private final ReadOnlyBooleanWrapper engineShopBuilt = new ReadOnlyBooleanWrapper(this, "engineShopBuilt");
    private final ObservableList<CargoRow> cargos = FXCollections.observableArrayList();
    private final ObservableList<StopRow> stops = FXCollections.observableArrayList();
    /** The tile of the station shown, or {@code null}. */
    private IntPoint2D location;

    /**
     * An amount of cargo as a row of wagon icons.
     *
     * @param icons the number of icons
     * @param text the car loads, after an ellipsis if there are more than icons
     */
    public record Amount(int icons, String text) {

        /**
         * Lays out an amount.
         *
         * @param units the cargo units
         * @return the amount in full car loads
         */
        static Amount of(int units) {
            int carLoads = WagonLoad.toCarLoads(units);
            if (carLoads == 0) {
                return new Amount(0, units > 0 ? Messages.text("cargo.less_than_one") : "0");
            }
            return new Amount(Math.min(carLoads, MAXIMUM_ICONS), (carLoads > MAXIMUM_ICONS ? "… " : "") + carLoads);
        }
    }

    /**
     * A cargo type at the station.
     *
     * @param cargoId the cargo type
     * @param name the name of the cargo type
     * @param demand whether the station demands it, as a text
     * @param supply the supply per year
     * @param waiting the waiting cargo
     */
    public record CargoRow(int cargoId, String name, String demand, Amount supply, Amount waiting) {
    }

    /**
     * A scheduled stop of a train at the station.
     *
     * @param trainId the train
     * @param orderIndex the position of the stop in the train's schedule
     * @param train the train's name
     * @param comingFrom the station before
     * @param delivers the wagons the train arrives with
     * @param picksUp what happens to the wagons at the stop
     * @param goingTo the station after
     */
    public record StopRow(int trainId, int orderIndex, String train, String comingFrom, String delivers,
                          String picksUp, String goingTo) {
    }

    /**
     * Creates the report without a station.
     *
     * @param actions builds improvements
     * @param queries reads the report
     * @param cursor the tile of the map cursor
     * @param ui the user interface thread
     * @param errors shows an error to the player
     */
    public StationReportViewModel(GameActions actions, GameQueries queries, Supplier<IntPoint2D> cursor,
                                  UiExecutor ui, Consumer<String> errors) {
        this.actions = Objects.requireNonNull(actions, "actions");
        this.queries = Objects.requireNonNull(queries, "queries");
        this.cursor = Objects.requireNonNull(cursor, "cursor");
        this.ui = Objects.requireNonNull(ui, "ui");
        this.errors = Objects.requireNonNull(errors, "errors");
    }

    /**
     * Returns the station's name and type, or a hint without a station.
     *
     * @return the property
     */
    public ReadOnlyStringProperty titleProperty() {
        return title.getReadOnlyProperty();
    }

    /**
     * Returns whether there is a station to show.
     *
     * @return the property
     */
    public ReadOnlyBooleanProperty stationShownProperty() {
        return stationShown.getReadOnlyProperty();
    }

    /**
     * Returns whether the station has an engine shop.
     *
     * @return the property
     */
    public ReadOnlyBooleanProperty engineShopBuiltProperty() {
        return engineShopBuilt.getReadOnlyProperty();
    }

    /**
     * Returns the cargo types the station demands or supplies or that wait there.
     *
     * @return the rows
     */
    public ObservableList<CargoRow> cargos() {
        return cargos;
    }

    /**
     * Returns the scheduled stops of the player's trains at the station.
     *
     * @return the rows
     */
    public ObservableList<StopRow> stops() {
        return stops;
    }

    /**
     * Returns the text of the button that builds an engine shop.
     *
     * @return the text with the price
     */
    public String buildEngineShopText() {
        return Messages.text("station.engine_shop.build",
                MoneyFormatter.format(EconomyConstants.ENGINE_SHOP_BUILD_COST));
    }

    /** Reads the report of the station under the cursor again. */
    public void refresh() {
        UiResults.handle(queries.stationReport(cursor.get()), ui, this::show, errors);
    }

    /** Builds an engine shop at the station shown. */
    public void buildEngineShop() {
        if (location == null) {
            return;
        }
        UiResults.handle(actions.buildEngineShop(location), ui, status -> {
            if (status.isSuccess()) {
                refresh();
            } else {
                errors.accept(status.getMessage());
            }
        }, errors);
    }

    /**
     * Shows a report. The rows change only if their texts do, so that a table keeps its selection
     * and scroll position.
     *
     * @param shown the report, or empty without a station
     */
    private void show(Optional<StationReport> shown) {
        stationShown.set(shown.isPresent());
        if (shown.isEmpty()) {
            location = null;
            title.set(Messages.text("station.no_station"));
            engineShopBuilt.set(false);
            cargos.clear();
            stops.clear();
            return;
        }
        StationReport report = shown.get();
        location = report.location();
        title.set(report.type().isEmpty() ? report.name() : report.name() + " ("
                + ScenarioNames.station(report.type()) + ")");
        engineShopBuilt.set(report.engineShop());
        update(cargos, report.cargos().stream().map(StationReportViewModel::cargoRow).toList());
        update(stops, report.stops().stream().map(stop -> stopRow(report, stop)).toList());
    }

    /**
     * Replaces the rows of a list if they changed.
     *
     * @param list the list
     * @param rows the new rows
     * @param <T> the type of the rows
     */
    private static <T> void update(ObservableList<T> list, List<T> rows) {
        if (!list.equals(rows)) {
            list.setAll(rows);
        }
    }

    /**
     * Lays out a cargo type.
     *
     * @param line the figures
     * @return the row
     */
    private static CargoRow cargoRow(StationCargoSummary.CargoLine line) {
        return new CargoRow(line.cargo().getId(), ScenarioNames.cargo(line.cargo().getName()),
                Messages.text(line.demanded() ? "station.demanded" : "station.not_demanded"),
                Amount.of(line.supplyPerYear()), Amount.of(line.waiting()));
    }

    /**
     * Lays out a stop.
     *
     * @param report the report with the names
     * @param stop the stop
     * @return the row
     */
    private static StopRow stopRow(StationReport report, StationStops.Stop stop) {
        TrainOrder order = stop.order();
        String picksUp = switch (order.getLoadingPolicy()) {
            case KEEP_CONSIST -> Messages.text("station.consist.keep");
            case AUTO_CONSIST -> Messages.text("station.consist.auto");
            case SPECIFIED_CONSIST -> wagons(report, order.getConsist());
        };
        return new StopRow(stop.trainId(), stop.orderIndex(),
                Messages.text(order.isOneShot() ? "station.train.urgent" : "station.train.name", stop.trainId()),
                stationName(report, stop.previousStationId()),
                stop.delivers().automatic() ? Messages.text("station.consist.auto")
                        : wagons(report, stop.delivers().cargoIds()),
                order.isWaitUntilFull() ? Messages.text("schedule.wait", picksUp) : picksUp,
                stationName(report, stop.nextStationId()));
    }

    /**
     * Names a station.
     *
     * @param report the report with the names
     * @param stationId the station, or -1 for none
     * @return the name, or a dash for none
     */
    private static String stationName(StationReport report, int stationId) {
        return stationId < 0 ? "–" : report.stationNames()
                .getOrDefault(stationId, Messages.text("schedule.unknown_station", stationId));
    }

    /**
     * Names a cargo type.
     *
     * @param report the report with the names
     * @param cargoId the cargo type
     * @return the name for display
     */
    private static String cargoName(StationReport report, int cargoId) {
        String name = report.cargoNames().get(cargoId);
        return name == null ? Messages.text("schedule.unknown_cargo", cargoId) : ScenarioNames.cargo(name);
    }

    /**
     * Lists wagons by cargo type.
     *
     * @param report the report with the names
     * @param cargoIds the cargo type of each wagon
     * @return the wagons, for example "Mail 2, Coal 1"
     */
    private static String wagons(StationReport report, List<Integer> cargoIds) {
        if (cargoIds.isEmpty()) {
            return Messages.text("station.consist.none");
        }
        Map<Integer, Integer> counts = new LinkedHashMap<>();
        cargoIds.forEach(id -> counts.merge(id, 1, Integer::sum));
        return counts.entrySet().stream()
                .map(entry -> cargoName(report, entry.getKey())
                        + " " + entry.getValue())
                .collect(Collectors.joining(", "));
    }
}
