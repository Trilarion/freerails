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
import freerails.client.i18n.Messages;
import freerails.client.i18n.ScenarioNames;
import freerails.client.service.game.GameActions;
import freerails.client.service.game.GameQueries;
import freerails.client.service.game.TrainConsist;
import freerails.client.service.game.TrainReportSnapshot;
import freerails.client.viewmodel.UiResults;
import freerails.model.train.schedule.ScheduleState;
import freerails.model.train.schedule.TrainOrder;
import freerails.client.service.game.StationChoice;
import freerails.client.service.game.CargoChoice;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.beans.property.SimpleBooleanProperty;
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
import java.util.stream.IntStream;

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
    private final BooleanProperty priority = new SimpleBooleanProperty(this, "priority");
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
     * Returns whether the train goes first on contested track. After changing the property, the
     * view calls {@link #applyPriority}.
     *
     * @return the property
     */
    public BooleanProperty priorityProperty() {
        return priority;
    }

    /** Gives the train the priority that the property has, or takes it away. */
    public void applyPriority() {
        boolean chosen = priority.get();
        change(schedule -> schedule.withPriority(chosen));
    }

    /**
     * Describes a stop: its station and what happens to the wagons there.
     *
     * @param order the stop
     * @return the text
     */
    public String describe(TrainOrder order) {
        String station = Objects.requireNonNullElseGet(stationNames.get(order.getStationId()),
                () -> Messages.text("schedule.unknown_station", order.getStationId()));
        String wagons = switch (order.getLoadingPolicy()) {
            case KEEP_CONSIST -> Messages.text("schedule.keep_consist");
            case AUTO_CONSIST -> Messages.text("schedule.auto_consist");
            case SPECIFIED_CONSIST -> order.getConsist().isEmpty() ? Messages.text("schedule.no_wagons")
                    : Messages.text("schedule.change_consist",
                    order.getConsist().stream().map(this::cargoName).collect(Collectors.joining(", ")));
        };
        String stop = station + " — " + (order.isWaitUntilFull() ? Messages.text("schedule.wait", wagons) : wagons);
        return order.isOneShot() ? Messages.text("schedule.urgent", stop) : stop;
    }

    /**
     * Names a cargo type.
     *
     * @param cargoId the cargo type
     * @return the name for display
     */
    private String cargoName(int cargoId) {
        String name = cargoNames.get(cargoId);
        return name == null ? Messages.text("schedule.unknown_cargo", cargoId) : ScenarioNames.cargo(name);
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
        cargoSummary.set(report.cargoOnBoard().isEmpty() ? Messages.text("train_report.empty")
                : report.cargoOnBoard().entrySet().stream()
                .map(entry -> ScenarioNames.cargo(entry.getKey()) + " (" + entry.getValue() + ")")
                .collect(Collectors.joining("; ")));
        nextStopIndex.set(report.currentIndex());
        priority.set(report.priority());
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
     * Lets the player select the station of a new stop, which keeps the consist.
     *
     * @param urgent whether the train goes there next, once, or the stop is added at the end
     * @param show shows the choice, if the player has a station
     */
    public void selectStationForNewStop(boolean urgent, Consumer<SelectStationViewModel> show) {
        // The schedule puts an urgent stop before the one the train heads for.
        int index = urgent && nextStopIndex.get() >= 0 ? nextStopIndex.get() : orders.size();
        selectStation(index, urgent ? SelectStationViewModel.Edit.URGENT : SelectStationViewModel.Edit.ADD,
                station -> addStop(station, urgent), show);
    }

    /**
     * Lets the player select another station for the selected stop. The game runs on meanwhile: if
     * the schedule changes, the choice is refused, because the stop may be another one by then.
     *
     * @param show shows the choice, if a stop is selected and the player has a station
     */
    public void selectStationForSelectedStop(Consumer<SelectStationViewModel> show) {
        if (!requireSelection()) {
            return;
        }
        int index = selectedIndex.get();
        List<TrainOrder> before = List.copyOf(orders);
        selectStation(index, SelectStationViewModel.Edit.CHANGE, station -> change(schedule -> {
            if (!before.equals(ordersOf(schedule))) {
                throw new IllegalStateException(
                        Messages.text("train_report.schedule_changed"));
            }
            return schedule.setOrder(index, schedule.getOrder(index).withStation(station.id()));
        }), show);
    }

    /**
     * Reads the map and lets the player select a station on it.
     *
     * @param index the position of the changed or new stop
     * @param edit what the station is for
     * @param accept receives the station
     * @param show shows the choice, if the player has a station
     */
    private void selectStation(int index, SelectStationViewModel.Edit edit, Consumer<StationChoice> accept,
                               Consumer<SelectStationViewModel> show) {
        List<Integer> stops = orders.stream().map(TrainOrder::getStationId).toList();
        UiResults.handle(queries.stationMap(), ui, map -> {
            if (map.stations().isEmpty()) {
                errors.accept(Messages.text("train_report.no_station"));
            } else {
                show.accept(new SelectStationViewModel(map, stops, index, edit, accept));
            }
        }, errors);
    }

    /**
     * Returns the stops of a schedule.
     *
     * @param schedule the schedule
     * @return the stops
     */
    private static List<TrainOrder> ordersOf(ScheduleState schedule) {
        return IntStream.range(0, schedule.getNumberOfOrders()).mapToObj(schedule::getOrder).toList();
    }

    /**
     * Lets the player choose a wagon to add to the selected stop.
     *
     * @param choose receives the cargo types, if a stop is selected and there are any
     */
    public void chooseWagon(Consumer<List<CargoChoice>> choose) {
        if (requireSelection()) {
            UiResults.offer(queries.cargoTypes(), ui, Messages.text("train_report.no_wagon_types"), choose, errors);
        }
    }

    /**
     * Returns whether a stop is selected, and tells the player to select one if not.
     *
     * @return whether a stop is selected
     */
    private boolean requireSelection() {
        if (selectedIndex.get() < 0) {
            errors.accept(Messages.text("train_report.no_stop_selected"));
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
    private void addStop(StationChoice station, boolean urgent) {
        TrainOrder order = TrainOrder.keepConsist(station.id());
        change(schedule -> urgent ? schedule.addUrgentOrder(order) : schedule.addOrder(order));
    }

    /** Sends the train to the selected stop now. */
    public void goTo() {
        changeSelected(ScheduleState::setOrderToGoto);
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
                throw new IllegalStateException(Messages.text("train_report.stop_gone"));
            }
            return update.apply(schedule, index);
        });
    }

    /**
     * Changes the schedule and reads it again, also after a failure, so that the report shows what
     * the train really does.
     *
     * @param update creates the new schedule from the current one
     */
    private void change(java.util.function.UnaryOperator<ScheduleState> update) {
        UiResults.handle(actions.changeSchedule(trainId.get(), update), ui, status -> {
            refresh();
            if (!status.isSuccess()) {
                errors.accept(status.getMessage());
            }
        }, message -> {
            refresh();
            errors.accept(message);
        });
    }
}
