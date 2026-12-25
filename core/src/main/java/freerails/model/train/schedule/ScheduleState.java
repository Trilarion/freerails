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

package freerails.model.train.schedule;

import java.io.Serial;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/** Immutable train schedule containing an ordered route and its current stop. */
public final class ScheduleState implements UnmodifiableSchedule {
    @Serial
    private static final long serialVersionUID = 1L;
    public static final UnmodifiableSchedule EMPTY = new ScheduleState();
    private static final int MAXIMUM_ONE_SHOT_STOPS = 1;
    /** The most stops that {@link #initialSchedule} gives a newly built train. */
    public static final int MAXIMUM_STOPS_OF_NEW_TRAIN = 5;

    /**
     * Stores the immutable stop orders and current order index for a train schedule, and
     * whether the train has priority.
     *
     * @param orders the ordered train stops in the schedule
     * @param currentOrderIndex the index of the stop currently being processed
     * @param priority whether the train goes first on contested track
     */
    private record State(List<TrainOrder> orders, int currentOrderIndex, boolean priority) implements java.io.Serializable {
        /**
         * Creates a state from the supplied values.
         *
         * @param orders the orders
         * @param currentOrderIndex the index to use
         * @param priority whether the train has priority
         */
        private State {
            orders = List.copyOf(orders);
        }
    }

    private final State state;

    /**
     * Creates a schedule state from the supplied values.
     */
    public ScheduleState() {
        this(List.of(), -1, false);
    }

    /**
     * Creates the schedule of a newly built train: a stop at each of the first
     * {@link #MAXIMUM_STOPS_OF_NEW_TRAIN} stations, starting with the first.
     *
     * @param stationIds IDs of the player's stations, in the order to visit them
     * @param autoConsist {@code true} to choose the wagons automatically at each stop, as for a
     *                    train built without wagons; {@code false} to keep the train's wagons
     * @return the schedule; empty if there are no stations
     */
    public static ScheduleState initialSchedule(Iterable<Integer> stationIds, boolean autoConsist) {
        ScheduleState schedule = new ScheduleState();
        for (int stationId : stationIds) {
            if (schedule.getNumberOfOrders() >= MAXIMUM_STOPS_OF_NEW_TRAIN) {
                break;
            }
            schedule = schedule.addOrder(autoConsist
                    ? TrainOrder.autoConsist(stationId)
                    : TrainOrder.keepConsist(stationId));
        }
        return schedule.getNumberOfOrders() == 0 ? schedule : schedule.setOrderToGoto(0);
    }

    /**
     * Creates a schedule state from the supplied values.
     *
     * @param schedule the schedule
     */
    public ScheduleState(UnmodifiableSchedule schedule) {
        this(copyOrders(schedule), schedule.getCurrentOrderIndex(), schedule.isPriority());
    }

    /**
     * Creates a schedule state without priority from the supplied values.
     *
     * @param orders the orders
     * @param currentOrderIndex the index to use
     */
    public ScheduleState(TrainOrder[] orders, int currentOrderIndex) {
        this(Arrays.asList(orders.clone()), currentOrderIndex, false);
    }

    /**
     * Creates a schedule state from the supplied values.
     *
     * @param orders the orders
     * @param currentOrderIndex the index to use
     * @param priority whether the train has priority
     */
    private ScheduleState(List<TrainOrder> orders, int currentOrderIndex, boolean priority) {
        validate(orders, currentOrderIndex);
        state = new State(orders, currentOrderIndex, priority);
    }

    /**
     * Returns the stop orders stored in this schedule state.
     *
     * @return the orders
     */
    private List<TrainOrder> orders() {
        return state.orders();
    }

    /**
     * Returns the orders.
     *
     * @param schedule the schedule
     * @return the orders
     */
    private static List<TrainOrder> copyOrders(UnmodifiableSchedule schedule) {
        List<TrainOrder> orders = new ArrayList<>(schedule.getNumberOfOrders());
        for (int i = 0; i < schedule.getNumberOfOrders(); i++) {
            orders.add(schedule.getOrder(i));
        }
        return orders;
    }

    /**
     * Validates the current state and reports invalid values.
     *
     * @param orders the orders
     * @param currentOrderIndex the index to use
     */
    private static void validate(List<TrainOrder> orders, int currentOrderIndex) {
        int oneShotCount = 0;
        int regularCount = 0;
        for (TrainOrder order : orders) {
            Objects.requireNonNull(order);
            if (order.isOneShot()) {
                oneShotCount++;
            } else {
                regularCount++;
            }
        }
        if (oneShotCount > MAXIMUM_ONE_SHOT_STOPS || regularCount > MAXIMUM_NUMBER_OF_STOPS
                || orders.size() > MAXIMUM_NUMBER_OF_STOPS + MAXIMUM_ONE_SHOT_STOPS) {
            throw new IllegalArgumentException("Schedule exceeds its stop limit.");
        }
        if (currentOrderIndex < -1 || currentOrderIndex >= orders.size()
                || (orders.isEmpty() != (currentOrderIndex == -1))) {
            throw new IllegalArgumentException("Invalid current stop index: " + currentOrderIndex);
        }
    }

