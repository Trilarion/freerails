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

package freerails.client.service.host;

/**
 * Lists the scenarios and saved games available on this computer, so the launcher can offer
 * them before a server is started. The application entry point supplies the implementation.
 */
public interface GameCatalog {

    /**
     * Returns the names of the available scenarios.
     *
     * @return scenario names
     */
    String[] getScenarioNames();

    /**
     * Returns the names of the available saved games.
     *
     * @return saved-game names
     */
    String[] getSaveGameNames();
}
