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
package freerails.move.automation;

import freerails.model.simulation.Time;
import freerails.model.train.Train;
import freerails.model.train.TrainTemplate;
import freerails.model.station.EngineShop;
import freerails.model.economy.transaction.CargoDeliveryTransaction;
import freerails.model.economy.transaction.Transaction;
import freerails.move.map.ChangeTrackPieceMove;
import freerails.move.Move;
import freerails.move.MoveStatus;
import freerails.move.generator.BuildStationMoveGenerator;

import freerails.util.geometry.IntPoint2D;
import freerails.model.world.World;
import freerails.model.cargo.*;
import freerails.model.station.StationDemand;
import freerails.model.station.Station;
import freerails.model.terrain.Terrain;
import freerails.model.world.TerrainTile;
import freerails.model.track.TrackConfiguration;
import freerails.model.track.TrackPiece;
import freerails.model.track.TrackType;
import freerails.model.WorldGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * This Junit TestCase tests whether a train picks up and drops off the right
 * cargo at a station.
 */
public class CargoTransferMovesTest {

    private final CargoBatch cargoType0FromStation2 = new CargoBatch(0, IntPoint2D.ZERO, new Time(0), 2);
    private final CargoBatch cargoType1FromStation2 = new CargoBatch(1, IntPoint2D.ZERO, new Time(0), 2);
    private final CargoBatch cargoType0FromStation0 = new CargoBatch(0,new IntPoint2D(0,0), new Time(0), 0);
    private World world;

    /**
     * Initializes the fixture before each test.
     * @throws Exception if the set up operation fails.
     */
    @BeforeEach
    protected void setUp() throws Exception {

        // Set up the world object with three cargo types, one station, and one train.
        world = WorldGenerator.defaultWorld();
        world.addPlayer(WorldGenerator.TEST_PLAYER);

        // Set up station
        int x = 10;
        int y = 10;
        String stationName = "Station 1";
        Station station = new Station(0, new IntPoint2D(x, y), stationName, CargoBatchBundle.EMPTY);
        world.addStation(WorldGenerator.TEST_PLAYER, station);
        TrackType stationTrackType = world.getTrackTypes().stream()
                .filter(TrackType::isStation)
                .findFirst()
                .orElseThrow();
        world.setTile(station.getLocation(), new TerrainTile(0,
                new TrackPiece(TrackConfiguration.from8bitTemplate(1), stationTrackType,
                        WorldGenerator.TEST_PLAYER.getId())));

        // Set up train: 3 wagons to carry cargo type 0.
        int engineId = world.getEngines().iterator().next().getId();
        Train train = new Train(0, engineId);
        train.setConsist(Arrays.asList(0, 0, 0));
        world.addTrain(WorldGenerator.TEST_PLAYER, train);
    }

    /**
     * Tests picking up cargo from a station.
     */
    @Test
    public void testPickUpCargo1() {
        // Set up the variables for this test.
        CargoBatchBundle cargoBundleWith2CarloadsOfCargo0 = new CargoBatchBundle();

        // cargoBundleWith2CarloadsOfCargo0.setAmount(cargoType0FromStation2, 2);
        cargoBundleWith2CarloadsOfCargo0.setAmount(cargoType0FromStation2, 80);

        assertEquals(CargoBatchBundle.EMPTY, getCargoAtStation(), "There shouldn't be any cargo at the station yet");
        assertEquals(CargoBatchBundle.EMPTY, getCargoOnTrain(), "There shouldn't be any cargo on the train yet");

        // Now add 2 carloads of cargo type 0 to the station.
        // getCargoAtStation().setAmount(cargoType0FromStation2, 2);
        setCargoAtStation(cargoType0FromStation2, 80);

        // The train should pick up this cargo, since it has three wagons
        // capable of carrying cargo type 0.
        stopAtStation();

        // The train should now have the two car loads of cargo and there should
        // be no cargo at the station.
        assertEquals(CargoBatchBundle.EMPTY, getCargoAtStation(),
                "There should no longer be any cargo at the station");
        assertEquals(cargoBundleWith2CarloadsOfCargo0, getCargoOnTrain(),
                "The train should now have the two car loads of cargo");
    }

