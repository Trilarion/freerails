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

package freerails.model.finance;

import freerails.model.MapFixtureFactory2;
import freerails.model.economy.transaction.Transaction;
import freerails.model.economy.transaction.TransactionCategory;
import freerails.model.player.Player;
import freerails.model.simulation.Clock;
import freerails.model.simulation.Time;
import freerails.model.world.World;
import freerails.move.Move;
import freerails.move.MoveStatus;
import freerails.move.generator.IssueBondMoveGenerator;
import freerails.move.generator.RepayBondMoveGenerator;
import freerails.move.generator.TradeSharesMoveGenerator;
import freerails.model.economy.EconomyConstants;
import freerails.model.economy.Money;
import freerails.model.economy.SharePrice;
import freerails.model.economy.transaction.BondItemTransaction;
import freerails.model.economy.transaction.ItemTransaction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the share and bond trading rules and that the generators apply them.
 */
public class BrokerTest {

    private static final int BUNDLE = EconomyConstants.STOCK_BUNDLE_SIZE;

    private World world;
    private Player player;

    /**
     * Initializes the fixture before each test.
     * @throws Exception if the set up operation fails.
     */
    @BeforeEach
    protected void setUp() throws Exception {
        world = MapFixtureFactory2.getCopy();
        player = world.getPlayer(0);
    }

    /**
     * Tests that only whole bundles of known railroads are traded.
     */
    @Test
    public void testTradesNeedBundlesOfKnownRailroads() {
        setBalance(new Money(1_000_000_000L));

        assertTrue(Broker.checkShareTrade(world, player, player.getId(), BUNDLE + 1).isPresent());
        assertTrue(Broker.checkShareTrade(world, player, 999, BUNDLE).isPresent());
        assertTrue(Broker.checkShareTrade(world, player, player.getId(), BUNDLE).isEmpty());
    }

    /**
     * Tests that buying needs cash and selling needs shares, and that the
     * generated trade uses the broker's price.
     */
    @Test
    public void testBuyingAndSellingShares() {
        int railroad = player.getId();
        assertEquals("You don't hold enough of these shares.",
                Broker.checkShareTrade(world, player, railroad, -BUNDLE).orElseThrow());

        setBalance(new Money(-1_000_000L));
        assertEquals("You can't afford that!", Broker.checkShareTrade(world, player, railroad, BUNDLE).orElseThrow());

        setBalance(new Money(1_000_000_000L));
        SharePrice price = Broker.sharePrice(world, player, railroad, BUNDLE);
        Money before = world.getCurrentBalance(player);
        apply(new TradeSharesMoveGenerator(railroad, BUNDLE, player).generate(world));
        assertEquals(Money.subtract(before, price.times(BUNDLE)), world.getCurrentBalance(player));

        assertTrue(Broker.checkShareTrade(world, player, railroad, -BUNDLE).isEmpty());
    }

    /**
     * Tests that a railroad with large losses pays a positive price for shares instead of being
     * paid for buying them.
     */
    @Test
    public void testLossesDoNotPayTheBuyer() {
        world.addTransaction(player, new Transaction(TransactionCategory.MISC_INCOME, new Money(-100_000_000),
                world.getClock().getCurrentTime()));
        Clock clock = world.getClock();
        clock.advanceTimeTo(new Time(clock.getCurrentTime(), clock.getTicksPerYear()));

        setBalance(new Money(1_000_000));
        int railroad = player.getId();
        SharePrice price = Broker.sharePrice(world, player, railroad, BUNDLE);
        assertTrue(price.compareTo(EconomyConstants.MIN_STOCK_PRICE) >= 0);

        Money before = world.getCurrentBalance(player);
        apply(new TradeSharesMoveGenerator(railroad, BUNDLE, player).generate(world));
        Money after = world.getCurrentBalance(player);
        assertEquals(Money.subtract(before, price.times(BUNDLE)), after);
        assertTrue(after.compareTo(before) < 0);
    }

