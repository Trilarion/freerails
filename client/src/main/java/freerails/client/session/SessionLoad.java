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

import freerails.util.concurrent.TimingWindow.Summary;

import java.util.OptionalDouble;

/**
 * How well the client keeps up with the server, over the last seconds.
 *
 * @param lagMillis how long messages waited in the client until they were applied, in milliseconds
 * @param waitingMessages how many messages waited at an update of the session
 * @param roundTripMillis the time from sending the last ping until its answer was read, or, if that
 *                        is longer, how long the current one has been without an answer; empty before
 *                        the first
 */
public record SessionLoad(Summary lagMillis, Summary waitingMessages, OptionalDouble roundTripMillis) {

    /** The load of a session that has received nothing. */
    public static final SessionLoad NONE = new SessionLoad(Summary.NONE, Summary.NONE, OptionalDouble.empty());
}
