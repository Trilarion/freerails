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

import freerails.model.train.motion.TrainConstants;
import freerails.util.Identifiable;
import freerails.util.IdentifiableUtils;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Immutable engine and wagon configuration for a train.
 *
 * <p>{@code wagonTypes} is the ordered list of wagon type identifiers; in train
 * terminology, that ordered list is the consist.
 *
 * @param engineId   the identifier of the engine
 * @param wagonTypes the wagon type identifiers, one per wagon, in order
 */
public record TrainConfiguration(int engineId, List<Integer> wagonTypes) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates a configuration with the specified engine and consist.
     *
     * @param engineId   engine type identifier
     * @param wagonTypes ordered wagon type identifiers forming the consist
     */
    public TrainConfiguration(int engineId, @NotNull List<Integer> wagonTypes) {
        this.engineId = engineId;
        this.wagonTypes = List.copyOf(wagonTypes);
    }

    /**
     * Returns the engine type identifier.
     */
    @Override
    public int engineId() {
        return engineId;
    }

    /**
     * Returns an immutable snapshot of the wagon type identifiers.
     */
    @Override
    public List<Integer> wagonTypes() {
        return wagonTypes;
    }

    /**
     * Returns the number of wagons in the consist.
     */
    public int getNumberOfWagons() {
        return wagonTypes.size();
    }

    /**
     * Returns the wagon type at the specified consist position.
     *
     * @param position zero-based wagon position
     * @return wagon type identifier
     * @throws IndexOutOfBoundsException if the position is outside the consist
     */
    public int getWagonType(int position) {
        return wagonTypes.get(position);
    }

    /**
     * Returns the train length in map-distance units, including its engine.
     */
    public int getLength() {
        return (1 + wagonTypes.size()) * TrainConstants.WAGON_LENGTH;
    }

    /**
     * Tests whether a train has at most {@link TrainConstants#MAX_NUMBER_OF_WAGONS} wagons.
     *
     * @param wagonTypes the train's wagons, one element per wagon
     * @return {@code true} if the number of wagons is allowed
     */
    public static boolean hasAllowedNumberOfWagons(Collection<?> wagonTypes) {
        return wagonTypes.size() <= TrainConstants.MAX_NUMBER_OF_WAGONS;
    }

    /**
     * Checks the wagons of a train: not more than {@link TrainConstants#MAX_NUMBER_OF_WAGONS},
     * and each of a known wagon type.
     *
     * @param wagonTypes      the train's wagon type identifiers, one element per wagon
     * @param knownWagonTypes the wagon types that exist, which are the cargo types
     * @return the reason why the wagons are not allowed, or empty if they are
     */
    public static Optional<String> checkWagons(@NotNull Collection<Integer> wagonTypes,
                                               @NotNull Collection<? extends Identifiable> knownWagonTypes) {
        if (!hasAllowedNumberOfWagons(wagonTypes)) {
            return Optional.of("A train has at most " + TrainConstants.MAX_NUMBER_OF_WAGONS + " wagons.");
        }
        for (int wagonTypeId : wagonTypes) {
            if (!IdentifiableUtils.containsId(wagonTypeId, knownWagonTypes)) {
                return Optional.of("Unknown wagon type ID " + wagonTypeId);
            }
        }
        return Optional.empty();
    }

    /**
     * Tests whether another wagon can be added to a train without exceeding
     * {@link TrainConstants#MAX_NUMBER_OF_WAGONS}.
     *
     * @param wagonTypes the train's wagons, one element per wagon
     * @return {@code true} if one more wagon is allowed
     */
    public static boolean canAddWagon(Collection<?> wagonTypes) {
        return wagonTypes.size() < TrainConstants.MAX_NUMBER_OF_WAGONS;
    }

    /**
     * Returns a configuration with a different engine and the same wagons.
     */
    public TrainConfiguration withEngineId(int newEngineId) {
        return new TrainConfiguration(newEngineId, wagonTypes);
    }

    /**
     * Returns a configuration with different wagons and the same engine.
     */
    public TrainConfiguration withWagonTypes(@NotNull List<Integer> newWagonTypes) {
        return new TrainConfiguration(engineId, newWagonTypes);
    }

    /**
     * Returns whether this object is equal to the specified object.
     *
     * @param obj the object to compare with this object
     * @return true if this object is equal to the specified object, otherwise false
     */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof TrainConfiguration(int id, List<Integer> types))) {
            return false;
        }
        return engineId == id && wagonTypes.equals(types);
    }

}
