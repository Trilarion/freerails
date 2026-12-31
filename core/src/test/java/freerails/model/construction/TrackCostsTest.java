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

package freerails.model.construction;

import freerails.model.economy.Money;
import freerails.model.economy.transaction.Transaction;
import freerails.model.economy.transaction.TransactionCategory;
import freerails.model.game.Rules;
import freerails.model.simulation.Time;
import freerails.model.terrain.Terrain;
import freerails.model.terrain.TerrainCategory;
import freerails.model.world.TerrainTile;
import freerails.model.world.World;
import freerails.util.geometry.IntPoint2D;
import freerails.model.track.TrackCategory;
import freerails.model.track.TrackConfiguration;
import freerails.model.track.TrackPiece;
import freerails.model.track.TrackProperty;
import freerails.model.track.TrackType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests the fixed costs and right-of-way costs of {@link TrackCosts}.
 */
public class TrackCostsTest {

    private static final IntPoint2D LOCATION = new IntPoint2D(0, 0);
    private TrackType track;
    private TrackType bridge;
    private TrackType tunnel;
    private World world;

    /**
     * Creates a world with plain track, a bridge type, and a tunnel type.
     */
    @BeforeEach
    protected void setUp() {
        Set<String> templates = Set.of("00010000", "00010001");
        track = new TrackType(0, "track", TrackCategory.TRACK, EnumSet.of(TrackProperty.SINGLE),
                Money.ZERO, new Money(10_000), Money.ZERO, EnumSet.of(TerrainCategory.COUNTRY), templates);
        bridge = new TrackType(1, "bridge", TrackCategory.BRIDGE, EnumSet.of(TrackProperty.SINGLE, TrackProperty.BRIDGE),
                new Money(2000), new Money(10_000), new Money(1000), EnumSet.of(TerrainCategory.COUNTRY), templates);
        tunnel = new TrackType(2, "tunnel", TrackCategory.TUNNEL, EnumSet.of(TrackProperty.SINGLE, TrackProperty.TUNNEL),
                new Money(2000), new Money(40_000), new Money(500), EnumSet.of(TerrainCategory.COUNTRY), templates);
        for (TrackType trackType : List.of(track, bridge, tunnel)) {
            trackType.validate();
        }
        SortedSet<Terrain> terrains = new TreeSet<>(List.of(new Terrain(0, "Clear", TerrainCategory.COUNTRY,
                Money.ZERO, null, List.of(), List.of(), List.of())));
        world = new World.Builder().setMapSize(new IntPoint2D(2, 1)).setTerrainTypes(terrains)
                .setTrackTypes(new TreeSet<>(List.of(track, bridge, tunnel))).setRules(new Rules(false, false)).build();
        world.setTile(LOCATION, new TerrainTile(0));
        world.setTile(new IntPoint2D(1, 0), new TerrainTile(0));
    }

    /** A bridge built on an empty tile pays its fixed cost, booked as bridges. */
    @Test
    public void testNewBridgePaysFixedCost() {
        TrackCosts costs = new TrackCosts(world);
        costs.addChange(null, piece("00010000", bridge), LOCATION);
        assertEquals(new Money(-1000), total(costs, TransactionCategory.BRIDGES));
    }

    /** A tunnel pays its fixed cost, booked as track. */
    @Test
    public void testTunnelPaysFixedCostAsTrack() {
        TrackCosts withTunnel = new TrackCosts(world);
        withTunnel.addChange(null, piece("00010000", tunnel), LOCATION);
        TrackCosts withTrack = new TrackCosts(world);
        withTrack.addChange(null, piece("00010000", track), LOCATION);
        long tunnelPrice = total(withTunnel, TransactionCategory.TRACK).amount()
                - total(withTrack, TransactionCategory.TRACK).amount() * 4;
        assertEquals(-500, tunnelPrice);
    }

    /** Upgrading track to a bridge pays the bridge's fixed cost once. */
    @Test
    public void testUpgradeToBridgePaysFixedCost() {
        TrackCosts costs = new TrackCosts(world);
        costs.addChange(piece("00010000", track), piece("00010000", bridge), LOCATION);
        assertEquals(new Money(-1000), total(costs, TransactionCategory.BRIDGES));
    }

    /** Extending the track on a bridge tile and removing a bridge pay no fixed cost. */
    @Test
    public void testNoFixedCostWithoutNewType() {
        TrackCosts costs = new TrackCosts(world);
        costs.addChange(piece("00010000", bridge), piece("00010001", bridge), LOCATION);
        costs.addChange(piece("00010000", bridge), null, new IntPoint2D(1, 0));
        assertEquals(Money.ZERO, total(costs, TransactionCategory.BRIDGES));
    }

    /** Added track pays the terrain's right-of-way cost for its length; removed track refunds none. */
    @Test
    public void testRightOfWayCost() {
        SortedSet<Terrain> terrains = new TreeSet<>(List.of(new Terrain(0, "Hills", TerrainCategory.COUNTRY,
                new Money(6000), null, List.of(), List.of(), List.of())));
        World hills = new World.Builder().setMapSize(new IntPoint2D(1, 1)).setTerrainTypes(terrains)
                .setTrackTypes(new TreeSet<>(List.of(track, bridge, tunnel))).setRules(new Rules(false, false)).build();
        hills.setTile(LOCATION, new TerrainTile(0));
        TrackPiece straight = piece("00010001", track);
        int length = straight.trackConfiguration().getLength();
        long rightOfWay = 6000L * length / TrackType.LENGTH_OF_STRAIGHT_TRACK_PIECE;
        long price = 10_000L * length / TrackType.LENGTH_OF_STRAIGHT_TRACK_PIECE;

        TrackCosts building = new TrackCosts(hills);
        building.addChange(null, straight, LOCATION);
        assertEquals(new Money(rightOfWay), building.getRightOfWayCost());
        assertEquals(new Money(-price - rightOfWay), total(building, TransactionCategory.TRACK));

        TrackCosts removing = new TrackCosts(hills);
        removing.addChange(straight, null, LOCATION);
        assertEquals(Money.ZERO, removing.getRightOfWayCost());
        assertEquals(new Money(price / 2), total(removing, TransactionCategory.TRACK));
    }

    /**
     * Creates a track piece of player 0.
     *
     * @param template the track configuration
     * @param trackType the track type
     * @return the track piece
     */
    private static TrackPiece piece(String template, TrackType trackType) {
        return new TrackPiece(TrackConfiguration.getFlatInstance(template), trackType, 0);
    }

    /**
     * Adds up the charges of a category.
     *
     * @param costs the costs
     * @param category the category
     * @return the total amount
     */
    private static Money total(TrackCosts costs, TransactionCategory category) {
        Money total = Money.ZERO;
        for (Transaction transaction : costs.createCharges(Time.ZERO)) {
            if (transaction.getCategory() == category) {
                total = Money.add(total, transaction.getAmount());
            }
        }
        return total;
    }
}
