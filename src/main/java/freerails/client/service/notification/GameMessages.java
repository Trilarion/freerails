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

package freerails.client.service.notification;

import freerails.util.concurrent.Listeners;
import freerails.util.concurrent.Subscription;

import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.function.LongSupplier;

/**
 * The messages the map shows to the player: a quick message, which disappears after
 * {@link #QUICK_MESSAGE_MILLIS}, and a permanent message, such as "Game is paused.", which
 * stays until it is cleared. Listeners are told whenever a message is set. The values may be
 * read from any thread.
 */
public final class GameMessages {

    /** How long a quick message is shown, in milliseconds. */
    public static final long QUICK_MESSAGE_MILLIS = 5_000;

    private final Listeners<Runnable> listeners = new Listeners<>();
    private final LongSupplier clock;
    private volatile QuickMessage quickMessage;
    private volatile String permanentMessage;

    /** Creates messages that expire by the system clock. */
    public GameMessages() {
        this(System::currentTimeMillis);
    }

    /**
     * Creates messages that expire by a clock.
     *
     * @param clock returns the current time in milliseconds
     */
    public GameMessages(LongSupplier clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Shows a quick message, which replaces the previous one. Null or an empty message
     * clears it.
     *
     * @param message the message; lines are separated by line breaks
     */
    public void showQuickMessage(String message) {
        quickMessage = message == null || message.isEmpty()
                ? null : new QuickMessage(message, clock.getAsLong() + QUICK_MESSAGE_MILLIS);
        listeners.fire(Runnable::run);
    }

    /**
     * Returns the quick message if it has not expired yet.
     *
     * @return the quick message, or {@code null} if there is none
     */
    public String quickMessage() {
        QuickMessage current = quickMessage;
        return current == null || clock.getAsLong() >= current.expiresAt() ? null : current.text();
    }

    /**
     * Sets the permanent message.
     *
     * @param message the message, or {@code null} to clear it
     */
    public void setPermanentMessage(String message) {
        permanentMessage = message;
        listeners.fire(Runnable::run);
    }

    /**
     * Returns the permanent message.
     *
     * @return the permanent message, or {@code null} if there is none
     */
    public String permanentMessage() {
        return permanentMessage;
    }

    /**
     * Subscribes a listener that is called whenever a message is set.
     *
     * @param listener the listener
     * @param executor the executor on which the listener is called
     * @return the subscription
     */
    public Subscription subscribe(Runnable listener, Executor executor) {
        return listeners.subscribe(listener, executor);
    }

    /**
     * A quick message with the time it expires.
     *
     * @param text the message
     * @param expiresAt when the message expires, in milliseconds
     */
    private record QuickMessage(String text, long expiresAt) {}
}
