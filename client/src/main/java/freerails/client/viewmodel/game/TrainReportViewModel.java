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
import freerails.client.service.game.GameActions;
import freerails.client.service.game.GameQueries;
import freerails.client.service.game.TrainConsist;
import freerails.client.service.game.TrainReportSnapshot;
import freerails.client.viewmodel.UiResults;
import freerails.model.train.schedule.ScheduleState;
import freerails.model.train.schedule.TrainOrder;
import freerails.client.service.game.StationChoice;
import freerails.client.service.game.CargoChoice;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * The train report: a train's engine and wagons, the cargo on board, its schedule, and the
 * commands that change the schedule. Each command works on the selected stop and reads the
 * report again once the server's world shows the change. "Last" and "next" step through the
 * player's trains. Confined to the user interface thread.
 */
public final class TrainReportViewModel {

    private final GameActions actions;
    private final GameQueries queries;
    private final UiExecutor ui;
    private final Consumer<String> errors;
    private final ReadOnlyIntegerWrapper trainId = new ReadOnlyIntegerWrapper(this, "trainId");
    private final ObjectProperty<TrainConsist> consist = new SimpleObjectProperty<>(this, "consist");
    private final StringProperty cargoSummary = new SimpleStringProperty(this, "cargoSummary", "");
    private final ObservableList<TrainOrder> orders = FXCollections.observableArrayList();
    private final IntegerProperty selectedIndex = new SimpleIntegerProperty(this, "selectedIndex", -1);
    private final IntegerProperty nextStopIndex = new SimpleIntegerProperty(this, "nextStopIndex", -1);
    private Map<Integer, String> stationNames = Map.of();
    private Map<Integer, String> cargoNames = Map.of();
    /** The train whose report is shown; a different train replaces the stops. */
    private int shownTrain = -1;

    /**
     * Creates the report of a train.
     *
     * @param trainId the train
     * @param actions changes the schedule
     * @param queries reads the report
     * @param ui the user interface thread
     * @param errors shows an error to the player
     */
    public TrainReportViewModel(int trainId, GameActions actions, GameQueries queries, UiExecutor ui,
                                Consumer<String> errors) {
        this.trainId.set(trainId);
        this.actions = Objects.requireNonNull(actions, "actions");
        this.queries = Objects.requireNonNull(queries, "queries");
        this.ui = Objects.requireNonNull(ui, "ui");
        this.errors = Objects.requireNonNull(errors, "errors");
    }

    /**
     * Returns the train.
     *
     * @return the train's id
     */
    public int trainId() {
        return trainId.get();
    }

    /**
     * Returns the train whose report is shown.
     *
     * @return the property
     */
    public ReadOnlyIntegerProperty trainIdProperty() {
        return trainId.getReadOnlyProperty();
    }

    /**
     * Returns the engine and wagons of the train.
     *
     * @return the property, {@code null} until the report was read
     */
    public ObjectProperty<TrainConsist> consistProperty() {
        return consist;
    }

    /**
     * Returns the cargo on board, for example "Mail (27); Passengers (72)", or "Empty".
     *
     * @return the property
     */
    public StringProperty cargoSummaryProperty() {
        return cargoSummary;
    }

    /**
     * Returns the stops of the schedule.
     *
     * @return the orders
     */
    public ObservableList<TrainOrder> orders() {
        return orders;
    }

    /**
     * Returns the index of the selected stop, or -1.
     *
     * @return the property
     */
    public IntegerProperty selectedIndexProperty() {
        return selectedIndex;
    }

    /**
     * Returns the index of the stop the train heads for, or -1.
     *
     * @return the property
     */
    public IntegerProperty nextStopIndexProperty() {
        return nextStopIndex;
    }

    /**
     * Describes a stop: its station and what happens to the wagons there.
     *
     * @param order the stop
     * @return the text
     */
    public String describe(TrainOrder order) {
        String station = stationNames.getOrDefault(order.getStationId(), "Station " + order.getStationId());
        String wagons = switch (order.getLoadingPolicy()) {
            case KEEP_CONSIST -> "keep consist";
            case AUTO_CONSIST -> "select wagons automatically";
            case SPECIFIED_CONSIST -> order.getConsist().isEmpty() ? "change consist to no wagons"
                    : "change consist to " + order.getConsist().stream()
                    .map(id -> cargoNames.getOrDefault(id, "Cargo " + id)).collect(Collectors.joining(", "));
        };
        return (order.isOneShot() ? "Urgent: " : "") + station + " — " + wagons
                + (order.isWaitUntilFull() ? ", wait until full" : "");
    }

    /**
     * Reads the report again. If the stops changed, the stop the train heads for is selected.
     */
    public void refresh() {
        int train = trainId.get();
        UiResults.handle(queries.trainReport(train), ui, report -> report.ifPresent(r -> show(train, r)), errors);
    }

    /**
     * Shows the report of the next of the player's trains, after the last the first.
     */
    public void next() {
        step(1);
    }

    /**
     * Shows the report of the previous of the player's trains, before the first the last.
     */
    public void last() {
        step(-1);
    }

    /**
     * Shows the report of another of the player's trains.
     *
     * @param direction 1 for the next train, -1 for the previous one
     */
    private void step(int direction) {
        UiResults.handle(queries.trainIds(), ui, ids -> {
            if (ids.isEmpty()) {
                return;
            }
            int index = ids.indexOf(trainId.get());
            int next = index < 0 ? 0 : Math.floorMod(index + direction, ids.size());
            trainId.set(ids.get(next));
            refresh();
        }, errors);
    }

