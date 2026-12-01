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

package freerails.model.cargo;

import freerails.model.economy.EconomyConstants;
import freerails.model.economy.Money;
import freerails.util.geometry.IntPoint2D;

/** Utility methods for converting and transferring cargo quantities. */
public class CargoUtils {

    /** Prevents instantiation of this utility class. */
    private CargoUtils() {
    }

    /**
     * Moves up to the requested amount of a cargo type between mutable bundles,
     * preserving the source batches.
     *
     * @param cargoTypeToTransfer cargo type identifier to move
     * @param amountToTransfer maximum quantity to move
     * @param from source bundle to remove cargo from
     * @param to destination bundle to receive cargo
     */
    public static void transferCargo(int cargoTypeToTransfer, int amountToTransfer, CargoBatchBundle from, CargoBatchBundle to) {
        if (0 == amountToTransfer) {
            return;
        }
        int amountTransferredSoFar = 0;

        for (CargoBatch cb: from.getCargoBatches()) {
            if (amountTransferredSoFar > amountToTransfer) {
                break;
            }

            if (cb.cargoTypeId() == cargoTypeToTransfer) {
                int amount = from.getAmount(cb);
                int amountOfThisBatchToTransfer;

                if (amount < amountToTransfer - amountTransferredSoFar) {
                    amountOfThisBatchToTransfer = amount;
                    from.setAmount(cb, 0);
                } else {
                    amountOfThisBatchToTransfer = amountToTransfer - amountTransferredSoFar;
                    from.addCargo(cb, -amountOfThisBatchToTransfer);
                }

                to.addCargo(cb, amountOfThisBatchToTransfer);
                amountTransferredSoFar += amountOfThisBatchToTransfer;
            }
        }
    }

    /**
     * Calculates what delivering cargo earns: the amount, times the logarithm of the distance
     * from the cargo's source to the delivering station, times
     * {@link EconomyConstants#CARGO_DELIVERY_EARNINGS_FACTOR}.
     *
     * @param cargoBatch the delivered cargo batch, which knows where the cargo came from
     * @param stationLocation location of the station where the cargo is delivered
     * @param amount delivered amount of cargo
     * @return the earnings
     */
    public static Money deliveryEarnings(CargoBatch cargoBatch, IntPoint2D stationLocation, int amount) {
        double distance = IntPoint2D.subtract(cargoBatch.sourceP(), stationLocation).norm();
        return new Money((long) (amount * Math.log(distance) * EconomyConstants.CARGO_DELIVERY_EARNINGS_FACTOR));
    }

    /**
     * Converts an amount of cargo units to whole car loads.
     *
     * @param units amount of cargo units
     * @return the number of full car loads
     */
    public static int toCarLoads(int units) {
        return units / WagonLoad.UNITS_OF_CARGO_PER_WAGON;
    }

    /**
     * Converts a rate of cargo units to car loads.
     *
     * @param units rate of cargo units
     * @return the rate in car loads, including fractions
     */
    public static double toCarLoads(double units) {
        return units / WagonLoad.UNITS_OF_CARGO_PER_WAGON;
    }
}
