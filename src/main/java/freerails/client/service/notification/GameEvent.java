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

import freerails.model.economy.Money;
import freerails.model.simulation.Speed;

import java.util.List;
import java.util.Objects;

/**
 * Something that happened in the game that the player should hear or read about.
 * {@link GameEventNotifier} publishes the events.
 */
public sealed interface GameEvent {

    /**
     * The player's trains delivered cargo.
     *
     * @param messages one message per train and station, with a line for the stop, one per cargo
     *                 type, and one for the revenue
     * @param revenue the revenue of all the deliveries
     */
    record DeliveryEvent(List<String> messages, Money revenue) implements GameEvent {
        /**
         * Copies the messages.
         *
         * @param messages the messages
         * @param revenue the revenue
         */
        public DeliveryEvent {
            messages = List.copyOf(messages);
            Objects.requireNonNull(revenue, "revenue");
        }
    }

    /**
     * The game speed changed.
     *
     * @param speed the new speed
     */
    record SpeedChangedEvent(Speed speed) implements GameEvent {
        /**
         * Checks the speed.
         *
         * @param speed the speed
         */
        public SpeedChangedEvent {
            Objects.requireNonNull(speed, "speed");
        }
    }

    /**
     * One of the player's trains left a station.
     *
     * @param trainId the train's id
     */
    record TrainDepartedEvent(int trainId) implements GameEvent {}

    /** The player built or upgraded track. */
    record TrackBuiltEvent() implements GameEvent {}

    /** The player removed track. */
    record TrackRemovedEvent() implements GameEvent {}

    /**
     * The server sent a message to the player.
     *
     * @param message the text
     */
    record ServerMessageEvent(String message) implements GameEvent {}

    /**
     * The server rejected a move the player already saw happen.
     *
     * @param reason the server's reason
     */
    record MoveRejectedEvent(String reason) implements GameEvent {}
}
