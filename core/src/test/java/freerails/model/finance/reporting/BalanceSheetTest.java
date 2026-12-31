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
package freerails.model.finance.reporting;

import freerails.model.player.Player;
import freerails.move.game.AddPlayerMove;
import freerails.move.Move;
import freerails.move.MoveStatus;
import freerails.model.*;
import freerails.model.economy.Money;
import freerails.model.world.World;
import freerails.model.economy.EconomyConstants;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Test for BalanceSheet.
 */
public class BalanceSheetTest {

    private Player player;
    private World world;

    /**
     * Tests bonds figure behavior.
     */
    @Test
    public void testBondsFigure() {
        BalanceSheet balanceSheet = BalanceSheet.of(world, player);
        assertEquals(EconomyConstants.BOND_VALUE_ISSUE, balanceSheet.total().getLoans());
        assertEquals(EconomyConstants.BOND_VALUE_ISSUE, balanceSheet.yearToDate().getLoans());
    }

    /**
     * Tests stock holder equity figure behavior.
     */
    @Test
    public void testStockHolderEquityFigure() {
        BalanceSheet balanceSheet = BalanceSheet.of(world, player);
        assertEquals(new Money(500000), balanceSheet.total().getEquity());
    }

    /**
     * Initializes the fixture before each test.
     * @throws Exception if the set up operation fails.
     */
    @BeforeEach
    protected void setUp() throws Exception {


        world = WorldGenerator.minimalWorld();
        player = new Player(world.getPlayers().size(), "Player X");
        // add a new player
        Move move = new AddPlayerMove(player);
        MoveStatus status = move.applicable(world);
        assertTrue(status.isSuccess(), status.getMessage());
        move.apply(world);

    }

}
