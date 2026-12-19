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
import freerails.model.economy.transaction.ItemTransaction;
import freerails.model.economy.transaction.Transaction;
import freerails.model.economy.transaction.TransactionCategory;
import freerails.model.simulation.Time;
import freerails.model.terrain.Terrain;
import freerails.model.world.UnmodifiableWorld;
import freerails.util.geometry.IntPoint2D;
import freerails.model.track.TrackPiece;
import freerails.model.track.TrackType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Collects the track piece changes of one player's action and calculates the track bookkeeping
 * and what the acting player pays or is refunded.
 *
 * <p><b>Track bookkeeping.</b> For every player and track type, the {@code TRACK}
 * item-transaction quantities add up to the length of that track type on the tiles the player
 * owns. Yearly maintenance, the balance-sheet track value, and
 * {@code Statistics.hasAnyTrackBeenBuilt} rely on this. Quantity
 * changes are therefore booked on the owner of each tile's track, as zero-amount transactions,
 * also when another player makes the change; a change of track type moves the length from the
 * old type to the new one.
 *
 * <p><b>Prices</b>, all charged to or refunded to the acting player:
 * <ul>
 *     <li>Added length: the track type's purchasing price per
 *     {@link TrackType#LENGTH_OF_STRAIGHT_TRACK_PIECE}, plus the terrain's
 *     right-of-way cost.</li>
 *     <li>Removed length: half the track type's purchasing price. The right-of-way cost is not
 *     refunded.</li>
 *     <li>A change of track type (upgrade, station, bridge): the difference in purchasing price
 *     for the length, if the new type costs more; there is no refund if it costs less.</li>
 *     <li>Each tile that gets a track type it did not have before, whether built new or changed:
 *     the new type's {@link TrackType#getFixedCost() fixed cost}, booked as stations, bridges, or
 *     (for other types such as tunnels) track. Removing track refunds nothing of it.</li>
 * </ul>
 */
public final class TrackCosts {

    private final UnmodifiableWorld world;
    /** Length changes, by owner player ID and track type ID. */
    private final Map<Integer, Map<Integer, Integer>> lengthChanges = new TreeMap<>();
    /** Added length to pay for, by track type ID. */
    private final Map<Integer, Integer> lengthAdded = new TreeMap<>();
    /** Removed length to refund, by track type ID. */
    private final Map<Integer, Integer> lengthRemoved = new TreeMap<>();
    /** Price differences of type changes, multiplied by the length. */
    private long typeChangeCostByLength;
    private long rightOfWayCostByLength;
    private long fixedCostsStations;
    private long fixedCostsBridges;
    private long fixedCostsOther;

    /**
     * Creates an empty collection of track changes.
     *
     * @param world world in which the changes are made
     */
    public TrackCosts(UnmodifiableWorld world) {
        this.world = world;
    }

    /**
     * Adds the change of the track piece on one tile.
     *
     * @param before track piece before the change, or {@code null} if the tile had none
     * @param after track piece after the change, or {@code null} if the track is removed
     * @param location tile of the change
     */
    public void addChange(TrackPiece before, TrackPiece after, IntPoint2D location) {
        if (before == null && after == null) {
            return;
        }
        // Track ownership never changes, so either piece names the owner.
        int owner = before != null ? before.playerId() : after.playerId();
        int oldLength = before != null ? before.trackConfiguration().getLength() : 0;
        int newLength = after != null ? after.trackConfiguration().getLength() : 0;

        if (before != null) {
            changeLength(owner, before.trackType(), -oldLength);
        }
        if (after != null) {
            changeLength(owner, after.trackType(), newLength);
            if (before == null || !before.trackType().equals(after.trackType())) {
                addFixedCost(after.trackType());
            }
        }

        if (before == null || after == null || before.trackType().equals(after.trackType())) {
            // Built, removed, or lengthened or shortened track of one type.
            TrackType trackType = before != null ? before.trackType() : after.trackType();
            if (newLength > oldLength) {
                lengthAdded.merge(trackType.getId(), newLength - oldLength, Integer::sum);
                addRightOfWayCost(location, newLength - oldLength);
            } else if (oldLength > newLength) {
                lengthRemoved.merge(trackType.getId(), oldLength - newLength, Integer::sum);
            }
            return;
        }

        // A change of track type: pay the price difference for the length that stays.
        TrackType oldType = before.trackType();
        TrackType newType = after.trackType();
        int keptLength = Math.min(oldLength, newLength);
        long priceDifference = newType.getPurchasingPrice().amount() - oldType.getPurchasingPrice().amount();
        if (priceDifference > 0) {
            typeChangeCostByLength = Math.addExact(typeChangeCostByLength, Math.multiplyExact(priceDifference, keptLength));
        }
        if (newLength > oldLength) {
            lengthAdded.merge(newType.getId(), newLength - oldLength, Integer::sum);
            addRightOfWayCost(location, newLength - oldLength);
        } else if (oldLength > newLength) {
            lengthRemoved.merge(oldType.getId(), oldLength - newLength, Integer::sum);
        }
    }

    /**
     * Creates the zero-amount {@code TRACK} item transactions that book the length changes on the
     * owners of the track.
     *
     * @param time time of the transactions
     * @return transactions by owner player ID; owners without a non-zero change are left out
     */
    public Map<Integer, List<Transaction>> createBookkeeping(Time time) {
        Map<Integer, List<Transaction>> bookkeeping = new TreeMap<>();
        for (Map.Entry<Integer, Map<Integer, Integer>> owner : lengthChanges.entrySet()) {
            for (Map.Entry<Integer, Integer> change : owner.getValue().entrySet()) {
                if (change.getValue() != 0) {
                    bookkeeping.computeIfAbsent(owner.getKey(), id -> new ArrayList<>()).add(new ItemTransaction(
                            TransactionCategory.TRACK, Money.ZERO, time, change.getValue(), change.getKey()));
                }
            }
        }
        return bookkeeping;
    }

    /**
     * Creates the transactions that charge or refund the acting player.
     *
     * @param time time of the transactions
     * @return the charges and refunds; transactions of zero amount are left out where possible
     */
    public List<Transaction> createCharges(Time time) {
        List<Transaction> charges = new ArrayList<>();
        for (Map.Entry<Integer, Integer> added : lengthAdded.entrySet()) {
            Money price = world.getTrackType(added.getKey()).getPurchasingPrice();
            Money total = Money.opposite(
                    Money.divide(new Money(Math.multiplyExact(price.amount(), added.getValue())),
                            TrackType.LENGTH_OF_STRAIGHT_TRACK_PIECE));
            charges.add(new ItemTransaction(TransactionCategory.TRACK, total, time, 0, added.getKey()));
        }
        for (Map.Entry<Integer, Integer> removed : lengthRemoved.entrySet()) {
            Money price = world.getTrackType(removed.getKey()).getPurchasingPrice();
            Money total = Money.divide(new Money(Math.multiplyExact(price.amount(), removed.getValue())),
                    TrackType.LENGTH_OF_STRAIGHT_TRACK_PIECE);
            // You only get half the money back.
            total = Money.divide(total, 2);
            charges.add(new ItemTransaction(TransactionCategory.TRACK, total, time, 0, removed.getKey()));
        }
        long typeChangeCost = typeChangeCostByLength / TrackType.LENGTH_OF_STRAIGHT_TRACK_PIECE;
        if (typeChangeCost != 0) {
            charges.add(new Transaction(TransactionCategory.TRACK, new Money(-typeChangeCost), time));
        }
        Money rightOfWayCost = getRightOfWayCost();
        if (!rightOfWayCost.equals(Money.ZERO)) {
            charges.add(new Transaction(TransactionCategory.TRACK, Money.opposite(rightOfWayCost), time));
        }
        if (fixedCostsStations != 0) {
            charges.add(new Transaction(TransactionCategory.STATIONS, new Money(-fixedCostsStations), time));
        }
        if (fixedCostsBridges != 0) {
            charges.add(new Transaction(TransactionCategory.BRIDGES, new Money(-fixedCostsBridges), time));
        }
        if (fixedCostsOther != 0) {
            charges.add(new Transaction(TransactionCategory.TRACK, new Money(-fixedCostsOther), time));
        }
        return charges;
    }

    /**
     * Returns the right-of-way cost of the added track, which {@link #createCharges} includes.
     *
     * @return the cost, as a positive amount
     */
    public Money getRightOfWayCost() {
        return new Money(rightOfWayCostByLength / TrackType.LENGTH_OF_STRAIGHT_TRACK_PIECE);
    }

    /**
     * Adds a length change of one track type on one owner.
     *
     * @param owner owner player ID
     * @param trackType track type
     * @param length change of length
     */
    private void changeLength(int owner, TrackType trackType, int length) {
        lengthChanges.computeIfAbsent(owner, id -> new TreeMap<>()).merge(trackType.getId(), length, Integer::sum);
    }

    /**
     * Adds the fixed cost of a tile that gets a track type.
     *
     * @param trackType the tile's new track type
     */
    private void addFixedCost(TrackType trackType) {
        long fixedCost = trackType.getFixedCost().amount();
        switch (trackType.getCategory()) {
            case STATION -> fixedCostsStations = Math.addExact(fixedCostsStations, fixedCost);
            case BRIDGE -> fixedCostsBridges = Math.addExact(fixedCostsBridges, fixedCost);
            default -> fixedCostsOther = Math.addExact(fixedCostsOther, fixedCost);
        }
    }

    /**
     * Adds the terrain's right-of-way cost for added track length.
     *
     * @param location tile of the added track
     * @param addedLength added track length
     */
    private void addRightOfWayCost(IntPoint2D location, int addedLength) {
        Terrain terrain = world.getTerrain(world.getTile(location).terrainTypeId());
        long weightedCost = Math.multiplyExact(terrain.getTrackConstructionCostPerMile().amount(), addedLength);
        rightOfWayCostByLength = Math.addExact(rightOfWayCostByLength, weightedCost);
    }
}
