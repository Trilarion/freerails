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

/**
 * The JavaFX desktop client of FreeRails and the desktop application that starts it, with an
 * embedded server of the {@code freerails.core} module if the player hosts a game.
 */
module freerails.client {
    requires freerails.core;
    requires java.desktop;
    requires javafx.controls;
    requires com.google.gson;
    requires org.tinylog.api;
    requires org.kordamp.ikonli.javafx;
    requires org.kordamp.ikonli.materialdesign2;
    requires static org.jetbrains.annotations;

    // JavaFX creates the launcher application through its class.
    exports freerails.client.view.launcher to javafx.graphics;

    // Gson reads and writes the settings, the tokens, and the terrain colors into their fields.
    opens freerails.client.settings to com.google.gson;
    opens freerails.client.render.asset to com.google.gson;
}
