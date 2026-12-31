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

package freerails.model;

import freerails.model.cargo.CargoConversion;
import freerails.model.cargo.CargoProduction;
import freerails.model.game.Rules;
import freerails.model.simulation.Time;
import freerails.model.world.TerrainTile;
import freerails.model.train.TrainTemplate;
import org.junit.jupiter.api.Test;


import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests record custom behavior behavior.
 */
public class RecordCustomBehaviorTest {

    /**
     * Tests record generated equality uses all components behavior.
     */
    @Test
    public void testRecordGeneratedEqualityUsesAllComponents() {
        Rules rules = new Rules(true, false, true);
        assertEquals(new Rules(true, false, true), rules);
        assertEquals(rules.hashCode(), new Rules(true, false, true).hashCode());
        assertFalse(rules.equals(new Rules(true, false, false)));
        assertTrue(new Rules(true, false).canRemoveOtherPlayersTracks());
        assertFalse(new Rules(false, false).canRemoveOtherPlayersTracks());

        CargoProduction production = new CargoProduction(2, 1.5);
        assertEquals(new CargoProduction(2, 1.5), production);
        assertFalse(production.equals(new CargoProduction(3, 1.5)));
        assertFalse(production.equals(new CargoProduction(2, 2.5)));

        CargoConversion conversion = new CargoConversion(2, 3, 1.5);
        assertEquals(new CargoConversion(2, 3, 1.5), conversion);
        assertFalse(conversion.equals(new CargoConversion(4, 3, 1.5)));
        assertFalse(conversion.equals(new CargoConversion(2, 4, 1.5)));
        assertFalse(conversion.equals(new CargoConversion(2, 3, 2.5)));
    }

    /**
     * Tests cargo rates normalize negative zero behavior.
     */
    @Test
    public void testCargoRatesNormalizeNegativeZero() {
        CargoProduction production = new CargoProduction(2, -0.0);
        assertEquals(0L, Double.doubleToRawLongBits(production.rate()));
        assertEquals(new CargoProduction(2, 0.0), production);

        CargoConversion conversion = new CargoConversion(2, 3, -0.0);
        assertEquals(0L, Double.doubleToRawLongBits(conversion.conversionRate()));
        assertEquals(new CargoConversion(2, 3, 0.0), conversion);
    }

    /**
     * Tests domain specific string representations behavior.
     */
    @Test
    public void testDomainSpecificStringRepresentations() {
        assertEquals("42", new Time(42).toString());
        assertEquals("trackPiece=null and terrainType is 7 variant 0", new TerrainTile(7).toString());
        assertEquals("engine type: 1, with 2 wagons", new TrainTemplate(1, List.of(2, 3)).toString());
    }
}
