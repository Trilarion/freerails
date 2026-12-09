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

import java.util.ArrayList;
import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.Objects;

/** Immutable stop instruction for a train. */
public final class TrainOrder implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;
    private static final int MAXIMUM_NUMBER_OF_WAGONS = 6;

    /** Loading and consist behavior to apply at a stop. */
    public enum LoadingPolicy {
        KEEP_CONSIST,
        SPECIFIED_CONSIST,
        AUTO_CONSIST
    }

    private final LoadingPolicy loadingPolicy;
    private final List<Integer> consist;
    private final boolean waitUntilFull;
    private final boolean oneShot;
    private final int stationId;

    /**
     * Creates a train order from the supplied values.
     *
     * @param stationId the identifier to use
     * @param loadingPolicy the loading policy
     * @param consist the consist
     * @param waitUntilFull whether to wait until the train is full
     * @param oneShot the one shot
     */
    private TrainOrder(int stationId, LoadingPolicy loadingPolicy, List<Integer> consist,
                       boolean waitUntilFull, boolean oneShot) {
        this.loadingPolicy = Objects.requireNonNull(loadingPolicy);
        this.consist = List.copyOf(consist);
        if (loadingPolicy != LoadingPolicy.SPECIFIED_CONSIST && !this.consist.isEmpty()) {
            throw new IllegalArgumentException("Only a specified-consist stop can contain wagon types.");
        }
        if (loadingPolicy == LoadingPolicy.AUTO_CONSIST && waitUntilFull) {
            throw new IllegalArgumentException("An auto-consist stop cannot wait until full.");
        }
        this.waitUntilFull = loadingPolicy == LoadingPolicy.SPECIFIED_CONSIST
                && !this.consist.isEmpty() && waitUntilFull;
        this.oneShot = oneShot;
        this.stationId = stationId;
    }

    /**
     * Creates a stop order that keeps the train's current consist at the specified station.
     *
     * @param stationId the identifier to use
     * @return the stop order using the KEEP_CONSIST policy
     */
    public static TrainOrder keepConsist(int stationId) {
        return new TrainOrder(stationId, LoadingPolicy.KEEP_CONSIST, List.of(), false, false);
    }

    /**
     * Creates a stop order that loads the specified wagon consist at the specified station.
     *
     * @param stationId the identifier to use
     * @param consist the consist
     * @param waitUntilFull whether to wait until the train is full
     * @return the stop order using the SPECIFIED_CONSIST policy
     */
    public static TrainOrder specifiedConsist(int stationId, List<Integer> consist, boolean waitUntilFull) {
        return new TrainOrder(stationId, LoadingPolicy.SPECIFIED_CONSIST, consist, waitUntilFull, false);
    }

    /**
     * Creates a stop order that automatically selects a wagon consist at the specified station.
     *
     * @param stationId the identifier to use
     * @return the stop order using the AUTO_CONSIST policy
     */
    public static TrainOrder autoConsist(int stationId) {
        return new TrainOrder(stationId, LoadingPolicy.AUTO_CONSIST, List.of(), false, false);
    }

    /** Returns an otherwise identical stop that is removed after it is visited. */
    public TrainOrder asOneShot() {
        return oneShot ? this : new TrainOrder(stationId, loadingPolicy, consist, waitUntilFull, true);
    }

    /** Returns this stop with a new station and the same policy and one-shot status. */
    public TrainOrder withStation(int newStationId) {
        return new TrainOrder(newStationId, loadingPolicy, consist, waitUntilFull, oneShot);
    }

    /** Returns this stop with a new policy and the same station and one-shot status. */
    public TrainOrder withPolicy(LoadingPolicy newPolicy, List<Integer> newConsist, boolean newWaitUntilFull) {
        return new TrainOrder(stationId, newPolicy, newConsist, newWaitUntilFull, oneShot);
    }

    /**
     * Returns this stop with the train waiting until it is full switched on or off.
     *
     * @return the changed stop
     * @throws IllegalStateException if the stop specifies no wagons
     */
    public TrainOrder withWaitUntilFullToggled() {
        if (!hasSpecifiedConsist() || consist.isEmpty()) {
            throw new IllegalStateException("Select a stop with a specified wagon consist first.");
        }
        return withPolicy(LoadingPolicy.SPECIFIED_CONSIST, consist, !waitUntilFull);
    }

    /**
     * Returns this stop with one more wagon in its specified consist. A stop with another
     * policy gets a specified consist of just this wagon.
     *
     * @param cargoTypeId the wagon's cargo type
     * @return the changed stop
     * @throws IllegalStateException if the consist has the maximum number of wagons
     */
    public TrainOrder withWagon(int cargoTypeId) {
        List<Integer> wagons = new ArrayList<>(hasSpecifiedConsist() ? consist : List.of());
        if (wagons.size() >= MAXIMUM_NUMBER_OF_WAGONS) {
            throw new IllegalStateException("The selected stop already has the maximum number of wagons.");
        }
        wagons.add(cargoTypeId);
        return withPolicy(LoadingPolicy.SPECIFIED_CONSIST, wagons, waitUntilFull);
    }

    /**
     * Returns this stop without the last wagon of its specified consist. A stop left without
     * wagons does not wait until full.
     *
     * @return the changed stop
     * @throws IllegalStateException if the stop specifies no wagons
     */
    public TrainOrder withoutLastWagon() {
        if (!hasSpecifiedConsist() || consist.isEmpty()) {
            throw new IllegalStateException("The selected stop has no specified wagons.");
        }
        List<Integer> wagons = consist.subList(0, consist.size() - 1);
        return withPolicy(LoadingPolicy.SPECIFIED_CONSIST, wagons, waitUntilFull && !wagons.isEmpty());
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
        if (!(obj instanceof TrainOrder other)) return false;
        return stationId == other.stationId
                && waitUntilFull == other.waitUntilFull
                && oneShot == other.oneShot
                && loadingPolicy == other.loadingPolicy
                && consist.equals(other.consist);
    }

    /**
     * Returns a hash code for this object.
     *
     * @return the hash code for this object
     */
    @Override
    public int hashCode() {
        return Objects.hash(stationId, loadingPolicy, consist, waitUntilFull, oneShot);
    }

    /**
     * Returns the consist.
     *
     * @return the consist
     */
    public List<Integer> getConsist() {
        return consist;
    }

    /**
     * Returns the loading policy.
     *
     * @return the loading policy
     */
    public LoadingPolicy getLoadingPolicy() {
        return loadingPolicy;
    }

    /**
     * Returns whether specified consist.
     *
     * @return true if specified consist, otherwise false
     */
    public boolean hasSpecifiedConsist() {
        return loadingPolicy == LoadingPolicy.SPECIFIED_CONSIST;
    }

    /**
     * Returns whether order has wagons.
     *
     * @return the order has wagons
     */
    public boolean orderHasWagons() {
        return hasSpecifiedConsist() && !consist.isEmpty();
    }

    /**
     * Returns whether less than maximum number of wagons.
     *
     * @return true if less than maximum number of wagons, otherwise false
     */
    public boolean hasLessThanMaximumNumberOfWagons() {
        return consist.size() < MAXIMUM_NUMBER_OF_WAGONS;
    }

    /**
     * Returns whether auto consist.
     *
     * @return true if auto consist, otherwise false
     */
    public boolean isAutoConsist() {
        return loadingPolicy == LoadingPolicy.AUTO_CONSIST;
    }

    /**
     * Returns whether wait until full.
     *
     * @return true if wait until full, otherwise false
     */
    public boolean isWaitUntilFull() {
        return waitUntilFull;
    }

    /**
     * Returns whether one shot.
     *
     * @return true if one shot, otherwise false
     */
    public boolean isOneShot() {
        return oneShot;
    }

    /**
     * Returns the station id.
     *
     * @return the station id
     */
    public int getStationId() {
        return stationId;
    }
}
