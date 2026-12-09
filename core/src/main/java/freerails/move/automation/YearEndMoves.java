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

package freerails.move.automation;

import freerails.model.economy.Money;
import freerails.model.economy.transaction.Transaction;
import freerails.model.economy.transaction.TransactionCategory;
import freerails.model.finance.Broker;
import freerails.model.finance.Maintenance;
import freerails.model.player.Player;
import freerails.model.world.UnmodifiableWorld;
import freerails.move.MoveReceiver;
import freerails.move.finance.AddTransactionMove;

import java.util.Random;

/**
 * Creates the moves made on the last tick of each year: the maintenance charges, the bond
 * interest, and the growth of the cities.
 */
public final class YearEndMoves {

    private YearEndMoves() {
    }

    /**
     * Creates all year-end moves, in order: maintenance, bond interest, and city growth.
     *
     * @param world the world, which the move receiver updates with each move it applies
     * @param moveReceiver applies the generated moves
     * @param random the source of the random city growth choices
     */
    public static void submitAll(UnmodifiableWorld world, MoveReceiver moveReceiver, Random random) {
        chargeMaintenance(world, moveReceiver);
        chargeBondInterest(world, moveReceiver);
        CityGrowthMoves.create(world, random).ifPresent(moveReceiver::process);
    }

    /**
     * Charges every player the yearly maintenance of their track, stations, and trains.
     *
     * @param world the game world
     * @param moveReceiver applies the generated moves
     */
    public static void chargeMaintenance(UnmodifiableWorld world, MoveReceiver moveReceiver) {
        for (Player player : world.getPlayers()) {
            charge(world, moveReceiver, player, TransactionCategory.TRACK_MAINTENANCE,
                    Maintenance.yearlyTrackMaintenance(world, player, TransactionCategory.TRACK_MAINTENANCE));
            charge(world, moveReceiver, player, TransactionCategory.STATION_MAINTENANCE,
                    Maintenance.yearlyTrackMaintenance(world, player, TransactionCategory.STATION_MAINTENANCE));
            charge(world, moveReceiver, player, TransactionCategory.TRAIN_MAINTENANCE,
                    Maintenance.yearlyTrainMaintenance(world, player));
        }
    }

    /**
     * Charges each player the yearly interest on their outstanding bonds, at each bond's own
     * interest rate (see {@link Broker#yearlyBondInterest}). A player without bonds is not charged.
     *
     * @param world the game world
     * @param moveReceiver applies the generated moves
     */
    public static void chargeBondInterest(UnmodifiableWorld world, MoveReceiver moveReceiver) {
        for (Player player : world.getPlayers()) {
            Money interestDue = Broker.yearlyBondInterest(world, player);
            if (interestDue.amount() > 0) {
                charge(world, moveReceiver, player, TransactionCategory.INTEREST_CHARGE, interestDue);
            }
        }
    }

    /**
     * Charges a player an amount.
     *
     * @param world the game world, which gives the time of the transaction
     * @param moveReceiver applies the move
     * @param player the player to charge
     * @param category the category of the charge
     * @param amount the amount to charge
     */
    private static void charge(UnmodifiableWorld world, MoveReceiver moveReceiver, Player player,
                               TransactionCategory category, Money amount) {
        Transaction transaction = new Transaction(category, Money.opposite(amount), world.getClock().getCurrentTime());
        moveReceiver.process(new AddTransactionMove(player, transaction));
    }
}
