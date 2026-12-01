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

package freerails.model.operations.train;

/**
 * Fixed train dimensions and timings: wagon and train lengths in model distance units, the
 * wagon limit, and how long a train stops at a station.
 */
public final class TrainConstants {

    /** Length of one engine or wagon, in model distance units. */
    public static final int WAGON_LENGTH = 80;
    /** Largest number of wagons a train may pull. */
    public static final int MAX_NUMBER_OF_WAGONS = 6;
    /** Length of the longest possible train: an engine and the maximum number of wagons. */
    public static final int MAX_TRAIN_LENGTH = (1 + MAX_NUMBER_OF_WAGONS) * WAGON_LENGTH;
    /** How long a train stops at a station to load and unload, in the time units of train motions. */
    public static final double STATION_STOP_DURATION = 10;

    /** Prevents instantiation of this constants class. */
    private TrainConstants() {
    }
}
