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

package freerails.model.map;

import freerails.util.geometry.Segment;
import freerails.util.TestUtils;
import freerails.util.geometry.IntPoint2D;
import org.junit.jupiter.api.Test;


import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests simple test path iterator behavior.
 */
public class SimpleTestPathIteratorTest {

    /**
     * Verifies that the iterator reports a segment before traversal and no segment after traversal.
     */
    @Test
    public void testHasNext() {
        IntPoint2D[] points = {IntPoint2D.ZERO, new IntPoint2D(100, 0)};
        PathIterator pathIterator = new SimplePathIteratorImpl(Arrays.asList(points));
        assertTrue(pathIterator.hasNext());
        pathIterator.nextSegment();
        assertFalse(pathIterator.hasNext());
    }

    /**
     * Tests next segment behavior.
     */
    @Test
    public void testNextSegment() {
        IntPoint2D[] points = {new IntPoint2D(1, 4), new IntPoint2D(2, 5), new IntPoint2D(3, 6)};

        PathIterator pathIterator = new SimplePathIteratorImpl(Arrays.asList(points));
        assertTrue(pathIterator.hasNext());

        Segment segment = pathIterator.nextSegment();
        TestUtils.assertLineSegmentEquals(points[0], points[1], segment);
        assertTrue(pathIterator.hasNext());
        segment = pathIterator.nextSegment();
        TestUtils.assertLineSegmentEquals(points[1], points[2], segment);
        assertFalse(pathIterator.hasNext());
    }

}