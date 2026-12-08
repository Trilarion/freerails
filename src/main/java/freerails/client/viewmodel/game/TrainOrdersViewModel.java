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
import freerails.client.service.game.GameQueries.Choice;
import freerails.client.service.game.GameQueries.ScheduleSnapshot;
import freerails.client.service.game.GameQueries.StationChoice;
import freerails.client.viewmodel.UiResults;
import freerails.model.train.TrainConfiguration;
import freerails.model.train.schedule.ScheduleState;
import freerails.model.train.schedule.TrainOrder;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;
import java.util.function.Consumer;

/**
 * The schedule of a train and the commands that change it. Each command works on the selected
 * stop and reads the schedule again once the server's world shows the change. Confined to the
 * user interface thread.
 */
public final class TrainOrdersViewModel {

    private final int trainId;
    private final GameActions actions;
    private final GameQueries queries;
    private final UiExecutor ui;
    private final Consumer<String> errors;
    private final ObservableList<TrainOrder> orders = FXCollections.observableArrayList();
    private final IntegerProperty selectedIndex = new SimpleIntegerProperty(this, "selectedIndex", -1);
    private Map<Integer, String> stationNames = Map.of();

    /**
     * Creates the view model of a train.
     *
     * @param trainId the train
     * @param actions changes the schedule
     * @param queries reads the schedule
     * @param ui the user interface thread
     * @param errors shows an error to the player
     */
    public TrainOrdersViewModel(int trainId, GameActions actions, GameQueries queries, UiExecutor ui,
                                Consumer<String> errors) {
        this.trainId = trainId;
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
        return trainId;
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
     * Describes a stop.
     *
     * @param order the stop
     * @return the text
     */
    public String describe(TrainOrder order) {
        String station = stationNames.getOrDefault(order.getStationId(), "Station " + order.getStationId());
        return (order.isOneShot() ? "Urgent: " : "") + station + " — " + order.getLoadingPolicy()
                + (order.isWaitUntilFull() ? ", wait until full" : "");
    }

    /**
     * Reads the schedule again. If the stops changed, the current stop is selected.
     */
    public void refresh() {
        UiResults.handle(queries.schedule(trainId), ui, schedule -> schedule.ifPresent(this::show), errors);
    }

    /**
     * Shows a schedule.
     *
     * @param schedule the schedule
     */
    private void show(ScheduleSnapshot schedule) {
        stationNames = schedule.stationNames();
        if (!orders.equals(schedule.orders())) {
            orders.setAll(schedule.orders());
            if (schedule.currentIndex() >= 0) {
                selectedIndex.set(schedule.currentIndex());
            }
        }
    }

    /**
     * Returns the player's stations to choose a stop from.
     *
     * @return the stations, on the user interface thread
     */
    public CompletableFuture<List<StationChoice>> stationChoices() {
        return UiResults.onUi(queries.stations(), ui);
    }

    /**
     * Returns the wagon types.
     *
     * @return the cargo types, on the user interface thread
     */
    public CompletableFuture<List<Choice>> cargoChoices() {
        return UiResults.onUi(queries.cargoTypes(), ui);
    }

    /**
     * Returns whether a stop is selected, and tells the player to select one if not.
     *
     * @return whether a stop is selected
     */
    public boolean requireSelection() {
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
        change(schedule -> {
            TrainOrder order = TrainOrder.keepConsist(station.id());
            if (urgent) {
                if (!schedule.canAddUrgentOrder()) {
                    throw new IllegalStateException("An urgent stop already exists or the schedule is full.");
                }
                return schedule.addUrgentOrder(order);
            }
            if (!schedule.canAddOrder()) {
                throw new IllegalStateException("The train schedule is full.");
            }
            return schedule.addOrder(order);
        });
    }

    /** Sends the train to the selected stop now. */
    public void goTo() {
        changeSelected((schedule, index) -> schedule.setOrderToGoto(index));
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
        changeSelected((schedule, index) -> {
            TrainOrder order = schedule.getOrder(index);
            if (!order.hasSpecifiedConsist() || order.getConsist().isEmpty()) {
                throw new IllegalStateException("Select a stop with a specified wagon consist first.");
            }
            return schedule.setOrder(index, order.withPolicy(TrainOrder.LoadingPolicy.SPECIFIED_CONSIST,
                    order.getConsist(), !order.isWaitUntilFull()));
        });
    }

    /**
     * Adds a wagon to the consist of the selected stop.
     *
     * @param cargo the wagon's cargo type
     */
    public void addWagon(Choice cargo) {
        changeSelected((schedule, index) -> {
            TrainOrder order = schedule.getOrder(index);
            List<Integer> consist = new ArrayList<>(order.hasSpecifiedConsist() ? order.getConsist() : List.of());
            if (!TrainConfiguration.canAddWagon(consist)) {
                throw new IllegalStateException("The selected stop already has the maximum number of wagons.");
            }
            consist.add(cargo.id());
            return schedule.setOrder(index, order.withPolicy(TrainOrder.LoadingPolicy.SPECIFIED_CONSIST,
                    consist, order.isWaitUntilFull()));
        });
    }

    /** Removes the last wagon of the selected stop's consist. */
    public void removeLastWagon() {
        changeSelected((schedule, index) -> {
            TrainOrder order = schedule.getOrder(index);
            if (!order.hasSpecifiedConsist() || order.getConsist().isEmpty()) {
                throw new IllegalStateException("The selected stop has no specified wagons.");
            }
            List<Integer> consist = new ArrayList<>(order.getConsist());
            consist.removeLast();
            return schedule.setOrder(index, order.withPolicy(TrainOrder.LoadingPolicy.SPECIFIED_CONSIST,
                    consist, order.isWaitUntilFull() && !consist.isEmpty()));
        });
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
        UiResults.handle(actions.changeSchedule(trainId, update), ui, status -> {
            if (status.isSuccess()) {
                refresh();
            } else {
                errors.accept(status.getMessage());
            }
        }, errors);
    }
}
