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

package freerails.model.operations;

import freerails.model.cargo.Cargo;
import freerails.model.cargo.UnmodifiableCargoBatchBundle;
import freerails.model.cargo.WagonLoad;
import freerails.model.station.Station;
import freerails.model.world.UnmodifiableWorld;

import java.util.ArrayList;
import java.util.List;

/**
 * What a station offers and asks for, per cargo type.
 *
 * @param cargos one entry for each cargo type the station demands or supplies or that waits there,
 *               in the order of the world's cargo types
 */
public record StationCargoSummary(List<CargoLine> cargos) {

    /**
     * Creates a summary.
     *
     * @param cargos the entries, copied
     */
    public StationCargoSummary {
        cargos = List.copyOf(cargos);
    }

    /**
     * Summarizes the demand, the yearly supply, and the waiting cargo of a station.
     *
     * @param world the world with the cargo types
     * @param station the station
     * @return the summary, which omits cargo types that the station neither demands nor supplies nor stores
     */
    public static StationCargoSummary of(UnmodifiableWorld world, Station station) {
        UnmodifiableCargoBatchBundle waiting = station.getCargoBatchBundle();
        List<CargoLine> cargos = new ArrayList<>();
        for (Cargo cargo : world.getCargos()) {
            int cargoId = cargo.getId();
            boolean demanded = station.getDemandForCargo().isCargoDemanded(cargoId);
            int supply = station.getSupply().getSupply(cargoId);
            int waitingUnits = waiting.getAmountOfType(cargoId);
            if (demanded || supply > 0 || waitingUnits > 0) {
                cargos.add(new CargoLine(cargo, demanded, supply, waitingUnits));
            }
        }
        return new StationCargoSummary(cargos);
    }

    /**
     * The figures of one cargo type at a station.
     *
     * @param cargo the cargo type
     * @param demanded whether the station accepts this cargo
     * @param supplyPerYear the cargo units the station supplies per year
     * @param waiting the cargo units waiting at the station
     */
    public record CargoLine(Cargo cargo, boolean demanded, int supplyPerYear, int waiting) {

        /** Returns the full car loads the station supplies per year. */
        public int supplyCarLoadsPerYear() {
            return WagonLoad.toCarLoads(supplyPerYear);
        }

        /** Returns the full car loads waiting at the station. */
        public int waitingCarLoads() {
            return WagonLoad.toCarLoads(waiting);
        }
    }
}
