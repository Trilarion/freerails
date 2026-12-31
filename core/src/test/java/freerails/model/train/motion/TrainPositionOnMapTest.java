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

package freerails.model.train.motion;

import freerails.util.geometry.Segment;
import freerails.util.TestUtils;
import freerails.model.map.PathIterator;
import freerails.model.map.SimplePathIteratorImpl;
import freerails.util.geometry.IntPoint2D;
import org.junit.jupiter.api.Test;


import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests train position on map behavior.
 */
public class TrainPositionOnMapTest {

    private final IntPoint2D p1 = new IntPoint2D(10, 11);


    private final IntPoint2D p7 = new IntPoint2D(20, 22);


    private final IntPoint2D p9 = new IntPoint2D(30, 33);

    private final IntPoint2D p12 = new IntPoint2D(40, 44);
    private final IntPoint2D p13 = new IntPoint2D(48, 49);

    private final IntPoint2D p14 = new IntPoint2D(50, 55);
    private final IntPoint2D p15 = new IntPoint2D(60, 66);

    /**
     * Tests get length behavior.
     */
    @Test
    public void testGetLength() {
        TrainPositionOnMap trainPositionOnMap = TrainPositionOnMap.createInstance(Arrays.asList(p1, p7, p9, p12));
        assertEquals(4, trainPositionOnMap.getLength());
    }

    /**
     * Tests get point behavior.
     */
    @Test
    public void testGetPoint() {
        TrainPositionOnMap trainPositionOnMap = TrainPositionOnMap.createInstance(Arrays.asList(p1, p7));

        assertEquals(trainPositionOnMap.getP(0), p1);
        assertEquals(trainPositionOnMap.getP(1), p7);
    }

    /**
     * Tests path behavior.
     */
    @Test
    public void testPath() {
        TrainPositionOnMap trainPositionOnMap = TrainPositionOnMap.createInstance(Arrays.asList(p1, p7, p9, p12));

        PathIterator pathIterator = trainPositionOnMap.path();
        assertTrue(pathIterator.hasNext());

        Segment segment = pathIterator.nextSegment();
        TestUtils.assertLineSegmentEquals(p1, p7,segment);
        assertTrue(pathIterator.hasNext());

        segment = pathIterator.nextSegment();
        TestUtils.assertLineSegmentEquals(p7, p9, segment);
        assertTrue(pathIterator.hasNext());

        segment = pathIterator.nextSegment();
        TestUtils.assertLineSegmentEquals(p9, p12, segment);
        assertFalse(pathIterator.hasNext());
    }

    /**
     * Tests reverse path behavior.
     */
    @Test
    public void testReversePath() {
        TrainPositionOnMap trainPositionOnMap = TrainPositionOnMap.createInstance(Arrays.asList(p12, p9, p7, p1));

        PathIterator pathIterator = trainPositionOnMap.reversePath();
        assertTrue(pathIterator.hasNext());

        Segment segment = pathIterator.nextSegment();
        TestUtils.assertLineSegmentEquals(p1, p7,segment);
        assertTrue(pathIterator.hasNext());

        segment = pathIterator.nextSegment();
        TestUtils.assertLineSegmentEquals(p7, p9,segment);
        assertTrue(pathIterator.hasNext());

        segment = pathIterator.nextSegment();
        TestUtils.assertLineSegmentEquals(p9, p12,segment);
        assertFalse(pathIterator.hasNext());
    }

    /**
     * Tests add to head behavior.
     */
    @Test
    public void testAddToHead() {
        TrainPositionOnMap a;
        TrainPositionOnMap b;
        TrainPositionOnMap c;
        TrainPositionOnMap d;
        TrainPositionOnMap f;
        TrainPositionOnMap g;
        TrainPositionOnMap i;
        TrainPositionOnMap j;
        a = TrainPositionOnMap.createInstance(Arrays.asList(p1, p7));
        b = TrainPositionOnMap.createInstance(Arrays.asList(p7, p9));
        c = TrainPositionOnMap.createInstance(Arrays.asList(p1, p9));

        d = b.addToHead(a);
        assertEquals(d, c);

        f = TrainPositionOnMap.createInstance(Arrays.asList(p12, p14));
        g = TrainPositionOnMap.createInstance(Arrays.asList(p1, p9, p12));

        i = TrainPositionOnMap.createInstance(Arrays.asList(p1, p9, p14));
        j = f.addToHead(g);
        assertEquals(i, j);
    }

    /**
     * Verifies that a path can be joined at its head only when the endpoints are compatible.
     */
    @Test
    public void testCanAddToHead() {
        TrainPositionOnMap a;
        TrainPositionOnMap b;
        TrainPositionOnMap c;
        a = TrainPositionOnMap.createInstance(Arrays.asList(p1, p7));
        b = TrainPositionOnMap.createInstance(Arrays.asList(p7, p9));
        c = TrainPositionOnMap.createInstance(Arrays.asList(p9, p12));

        assertTrue(b.canAddToHead(a));
        assertFalse(a.canAddToHead(b));

        assertTrue(c.canAddToHead(b));
        assertFalse(b.canAddToHead(c));

        assertFalse(c.canAddToHead(a));
        assertFalse(a.canAddToHead(c));
    }

