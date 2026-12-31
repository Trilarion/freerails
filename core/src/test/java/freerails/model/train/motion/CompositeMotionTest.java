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
package freerails.model.train.motion;

import freerails.util.TestUtils;
import org.junit.jupiter.api.Test;


import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests composite motion behavior.
 */
public class CompositeMotionTest {

    /**
     * Tests bounds behavior.
     */
    @Test
    public void testBounds() {
        Motion sat = ConstantAccelerationMotion.fromSpeedAccelerationDistance(10, 2, 400.0d);
        CompositeMotion csat = new CompositeMotion(sat);
        double t = csat.getDuration();
        double t2 = csat.calculateTimeAtDistance(400.0d);
        assertEquals(t, t2);
        double s = csat.calculateDistanceAtTime(t);
        assertEquals(400.0d, s);
        double t3 = csat.calculateTimeAtDistance(0.0d);
        assertEquals(0.0d, t3);
    }

    /**
     * Tests that negative distances are rejected, including by an empty motion.
     */
    @Test
    public void testNegativeDistanceIsRejected() {
        CompositeMotion emptyMotion = new CompositeMotion();
        TestUtils.assertThrows(IllegalArgumentException.class, () -> emptyMotion.calculateTimeAtDistance(-1));
    }

    /**
     * Tests contract behavior.
     */
    @Test
    public void testContract() {
        Random r = new Random(123);
        for (int i = 0; i < 1000; i++) {
            int numberOfParts = r.nextInt(10) + 1;
            Motion[] parts = new Motion[numberOfParts];
            for (int j = 0; j < numberOfParts; j++) {
                parts[j] = ConstantAccelerationMotion.fromSpeedAccelerationTime(r.nextDouble(), r.nextDouble(), r.nextDouble());
            }
            CompositeMotion csat = new CompositeMotion(parts);
            ConstantAccelerationMotionTest.checkContract(csat);
        }
    }

}
