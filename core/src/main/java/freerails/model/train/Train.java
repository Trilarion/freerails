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

package freerails.model.train;

import freerails.util.Identifiable;
import freerails.model.simulation.Time;
import freerails.model.track.TrackSection;
import freerails.model.cargo.UnmodifiableCargoBatchBundle;
import freerails.model.train.motion.TrainMotion;
import freerails.model.train.motion.TrainPositionOnMap;
import freerails.model.train.schedule.UnmodifiableSchedule;
import freerails.util.collections.BidirectionalIterator;
import freerails.util.geometry.IntPoint2D;
import freerails.model.map.TilePosition;
import org.jetbrains.annotations.NotNull;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/**
 * Identified train combining an immutable configuration with mutable runtime state.
 */
public class Train extends Identifiable {

    private TrainConfiguration configuration;
    private final TrainRuntimeState runtimeState;

    /**
     * Creates a train with the specified identifier and engine type.
     *
     * @param id unique train identifier
     * @param engineId engine type identifier
     */
    public Train(int id, int engineId) {
        this(id, new TrainConfiguration(engineId, List.of()));
    }

    /**
     * Creates a train with the specified immutable configuration.
     *
     * @param id unique train identifier
     * @param configuration engine and wagon configuration
     */
    public Train(int id, @NotNull TrainConfiguration configuration) {
        super(id);
        this.configuration = Objects.requireNonNull(configuration);
        this.runtimeState = new TrainRuntimeState();
    }

    /** Returns an iterator over this train's activities. */
    public BidirectionalIterator<TrainMotion> getActivities() {
        return runtimeState.getActivities();
    }

    /**
     * Does not start before the last activity has ended.
     *
     * @param activity activity to append; it is delayed until the previous activity ends
     */
    public void addActivity(@NotNull TrainMotion activity) {
        runtimeState.addActivity(activity);
    }

    /** Returns the train length in map-distance units, including its engine. */
    public int getLength() {
        return configuration.getLength();
    }

    /** Returns the number of wagons in the consist. */
    public int getNumberOfWagons() {
        return configuration.getNumberOfWagons();
    }

    /**
     * Returns the wagon type at the specified consist position.
     *
     * @param position zero-based wagon position
     * @return wagon type identifier
     * @throws IndexOutOfBoundsException if the position is outside the consist
     */
    public int getWagonType(int position) {
        return configuration.getWagonType(position);
    }

    /** Returns the engine type identifier. */
    public int getEngine() {
        return configuration.engineId();
    }

    /**
     * Sets the train's engine type.
     *
     * @param engineId engine type identifier
     */
    public void setEngine(int engineId) {
        configuration = configuration.withEngineId(engineId);
    }

    /** Returns the immutable engine and wagon configuration. */
    public TrainConfiguration getConfiguration() {
        return configuration;
    }

    /**
     * Replaces this train's configuration with an immutable value.
     *
     * @param configuration replacement configuration
     */
    public void setConfiguration(@NotNull TrainConfiguration configuration) {
        this.configuration = Objects.requireNonNull(configuration);
    }

    /** Returns this train's mutable cargo, schedule, and activity state. */
    public TrainRuntimeState getRuntimeState() {
        return runtimeState;
    }

    /** Returns the train's cargo batches through the read-only bundle interface. */
    public UnmodifiableCargoBatchBundle getCargoBatchBundle() {
        return runtimeState.getCargoBatchBundle();
    }

    /**
     * Makes a copy.
     *
     * @param cargoBatchBundle cargo contents to copy
     */
    public void setCargoBatchBundle(@NotNull UnmodifiableCargoBatchBundle cargoBatchBundle) {
        runtimeState.setCargoBatchBundle(cargoBatchBundle);
    }

    /** Returns the train's schedule through the read-only schedule interface. */
    public UnmodifiableSchedule getSchedule() {
        return runtimeState.getSchedule();
    }

    /**
     * Replaces the schedule with a defensive copy.
     *
     * @param schedule schedule to copy
     */
    public void setSchedule(@NotNull UnmodifiableSchedule schedule) {
        runtimeState.setSchedule(schedule);
    }