    /**
     * Tests station creation is rejected when the tile has no track connections.
     */
    @Test
    public void testStationRequiresExistingTrack() {
        IntPoint2D emptyLocation = IntPoint2D.ZERO;
        assertFalse(world.getTile(emptyLocation).hasTrack());
        TrackType stationTrackType = world.getTrackTypes().stream()
                .filter(TrackType::isStation)
                .findFirst()
                .orElseThrow();

        Move refused = new BuildStationMoveGenerator(emptyLocation, stationTrackType.getId(),
                WorldGenerator.TEST_PLAYER).generate(world);
        assertEquals("A station must be placed on existing connected track.", refused.applicable(world).getMessage());

        TrackPiece stationWithoutExistingTrack = new TrackPiece(TrackConfiguration.from8bitTemplate(1),
                stationTrackType, WorldGenerator.TEST_PLAYER.getId());
        ChangeTrackPieceMove invalidMove = new ChangeTrackPieceMove(WorldGenerator.TEST_PLAYER,
                null, stationWithoutExistingTrack, emptyLocation);
        assertFalse(invalidMove.applicable(world).isSuccess());
    }

    /**
     * Tests picking up cargo when the there is too much cargo at the station
     * for the train to carry.
     */
    @Test
    public void testPickUpCargo2() {
        setCargoAtStation(cargoType0FromStation2, 200);

        stopAtStation();

        // The train has 3 wagons, each wagon carries 40 units of cargo, so
        // the train should pickup 120 units of cargo.
        CargoBatchBundle expectedOnTrain = new CargoBatchBundle();
        expectedOnTrain.setAmount(cargoType0FromStation2, 120);

        // The remaining 80 units of cargo should be left at the station.
        CargoBatchBundle expectedAtStation = new CargoBatchBundle();
        expectedAtStation.setAmount(cargoType0FromStation2, 80);

        // Test the expected values against the actual values.
        assertEquals(expectedOnTrain, getCargoOnTrain());
        assertEquals(expectedAtStation, getCargoAtStation());
    }

    /**
     * Tests that a train takes into account how much cargo it already has and
     * the type of wagons it has when it is picking up cargo.
     */
    @Test
    public void testPickUpCargo3() {
        List<Integer> wagons = Arrays.asList(0, 0, 2, 2);

        // 2 wagons for cargo type 0; 2 wagons for cargo type 2.
        setWagons(wagons);

        // Set cargo on train.
        setCargoOnTrain(cargoType0FromStation2, 30);

        // Set cargo at station.
        setCargoAtStation(cargoType0FromStation0, 110);

        // Check that station does not demand cargo type 0.
        Station station = world.getStation(WorldGenerator.TEST_PLAYER, 0);
        assertFalse(station.getDemandForCargo().isCargoDemanded(0));

        // Stop at station.
        stopAtStation();

        /*
         * The train has 2 wagons for cargo type 0 but had 30 units of cargo
         * type 0 before stopping so it can only pick up 50 units.
         */
        CargoBatchBundle expectedAtStation = new CargoBatchBundle();
        expectedAtStation.setAmount(cargoType0FromStation0, 60);

        CargoBatchBundle expectedOnTrain = new CargoBatchBundle();
        expectedOnTrain.setAmount(cargoType0FromStation2, 30);
        expectedOnTrain.setAmount(cargoType0FromStation0, 50);

        assertEquals(expectedAtStation, getCargoAtStation());
        assertEquals(expectedOnTrain, getCargoOnTrain());
    }

