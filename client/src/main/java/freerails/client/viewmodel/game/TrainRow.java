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
import freerails.client.i18n.ScenarioNames;
import freerails.client.service.game.TrainConsist;
import freerails.client.service.game.TrainSummary;
import freerails.model.cargo.WagonLoad;

import java.util.List;

/**
 * A train in the train list, ready for display.
 *
 * @param consist the engine and wagons
 * @param wagons how full each wagon is, in the order of the consist
 * @param title the train and its destination
 * @param priority whether the train goes first on contested track
 * @param standing why the train has no speed, or empty if it runs
 * @param speed the share of the top speed in steps of a tenth, from 0 to 1
 */
public record TrainRow(TrainConsist consist, List<Wagon> wagons, String title, boolean priority, String standing,
                       double speed) {

    /**
     * A wagon.
     *
     * @param fill how full the wagon is, from 0 to 1
     * @param text the cargo type and amount
     */
    public record Wagon(double fill, String text) {
    }

    /**
     * Lays out a train.
     *
     * @param train the train
     * @return the row
     */
    static TrainRow of(TrainSummary train) {
        int capacity = WagonLoad.UNITS_OF_CARGO_PER_WAGON;
        List<Wagon> wagons = train.wagons().stream().map(wagon -> new Wagon(wagon.load() / (double) capacity,
                Messages.text("trains.wagon", ScenarioNames.cargo(wagon.cargoName()), wagon.load(),
                        capacity))).toList();
        String title = train.destination() == null ? Messages.text("trains.title.none", train.consist().trainId())
                : Messages.text("trains.title", train.consist().trainId(), train.destination());
        String standing = switch (train.status()) {
            case MOVING -> "";
            case STOPPED -> Messages.text("trains.stopped");
            case WAITING_FOR_FULL_LOAD -> Messages.text("trains.waiting");
        };
        // Steps, so that a row changes only when the player can see it.
        return new TrainRow(train.consist(), wagons, title, train.priority(), standing,
                Math.round(train.relativeSpeed() * 10) / 10.0);
    }
}
