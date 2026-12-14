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

import freerails.client.format.MoneyFormatter;
import freerails.client.viewmodel.TestGame;
import freerails.model.finance.reporting.BrokerReport;
import freerails.model.player.Player;
import freerails.move.game.AddPlayerMove;
import freerails.move.game.RenamePlayerMove;
import junit.framework.TestCase;

import java.util.List;

/**
 * Tests {@link BrokerViewModel}.
 */
public class BrokerViewModelTest extends TestCase {

    private TestGame game;
    private BrokerViewModel broker;

    /**
     * Builds the game with a second railroad.
     *
     * @throws Exception if the set up fails
     */
    @Override
    protected void setUp() throws Exception {
        super.setUp();
        game = new TestGame();
        new AddPlayerMove(new Player(game.world.getPlayers().size(), "Rival")).apply(game.world);
        broker = new BrokerViewModel(game.actions, game.queries, TestGame.UI, game.errors::add);
    }

    /** Tests that the figures are read once the broker is shown, and the own railroad is the target. */
    public void testReadsTheFiguresWhenShown() {
        broker.refresh();
        assertNull(broker.ownProperty().get());

        broker.setShown(true);

        assertEquals(List.copyOf(game.world.getPlayers()), broker.players());
        assertEquals(game.player, broker.targetProperty().get());
        BrokerReport report = BrokerReport.create(game.world, game.player);
        RailroadFigures own = broker.ownProperty().get();
        assertEquals(game.player.getName(), own.name());
        assertEquals(MoneyFormatter.format(report.cash()), own.cash());
        assertEquals(MoneyFormatter.format(report.netWorth()), own.netWorth());
        assertEquals(MoneyFormatter.format(report.pricePerShare()), own.sharePrice());
        assertEquals(report.bonds(), own.bonds());
        assertEquals(List.of("Public", "Treasury"),
                own.holdings().stream().map(RailroadFigures.Holding::owner).toList());
        assertEquals(own, broker.targetFiguresProperty().get());
        assertTrue(game.errors.toString(), game.errors.isEmpty());
    }

    /** Tests that another railroad shows the player's holding, and buying shares of it changes the holding. */
    public void testBuysSharesOfAnotherRailroad() {
        broker.setShown(true);

        broker.targetProperty().set(broker.players().getLast());

        RailroadFigures before = broker.targetFiguresProperty().get();
        assertEquals("Rival", before.name());
        assertEquals(new RailroadFigures.Holding(game.player.getName(), "0"), before.holdings().getLast());
        assertTrue(broker.canBuyProperty().get());
        assertFalse(broker.canSellProperty().get());

        broker.buy();

        assertTrue(game.errors.toString(), game.errors.isEmpty());
        RailroadFigures.Holding holding = broker.targetFiguresProperty().get().holdings().getLast();
        assertEquals(game.player.getName(), holding.owner());
        assertFalse("0".equals(holding.shares()));
        assertTrue(broker.canSellProperty().get());
        assertEquals(game.player.getName(), broker.ownProperty().get().name());
    }

    /** Tests that a railroad whose player changed their name stays the target under the new name. */
    public void testFollowsARenamedPlayer() {
        broker.setShown(true);
        Player rival = broker.players().getLast();
        broker.targetProperty().set(rival);

        new RenamePlayerMove(rival.getId(), "Renamed").apply(game.world);
        broker.refresh();

        assertEquals("Renamed", broker.players().getLast().getName());
        assertEquals("Renamed", broker.targetProperty().get().getName());
        assertEquals("Renamed", broker.targetFiguresProperty().get().name());
    }

    /** Tests that issuing a bond reads the figures again. */
    public void testIssuesABond() {
        broker.setShown(true);
        assertTrue(broker.canIssueBondProperty().get());
        int bonds = broker.ownProperty().get().bonds();

        broker.issueBond();

        assertTrue(game.errors.toString(), game.errors.isEmpty());
        assertEquals(bonds + 1, broker.ownProperty().get().bonds());
    }
}
