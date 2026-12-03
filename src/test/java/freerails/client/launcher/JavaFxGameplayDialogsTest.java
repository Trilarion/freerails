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

package freerails.client.launcher;

import freerails.client.ClientConstants;
import freerails.model.finance.reporting.BalanceSheetGenerator;
import freerails.model.finance.reporting.IncomeStatementGenerator;
import freerails.model.player.Player;
import freerails.model.world.World;
import freerails.move.game.AddPlayerMove;
import freerails.model.WorldGenerator;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Tests that the JavaFX report dialogs fill their report templates. */
public class JavaFxGameplayDialogsTest {

    /** Renders the financial report templates with values produced by their generators. */
    @Test
    public void rendersFinancialReports() {
        World world = WorldGenerator.minimalWorld();
        Player player = WorldGenerator.TEST_PLAYER;
        new AddPlayerMove(player).apply(world);

        String balanceSheet = JavaFxGameplayDialogs.populateTemplate(
                ClientConstants.VIEW_BALANCE_SHEET,
                new BalanceSheetGenerator(world, player).getTemplateValues());
        assertTrue(balanceSheet.startsWith("<html>"));
        assertTrue(balanceSheet.contains("Balance Sheet: " + world.getClock().getCurrentYear()));
        assertFalse(balanceSheet.contains("$"));

        IncomeStatementGenerator incomeStatementGenerator = new IncomeStatementGenerator(world, player);
        incomeStatementGenerator.calculateAll();
        String incomeStatement = JavaFxGameplayDialogs.populateTemplate(
                ClientConstants.VIEW_INCOME_STATEMENT,
                incomeStatementGenerator.getTemplateValues());
        assertTrue(incomeStatement.startsWith("<html>"));
        assertTrue(incomeStatement.contains("Income Statement: " + world.getClock().getCurrentYear()));
        assertFalse(incomeStatement.contains("$"));
    }

    /** Renders the broker template with values produced by the broker report generator. */
    @Test
    public void rendersBrokerReport() {
        World world = WorldGenerator.minimalWorld();
        Player player = WorldGenerator.TEST_PLAYER;
        new AddPlayerMove(player).apply(world);

        String brokerReport = JavaFxGameplayDialogs.populateTemplate(
                ClientConstants.VIEW_BROKER,
                new freerails.client.view.BrokerScreenGenerator(world, player).getTemplateValues());
        assertTrue(brokerReport.contains(player.getName()));
        assertFalse(brokerReport.contains("$"));
    }
}