    /**
     * Tests that a train drops of cargo that a station demands and does not
     * drop off cargo that is not demanded unless it has to.
     */
    @Test
    public void testDropOffCargo() {
        // Set the station to demand cargo type 0.
        Station station = world.getStation(WorldGenerator.TEST_PLAYER, 0);
        StationDemand demand = new StationDemand(Set.of(0));
        station.setDemandForCargo(demand);

        // Check that the station demands what we think it does.
        assertTrue(station
                .getDemandForCargo().isCargoDemanded(0), "The station should demand cargo type 0.");
        assertFalse(station
                .getDemandForCargo().isCargoDemanded(1), "The station shouldn't demand cargo type 1.");

        // Add 2 wagons for cargo type 0 and 1 for cargo type 1 to train.
        List<Integer> wagons = Arrays.asList(0, 0, 1, 1);
        setWagons(wagons);

        // Add quantities of cargo type 0 and 2 to the train.
        setCargoOnTrain(cargoType0FromStation2, 50);
        setCargoOnTrain(cargoType1FromStation2, 40);

        stopAtStation();

        /*
         * The train should have dropped of the 50 units cargo of type 0 since
         * the station demands it but not the 40 units of cargo type 1 which is
         * does not demand.
         */
        CargoBatchBundle expectedOnTrain = new CargoBatchBundle();
        expectedOnTrain.setAmount(cargoType1FromStation2, 40);

        assertEquals(expectedOnTrain, getCargoOnTrain());
        assertEquals(CargoBatchBundle.EMPTY, getCargoAtStation());

        // Now remove the wagons from the train.
        removeAllWagonsFromTrain();
        stopAtStation();

        /*
         * This time the train has no wagons, so has to drop the 40 units of
         * cargo type 1 even though the station does not demand it. Since ths
         * station does not demand it, it is added to the cargo waiting at the
         * station.
         */
        CargoBatchBundle expectedAtStation = new CargoBatchBundle();
        expectedAtStation.setAmount(cargoType1FromStation2, 40);

        assertEquals(expectedAtStation, getCargoAtStation());
        assertEquals(CargoBatchBundle.EMPTY, getCargoOnTrain());
    }

    /**
     * Tests that a train does not drop cargo off at its station of origin
     * unless it has to.
     */
    @Test
    public void testDontDropOffCargo() {
        // Set station to
        setCargoOnTrain(cargoType0FromStation0, 50);
        setCargoOnTrain(cargoType0FromStation2, 50);

        stopAtStation();

        // The train shouldn't have dropped anything off.
        CargoBatchBundle expectedOnTrain = new CargoBatchBundle();
        expectedOnTrain.setAmount(cargoType0FromStation0, 50);
        expectedOnTrain.setAmount(cargoType0FromStation2, 50);

        assertEquals(expectedOnTrain, getCargoOnTrain());
        assertEquals(CargoBatchBundle.EMPTY, getCargoAtStation());

        // Now remove the wagons from the train.
        removeAllWagonsFromTrain();

        stopAtStation();

        /*
         * The train now has no wagons, so must drop off the cargo whether the
         * station demands it or not. Since the station does not demand it, the
         * cargo should get added to the cargo waiting at the station.
         */
        CargoBatchBundle expectedAtStation = new CargoBatchBundle();
        expectedAtStation.setAmount(cargoType0FromStation0, 50);
        expectedAtStation.setAmount(cargoType0FromStation2, 50);

        assertEquals(expectedAtStation, getCargoAtStation());
        assertEquals(CargoBatchBundle.EMPTY, getCargoOnTrain());
    }