    /**
     * Returns the train's consist: an immutable ordered snapshot of its wagon type identifiers.
     *
     * @return wagon type identifiers in consist order
     */
    public List<Integer> getConsist() {
        return configuration.wagonTypes();
    }

    /**
     * Replaces the train's consist with a copy of the supplied wagon type identifiers.
     *
     * @param wagonTypes ordered wagon type identifiers for the new consist
     */
    public void setConsist(@NotNull List<Integer> wagonTypes) {
        configuration = configuration.withWagonTypes(wagonTypes);
    }

    /**
     * Finds the activity whose time interval contains or precedes the requested time.
     *
     * @param time game time in ticks
     * @return current or most recently started train motion
     * @throws IllegalStateException if the train has no activities
     */
    public TrainMotion findCurrentMotion(double time) {
        return runtimeState.findCurrentMotion(time);
    }

    /**
     * Returns where the train is at a time.
     *
     * <p>A time before the start of the current motion (a gap between two motions or a time
     * before the first one) yields the motion's start position; a time after its end yields
     * its end position.
     *
     * @param time game time in ticks, including the fraction since the last tick
     * @return the train's position at that time
     * @throws IllegalStateException if the train has no activities
     */
    public TrainPositionOnMap positionAt(double time) {
        TrainMotion motion = findCurrentMotion(time);
        double elapsed = Math.clamp(time - motion.getStartTime(), 0.0d, motion.getDuration());
        return motion.getStateAtTime(elapsed);
    }

    /**
     * Returns how fast the train runs at a time.
     *
     * @param time game time in ticks
     * @return the speed in model units per tick, 0 if the train stands or its last movement is over
     * @throws IllegalStateException if the train has no activities
     */
    public double speedAt(double time) {
        TrainMotion motion = findCurrentMotion(time);
        double elapsed = time - motion.getStartTime();
        if (!motion.isMovement() || elapsed < 0 || elapsed > motion.getDuration()) {
            return 0;
        }
        return motion.getSpeeds().calculateSpeedAtTime(Math.min(elapsed, motion.getSpeeds().getTotalTime()));
    }

    /**
     * Returns whether the train's latest movement is a departure: it starts from a stop at a
     * station or it is the train's first movement.
     *
     * @return {@code true} if the latest movement directly follows a station stop or no earlier
     *         movement exists
     */
    public boolean latestMovementLeavesStation() {
        return runtimeState.latestMovementLeavesStation();
    }

    /**
     * Returns the latest activity, which is the one the train ends up in.
     *
     * @return last train motion
     * @throws IllegalStateException if the train has no activities
     */
    public TrainMotion getLastMotion() {
        return runtimeState.getLastMotion();
    }

    /**
     * Convenience function.
     *
     * @param time the time at which train movement is checked
     * @return {@code true} if the train's current motion ends with nonzero speed
     */
    public boolean isMoving(@NotNull Time time) {
        TrainMotion trainMotion = findCurrentMotion(time.ticks());
        double speed = trainMotion.getSpeedAtEnd();
        return speed != 0;
    }

    /**
     * Returns the track sections traversed by the train's current motion path.
     *
     * @param time game time
     * @return track sections occupied along the current motion path
     */
    public HashSet<TrackSection> occupiedTrackSection(@NotNull Time time) {
        TrainMotion trainMotion = findCurrentMotion(time.ticks());
        return TrackSection.along(trainMotion.getPath());
    }

    /**
     * Returns the tile location at the end of the current motion's path.
     *
     * @param time game time
     * @return train location in tile coordinates
     */
    public @NotNull IntPoint2D getLocation(@NotNull Time time) {
        TrainMotion trainMotion = findCurrentMotion(time.ticks());
        TilePosition tilePosition = trainMotion.getFinalPosition();
        return tilePosition.getLocation();
    }

    /** Compares train identity, configuration, and runtime state. */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Train o)) {
            return false;
        }
        return getId() == o.getId()
                && Objects.equals(configuration, o.configuration)
                && Objects.equals(runtimeState, o.runtimeState);
    }
}