    /**
     * Tests the bond rules: issue while allowed, repay only outstanding bonds
     * the player can pay for.
     */
    @Test
    public void testBonds() {
        assertTrue(Broker.checkIssueBond(world, player).isEmpty());
        Money before = world.getCurrentBalance(player);
        apply(new IssueBondMoveGenerator(player).generate(world));
        assertEquals(Money.add(before, EconomyConstants.BOND_VALUE_ISSUE), world.getCurrentBalance(player));

        setBalance(Money.ZERO);
        assertEquals("You can't afford that!", Broker.checkRepayBond(world, player).orElseThrow());
        assertFalse(new RepayBondMoveGenerator(player).generate(world).applicable(world).isSuccess());

        // Repay every outstanding bond, including any the fixture starts with.
        setBalance(new Money(1_000_000_000L));
        for (int i = 0; i < 100 && Broker.checkRepayBond(world, player).isEmpty(); i++) {
            apply(new RepayBondMoveGenerator(player).generate(world));
        }
        assertEquals("There are no bonds to repay.", Broker.checkRepayBond(world, player).orElseThrow());
        assertFalse(new RepayBondMoveGenerator(player).generate(world).applicable(world).isSuccess());
    }

    /**
     * Tests that outstanding bonds keep their own rates, that repaying a bond
     * repays the most expensive one, and that interest follows the remaining rates.
     */
    @Test
    public void testRepayingRepaysTheMostExpensiveBond() {
        Time now = world.getClock().getCurrentTime();
        for (double rate : Broker.outstandingBondRates(world, player)) {
            world.addTransaction(player, BondItemTransaction.repayBond(rate, now));
        }
        assertEquals(Money.ZERO, Broker.yearlyBondInterest(world, player));

        world.addTransaction(player, BondItemTransaction.issueBond(3, now));
        world.addTransaction(player, BondItemTransaction.issueBond(6, now));
        assertEquals(List.of(3.0, 6.0), Broker.outstandingBondRates(world, player));

        setBalance(new Money(1_000_000_000L));
        apply(new RepayBondMoveGenerator(player).generate(world));

        assertEquals(List.of(3.0), Broker.outstandingBondRates(world, player));
        assertEquals(Money.divide(Money.multiply(EconomyConstants.BOND_VALUE_ISSUE, 3), 100),
                Broker.yearlyBondInterest(world, player));
    }

    /**
     * Tests that a new railroad starts with one bond and its initial public offering.
     */
    @Test
    public void testStartingTransactions() {
        Time time = new Time(7);
        List<Transaction> transactions = Broker.startingTransactions(3, time);

        assertEquals(2, transactions.size());
        BondItemTransaction bond = (BondItemTransaction) transactions.getFirst();
        assertEquals(TransactionCategory.BOND, bond.getCategory());
        assertEquals(EconomyConstants.BOND_VALUE_ISSUE, bond.getAmount());
        assertEquals(EconomyConstants.INITIAL_BOND_INTEREST_RATE, bond.getInterestRate());
        assertEquals(time, bond.getTime());

        ItemTransaction stock = (ItemTransaction) transactions.get(1);
        assertEquals(TransactionCategory.ISSUE_STOCK, stock.getCategory());
        assertEquals(3, stock.getId());
        assertEquals(EconomyConstants.IPO_SIZE, stock.getQuantity());
        assertEquals(EconomyConstants.INITIAL_STOCK_PRICE.times(EconomyConstants.IPO_SIZE), stock.getAmount());
        assertEquals(time, stock.getTime());
    }

    private void apply(Move move) {
        MoveStatus status = move.applicable(world);
        assertTrue(status.isSuccess(), status.getMessage());
        move.apply(world);
    }

    private void setBalance(Money balance) {
        Money change = Money.subtract(balance, world.getCurrentBalance(player));
        world.addTransaction(player, new Transaction(TransactionCategory.MISC_INCOME, change,
                world.getClock().getCurrentTime()));
    }
}
