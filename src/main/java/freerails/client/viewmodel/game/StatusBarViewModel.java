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

import freerails.client.service.game.GameQueries.StatusSnapshot;
import freerails.client.viewmodel.format.GameDateFormatter;
import freerails.client.viewmodel.format.MoneyFormatter;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;

/**
 * The date and the player's cash in the status bar. Confined to the user interface thread.
 */
public final class StatusBarViewModel {

    private final ReadOnlyStringWrapper date = new ReadOnlyStringWrapper(this, "date", "");
    private final ReadOnlyStringWrapper cash = new ReadOnlyStringWrapper(this, "cash", "");

    /** Creates the status bar with empty values. */
    public StatusBarViewModel() {}

    /**
     * Returns the game date.
     *
     * @return the property
     */
    public ReadOnlyStringProperty dateProperty() {
        return date.getReadOnlyProperty();
    }

    /**
     * Returns the player's cash.
     *
     * @return the property
     */
    public ReadOnlyStringProperty cashProperty() {
        return cash.getReadOnlyProperty();
    }

    /**
     * Shows a status snapshot.
     *
     * @param snapshot the snapshot
     */
    public void show(StatusSnapshot snapshot) {
        date.set(GameDateFormatter.format(snapshot.clock(), snapshot.time()));
        cash.set(MoneyFormatter.format(snapshot.cash()));
    }
}
