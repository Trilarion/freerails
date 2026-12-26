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

package freerails.client.runtime;

import freerails.client.render.frame.FrameLoad;
import freerails.client.session.SessionLoad;

/**
 * How busy the client was in the last seconds.
 *
 * @param session how well it keeps up with the server
 * @param frames how long it takes to render the map
 */
public record ClientLoad(SessionLoad session, FrameLoad frames) {

    /** The load of a client that does nothing. */
    public static final ClientLoad NONE = new ClientLoad(SessionLoad.NONE, FrameLoad.NONE);
}
