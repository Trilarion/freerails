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
import freerails.client.service.game.GameActions;
import freerails.client.service.game.GameQueries;
import freerails.client.session.TestGameSessions;
import freerails.client.session.TestGameSessions.LocalGameSession;
import freerails.client.viewmodel.TestGame;
import freerails.model.WorldGenerator;
import freerails.model.economy.EconomyConstants;
import freerails.model.finance.reporting.BrokerReport;
import freerails.model.player.Player;
import freerails.model.world.World;
import freerails.move.game.AddPlayerMove;
import freerails.client.format.RailroadLabel;
import freerails.move.game.RenamePlayerMove;
import freerails.move.game.RenameRailroadMove;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.text.NumberFormat;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests {@link BrokerViewModel}.
 */
public class BrokerViewModelTest {

    private TestGame game;
    private BrokerViewModel broker;

    /**
     * Builds the game with a second railroad.
     *
     * @throws Exception if the set up fails
     */
    @BeforeEach
    protected void setUp() throws Exception {
        game = new TestGame();
        new AddPlayerMove(new Player(game.world.getPlayers().size(), "Rival")).apply(game.world);
        broker = new BrokerViewModel(game.actions, game.queries, TestGame.UI, game.errors::add);
    }

    /** Tests that the figures are read once the broker is shown, and another railroad is the target. */
    @Test
    public void testReadsTheFiguresWhenShown() {
        broker.refresh();
        assertNull(broker.ownProperty().get());

        broker.setShown(true);

        List<Player> others = game.world.getPlayers().stream().filter(each -> !each.equals(game.player)).toList();
        assertEquals(others,
                broker.railroads().stream().map(RailroadChoice::player).toList());
        assertEquals(others.getFirst(), broker.targetProperty().get().player());
        BrokerReport report = BrokerReport.create(game.world, game.player);
        RailroadFigures own = broker.ownProperty().get();
        assertEquals(label(game.player), own.name());
        assertEquals(MoneyFormatter.format(report.cash()), own.cash());
        assertEquals(MoneyFormatter.format(report.netWorth()), own.netWorth());
        assertEquals(MoneyFormatter.format(report.pricePerShare()), own.sharePrice());
        assertEquals(report.bonds(), own.bonds());
        assertEquals(List.of("Public", "Treasury"),
                own.holdings().stream().map(RailroadFigures.Holding::owner).toList());
        // Trading the own shares changes the treasury.
        assertEquals(List.of(false, true), own.holdings().stream().map(RailroadFigures.Holding::tradable).toList());
        assertEquals(label(others.getFirst()), broker.targetFiguresProperty().get().name());
        assertFalse(broker.noOthersProperty().get());
        assertTrue(game.errors.isEmpty(), game.errors.toString());
    }

    /** Tests that another railroad shows the player's holding, and buying shares of it changes the holding. */
    @Test
    public void testBuysSharesOfAnotherRailroad() {
        broker.setShown(true);

        broker.targetProperty().set(broker.railroads().getLast());

        RailroadFigures before = broker.targetFiguresProperty().get();
        assertEquals(label(game.world.getPlayer(game.world.getPlayers().size() - 1)), before.name());
        assertEquals(new RailroadFigures.Holding(label(game.player), "0", true), before.holdings().getLast());
        assertEquals(1, before.holdings().stream().filter(RailroadFigures.Holding::tradable).count());
        assertTrue(broker.canBuyProperty().get());
        assertFalse(broker.canSellProperty().get());

        broker.buy();

        assertTrue(game.errors.isEmpty(), game.errors.toString());
        RailroadFigures.Holding holding = broker.targetFiguresProperty().get().holdings().getLast();
        assertEquals(label(game.player), holding.owner());
        assertNotEquals("0", holding.shares());
        assertTrue(broker.canSellProperty().get());
        assertEquals(label(game.player), broker.ownProperty().get().name());
    }

