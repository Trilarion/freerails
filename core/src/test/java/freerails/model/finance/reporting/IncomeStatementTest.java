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

package freerails.model.finance.reporting;

import freerails.model.economy.EconomyConstants;
import freerails.model.economy.SharePrice;
import freerails.model.economy.transaction.ItemTransaction;
import freerails.model.simulation.Clock;
import freerails.model.simulation.Time;
import freerails.model.cargo.CargoCategory;
import freerails.model.cargo.Cargo;
import freerails.util.geometry.IntPoint2D;
import freerails.model.world.World;
import freerails.model.cargo.CargoBatch;
import freerails.model.economy.transaction.CargoDeliveryTransaction;
import freerails.model.economy.Money;
import freerails.model.WorldGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Test for IncomeStatement.
 */
public class IncomeStatementTest {

    private static final int QUANTITY = 10;
    private static final int STATION_ID = 0;
    private static final int TRAIN_ID = 1;
    private static final int OTHER_RAILROAD = 77;
    private static final int BUNDLE = EconomyConstants.STOCK_BUNDLE_SIZE;

    private World world;

    /**
     * Tests cal expense behavior.
     */
    @Test
    public void testCalExpense() {
        Money money = IncomeStatement.of(world, WorldGenerator.TEST_PLAYER).total().mail();
        assertEquals(0, money.amount());

        Cargo cargo = world.getCargo(0);
        assertEquals(CargoCategory.MAIL, cargo.getCategory());

        Money amount = new Money(100);
        addTransaction(CargoCategory.MAIL, amount);
        addTransaction(CargoCategory.PASSENGER, amount);
        IncomeStatement statement = IncomeStatement.of(world, WorldGenerator.TEST_PLAYER);
        money = statement.total().mail();
        assertEquals(amount, money);
        assertEquals(amount, statement.yearToDate().mail());
        assertEquals(amount, statement.total().passengers());
        assertEquals(new Money(200), statement.total().profit());
        assertEquals(Money.ZERO, statement.total().bulkFreight());
    }

    /**
     * Tests that selling shares of another railroad above their price shows a gain in both columns.
     */
    @Test
    public void testGainOnSharesSold() {
        trade(OTHER_RAILROAD, BUNDLE, 500);
        trade(OTHER_RAILROAD, -BUNDLE, 700);

        IncomeStatement statement = IncomeStatement.of(world, WorldGenerator.TEST_PLAYER);
        assertEquals(new Money(20_000), statement.total().shareGains());
        assertEquals(new Money(20_000), statement.yearToDate().shareGains());
        assertEquals(new Money(20_000), statement.total().profit());
    }

    /**
     * Tests that a sale is measured against the average price of the shares held.
     */
    @Test
    public void testGainUsesTheAveragePrice() {
        trade(OTHER_RAILROAD, BUNDLE, 400);
        trade(OTHER_RAILROAD, BUNDLE, 600);
        trade(OTHER_RAILROAD, -BUNDLE, 700);

        // The shares held cost $5 on average, so a sale at $7 gains $2 a share.
        assertEquals(new Money(20_000), IncomeStatement.of(world, WorldGenerator.TEST_PLAYER).total().shareGains());

        trade(OTHER_RAILROAD, -BUNDLE, 300);
        assertEquals(new Money(0), IncomeStatement.of(world, WorldGenerator.TEST_PLAYER).total().shareGains());
    }

    /**
     * Tests that a sale below the price paid shows a loss.
     */
    @Test
    public void testLossOnSharesSold() {
        trade(OTHER_RAILROAD, BUNDLE, 500);
        trade(OTHER_RAILROAD, -BUNDLE, 200);

        assertEquals(new Money(-30_000), IncomeStatement.of(world, WorldGenerator.TEST_PLAYER).total().shareGains());
    }

    /**
     * Tests that trading the railroad's own shares is not income.
     */
    @Test
    public void testTreasurySharesAreNotIncome() {
        int own = WorldGenerator.TEST_PLAYER.getId();
        trade(own, BUNDLE, 500);
        trade(own, -BUNDLE, 900);

        assertEquals(Money.ZERO, IncomeStatement.of(world, WorldGenerator.TEST_PLAYER).total().shareGains());
    }

    /**
     * Tests that a gain of an earlier year counts in the total only.
     */
    @Test
    public void testGainOfAnEarlierYear() {
        trade(OTHER_RAILROAD, BUNDLE, 500);
        trade(OTHER_RAILROAD, -BUNDLE, 700);
        Clock clock = world.getClock();
        clock.advanceTimeTo(new Time(clock.getCurrentTime(), clock.getTicksPerYear()));

        IncomeStatement statement = IncomeStatement.of(world, WorldGenerator.TEST_PLAYER);
        assertEquals(new Money(20_000), statement.total().shareGains());
        assertEquals(Money.ZERO, statement.yearToDate().shareGains());
    }

    /**
     * Adds a trade of shares for the test player.
     * @param railroad the railroad whose shares are traded.
     * @param quantity the number of shares, negative to sell.
     * @param cents the price per share in cents.
     */
    private void trade(int railroad, int quantity, long cents) {
        world.addTransaction(WorldGenerator.TEST_PLAYER, ItemTransaction.buyOrSellStock(
                railroad, quantity, new SharePrice(cents), world.getClock().getCurrentTime()));
    }

    /**
     * Adds a delivery of the first cargo of a category for the test player.
     * @param category the category of the delivered cargo.
     * @param amount the revenue of the delivery.
     */
    private void addTransaction(CargoCategory category, Money amount) {
        for (Cargo cargo : world.getCargos()) {
            if (cargo.getCategory() == category) {
                CargoBatch cargoBatch = new CargoBatch(cargo.getId(), IntPoint2D.ZERO, new Time(0), 0);
                world.addTransaction(WorldGenerator.TEST_PLAYER, new CargoDeliveryTransaction(
                        amount, world.getClock().getCurrentTime(), QUANTITY, STATION_ID, TRAIN_ID, cargoBatch));
                return;
            }
        }

        throw new IllegalArgumentException(category.toString());
    }

    /**
     * Initializes the fixture before each test.
     * @throws Exception if the set up operation fails.
     */
    @BeforeEach
    protected void setUp() throws Exception {


        world = WorldGenerator.defaultWorld();
        world.addPlayer(WorldGenerator.TEST_PLAYER);
    }
}