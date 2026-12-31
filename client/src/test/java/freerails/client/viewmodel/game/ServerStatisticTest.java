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

package freerails.client.viewmodel.game;

import freerails.network.message.SetServerStatsCommandToClient.Load;
import freerails.network.message.SetServerStatsCommandToClient.Stats;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests how the server's statistics are shown.
 */
public class ServerStatisticTest {

    private static final long MEGABYTE = 1024 * 1024;

    /** Tests the statistics of a dedicated server with a running game. */
    @Test
    public void testRunningGame() {
        Stats stats = new Stats(3_723_000, 4, 5, true, 9, 3, 1, 2, 3, 1, 1234, 123 * MEGABYTE, 4096 * MEGABYTE,
                new Load(0.25, 3, 7, 24.4, 51, 6, 44.6, 48));

        assertEquals(List.of(new ServerStatistic("Uptime", "1:02:03"),
                new ServerStatistic("Users logged on", "4"),
                new ServerStatistic("Users not in the game", "1"),
                new ServerStatistic("Connections", "5"),
                new ServerStatistic("Waiting messages", String.format("%.1f (max 3)", 0.25)),
                new ServerStatistic("Reaction to moves", "24 ms (max 51)"),
                new ServerStatistic("Game", "in progress, 1234 ticks"),
                new ServerStatistic("Seats", "9 (3 held, 1 reserved, 2 open, 3 computer)"),
                new ServerStatistic("Java memory", "123 of 4096 MB"),
                new ServerStatistic("Server update", String.format("%.1f ms (max 45)", 6.0)),
                new ServerStatistic("Behind schedule", "at most 48 ms")), ServerStatistic.of(stats, false));
    }

    /** Tests that the statistics keep their number and labels without a game and before they arrive. */
    @Test
    public void testWithoutGame() {
        Stats stats = new Stats(0, 1, 1, false, 0, 0, 0, 0, 0, 1, -1, MEGABYTE, 2 * MEGABYTE, Load.NONE);
        List<ServerStatistic> shown = ServerStatistic.of(stats, false);

        assertEquals("—", shown.get(5).value());
        assertEquals("none", shown.get(6).value());
        assertEquals("—", shown.get(7).value());
        assertEquals("—", shown.get(10).value());
        assertEquals(shown.stream().map(ServerStatistic::label).toList(),
                ServerStatistic.unknown().stream().map(ServerStatistic::label).toList());
    }
}