    /** Tests that buying and selling the own shares changes the treasury and not the target. */
    @Test
    public void testTradesOwnShares() {
        broker.setShown(true);
        RailroadFigures target = broker.targetFiguresProperty().get();
        assertTrue(broker.canBuyOwnProperty().get());
        assertFalse(broker.canSellOwnProperty().get());

        broker.buyOwn();

        assertTrue(game.errors.isEmpty(), game.errors.toString());
        assertEquals(EconomyConstants.STOCK_BUNDLE_SIZE, BrokerReport.create(game.world, game.player).treasuryStock());
        assertEquals(NumberFormat.getIntegerInstance().format(EconomyConstants.STOCK_BUNDLE_SIZE),
                broker.ownProperty().get().holdings().get(1).shares());
        assertTrue(broker.canSellOwnProperty().get());
        assertEquals(target, broker.targetFiguresProperty().get());

        broker.sellOwn();

        assertEquals("0", broker.ownProperty().get().holdings().get(1).shares());
        assertFalse(broker.canSellOwnProperty().get());
    }

    /** Tests a game in which the player has the only railroad. */
    @Test
    public void testNoOtherRailroads() {
        World world = WorldGenerator.defaultWorld();
        Player player = new Player(0, "Alone");
        new AddPlayerMove(player).apply(world);
        LocalGameSession session = TestGameSessions.create(world, player);
        broker = new BrokerViewModel(new GameActions(session, TestGame.GAME), new GameQueries(session, TestGame.GAME),
                TestGame.UI, game.errors::add);
        assertFalse(broker.noOthersProperty().get());

        broker.setShown(true);

        assertTrue(broker.noOthersProperty().get());
        assertTrue(broker.railroads().isEmpty());
        assertNull(broker.targetFiguresProperty().get());
        assertEquals("A", broker.ownProperty().get().president().initials());
        assertTrue(broker.canBuyOwnProperty().get());
        assertFalse(broker.canBuyProperty().get());

        // Another railroad is shown as soon as it exists.
        new AddPlayerMove(new Player(1, "Rival")).apply(world);
        broker.refresh();
        assertFalse(broker.noOthersProperty().get());
        assertEquals("Rival", broker.targetFiguresProperty().get().president().name());
        assertTrue(game.errors.isEmpty(), game.errors.toString());
    }

    /** Tests the initials in the portraits. */
    @Test
    public void testInitials() {
        assertEquals("R", RailroadFigures.President.initialsOf("rival"));
        assertEquals("JG", RailroadFigures.President.initialsOf("Jay Gould"));
        assertEquals("JH", RailroadFigures.President.initialsOf("James J. Hill"));
        assertEquals("C1", RailroadFigures.President.initialsOf(" Computer  1 "));
        assertEquals("", RailroadFigures.President.initialsOf(""));
    }

    /** Tests that a railroad stays the target when its player or the railroad gets a new name. */
    @Test
    public void testFollowsNewNames() {
        broker.setShown(true);
        RailroadChoice rival = broker.railroads().getLast();
        broker.targetProperty().set(rival);

        new RenamePlayerMove(rival.player().getId(), "Renamed").apply(game.world);
        new RenameRailroadMove(rival.player(), "Condor Line").apply(game.world);
        broker.refresh();

        assertEquals("Condor Line (Renamed)", broker.railroads().getLast().label());
        assertEquals("Condor Line (Renamed)", broker.targetProperty().get().label());
        assertEquals("Condor Line (Renamed)", broker.targetFiguresProperty().get().name());
    }

    private String label(Player player) {
        return RailroadLabel.of(game.world.getRailroadName(player), player.getName());
    }

    /** Tests that issuing a bond reads the figures again. */
    @Test
    public void testIssuesABond() {
        broker.setShown(true);
        assertTrue(broker.canIssueBondProperty().get());
        int bonds = broker.ownProperty().get().bonds();

        broker.issueBond();

        assertTrue(game.errors.isEmpty(), game.errors.toString());
        assertEquals(bonds + 1, broker.ownProperty().get().bonds());
    }
}
