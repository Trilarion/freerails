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

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/**
 * A thread-safe list of listeners, each of which is called on its own executor. A view
 * model, for example, subscribes with an executor that runs on the UI thread, while the
 * events are fired on the game thread.
 *
 * <p>A listener that is unsubscribed before a delivery runs does not get it, even if the
 * event was fired while it was subscribed. A listener that throws affects only the delivery
 * to it: the exception goes to its executor, which for {@link DirectExecutor} means to the
 * caller of {@link #fire(Consumer)}, before the remaining listeners are called.
 *
 * @param <T> the listener type
 */
public final class Listeners<T> {

    private final List<Registration> registrations = new CopyOnWriteArrayList<>();

    /**
     * Subscribes a listener. The same listener may be subscribed more than once; it is then
     * called once for each subscription.
     *
     * @param listener the listener
     * @param executor the executor on which the listener is called
     * @return the subscription, which unsubscribes the listener when it is closed
     * @throws NullPointerException if an argument is null
     */
    public Subscription subscribe(T listener, Executor executor) {
        Registration registration = new Registration(
                Objects.requireNonNull(listener, "listener"), Objects.requireNonNull(executor, "executor"));
        registrations.add(registration);
        return registration;
    }

    /**
     * Delivers an event to each listener that is subscribed now, on the listener's executor.
     *
     * @param event calls the listener with the event
     * @throws NullPointerException if the event is null
     */
    public void fire(Consumer<? super T> event) {
        Objects.requireNonNull(event, "event");
        for (Registration registration : registrations) {
            registration.executor.execute(() -> {
                if (registration.isActive()) {
                    event.accept(registration.listener);
                }
            });
        }
    }

    /**
     * Returns whether no listener is subscribed.
     *
     * @return {@code true} if there is no subscription
     */
    public boolean isEmpty() {
        return registrations.isEmpty();
    }

    /**
     * A listener with its executor.
     */
    private final class Registration implements Subscription {

        private final T listener;
        private final Executor executor;
        private volatile boolean active = true;

        /**
         * Creates an active registration.
         *
         * @param listener the listener
         * @param executor the executor on which the listener is called
         */
        Registration(T listener, Executor executor) {
            this.listener = listener;
            this.executor = executor;
        }

        /**
         * Returns whether the registration has not been closed.
         *
         * @return {@code true} while subscribed
         */
        boolean isActive() {
            return active;
        }

        @Override
        public void close() {
            active = false;
            registrations.remove(this);
        }
    }
}
