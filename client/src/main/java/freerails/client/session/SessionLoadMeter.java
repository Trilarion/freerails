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

package freerails.client.session;

import freerails.util.concurrent.TimingWindow;

import java.time.Duration;
import java.util.OptionalDouble;

/**
 * Measures how well the client keeps up with the server. The clocks of two computers cannot be
 * compared, so only the wait inside the client and the round trip of a ping can be measured.
 * Confined to the game thread, like its {@link ClientSession}.
 */
final class SessionLoadMeter {

    private static final Duration WINDOW = Duration.ofSeconds(5);
    private static final long PING_INTERVAL_NANOS = Duration.ofSeconds(2).toNanos();

    private final TimingWindow lag = new TimingWindow(WINDOW);
    private final TimingWindow waiting = new TimingWindow(WINDOW);
    private OptionalDouble roundTrip = OptionalDouble.empty();
    private boolean pinged;
    private boolean unanswered;
    private long pingNanos;

    /**
     * Notes how many messages waited at an update.
     *
     * @param messages the number of messages
     * @param nowNanos the current {@link System#nanoTime()}
     */
    void received(int messages, long nowNanos) {
        waiting.add(messages, nowNanos);
    }

    /**
     * Notes that a message was applied.
     *
     * @param millis the time since it arrived
     * @param nowNanos the current {@link System#nanoTime()}
     */
    void applied(double millis, long nowNanos) {
        lag.add(millis, nowNanos);
    }

    /**
     * Returns whether to send a ping, and notes that it is sent: the last one has been answered and
     * is some time ago.
     *
     * @param nowNanos the current {@link System#nanoTime()}
     * @return whether to send a ping
     */
    boolean pingDue(long nowNanos) {
        if (unanswered || pinged && nowNanos - pingNanos < PING_INTERVAL_NANOS) {
            return false;
        }
        pinged = true;
        unanswered = true;
        pingNanos = nowNanos;
        return true;
    }

    /**
     * Notes the answer to a ping.
     *
     * @param sentNanos when the ping was sent
     * @param nowNanos the current {@link System#nanoTime()}
     */
    void pongReceived(long sentNanos, long nowNanos) {
        unanswered = false;
        roundTrip = OptionalDouble.of((nowNanos - sentNanos) / 1e6);
    }

    /**
     * Returns the load of the last seconds.
     *
     * @param nowNanos the current {@link System#nanoTime()}
     * @return the load
     */
    SessionLoad load(long nowNanos) {
        OptionalDouble trip = roundTrip;
        if (unanswered && trip.isPresent()) {
            trip = OptionalDouble.of(Math.max(trip.getAsDouble(), (nowNanos - pingNanos) / 1e6));
        }
        return new SessionLoad(lag.summary(nowNanos), waiting.summary(nowNanos), trip);
    }
}
