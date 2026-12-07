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

package freerails.client.viewmodel.map;

import freerails.util.concurrent.Listeners;
import freerails.util.concurrent.Subscription;
import freerails.util.geometry.IntPoint2D;

import java.util.Objects;
import java.util.concurrent.Executor;

/**
 * The map cursor: the tile it is on and the message shown below it. Listeners are told
 * whenever either changes. The values may be read from any thread.
 */
public final class MapCursor {

    private final Listeners<Runnable> listeners = new Listeners<>();
    private volatile IntPoint2D position = IntPoint2D.ZERO;
    private volatile String message;

    /** Creates a cursor at the map origin without a message. */
    public MapCursor() {}

    /**
     * Returns the tile the cursor is on.
     *
     * @return the cursor tile
     */
    public IntPoint2D position() {
        return position;
    }

    /**
     * Moves the cursor.
     *
     * @param newPosition the new cursor tile
     */
    public void setPosition(IntPoint2D newPosition) {
        Objects.requireNonNull(newPosition, "newPosition");
        if (!newPosition.equals(position)) {
            position = newPosition;
            listeners.fire(Runnable::run);
        }
    }

    /**
     * Returns the message shown below the cursor.
     *
     * @return the message, or {@code null} if there is none
     */
    public String message() {
        return message;
    }

    /**
     * Sets the message shown below the cursor; null or an empty message shows none.
     *
     * @param newMessage the message
     */
    public void setMessage(String newMessage) {
        String normalized = newMessage == null || newMessage.isEmpty() ? null : newMessage;
        if (!Objects.equals(normalized, message)) {
            message = normalized;
            listeners.fire(Runnable::run);
        }
    }

    /**
     * Subscribes a listener that is called whenever the position or message changes.
     *
     * @param listener the listener
     * @param executor the executor on which the listener is called
     * @return the subscription
     */
    public Subscription subscribe(Runnable listener, Executor executor) {
        return listeners.subscribe(listener, executor);
    }
}