    /**
     * Tests delivery removes cargo and records payment only once behavior.
     */
    @Test
    public void testDeliveryRemovesCargoAndRecordsPaymentOnlyOnce() {
        Station station = world.getStation(WorldGenerator.TEST_PLAYER, 0);
        station.setDemandForCargo(new StationDemand(Set.of(0)));
        setCargoOnTrain(cargoType0FromStation2, 50);

        Move delivery = new CargoTransferMoves(
                0, 0, world, WorldGenerator.TEST_PLAYER, false, false).createMove();
        assertNotNull(delivery);
        assertEquals(MoveStatus.OK, delivery.applicable(world));
        delivery.apply(world);

        assertEquals(CargoBatchBundle.EMPTY, getCargoOnTrain());
        assertEquals(CargoBatchBundle.EMPTY, getCargoAtStation());
        assertEquals(1, world.getTransactions(WorldGenerator.TEST_PLAYER).size());
        Transaction transaction = world.getTransaction(WorldGenerator.TEST_PLAYER, 0);
        assertTrue(transaction instanceof CargoDeliveryTransaction);
        CargoDeliveryTransaction cargoDelivery = (CargoDeliveryTransaction) transaction;
        assertEquals(50, cargoDelivery.getQuantity());
        assertEquals(0, cargoDelivery.getStationId());
        assertEquals(0, cargoDelivery.getTrainId());
        assertEquals(cargoType0FromStation2, cargoDelivery.getCargoBatch());
        assertEquals(cargoDelivery.getAmount(), world.getCurrentBalance(WorldGenerator.TEST_PLAYER));

        Move repeatedDelivery = new CargoTransferMoves(
                0, 0, world, WorldGenerator.TEST_PLAYER, false, false).createMove();
        assertNotNull(repeatedDelivery);
        assertEquals(MoveStatus.OK, repeatedDelivery.applicable(world));
        repeatedDelivery.apply(world);
        assertEquals(1, world.getTransactions(WorldGenerator.TEST_PLAYER).size());
        assertEquals(cargoDelivery.getAmount(), world.getCurrentBalance(WorldGenerator.TEST_PLAYER));
    }

    /**
     * Tests delivery converts cargo by cargo id behavior.
     */
    @Test
    public void testDeliveryConvertsCargoByCargoId() {
        Station station = world.getStation(WorldGenerator.TEST_PLAYER, 0);
        Terrain conversionTerrain = world.getTerrains().stream()
                .filter(terrain -> !terrain.getConversions().isEmpty())
                .findFirst()
                .orElseThrow();
        CargoConversion conversion = conversionTerrain.getConversions().getFirst();
        station.setDemandForCargo(new StationDemand(Set.of(conversion.sourceCargoId())));
        world.setTile(new IntPoint2D(11, 10), new TerrainTile(conversionTerrain.getId()));
        world.getClock().advanceTimeTo(new Time(42));
        CargoBatch sourceCargo = new CargoBatch(conversion.sourceCargoId(), IntPoint2D.ZERO, new Time(0), 2);
        setCargoOnTrain(sourceCargo, 50);

        stopAtStation();

        CargoBatchBundle expectedAtStation = new CargoBatchBundle();
        expectedAtStation.setAmount(new CargoBatch(conversion.productCargoId(), station.getLocation(), new Time(42),
                station.getId()), 50);
        assertEquals(CargoBatchBundle.EMPTY, getCargoOnTrain());
        assertEquals(expectedAtStation, getCargoAtStation());
    }

    /**
     * Tests that a train drops off any cargo before picking up cargo.
     */
    @Test
    public void testPickUpAndDropOffSameCargoType() {
        // Set cargo at station and on train.
        setCargoOnTrain(cargoType0FromStation2, 120);
        setCargoAtStation(cargoType0FromStation0, 200);

        // Set station to demand cargo 0.
        Station station = world.getStation(WorldGenerator.TEST_PLAYER, 0);
        StationDemand demand = new StationDemand(Set.of(0));
        station.setDemandForCargo(demand);

        assertTrue(station.getDemandForCargo().isCargoDemanded(0));
        stopAtStation();

        CargoBatchBundle expectedOnTrain = new CargoBatchBundle();
        expectedOnTrain.setAmount(cargoType0FromStation0, 120);

        CargoBatchBundle expectedAtStation = new CargoBatchBundle();
        expectedAtStation.setAmount(cargoType0FromStation0, 80);

        assertEquals(expectedOnTrain, getCargoOnTrain());
        assertEquals(expectedAtStation, getCargoAtStation());
    }

