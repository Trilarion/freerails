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

package freerails.util.net;

import java.util.Objects;

/**
 * A received message and when it arrived, so that its receiver can tell how long it waited.
 *
 * @param message the message
 * @param arrivedNanos the {@link System#nanoTime()} at which the message was read and decoded,
 *                     before it waited for a place in the queue
 * @param <T> the type of the message
 */
public record Received<T>(T message, long arrivedNanos) {

    /** Checks the message. */
    public Received {
        Objects.requireNonNull(message, "message");
    }

    /**
     * Returns how long ago the message arrived.
     *
     * @param nowNanos the current {@link System#nanoTime()}
     * @return the time in milliseconds
     */
    public double ageMillis(long nowNanos) {
        return (nowNanos - arrivedNanos) / 1e6;
    }
}
