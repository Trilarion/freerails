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

package freerails.move.generator;

import freerails.model.WorldGenerator;
import freerails.model.cargo.CargoBatchBundle;
import freerails.model.economy.EconomyConstants;
import freerails.model.economy.Money;
import freerails.model.economy.transaction.Transaction;
import freerails.model.economy.transaction.TransactionCategory;
import freerails.model.station.Station;
import freerails.model.world.World;
import freerails.move.Move;
import freerails.move.RefusedMove;
import freerails.util.geometry.IntPoint2D;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the generator that builds and charges for an engine shop.
 */
public class BuildEngineShopMoveGeneratorTest {

    private final IntPoint2D location = new IntPoint2D(4, 5);
    private World world;

    /**
     * Creates a world in which the test player has a station and exactly the cost of an engine shop.
     * @throws Exception if the operation fails.
     */
    @BeforeEach
    protected void setUp() throws Exception {

        world = WorldGenerator.testWorld(true);
        world.addPlayer(WorldGenerator.TEST_PLAYER);
        world.addStation(WorldGenerator.TEST_PLAYER, new Station(0, location, "Central", CargoBatchBundle.EMPTY));
        setBalance(EconomyConstants.ENGINE_SHOP_BUILD_COST);
    }

    /**
     * Tests that the generated move adds the engine shop and charges its cost.
     */
    @Test
    public void testBuildsAndCharges() {
        Move move = new BuildEngineShopMoveGenerator(location, WorldGenerator.TEST_PLAYER).generate(world);
        assertTrue(move.applicable(world).isSuccess());
        move.apply(world);

        assertEquals(1, world.getEngineShops(WorldGenerator.TEST_PLAYER).size());
        assertEquals(location, world.getEngineShop(WorldGenerator.TEST_PLAYER, 0).getLocation());
        assertEquals(Money.ZERO, world.getCurrentBalance(WorldGenerator.TEST_PLAYER));
        int last = world.getTransactions(WorldGenerator.TEST_PLAYER).size() - 1;
        assertEquals(TransactionCategory.STATIONS, world.getTransaction(WorldGenerator.TEST_PLAYER, last).getCategory());
    }

    /**
     * Tests that the engine shop gets the next free identifier of the player's engine shops.
     */
    @Test
    public void testUsesNextFreeIdentifier() {
        setBalance(Money.multiply(EconomyConstants.ENGINE_SHOP_BUILD_COST, 2));
        new BuildEngineShopMoveGenerator(location, WorldGenerator.TEST_PLAYER).generate(world).apply(world);
        IntPoint2D otherLocation = new IntPoint2D(6, 5);
        world.addStation(WorldGenerator.TEST_PLAYER, new Station(1, otherLocation, "Other", CargoBatchBundle.EMPTY));

        new BuildEngineShopMoveGenerator(otherLocation, WorldGenerator.TEST_PLAYER).generate(world).apply(world);

        assertEquals(otherLocation, world.getEngineShop(WorldGenerator.TEST_PLAYER, 1).getLocation());
    }

    /**
     * Tests that the generated move is refused if the player cannot afford the engine shop.
     */
    @Test
    public void testRefusedWithoutFunds() {
        setBalance(Money.subtract(EconomyConstants.ENGINE_SHOP_BUILD_COST, new Money(1)));

        Move move = new BuildEngineShopMoveGenerator(location, WorldGenerator.TEST_PLAYER).generate(world);

        assertFalse(move.applicable(world).isSuccess());
    }

    /**
     * Tests that a location without one of the player's stations is refused.
     */
    @Test
    public void testRefusedWithoutStation() {
        Move move = new BuildEngineShopMoveGenerator(IntPoint2D.ZERO, WorldGenerator.TEST_PLAYER).generate(world);

        assertTrue(move instanceof RefusedMove);
    }

    /**
     * Sets the test player's balance by adding the difference as income.
     *
     * @param balance the new balance
     */
    private void setBalance(Money balance) {
        Money difference = Money.subtract(balance, world.getCurrentBalance(WorldGenerator.TEST_PLAYER));
        world.addTransaction(WorldGenerator.TEST_PLAYER,
                new Transaction(TransactionCategory.MISC_INCOME, difference, world.getClock().getCurrentTime()));
    }
}
