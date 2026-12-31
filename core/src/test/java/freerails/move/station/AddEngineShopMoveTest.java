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

package freerails.move.station;

import freerails.model.WorldGenerator;
import freerails.model.cargo.CargoBatchBundle;
import freerails.model.economy.Money;
import freerails.model.station.Station;
import freerails.util.geometry.IntPoint2D;
import freerails.move.AbstractMoveTestCase;
import freerails.move.MoveStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests adding an engine shop at a station.
 */
public class AddEngineShopMoveTest extends AbstractMoveTestCase {

    private final IntPoint2D location = new IntPoint2D(4, 5);

    /**
     * Adds a station of the test player.
     * @throws Exception if the operation fails.
     */
    @BeforeEach
    @Override
    protected void setUp() throws Exception {
        super.setUp();
        getWorld().addStation(WorldGenerator.TEST_PLAYER,
                new Station(0, location, "Central", CargoBatchBundle.EMPTY));
    }

    /**
     * Tests that the engine shop is added at the station, without any charge.
     */
    @Test
    public void testAddsEngineShopWithoutCharge() {
        Money balance = getWorld().getCurrentBalance(WorldGenerator.TEST_PLAYER);
        AddEngineShopMove move = new AddEngineShopMove(WorldGenerator.TEST_PLAYER, 0, location);
        assertEquals(MoveStatus.OK, move.applicable(getWorld()));
        move.apply(getWorld());

        assertEquals(1, getWorld().getEngineShops(WorldGenerator.TEST_PLAYER).size());
        assertEquals(location, getWorld().getEngineShop(WorldGenerator.TEST_PLAYER, 0).getLocation());
        assertEquals(balance, getWorld().getCurrentBalance(WorldGenerator.TEST_PLAYER));
    }

    /**
     * Tests that an engine shop needs one of the player's stations without an engine shop, and a new identifier.
     */
    @Test
    public void testRequiresStationAndNewIdentifier() {
        assertFalse(new AddEngineShopMove(WorldGenerator.TEST_PLAYER, 0, IntPoint2D.ZERO)
                .applicable(getWorld()).isSuccess());

        new AddEngineShopMove(WorldGenerator.TEST_PLAYER, 0, location).apply(getWorld());
        assertFalse(new AddEngineShopMove(WorldGenerator.TEST_PLAYER, 1, location)
                .applicable(getWorld()).isSuccess());

        IntPoint2D otherLocation = new IntPoint2D(6, 5);
        getWorld().addStation(WorldGenerator.TEST_PLAYER,
                new Station(1, otherLocation, "Other", CargoBatchBundle.EMPTY));
        assertFalse(new AddEngineShopMove(WorldGenerator.TEST_PLAYER, 0, otherLocation)
                .applicable(getWorld()).isSuccess());
        assertTrue(new AddEngineShopMove(WorldGenerator.TEST_PLAYER, 1, otherLocation)
                .applicable(getWorld()).isSuccess());
    }

    /**
     * Tests that the move survives serialization.
     */
    @Test
    public void testSurvivesSerialization() {
        assertSurvivesSerialisation(new AddEngineShopMove(WorldGenerator.TEST_PLAYER, 0, location));
    }
}
