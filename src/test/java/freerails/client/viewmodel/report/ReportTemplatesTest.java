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

import freerails.model.WorldGenerator;
import freerails.model.finance.reporting.BalanceSheet;
import freerails.model.finance.reporting.IncomeStatement;
import freerails.model.player.Player;
import freerails.model.world.World;
import freerails.move.game.AddPlayerMove;
import freerails.model.finance.reporting.BrokerReport;
import java.util.List;
import junit.framework.TestCase;

/**
 * Tests that the report templates are filled completely.
 */
public class ReportTemplatesTest extends TestCase {

    private World world;
    private Player player;

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        world = WorldGenerator.minimalWorld();
        player = WorldGenerator.TEST_PLAYER;
        new AddPlayerMove(player).apply(world);
    }

    /**
     * Tests that the balance sheet is rendered with the current year and no token left.
     */
    public void testBalanceSheet() {
        String html = BalanceSheetTemplate.html(BalanceSheet.of(world, player));
        assertTrue(html.startsWith("<html>"));
        assertTrue(html.contains("Balance Sheet: " + world.getClock().getCurrentYear()));
        assertFalse("A token is left", html.matches("(?s).*[$][a-zA-Z][a-zA-Z.]*[$].*"));
    }

    /**
     * Tests that the income statement is rendered with the current year and no token left.
     */
    public void testIncomeStatement() {
        String html = IncomeStatementTemplate.html(IncomeStatement.of(world, player));
        assertTrue(html.startsWith("<html>"));
        assertTrue(html.contains("Income Statement: " + world.getClock().getCurrentYear()));
        assertFalse("A token is left", html.matches("(?s).*[$][a-zA-Z][a-zA-Z.]*[$].*"));
    }

    /**
     * Tests that the broker report names the player and has no token left.
     */
    public void testBrokerReport() {
        List<Player> players = List.copyOf(world.getPlayers());
        String html = BrokerReportTemplate.html(players,
                players.stream().map(each -> BrokerReport.create(world, each)).toList());
        assertTrue(html.contains(player.getName()));
        assertFalse("A token is left", html.matches("(?s).*[$][a-zA-Z][a-zA-Z.]*[$].*"));
    }
}
