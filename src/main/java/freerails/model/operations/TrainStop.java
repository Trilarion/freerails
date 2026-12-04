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

package freerails.model.operations;

import freerails.model.cargo.CargoBatchBundle;
import freerails.model.cargo.ImmutableCargoBatchBundle;
import freerails.model.cargo.UnmodifiableCargoBatchBundle;
import freerails.model.train.motion.TrainMotion;
import freerails.model.train.schedule.ScheduleState;
import freerails.model.train.schedule.TrainOrder;
import freerails.model.player.Player;
import freerails.model.simulation.Time;
import freerails.model.world.UnmodifiableWorld;
import freerails.util.geometry.IntPoint2D;
import freerails.model.train.Train;
import freerails.model.train.TrainConfiguration;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.util.ArrayList;
import java.util.List;

/**
 * Decides what happens to a train at a station: changes of its wagons and schedule, loading and
 * unloading of cargo, and whether it waits for a full load. It works on a read-only world and
 * records the resulting changes in order, for the caller to turn into moves.
 */
public final class TrainStop {

    /** How long a train stops at a station to load and unload, in the time units of train motions. */
    public static final double STOP_DURATION = 10;

    private static final TaggedLogger logger = Logger.tag("TrainStop");

    /** A change that a train stop makes. */
    public sealed interface Change permits ConsistChange, ScheduleChange, CargoTransfer, MotionChange {
    }

    /**
     * The train gets other wagons.
     *
     * @param wagonTypes the new wagon types
     */
    public record ConsistChange(List<Integer> wagonTypes) implements Change {
    }

    /**
     * The train's schedule changes.
     *
     * @param schedule the new schedule
     */
    public record ScheduleChange(ScheduleState schedule) implements Change {
    }

    /**
     * Cargo is unloaded from and loaded onto the train at a station.
     *
     * @param stationId the station
     * @param waiting whether the train waits for a full load there
     * @param autoConsist whether the wagons are chosen automatically
     * @param trainCargoBefore the train's cargo before the transfer
     * @param plan the cargo transfer
     */
    public record CargoTransfer(int stationId, boolean waiting, boolean autoConsist,
                                UnmodifiableCargoBatchBundle trainCargoBefore, CargoHandling.CargoTransferPlan plan)
            implements Change {
    }

    /**
     * The train gets a new motion.
     *
     * @param motion the new motion
     */
    public record MotionChange(TrainMotion motion) implements Change {
    }

    private final Player player;
    private final int trainId;
    private final UnmodifiableWorld world;
    private final List<Change> changes = new ArrayList<>();
    private TrainConfiguration resultingConfiguration;
    private ScheduleState resultingSchedule;
    private CargoBatchBundle resultingCargo;
    private boolean waitingForFullLoad;

    /**
     * Starts deciding the stop of a train from its current state.
     *
     * @param trainId the train
     * @param player the train's owner
     * @param world read-only world containing the train
     */
    public TrainStop(int trainId, Player player, UnmodifiableWorld world) {
        this.trainId = trainId;
        this.player = player;
        this.world = world;
        Train train = world.getTrain(player, trainId);
        resultingConfiguration = train.getConfiguration();
        resultingSchedule = new ScheduleState(train.getSchedule());
        resultingCargo = new CargoBatchBundle(train.getCargoBatchBundle());
    }

    /**
     * Handles the train arriving at a location. At its scheduled stop, the train takes the
     * order's wagons, moves on in its schedule unless it waits for a full load, and loads and
     * unloads cargo. At another station, it only loads and unloads cargo.
     *
     * @param location the location the train arrives at
     */
    public void arrivesAtPoint(IntPoint2D location) {
        IntPoint2D targetPoint = TrainMovement.getTargetLocation(world, player, trainId);

        if (location.equals(targetPoint)) {
            TrainOrder order = resultingSchedule.getOrder(resultingSchedule.getCurrentOrderIndex());
            int stationId = resultingSchedule.getNextStationId();

            // Loading time is modelled by the station-stop motion duration.
            if (order.hasSpecifiedConsist()) {
                resultingConfiguration = resultingConfiguration.withWagonTypes(order.getConsist());
                changes.add(new ConsistChange(order.getConsist()));
            }
            updateSchedule();
            loadAndUnloadCargo(stationId, true, order.isAutoConsist());
        } else {
            // not a scheduled stop but still a station
            Integer stationId = StationLookup.getStationId(world, player, location);
            if (stationId != null) {
                loadAndUnloadCargo(stationId, false, false);
            }
        }
    }

