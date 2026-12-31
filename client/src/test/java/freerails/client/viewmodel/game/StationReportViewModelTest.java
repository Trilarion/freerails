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

package freerails.client.viewmodel.game;

import freerails.client.i18n.Messages;
import freerails.client.viewmodel.TestGame;
import freerails.client.viewmodel.game.StationReportViewModel.Amount;
import freerails.client.viewmodel.game.StationReportViewModel.CargoRow;
import freerails.client.viewmodel.game.StationReportViewModel.StopRow;
import freerails.model.cargo.CargoBatch;
import freerails.model.cargo.CargoBatchBundle;
import freerails.model.simulation.Time;
import freerails.model.station.Station;
import freerails.model.station.StationDemand;
import freerails.model.station.StationSupply;
import freerails.model.train.schedule.ScheduleState;
import freerails.model.train.schedule.TrainOrder;
import freerails.util.geometry.IntPoint2D;
import javafx.collections.ListChangeListener;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the station report. */
public class StationReportViewModelTest {

    private static final IntPoint2D STATION = new IntPoint2D(10, 10);

    private TestGame game;
    private IntPoint2D cursor;
    private StationReportViewModel report;

    /** Creates the report of station 0. */
    @BeforeEach
    protected void setUp() {
        game = new TestGame();
        cursor = STATION;
        report = new StationReportViewModel(game.actions, game.queries, () -> cursor, TestGame.UI, game.errors::add);
    }

    /**
     * Returns the name of a station.
     *
     * @param id the station
     * @return the name
     */
    private String name(int id) {
        return game.world.getStation(game.player, id).getStationName();
    }

    /** Tests the hint and the empty lists without a station. */
    @Test
    public void testWithoutStation() {
        report.refresh();
        assertTrue(report.stationShownProperty().get());
        assertEquals(name(0) + " (Terminal)", report.titleProperty().get());

        for (IntPoint2D tile : List.of(new IntPoint2D(5, 5), new IntPoint2D(-1, 0))) {
            cursor = tile;
            report.refresh();
            assertFalse(report.stationShownProperty().get());
            assertEquals(Messages.text("station.no_station"), report.titleProperty().get());
            assertTrue(report.cargos().isEmpty());
            assertTrue(report.stops().isEmpty());
            report.buildEngineShop();
        }
        assertTrue(game.world.getEngineShops(game.player).isEmpty());
    }

    /** Tests the texts and icons of the cargo, and that equal rows are not replaced. */
    @Test
    public void testCargo() {
        Station station = game.world.getStation(game.player, 0);
        station.setDemandForCargo(new StationDemand(Set.of(0)));
        station.setSupply(new StationSupply(Map.of(0, 11 * 40, 1, 10 * 40)));
        CargoBatchBundle waiting = new CargoBatchBundle();
        waiting.addCargo(new CargoBatch(0, STATION, Time.ZERO, 0), 85);
        waiting.addCargo(new CargoBatch(2, STATION, Time.ZERO, 0), 39);
        station.setCargoBatchBundle(waiting);

        report.refresh();
        assertEquals(List.of(
                new CargoRow(0, game.world.getCargo(0).getName(), "demanded", new Amount(10, "… 11"), new Amount(2, "2")),
                new CargoRow(1, game.world.getCargo(1).getName(), "not demanded", new Amount(10, "10"), new Amount(0, "0")),
                new CargoRow(2, game.world.getCargo(2).getName(), "not demanded", new Amount(0, "0"),
                        new Amount(0, "less than 1"))), report.cargos());

        AtomicInteger changes = new AtomicInteger();
        report.cargos().addListener((ListChangeListener<CargoRow>) change -> changes.incrementAndGet());
        report.refresh();
        assertEquals(0, changes.get());
    }

    /** Tests the texts of the stops. */
    @Test
    public void testStops() {
        String mail = game.world.getCargo(0).getName();
        report.refresh();
        assertEquals(List.of(new StopRow(0, 1, "Train 0", name(2), mail + " 2", "no change", name(2))), report.stops());

        String second = game.world.getCargo(1).getName();
        game.world.getTrain(game.player, 0).setSchedule(new ScheduleState()
                .addOrder(TrainOrder.specifiedConsist(0, List.of(0, 1, 0), true))
                .addOrder(TrainOrder.autoConsist(1))
                .addUrgentOrder(TrainOrder.specifiedConsist(0, List.of(), false)));
        report.refresh();
        String wagons = mail + " 2, " + second + " 1";
        assertEquals(List.of(
                new StopRow(0, 0, "Train 0 (urgent)", name(1), "automatic", "no wagons", name(0)),
                new StopRow(0, 1, "Train 0", name(0), "no wagons", wagons + ", wait until full", name(1))),
                report.stops());
    }

    /** Tests that the engine shop is built at the station shown. */
    @Test
    public void testBuildEngineShop() {
        report.refresh();
        assertFalse(report.engineShopBuiltProperty().get());

        report.buildEngineShop();
        assertEquals(List.of(), game.errors);
        assertTrue(report.engineShopBuiltProperty().get());

        report.buildEngineShop();
        assertEquals(1, game.errors.size(), "A refusal is shown.");
    }
}
