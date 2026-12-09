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

/*
 *
 */
package freerails.client.viewmodel.report;

import freerails.model.economy.*;
import freerails.model.economy.transaction.ItemTransaction;
import freerails.move.game.AddPlayerMove;
import freerails.move.finance.AddTransactionMove;
import freerails.move.Move;
import freerails.move.MoveStatus;
import freerails.model.*;
import freerails.model.player.Player;
import freerails.model.world.World;
import freerails.model.WorldGenerator;
import freerails.model.finance.StockPriceCalculator;
import freerails.model.finance.reporting.BrokerReport;
import junit.framework.TestCase;

import java.util.List;
import java.util.Map;

/**
 * Tests the values of the broker report template.
 */
public class BrokerReportTemplateTest extends TestCase {

    private int playerID;
    private Player player;
    private World world;

    /**
     * Initializes the fixture before each test.
     * @throws Exception if the set up operation fails.
     */
    @Override
    protected void setUp() throws Exception {
        super.setUp();

        world = WorldGenerator.minimalWorld();
        // Set the time..
        Player player = WorldGenerator.TEST_PLAYER;

        // add a new player
        AddPlayerMove move = new AddPlayerMove(player);
        MoveStatus status = move.applicable(world);
        assertTrue(status.isSuccess());
        move.apply(world);
        playerID = world.getPlayers().size() - 1;
        this.player = world.getPlayer(playerID);
    }

    /**
     * Testcase to reproduce bug [ 1341365 ] Exception when calculating stock
     * price after buying shares
     */
    public void testBuyingStock() {

        for (int i = 0; i < 9; i++) {
            StockPrice stockPrice = new StockPriceCalculator(world).calculate()[playerID];
            Money sharePrice = stockPrice.treasuryBuyPrice;
            ItemTransaction stockItemTransaction = ItemTransaction.buyOrSellStock(playerID, EconomyConstants.STOCK_BUNDLE_SIZE, sharePrice, world.getClock().getCurrentTime());
            Move move = new AddTransactionMove(player, stockItemTransaction);
            MoveStatus status = move.applicable(world);
            assertTrue(status.isSuccess());
            move.apply(world);
            // The line below threw an exception that caused bug 1341365.
            assertNotNull(values());
        }
    }

    /** Tests that the broker template gets the player's report values. */
    public void testBrokerTemplateValues() {
        Map<String, String> values = values();
        assertEquals(player.getName(), values.get("playername"));
        assertNotNull(values.get("netWorth"));
        assertNotNull(values.get("othersRRsStockRows"));
    }

    /** Tests that a player name with markup is shown as text. */
    public void testEscapesPlayerNames() {
        Player intruder = new Player(world.getPlayers().size(), "<script>x</script>");
        new AddPlayerMove(intruder).apply(world);

        Map<String, String> values = BrokerReportTemplate.values(List.copyOf(world.getPlayers()),
                world.getPlayerIndex(intruder.getId()), BrokerReport.create(world, intruder));

        assertEquals("&lt;script&gt;x&lt;/script&gt;", values.get("playername"));
    }

    /**
     * Returns the template values of the player's current broker report.
     *
     * @return the values by token name
     */
    private Map<String, String> values() {
        return BrokerReportTemplate.values(List.copyOf(world.getPlayers()), world.getPlayerIndex(player.getId()),
                BrokerReport.create(world, player));
    }

}