    /**
     * Tests add to tail behavior.
     */
    @Test
    public void testAddToTail() {
        TrainPositionOnMap a;
        TrainPositionOnMap b;
        TrainPositionOnMap c;
        TrainPositionOnMap d;
        TrainPositionOnMap f;
        TrainPositionOnMap g;
        TrainPositionOnMap i;
        TrainPositionOnMap j;
        a = TrainPositionOnMap.createInstance(Arrays.asList(p1, p7));
        b = TrainPositionOnMap.createInstance(Arrays.asList(p7, p9));
        c = TrainPositionOnMap.createInstance(Arrays.asList(p1, p9));

        d = a.addToTail(b);
        assertEquals(d, c);

        f = TrainPositionOnMap.createInstance(Arrays.asList(p12, p14));
        g = TrainPositionOnMap.createInstance(Arrays.asList(p1, p9, p12));
        i = TrainPositionOnMap.createInstance(Arrays.asList(p1, p9, p14));
        j = g.addToTail(f);
        assertEquals(i, j);
    }

    /**
     * Verifies that a path can be joined at its tail only when the endpoints are compatible.
     */
    @Test
    public void testCanAddToTail() {
        TrainPositionOnMap a;
        TrainPositionOnMap b;
        TrainPositionOnMap c;
        a = TrainPositionOnMap.createInstance(Arrays.asList(p1, p7));
        b = TrainPositionOnMap.createInstance(Arrays.asList(p7, p9));
        c = TrainPositionOnMap.createInstance(Arrays.asList(p9, p12));

        assertFalse(b.canAddToTail(a));
        assertTrue(a.canAddToTail(b));

        assertFalse(c.canAddToTail(b));
        assertTrue(b.canAddToTail(c));

        assertFalse(c.canAddToTail(a));
        assertFalse(a.canAddToTail(c));
    }

    /**
     * Verifies that a path can be shortened at its head only when the removed path matches.
     */
    @Test
    public void testCanRemoveFromHead() {
        TrainPositionOnMap a;
        TrainPositionOnMap b;
        TrainPositionOnMap c;
        a = TrainPositionOnMap.createInstance(Arrays.asList(p1, p7, p12, p14));
        b = TrainPositionOnMap.createInstance(Arrays.asList(p1, p7, p9));
        c = TrainPositionOnMap.createInstance(Arrays.asList(p1, p12, p14));

        assertFalse(b.canRemoveFromHead(a));
        assertTrue(a.canRemoveFromHead(b));

        assertFalse(c.canRemoveFromHead(b));
        assertFalse(b.canRemoveFromHead(c));

        assertFalse(c.canRemoveFromHead(a));
        assertFalse(a.canRemoveFromHead(c));
    }

    /**
     * Tests remove from tail behavior.
     */
    @Test
    public void testRemoveFromTail() {
        TrainPositionOnMap a;
        TrainPositionOnMap c;
        TrainPositionOnMap e;
        TrainPositionOnMap f;
        a = TrainPositionOnMap.createInstance(Arrays.asList(p1, p7, p12, p14, p15));
        c = TrainPositionOnMap.createInstance(Arrays.asList(p13, p14, p15));
        e = TrainPositionOnMap.createInstance(Arrays.asList(p1, p7, p12, p13));

        f = a.removeFromTail(c);
        assertEquals(e, f);
    }

    /**
     * Verifies that a path can be shortened at its tail only when the removed path matches.
     */
    @Test
    public void testCanRemoveFromTail() {
        TrainPositionOnMap a;
        TrainPositionOnMap b;
        TrainPositionOnMap c;
        a = TrainPositionOnMap.createInstance(Arrays.asList(p1, p7, p12, p14));
        b = TrainPositionOnMap.createInstance(Arrays.asList(p1, p7, p9));
        c = TrainPositionOnMap.createInstance(Arrays.asList(p9, p12, p14));

        assertFalse(b.canRemoveFromTail(a));
        assertFalse(a.canRemoveFromTail(b));

        assertFalse(c.canRemoveFromTail(b));
        assertFalse(b.canRemoveFromTail(c));

        assertFalse(c.canRemoveFromTail(a));
        assertTrue(a.canRemoveFromTail(c));
    }

    /**
     * Tests equals behavior.
     */
    @Test
    public void testEquals() {
        TrainPositionOnMap a;
        TrainPositionOnMap b;
        TrainPositionOnMap c;
        a = TrainPositionOnMap.createInstance(Arrays.asList(p1, p7));
        b = TrainPositionOnMap.createInstance(Arrays.asList(p1, p7));
        c = TrainPositionOnMap.createInstance(Arrays.asList(p9, p12));

        assertNotNull(a);
        assertFalse(a.equals(new Object()));
        //noinspection EqualsWithItself
        assertTrue(a.equals(a));
        assertTrue(a.equals(b));
        assertFalse(a.equals(c));
    }

    /**
     * Test for TrainPosition createInstance(PathIterator)
     */
    @Test
    public void testCreateInstanceFreerailsPathIterator() {
        PathIterator path = new SimplePathIteratorImpl(Arrays.asList(p12, p9, p7, p1));
        TrainPositionOnMap a = TrainPositionOnMap
                .createInSameDirectionAsPath(path);

        assertEquals(4, a.getLength());

        assertEquals(a.getP(0), p12);
        assertEquals(a.getP(1), p9);
        assertEquals(a.getP(2), p7);
        assertEquals(a.getP(3), p1);
    }

    /**
     * Tests create in opposite direction to path behavior.
     */
    @Test
    public void testCreateInOppositeDirectionToPath() {
        PathIterator path = new SimplePathIteratorImpl(Arrays.asList(p12, p9, p7, p1));
        TrainPositionOnMap a = TrainPositionOnMap.createInSameDirectionAsPath(path).reverse();

        assertEquals(4, a.getLength());

        assertEquals(a.getP(3), p12);
        assertEquals(a.getP(2), p9);
        assertEquals(a.getP(1), p7);
        assertEquals(a.getP(0), p1);
    }
}