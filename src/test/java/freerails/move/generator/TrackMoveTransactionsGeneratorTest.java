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
package freerails.move.generator;

import freerails.io.GsonManager;
import freerails.model.economy.Money;
import freerails.model.game.Rules;
import freerails.model.economy.transaction.Transaction;
import freerails.model.economy.transaction.TransactionCategory;
import freerails.model.map.TileTransition;
import freerails.model.terrain.Terrain;
import freerails.model.terrain.TerrainCategory;
import freerails.model.world.TerrainTile;
import freerails.model.track.TrackType;
import freerails.model.world.*;
import freerails.move.mapupdatemove.ChangeTrackPieceMove;
import freerails.move.mapupdatemove.TrackMove;
import freerails.util.geometry.IntPoint2D;
import freerails.model.track.TrackConfiguration;
import freerails.model.track.TrackPiece;
import freerails.model.WorldGenerator;
import freerails.move.AddTransactionMove;
import freerails.move.ContainerMove;
import freerails.move.Move;
import junit.framework.TestCase;

import java.io.File;
import java.net.URL;
import java.util.List;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 * Test for TrackMoveTransactionsGenerator.
 */
public class TrackMoveTransactionsGeneratorTest extends TestCase {

    private World world;
    private TrackMoveTransactionsGenerator transactionGenerator;

    /**
     * Initializes the fixture before each test.
     * @throws Exception if the set up operation fails.
     */
    @Override
    protected void setUp() throws Exception {
        super.setUp();
        world = WorldGenerator.testWorld(true);
        world.addPlayer(WorldGenerator.TEST_PLAYER);
        transactionGenerator = new TrackMoveTransactionsGenerator(world, WorldGenerator.TEST_PLAYER);
    }

    /**
     * Tests add track move behavior.
     */
    public void testAddTrackMove() {
        TrackPiece oldTrackPiece;
        TrackPiece newTrackPiece;
        TrackConfiguration newConfig;
        TrackMove trackMove;

        // Try building the simplest piece of track.
        newConfig = TrackConfiguration.getFlatInstance("00010000");
        oldTrackPiece = world.getTile(IntPoint2D.ZERO).trackPiece();

        TrackType trackType = world.getTrackType(0);
        int owner = WorldGenerator.TEST_PLAYER.getId();
        newTrackPiece = new TrackPiece(newConfig, trackType, owner);
        trackMove = new ChangeTrackPieceMove(WorldGenerator.TEST_PLAYER, oldTrackPiece, newTrackPiece, IntPoint2D.ZERO);

        Move move = transactionGenerator.addTransactions(trackMove);
        assertNotNull(move);
    }

    /**
     * Tests terrain track cost is added to track price and not refunded behavior.
     * @throws Exception if the test terrain track cost is added to track price and not refunded operation fails.
     */
    public void testTerrainTrackCostIsAddedToTrackPriceAndNotRefunded() throws Exception {
        World testWorld = costlyTerrainWorld(new Money(100_000));

        TrackMoveTransactionsGenerator generator =
                new TrackMoveTransactionsGenerator(testWorld, WorldGenerator.TEST_PLAYER);
        Money startingBalance = testWorld.getCurrentBalance(WorldGenerator.TEST_PLAYER);
        TrackType standardTrack = testWorld.getTrackType(0);
        Move buildMove = TrackMoveGenerator.generateBuildTrackMove(
                IntPoint2D.ZERO, TileTransition.EAST, standardTrack, standardTrack,
                testWorld, WorldGenerator.TEST_PLAYER);

        generator.addTransactions(buildMove).apply(testWorld);

        assertEquals(new Money(startingBalance.amount() - 10_500),
                testWorld.getCurrentBalance(WorldGenerator.TEST_PLAYER));

        Move removeMove = TrackMoveGenerator.generateRemoveTrackMove(
                IntPoint2D.ZERO, TileTransition.EAST, testWorld, WorldGenerator.TEST_PLAYER);
        generator.addTransactions(removeMove).apply(testWorld);

        assertEquals(new Money(startingBalance.amount() - 5_500),
                testWorld.getCurrentBalance(WorldGenerator.TEST_PLAYER));
    }

    /**
     * Tests that the player must afford all charges of a track change together, not only each
     * charge on its own: building track on costly terrain charges the track and the terrain.
     * @throws Exception if the test world cannot be created
     */
    public void testChargesMustBeAffordableTogether() throws Exception {
        Money total = new Money(10_500);
        World poorWorld = costlyTerrainWorld(Money.subtract(total, new Money(1)));
        Move poorMove = buildTrackWithTransactions(poorWorld);

        List<Money> charges = ContainerMove.leaves(poorMove).stream()
                .filter(move -> move instanceof AddTransactionMove transaction
                        && transaction.getPlayer().equals(WorldGenerator.TEST_PLAYER)
                        && !transaction.getTransaction().getAmount().isNonNegative())
                .map(move -> ((AddTransactionMove) move).getTransaction().getAmount())
                .toList();
        assertTrue("The test needs several charges.", charges.size() > 1);
        assertEquals(total, Money.opposite(charges.stream().reduce(Money.ZERO, Money::add)));

        assertFalse(poorMove.applicable(poorWorld).isSuccess());

        World richWorld = costlyTerrainWorld(total);
        assertTrue(buildTrackWithTransactions(richWorld).applicable(richWorld).isSuccess());
    }

    /**
     * Returns the move that builds standard track from the costly to the free tile, with its transactions.
     *
     * @param testWorld a world from {@link #costlyTerrainWorld(Money)}
     * @return the move
     */
    private static Move buildTrackWithTransactions(World testWorld) {
        TrackType standardTrack = testWorld.getTrackType(0);
        Move buildMove = TrackMoveGenerator.generateBuildTrackMove(
                IntPoint2D.ZERO, TileTransition.EAST, standardTrack, standardTrack,
                testWorld, WorldGenerator.TEST_PLAYER);
        return new TrackMoveTransactionsGenerator(testWorld, WorldGenerator.TEST_PLAYER).addTransactions(buildMove);
    }

    /**
     * Creates a two-tile world: a tile on which building track costs 1000, then a free tile.
     *
     * @param balance the test player's balance
     * @return the world
     * @throws Exception if the track types cannot be loaded
     */
    private World costlyTerrainWorld(Money balance) throws Exception {
        URL url = getClass().getResource("/freerails/data/scenario/track_types.json");
        SortedSet<TrackType> trackTypes = GsonManager.loadTrackTypes(new File(url.toURI()));
        SortedSet<Terrain> terrainTypes = new TreeSet<>();
        terrainTypes.add(new Terrain(0, "Costly", TerrainCategory.COUNTRY, new Money(1000), null,
                List.of(), List.of(), List.of()));
        terrainTypes.add(new Terrain(1, "Free", TerrainCategory.COUNTRY, Money.ZERO, null,
                List.of(), List.of(), List.of()));
        World testWorld = new World.Builder()
                .setMapSize(new IntPoint2D(2, 1))
                .setTerrainTypes(terrainTypes)
                .setTrackTypes(trackTypes)
                .setRules(new Rules(false, false))
                .build();
        testWorld.addPlayer(WorldGenerator.TEST_PLAYER);
        testWorld.addTransaction(WorldGenerator.TEST_PLAYER, new Transaction(
                TransactionCategory.MISC_INCOME, balance, testWorld.getClock().getCurrentTime()));
        testWorld.setTile(IntPoint2D.ZERO, new TerrainTile(0));
        testWorld.setTile(new IntPoint2D(1, 0), new TerrainTile(1));
        return testWorld;
    }
}