    /**
     * Tests that an engine shop at the station does not affect dropping off and
     * picking up cargo, and that the engine shop is left unchanged.
     */
    @Test
    public void testDropOffAndPickUpAtStationWithEngineShop() {
        Station station = world.getStation(WorldGenerator.TEST_PLAYER, 0);
        int engineId = world.getEngines().iterator().next().getId();
        List<TrainTemplate> production = List.of(new TrainTemplate(engineId, List.of(0, 0)));
        EngineShop engineShop = new EngineShop(0, station.getLocation());
        engineShop.setProduction(production);
        world.addEngineShop(WorldGenerator.TEST_PLAYER, engineShop);

        setCargoOnTrain(cargoType0FromStation2, 120);
        setCargoAtStation(cargoType0FromStation0, 200);
        station.setDemandForCargo(new StationDemand(Set.of(0)));

        stopAtStation();

        CargoBatchBundle expectedOnTrain = new CargoBatchBundle();
        expectedOnTrain.setAmount(cargoType0FromStation0, 120);

        CargoBatchBundle expectedAtStation = new CargoBatchBundle();
        expectedAtStation.setAmount(cargoType0FromStation0, 80);

        assertEquals(expectedOnTrain, getCargoOnTrain());
        assertEquals(expectedAtStation, getCargoAtStation());

        assertEquals(1, world.getEngineShops(WorldGenerator.TEST_PLAYER).size());
        EngineShop engineShopAfterStop = world.getEngineShop(WorldGenerator.TEST_PLAYER, 0);
        assertEquals(station.getLocation(), engineShopAfterStop.getLocation());
        assertEquals(production, engineShopAfterStop.getProduction());
    }

    /**
     * Removes all wagons from train.
     */
    private void removeAllWagonsFromTrain() {
        setWagons(new ArrayList<>());
    }

    /**
     * Sets wagons.
     * @param wagons the wagons used by this test.
     */
    private void setWagons(List<Integer> wagons) {
        Train train = world.getTrain(WorldGenerator.TEST_PLAYER, 0);
        train.setConsist(wagons);
    }

    /**
     * Performs stop at station.
     */
    private void stopAtStation() {
        CargoTransferMoves moveGenerator = new CargoTransferMoves(
                0, 0, world, WorldGenerator.TEST_PLAYER, false, false);
        Move move = moveGenerator.createMove();
        if (null != move) {
            MoveStatus status = move.applicable(world);
            assertEquals(MoveStatus.OK, status);
            move.apply(world);
        }
    }

    /**
     * Retrieves the cargo bundle that is waiting at the station from the world
     * object.
     */
    private UnmodifiableCargoBatchBundle getCargoAtStation() {
        Station station = world.getStation(WorldGenerator.TEST_PLAYER, 0);
        return station.getCargoBatchBundle();
    }

    /**
     * Retrieves the cargo bundle that the train is carrying from the world
     * object.
     */
    private UnmodifiableCargoBatchBundle getCargoOnTrain() {
        Train train = world.getTrain(WorldGenerator.TEST_PLAYER, 0);
        return train.getCargoBatchBundle();
    }

    /**
     * Sets cargo at station.
     * @param cargoBatch the cargo batch used by this test.
     * @param amount the amount used by this test.
     */
    private void setCargoAtStation(CargoBatch cargoBatch, int amount) {
        Station station = world.getStation(WorldGenerator.TEST_PLAYER, 0);
        CargoBatchBundle cargoBatchBundle = new CargoBatchBundle(getCargoAtStation());
        cargoBatchBundle.setAmount(cargoBatch, amount);
        station.setCargoBatchBundle(cargoBatchBundle);
    }

    /**
     * Sets cargo on train.
     * @param cargoBatch the cargo batch used by this test.
     * @param amount the amount used by this test.
     */
    private void setCargoOnTrain(CargoBatch cargoBatch, int amount) {
        Train train = world.getTrain(WorldGenerator.TEST_PLAYER, 0);
        CargoBatchBundle cargoBatchBundle = new CargoBatchBundle(getCargoOnTrain());
        cargoBatchBundle.setAmount(cargoBatch, amount);
        train.setCargoBatchBundle(cargoBatchBundle);
    }
}