    /** Returns a schedule with an urgent one-shot stop inserted before the current stop. */
    public ScheduleState addUrgentOrder(TrainOrder order) {
        if (!canAddUrgentOrder()) {
            throw new IllegalStateException("An urgent stop already exists or the schedule is full.");
        }
        List<TrainOrder> updatedOrders = new ArrayList<>(orders());
        int insertionIndex = state.currentOrderIndex() == -1 ? updatedOrders.size() : state.currentOrderIndex();
        updatedOrders.add(insertionIndex, order.asOneShot());
        return new ScheduleState(updatedOrders, insertionIndex, state.priority());
    }

    /**
     * Returns whether add urgent order.
     *
     * @return true if add urgent order, otherwise false
     */
    public boolean canAddUrgentOrder() {
        if (orders().stream().anyMatch(TrainOrder::isOneShot)) {
            return false;
        }
        long regularCount = orders().stream().filter(order -> !order.isOneShot()).count();
        return regularCount <= MAXIMUM_NUMBER_OF_STOPS;
    }

    /**
     * Removes the stop at the specified position.
     * Removing an index beyond the end of the schedule leaves it unchanged.
     */
    public ScheduleState removeOrder(int orderNumber) {
        if (orderNumber >= orders().size()) {
            return this;
        }
        List<TrainOrder> updatedOrders = new ArrayList<>(orders());
        updatedOrders.remove(orderNumber);
        int currentIndex = state.currentOrderIndex();
        if (updatedOrders.isEmpty()) {
            currentIndex = -1;
        } else if (currentIndex > orderNumber) {
            currentIndex--;
        } else if (currentIndex == orderNumber && currentIndex >= updatedOrders.size()) {
            currentIndex = 0;
        }
        return new ScheduleState(updatedOrders, currentIndex, state.priority());
    }

    /** Returns a schedule with an ordinary stop inserted at the specified position. */
    public ScheduleState addOrder(int orderNumber, TrainOrder order) {
        if (order.isOneShot()) {
            throw new IllegalArgumentException("Use addUrgentOrder for a one-shot stop.");
        }
        if (orderNumber < 0 || orderNumber > orders().size()) {
            throw new IllegalArgumentException(String.valueOf(orderNumber));
        }
        if (!canAddOrder()) {
            throw new IllegalStateException("The train schedule is full.");
        }
        List<TrainOrder> updatedOrders = new ArrayList<>(orders());
        updatedOrders.add(orderNumber, order);
        int currentIndex = state.currentOrderIndex();
        if (currentIndex == -1) {
            currentIndex = orderNumber;
        } else if (currentIndex >= orderNumber) {
            currentIndex++;
        }
        return new ScheduleState(updatedOrders, currentIndex, state.priority());
    }

    /**
     * Adds the add order to this schedule state.
     *
     * @param order the order
     * @return the add order
     */
    public ScheduleState addOrder(TrainOrder order) {
        return addOrder(orders().size(), order);
    }

    /** Replaces a stop, preserving its one-shot marker. */
    public ScheduleState setOrder(int orderNumber, TrainOrder order) {
        if (orderNumber < 0 || orderNumber > orders().size()) {
            throw new IllegalArgumentException(String.valueOf(orderNumber));
        }
        if (orderNumber == orders().size()) {
            return addOrder(orderNumber, order);
        }
        List<TrainOrder> updatedOrders = new ArrayList<>(orders());
        TrainOrder previous = updatedOrders.get(orderNumber);
        if (previous.isOneShot() && !order.isOneShot()) {
            order = order.asOneShot();
        }
        updatedOrders.set(orderNumber, order);
        return new ScheduleState(updatedOrders, state.currentOrderIndex(), state.priority());
    }

    /**
     * Returns the order.
     *
     * @param index the index to use
     * @return the order
     */
    @Override
    public TrainOrder getOrder(int index) {
        return orders().get(index);
    }

    /**
     * Returns the current order index.
     *
     * @return the current order index
     */
    @Override
    public int getCurrentOrderIndex() {
        return state.currentOrderIndex();
    }

    /**
     * Returns the next station id.
     *
     * @return the next station id
     */
    @Override
    public int getNextStationId() {
        int index = getCurrentOrderIndex();
        return index == -1 ? -1 : orders().get(index).getStationId();
    }

    /**
     * Returns whether the train goes before others on contested track.
     *
     * @return whether the train has priority
     */
    @Override
    public boolean isPriority() {
        return state.priority();
    }

    /**
     * Returns the schedule with or without priority.
     *
     * @param priority whether the train goes before others on contested track
     * @return the schedule with the same stops
     */
    public ScheduleState withPriority(boolean priority) {
        return new ScheduleState(orders(), state.currentOrderIndex(), priority);
    }

