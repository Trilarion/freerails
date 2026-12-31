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

import freerails.util.concurrent.DirectExecutor;
import freerails.client.format.MoneyFormatter;
import freerails.model.economy.Money;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Tests {@link MapMessages}.
 */
public class MapMessagesTest {

    private final AtomicLong now = new AtomicLong(1_000);
    private final MapMessages messages = new MapMessages(now::get);

    /** A quick message disappears after its time. */
    @Test
    public void quickMessageExpires() {
        messages.showQuickMessage("Game speed: Fast");

        now.addAndGet(MapMessages.QUICK_MESSAGE_MILLIS - 1);
        assertEquals("Game speed: Fast", messages.quickMessage());
        now.addAndGet(1);
        assertNull(messages.quickMessage());
    }

    /** A delivery names the station, or its number once it is removed, and the revenue. */
    @Test
    public void deliveriesAreWrittenAsLines() {
        GameEvent.Delivery delivery = new GameEvent.Delivery(3, 7, Optional.empty(),
                List.of(new GameEvent.CargoQuantity("Mail", 30)), new Money(300));

        messages.show(new GameEvent.DeliveryEvent(List.of(delivery), delivery.revenue()));

        assertEquals("Train 3 delivers at station 7\n30 Mail\nRevenue " + MoneyFormatter.format(new Money(300)),
                messages.quickMessage());
    }

    /** An empty or null quick message clears the current one. */
    @Test
    public void emptyQuickMessageClears() {
        messages.showQuickMessage("Saving game");
        messages.showQuickMessage("");
        assertNull(messages.quickMessage());

        messages.showQuickMessage("Saving game");
        messages.showQuickMessage(null);
        assertNull(messages.quickMessage());
    }

    /** The permanent message stays until it is cleared, and listeners hear of each change. */
    @Test
    public void permanentMessageStaysUntilCleared() {
        AtomicInteger changes = new AtomicInteger();
        messages.subscribe(changes::incrementAndGet, DirectExecutor.INSTANCE);

        messages.setPermanentMessage("Game is paused.");
        now.addAndGet(60_000);
        assertEquals("Game is paused.", messages.permanentMessage());

        messages.setPermanentMessage(null);
        assertNull(messages.permanentMessage());
        assertEquals(2, changes.get());
    }
}