    /**
     * Shows a report, unless another train was chosen meanwhile.
     *
     * @param train the train the report was read for
     * @param report the report
     */
    private void show(int train, TrainReportSnapshot report) {
        if (train != trainId.get()) {
            return;
        }
        stationNames = report.stationNames();
        cargoNames = report.cargoNames();
        consist.set(report.consist());
        cargoSummary.set(report.cargoOnBoard().isEmpty() ? "Empty" : report.cargoOnBoard().entrySet().stream()
                .map(entry -> entry.getKey() + " (" + entry.getValue() + ")").collect(Collectors.joining("; ")));
        nextStopIndex.set(report.currentIndex());
        if (train != shownTrain || !orders.equals(report.orders())) {
            shownTrain = train;
            orders.setAll(report.orders());
            if (report.currentIndex() >= 0) {
                selectedIndex.set(report.currentIndex());
            } else if (orders.isEmpty()) {
                selectedIndex.set(-1);
            }
        }
    }

    /**
     * Lets the player choose the station of a new stop.
     *
     * @param choose receives the player's stations, if there are any
     */
    public void chooseStation(Consumer<List<StationChoice>> choose) {
        UiResults.offer(queries.stations(), ui, "Build a station before editing a train schedule.", choose, errors);
    }

    /**
     * Lets the player choose another station for the selected stop.
     *
     * @param choose receives the player's stations, if a stop is selected and there are any
     */
    public void chooseStationForSelected(Consumer<List<StationChoice>> choose) {
        if (requireSelection()) {
            chooseStation(choose);
        }
    }

    /**
     * Lets the player choose a wagon to add to the selected stop.
     *
     * @param choose receives the cargo types, if a stop is selected and there are any
     */
    public void chooseWagon(Consumer<List<CargoChoice>> choose) {
        if (requireSelection()) {
            UiResults.offer(queries.cargoTypes(), ui, "This game has no wagon types.", choose, errors);
        }
    }

    /**
     * Returns whether a stop is selected, and tells the player to select one if not.
     *
     * @return whether a stop is selected
     */
    private boolean requireSelection() {
        if (selectedIndex.get() < 0) {
            errors.accept("Select a train stop first.");
            return false;
        }
        return true;
    }

    /**
     * Adds a stop that keeps the consist.
     *
     * @param station the station of the stop
     * @param urgent whether the train goes there next, once
     */
    public void addStop(StationChoice station, boolean urgent) {
        TrainOrder order = TrainOrder.keepConsist(station.id());
        change(schedule -> urgent ? schedule.addUrgentOrder(order) : schedule.addOrder(order));
    }

    /** Sends the train to the selected stop now. */
    public void goTo() {
        changeSelected(ScheduleState::setOrderToGoto);
    }

    /**
     * Changes the station of the selected stop.
     *
     * @param station the new station
     */
    public void changeStation(StationChoice station) {
        changeSelected((schedule, index) -> schedule.setOrder(index, schedule.getOrder(index).withStation(station.id())));
    }

    /** Removes the selected stop. */
    public void removeStop() {
        changeSelected(ScheduleState::removeOrder);
    }

    /** Moves the selected stop up. */
    public void moveUp() {
        changeSelected(ScheduleState::pullUp);
    }

    /** Moves the selected stop down. */
    public void moveDown() {
        changeSelected(ScheduleState::pushDown);
    }

    /** Makes the selected stop keep the consist. */
    public void keepConsist() {
        changeSelected((schedule, index) -> schedule.setOrder(index,
                schedule.getOrder(index).withPolicy(TrainOrder.LoadingPolicy.KEEP_CONSIST, List.of(), false)));
    }

    /** Makes the selected stop choose the consist by the waiting cargo. */
    public void autoConsist() {
        changeSelected((schedule, index) -> schedule.setOrder(index,
                schedule.getOrder(index).withPolicy(TrainOrder.LoadingPolicy.AUTO_CONSIST, List.of(), false)));
    }

    /** Toggles whether the train waits at the selected stop until it is full. */
    public void toggleWait() {
        changeSelected((schedule, index) -> schedule.setOrder(index,
                schedule.getOrder(index).withWaitUntilFullToggled()));
    }

    /**
     * Adds a wagon to the consist of the selected stop.
     *
     * @param cargo the wagon's cargo type
     */
    public void addWagon(CargoChoice cargo) {
        changeSelected((schedule, index) -> schedule.setOrder(index, schedule.getOrder(index).withWagon(cargo.id())));
    }

    /** Removes the last wagon of the selected stop's consist. */
    public void removeLastWagon() {
        changeSelected((schedule, index) -> schedule.setOrder(index, schedule.getOrder(index).withoutLastWagon()));
    }

    /**
     * Changes the selected stop.
     *
     * @param update creates the new schedule from the current one and the selected index
     */
    private void changeSelected(BiFunction<ScheduleState, Integer, ScheduleState> update) {
        if (!requireSelection()) {
            return;
        }
        int index = selectedIndex.get();
        change(schedule -> {
            if (index >= schedule.getNumberOfOrders()) {
                throw new IllegalStateException("The selected train stop no longer exists.");
            }
            return update.apply(schedule, index);
        });
    }

    /**
     * Changes the schedule and reads it again.
     *
     * @param update creates the new schedule from the current one
     */
    private void change(java.util.function.UnaryOperator<ScheduleState> update) {
        UiResults.handle(actions.changeSchedule(trainId.get(), update), ui, status -> {
            if (status.isSuccess()) {
                refresh();
            } else {
                errors.accept(status.getMessage());
            }
        }, errors);
    }
}