    /** Selects the specified stop as the next stop to visit. */
    public ScheduleState setOrderToGoto(int orderNumber) {
        if (orderNumber < 0 || orderNumber >= orders().size()) {
            throw new IllegalArgumentException(String.valueOf(orderNumber));
        }
        return new ScheduleState(orders(), orderNumber, state.priority());
    }

    /**
     * Completes the current stop. A one-shot stop is removed and the ordinary
     * stop that followed it becomes current; a regular stop advances cyclically.
     */
    public ScheduleState gotoNextStation() {
        int currentIndex = getCurrentOrderIndex();
        if (currentIndex == -1) {
            return this;
        }
        if (getOrder(currentIndex).isOneShot()) {
            return removeOrder(currentIndex);
        }
        int nextIndex = currentIndex + 1;
        if (nextIndex == orders().size()) {
            nextIndex = 0;
        }
        return new ScheduleState(orders(), nextIndex, state.priority());
    }

    /**
     * Returns the number of orders.
     *
     * @return the number of orders
     */
    @Override
    public int getNumberOfOrders() {
        return orders().size();
    }

    /**
     * Returns whether pull up.
     *
     * @param orderNumber the order number
     * @return true if pull up, otherwise false
     */
    public boolean canPullUp(int orderNumber) {
        return orderNumber > 0 && orderNumber < orders().size();
    }

    /**
     * Returns whether push down.
     *
     * @param orderNumber the order number
     * @return true if push down, otherwise false
     */
    public boolean canPushDown(int orderNumber) {
        return orderNumber >= 0 && orderNumber < orders().size() - 1;
    }

    /**
     * Moves the specified stop order one position earlier when possible.
     *
     * @param orderNumber the order number
     * @return the pull up
     */
    public ScheduleState pullUp(int orderNumber) {
        if (!canPullUp(orderNumber)) {
            throw new IllegalArgumentException(String.valueOf(orderNumber));
        }
        return moveOrder(orderNumber, orderNumber - 1);
    }

    /**
     * Moves the specified stop order one position later when possible.
     *
     * @param orderNumber the order number
     * @return the push down
     */
    public ScheduleState pushDown(int orderNumber) {
        if (!canPushDown(orderNumber)) {
            throw new IllegalArgumentException(String.valueOf(orderNumber));
        }
        return moveOrder(orderNumber, orderNumber + 1);
    }

    /**
     * Moves a stop order to the requested position when the move is valid.
     *
     * @param from the from
     * @param to the to
     * @return the move order
     */
    private ScheduleState moveOrder(int from, int to) {
        List<TrainOrder> updatedOrders = new ArrayList<>(orders());
        TrainOrder order = updatedOrders.remove(from);
        updatedOrders.add(to, order);
        int currentIndex = state.currentOrderIndex();
        if (currentIndex == from) {
            currentIndex = to;
        } else if (from < currentIndex && to >= currentIndex) {
            currentIndex--;
        } else if (from > currentIndex && to <= currentIndex) {
            currentIndex++;
        }
        return new ScheduleState(updatedOrders, currentIndex, state.priority());
    }

    /**
     * Returns whether add order.
     *
     * @return true if add order, otherwise false
     */
    public boolean canAddOrder() {
        return orders().stream().filter(order -> !order.isOneShot()).count() < MAXIMUM_NUMBER_OF_STOPS;
    }

    /**
     * Returns whether set goto station.
     *
     * @param orderNumber the order number
     * @return true if set goto station, otherwise false
     */
    public boolean canSetGotoStation(int orderNumber) {
        return orderNumber >= 0 && orderNumber < orders().size();
    }

    /**
     * Returns whether stops at station.
     *
     * @param stationId the identifier to use
     * @return the stops at station
     */
    @Override
    public boolean stopsAtStation(int stationId) {
        return orders().stream().anyMatch(order -> order.getStationId() == stationId);
    }

    /**
     * Removes the remove all stops at station from this schedule state.
     *
     * @param stationId the identifier to use
     * @return the remove all stops at station
     */
    public ScheduleState removeAllStopsAtStation(int stationId) {
        ScheduleState updated = this;
        int index = 0;
        while (index < updated.getNumberOfOrders()) {
            if (updated.getOrder(index).getStationId() == stationId) {
                updated = updated.removeOrder(index);
            } else {
                index++;
            }
        }
        return updated;
    }

    /**
     * Returns the canonical form of this object after deserialization.
     *
     * @return the read resolve
     */
    @Serial
    private Object readResolve() {
        return new ScheduleState(orders(), state.currentOrderIndex(), state.priority());
    }

    /**
     * Returns whether this object is equal to the specified object.
     *
     * @param obj the object to compare with this object
     * @return true if this object is equal to the specified object, otherwise false
     */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof ScheduleState schedule)) return false;
        return state.currentOrderIndex() == schedule.state.currentOrderIndex()
                && state.priority() == schedule.state.priority()
                && orders().equals(schedule.orders());
    }

    /**
     * Returns a hash code for this object.
     *
     * @return the hash code for this object
     */
    @Override
    public int hashCode() {
        return Objects.hash(orders(), state.currentOrderIndex(), state.priority());
    }
}
