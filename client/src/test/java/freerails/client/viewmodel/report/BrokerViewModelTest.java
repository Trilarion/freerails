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

package freerails.client.viewmodel.report;

import freerails.client.viewmodel.TestGame;
import freerails.model.finance.reporting.BrokerReport;
import freerails.client.format.MoneyFormatter;
import junit.framework.TestCase;

import java.util.List;

/**
 * Tests the broker view model: its figures and issuing a bond.
 */
public class BrokerViewModelTest extends TestCase {

    /** Tests that the figures are read and the first railroad becomes the target. */
    public void testReadsTheFigures() {
        TestGame game = new TestGame();
        BrokerViewModel broker = new BrokerViewModel(game.actions, game.queries, TestGame.UI, game.errors::add);

        broker.refresh();

        assertEquals(List.copyOf(game.world.getPlayers()), broker.players());
        assertEquals(game.player, broker.targetProperty().get());
        assertTrue(broker.htmlProperty().get().contains(game.player.getName()));
        BrokerReport report = BrokerReport.create(game.world, game.player);
        assertTrue(broker.summaryProperty().get().startsWith(
                "Cash: " + MoneyFormatter.format(report.cash()) + "\nOutstanding bonds: " + report.bonds()));
        assertTrue(broker.summaryProperty().get().contains("share price: " + MoneyFormatter.format(report.pricePerShare())));
        assertTrue(game.errors.isEmpty());
    }

    /** Tests that issuing a bond reads the figures again. */
    public void testIssuesABond() {
        TestGame game = new TestGame();
        BrokerViewModel broker = new BrokerViewModel(game.actions, game.queries, TestGame.UI, game.errors::add);
        broker.refresh();
        assertTrue(broker.canIssueBondProperty().get());
        int bonds = BrokerReport.create(game.world, game.player).bonds();

        broker.issueBond();

        assertTrue(game.errors.toString(), game.errors.isEmpty());
        assertEquals(bonds + 1, BrokerReport.create(game.world, game.player).bonds());
        assertTrue(broker.summaryProperty().get().contains("Outstanding bonds: " + (bonds + 1)));
    }
}