    /**
     * Decides again for a train that waits for a full load at a station: it may change its
     * wagons, loads any waiting cargo, and stops waiting when it is full or its order no longer
     * says to wait. If the train becomes longer, a stop motion with the new length and the
     * resulting state is planned; the train then continues in its next update.
     *
     * @return {@code true} if the train keeps waiting
     * @throws IllegalStateException if the train is not at a station
     */
    public boolean refreshWaitingForFullLoad() {
        Train train = world.getTrain(player, trainId);
        Integer stationId = StationLookup.getStationId(world, player, train.getLocation(Time.INFINITY));
        if (stationId == null) {
            throw new IllegalStateException();
        }

        // The train's orders may have changed...
        TrainOrder order = resultingSchedule.getOrder(resultingSchedule.getCurrentOrderIndex());

        // Should we go to another station?
        if (stationId != order.getStationId()) {
            return false;
        }

        // Should we change the consist?
        int oldLength = resultingConfiguration.getLength();
        if (order.hasSpecifiedConsist() && !resultingConfiguration.wagonTypes().equals(order.getConsist())) {
            resultingConfiguration = resultingConfiguration.withWagonTypes(order.getConsist());
            changes.add(new ConsistChange(order.getConsist()));
        }

        // Add any cargo that is waiting.
        loadAndUnloadCargo(resultingSchedule.getNextStationId(), order.isWaitUntilFull(), order.isAutoConsist());

        // Should we stop waiting?
        if (!order.isWaitUntilFull()
                || TrainLoading.isTrainFull(world, resultingCargo, resultingConfiguration.wagonTypes())) {
            updateSchedule();
            waitingForFullLoad = false;
        } else {
            waitingForFullLoad = true;
        }

        // Has the train become longer? Then its motion must hold the longer train. The train
        // stops for this update with the state it ends in, and continues in the next one.
        if (resultingConfiguration.getLength() > oldLength) {
            changes.add(new MotionChange(TrainMovement.stopMotion(world, train.getLastMotion(),
                    resultingConfiguration.getLength(), 0, waitingForFullLoad)));
        }
        return waitingForFullLoad;
    }

    /**
     * Returns the changes recorded since the last call and forgets them.
     *
     * @return the changes, in the order they were made
     */
    public List<Change> takeChanges() {
        List<Change> currentChanges = List.copyOf(changes);
        changes.clear();
        return currentChanges;
    }

    /**
     * Returns the train's wagons after the changes.
     *
     * @return the resulting configuration
     */
    public TrainConfiguration getResultingTrainConfiguration() {
        return resultingConfiguration;
    }

    /**
     * Tells whether the train waits for a full load after the changes.
     *
     * @return {@code true} if the train waits
     */
    public boolean isWaitingForFullLoad() {
        return waitingForFullLoad;
    }

    /**
     * Unloads and loads cargo at a station.
     *
     * @param stationId the station
     * @param waiting whether the train waits for a full load there
     * @param autoConsist whether the wagons are chosen automatically
     */
    private void loadAndUnloadCargo(int stationId, boolean waiting, boolean autoConsist) {
        UnmodifiableCargoBatchBundle cargoBefore = new ImmutableCargoBatchBundle(resultingCargo);
        CargoHandling.CargoTransferPlan plan = CargoHandling.prepareCargoTransfer(world, player, resultingSchedule,
                resultingCargo, resultingConfiguration, world.getStation(player, stationId), autoConsist);
        changes.add(new CargoTransfer(stationId, waiting, autoConsist, cargoBefore, plan));
        resultingCargo = new CargoBatchBundle(plan.trainAfter());
        resultingConfiguration = resultingConfiguration.withWagonTypes(plan.consist());
    }

    /**
     * Moves the train on to its next stop unless it waits for a full load.
     */
    private void updateSchedule() {
        waitingForFullLoad = TrainLoading.isWaitingForFullLoad(
                world, resultingSchedule, resultingCargo, resultingConfiguration.wagonTypes());

        if (!waitingForFullLoad) {
            resultingSchedule = resultingSchedule.gotoNextStation();
            changes.add(new ScheduleChange(resultingSchedule));

            if (resultingSchedule.getNextStationId() == -1) {
                logger.warn("Train " + trainId + " has no next stop and doesn't know where to go next!");
            }
        }
    }
}
