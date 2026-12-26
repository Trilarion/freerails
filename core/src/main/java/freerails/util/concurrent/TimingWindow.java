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

package freerails.util.concurrent;

import java.time.Duration;
import java.util.Objects;

/**
 * Sums up measured values, such as durations, of the last few seconds: how many there were, their
 * average, and the largest. Older values drop out in steps of a tenth of the window, so adding a
 * value costs next to nothing. The caller passes the time. Not thread-safe.
 */
public final class TimingWindow {

    private static final int STEPS = 10;
    private static final double NANOS_PER_SECOND = 1e9;

    private final long stepNanos;
    private final long[] steps = new long[STEPS];
    private final int[] counts = new int[STEPS];
    private final double[] sums = new double[STEPS];
    private final double[] maxima = new double[STEPS];
    private boolean started;
    private long firstNanos;

    /**
     * Creates an empty window.
     *
     * @param length how long a value counts
     * @throws IllegalArgumentException if the length is not positive
     */
    public TimingWindow(Duration length) {
        stepNanos = Objects.requireNonNull(length, "length").toNanos() / STEPS;
        if (stepNanos <= 0) {
            throw new IllegalArgumentException("The length must be positive.");
        }
    }

    /**
     * Adds a value.
     *
     * @param value the value, not negative
     * @param nowNanos the current {@link System#nanoTime()}
     */
    public void add(double value, long nowNanos) {
        if (!started) {
            started = true;
            firstNanos = nowNanos;
        }
        long step = Math.floorDiv(nowNanos, stepNanos);
        int index = Math.floorMod(step, STEPS);
        if (steps[index] != step) {
            steps[index] = step;
            counts[index] = 0;
            sums[index] = 0;
            maxima[index] = 0;
        }
        counts[index]++;
        sums[index] += value;
        maxima[index] = Math.max(maxima[index], value);
    }

    /**
     * Sums up the values that still count.
     *
     * @param nowNanos the current {@link System#nanoTime()}
     * @return the summary
     */
    public Summary summary(long nowNanos) {
        long step = Math.floorDiv(nowNanos, stepNanos);
        int count = 0;
        double sum = 0;
        double maximum = 0;
        for (int i = 0; i < STEPS; i++) {
            if (counts[i] > 0 && step - steps[i] < STEPS) {
                count += counts[i];
                sum += sums[i];
                maximum = Math.max(maximum, maxima[i]);
            }
        }
        if (count == 0) {
            return Summary.NONE;
        }
        // The window reaches back to the start of its oldest step, but not before the first value.
        long covered = Math.min(nowNanos - firstNanos, nowNanos - (step - STEPS + 1) * stepNanos);
        return new Summary(count, sum / count, maximum, count * NANOS_PER_SECOND / Math.max(covered, stepNanos));
    }

    /**
     * The values of a window.
     *
     * @param count how many values there are
     * @param average their average, or 0 without values
     * @param maximum the largest, or 0 without values
     * @param perSecond how many values there were per second
     */
    public record Summary(int count, double average, double maximum, double perSecond) {

        /** The summary of no values. */
        public static final Summary NONE = new Summary(0, 0, 0, 0);

        /**
         * Sums up the values of two windows of the same length.
         *
         * @param other the other summary
         * @return the summary of all values
         */
        public Summary plus(Summary other) {
            int total = count + other.count;
            return total == 0 ? NONE : new Summary(total, (average * count + other.average * other.count) / total,
                    Math.max(maximum, other.maximum), perSecond + other.perSecond);
        }
    }
}
