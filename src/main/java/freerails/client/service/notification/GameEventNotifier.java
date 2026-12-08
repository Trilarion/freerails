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

import freerails.client.session.GameSession;
import freerails.model.economy.Money;
import freerails.model.economy.transaction.CargoDeliveryTransaction;
import freerails.model.economy.transaction.DeliverySummary;
import freerails.model.economy.transaction.Transaction;
import freerails.model.player.Player;
import freerails.model.train.motion.TrainMotion;
import freerails.model.world.UnmodifiableWorld;
import freerails.move.ContainerMove;
import freerails.move.Move;
import freerails.move.MoveReceiver;
import freerails.move.finance.AddTransactionMove;
import freerails.move.game.ChangeGameSpeedMove;
import freerails.move.train.AddTrainMotionMove;
import freerails.util.IdentifiableUtils;
import freerails.util.concurrent.Listeners;
import freerails.util.concurrent.Subscription;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Publishes the {@link GameEvent}s of the game. It inspects the complete moves applied to the
 * client's world, so that all deliveries made at one stop produce one event, and passes on
 * events that others report with {@link #publish(GameEvent)}, such as built track or messages
 * from the server.
 * <p>
 * Moves are processed on the game thread, which applies them.
 */
public final class GameEventNotifier implements MoveReceiver {

    private final GameSession gameSession;
    private final Function<Money, String> moneyFormat;
    private final Listeners<Consumer<GameEvent>> listeners = new Listeners<>();

    /**
     * Creates a notifier for the games of a session.
     *
     * @param gameSession the session whose moves are inspected
     * @param moneyFormat formats the amounts in the messages
     */
    public GameEventNotifier(GameSession gameSession, Function<Money, String> moneyFormat) {
        this.gameSession = Objects.requireNonNull(gameSession, "gameSession");
        this.moneyFormat = Objects.requireNonNull(moneyFormat, "moneyFormat");
    }

    /**
     * Subscribes a listener to the events.
     *
     * @param listener the listener
     * @param executor the executor on which the listener is called
     * @return the subscription
     */
    public Subscription subscribe(Consumer<GameEvent> listener, Executor executor) {
        return listeners.subscribe(listener, executor);
    }

    /**
     * Tells the listeners of an event.
     *
     * @param event the event
     */
    public void publish(GameEvent event) {
        Objects.requireNonNull(event, "event");
        listeners.fire(listener -> listener.accept(event));
    }

    /**
     * Publishes the speed changes, the player's cargo deliveries, and the player's trains
     * leaving stations contained in the move.
     *
     * @param move the move that was applied
     */
    @Override
    public void process(Move move) {
        List<Move> leaves = ContainerMove.leaves(move);

        for (Move leaf : leaves) {
            if (leaf instanceof ChangeGameSpeedMove) {
                publish(new GameEvent.SpeedChangedEvent(gameSession.getWorld().getSpeed()));
            }
        }
        reportDeliveries(leaves);
        reportDepartures(leaves);
    }

    /**
     * Publishes the cargo the player's trains delivered and the revenue. Deliveries made by one
     * train at one station are combined into one message.
     *
     * @param leaves the non-container moves of the applied move
     */
    private void reportDeliveries(List<Move> leaves) {
        Player player = gameSession.getPlayer();
        List<CargoDeliveryTransaction> deliveries = new ArrayList<>();
        for (Move leaf : leaves) {
            // Moves are broadcast to all clients; other players' income is not reported.
            if (leaf instanceof AddTransactionMove(Player owner, Transaction transaction) && owner.equals(player)
                    && transaction instanceof CargoDeliveryTransaction delivery) {
                deliveries.add(delivery);
            }
        }
        if (deliveries.isEmpty()) {
            return;
        }

        UnmodifiableWorld world = gameSession.getWorld();
        List<String> messages = new ArrayList<>();
        Money revenue = Money.ZERO;
        for (Map.Entry<DeliverySummary.Stop, DeliverySummary> entry : DeliverySummary.byStop(deliveries).entrySet()) {
            messages.add(deliveryMessage(world, player, entry.getKey(), entry.getValue()));
            revenue = Money.add(revenue, entry.getValue().revenue());
        }
        publish(new GameEvent.DeliveryEvent(messages, revenue));
    }

    /**
     * Builds the message for the deliveries of one train at one station.
     *
     * @param world the world after the deliveries
     * @param player the player who made the deliveries
     * @param stop the train and station of the deliveries
     * @param summary totals of the deliveries
     * @return the message, one line for the stop, one per cargo type, and one for the revenue
     */
    private String deliveryMessage(UnmodifiableWorld world, Player player, DeliverySummary.Stop stop,
                                          DeliverySummary summary) {
        // The station may have been removed since the delivery.
        String stationName = IdentifiableUtils.containsId(stop.stationId(), world.getStations(player))
                ? world.getStation(player, stop.stationId()).getStationName()
                : "station " + stop.stationId();
        StringBuilder message = new StringBuilder();
        message.append("Train ").append(stop.trainId()).append(" delivers at ").append(stationName).append('\n');
        for (Map.Entry<Integer, Integer> quantity : summary.quantitiesByCargoType().entrySet()) {
            if (quantity.getValue() > 0) {
                message.append(quantity.getValue()).append(' ')
                        .append(world.getCargo(quantity.getKey()).getName()).append('\n');
            }
        }
        message.append("Revenue ").append(moneyFormat.apply(summary.revenue()));
        return message.toString();
    }

    /**
     * Publishes each of the player's trains that starts moving away from a station.
     *
     * @param leaves the non-container moves of the applied move
     */
    private void reportDepartures(List<Move> leaves) {
        Player player = gameSession.getPlayer();
        Set<Integer> movingTrains = new LinkedHashSet<>();
        for (Move leaf : leaves) {
            if (leaf instanceof AddTrainMotionMove(Player owner, int trainId, TrainMotion activity)
                    && owner.equals(player) && activity.isMovement()) {
                movingTrains.add(trainId);
            }
        }

        UnmodifiableWorld world = gameSession.getWorld();
        for (int trainId : movingTrains) {
            if (world.getTrain(player, trainId).latestMovementLeavesStation()) {
                publish(new GameEvent.TrainDepartedEvent(trainId));
            }
        }
    }
}
