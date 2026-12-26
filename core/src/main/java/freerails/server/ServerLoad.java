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

package freerails.server;

import freerails.network.message.SetServerStatsCommandToClient.Load;
import freerails.util.concurrent.TimingWindow;

import java.time.Duration;

/**
 * Measures how busy the server is: the messages that wait at its updates, how fast it answers
 * moves, how long its updates take, and how far the game is behind its schedule. The server guards
 * it with its lock.
 */
final class ServerLoad {

    private static final Duration WINDOW = Duration.ofSeconds(10);
    /** How far the game has to be behind for a warning. */
    static final long WARNING_MILLIS = 1000;
    private static final long WARNING_INTERVAL_NANOS = Duration.ofMinutes(1).toNanos();

    private final TimingWindow waiting = new TimingWindow(WINDOW);
    private final TimingWindow reaction = new TimingWindow(WINDOW);
    private final TimingWindow update = new TimingWindow(WINDOW);
    private final TimingWindow behind = new TimingWindow(WINDOW);
    private boolean warned;
    private long warnedNanos;

    /**
     * Notes that a move of a client was answered.
     *
     * @param millis the time since the move arrived
     * @param nowNanos the current {@link System#nanoTime()}
     */
    void moveAnswered(double millis, long nowNanos) {
        reaction.add(millis, nowNanos);
    }

    /**
     * Notes that an update ended.
     *
     * @param messages how many messages from clients waited at it
     * @param startNanos when it began
     * @param behindMillis how far the game was behind its schedule when it began
     * @param nowNanos the current {@link System#nanoTime()}
     * @return whether to warn that the server cannot keep up, at most once a minute
     */
    boolean updated(int messages, long startNanos, long behindMillis, long nowNanos) {
        waiting.add(messages, nowNanos);
        update.add((nowNanos - startNanos) / 1e6, nowNanos);
        behind.add(behindMillis, nowNanos);
        if (behindMillis <= WARNING_MILLIS || warned && nowNanos - warnedNanos < WARNING_INTERVAL_NANOS) {
            return false;
        }
        warned = true;
        warnedNanos = nowNanos;
        return true;
    }

    /**
     * Returns the load of the last seconds.
     *
     * @param nowNanos the current {@link System#nanoTime()}
     * @return the load
     */
    Load load(long nowNanos) {
        TimingWindow.Summary messages = waiting.summary(nowNanos);
        TimingWindow.Summary moves = reaction.summary(nowNanos);
        TimingWindow.Summary updates = update.summary(nowNanos);
        return new Load(messages.average(), (int) messages.maximum(), moves.count(), moves.average(), moves.maximum(),
                updates.average(), updates.maximum(), (long) behind.summary(nowNanos).maximum());
    }
}
