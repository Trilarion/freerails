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

package freerails.client;

import freerails.client.i18n.Messages;
import freerails.client.render.TileSetGraphicsAssets;
import freerails.io.scenario.ClasspathScenarioSource;
import freerails.model.scenario.ScenarioWorldInitializer;
import freerails.model.world.World;

import java.util.List;
import java.util.Locale;

/**
 * Run by {@link ModulePathClientTest} inside the module {@code freerails.client} on the module
 * path: reads the resources the client needs, which a module encapsulates, and exits with an
 * error if one is missing or a reflective access is blocked.
 */
public final class ModuleResourceCheck {

    private ModuleResourceCheck() {}

    /**
     * Loads the graphics, the terrain colors, and the texts of the client.
     *
     * @param args not used
     * @throws Exception if a resource cannot be read
     */
    public static void main(String[] args) throws Exception {
        for (String scenario : new ClasspathScenarioSource().names()) {
            World world = ScenarioWorldInitializer.createWorld(
                    new ClasspathScenarioSource().load(scenario), List.of("Player"));
            // Reads the tile sets and the terrain colors (Gson), and the images.
            TileSetGraphicsAssets assets = new TileSetGraphicsAssets(world);
            if (assets.getTerrainColors().isEmpty()) {
                throw new IllegalStateException("No terrain colors for " + scenario);
            }
        }
        // The texts, also where the operating system has another language than the chosen one.
        Locale.setDefault(Locale.GERMANY);
        for (Locale locale : List.of(Locale.GERMANY, Locale.US)) {
            Messages.use(locale);
            String expected = locale.equals(Locale.US) ? "Connect" : "Verbinden";
            if (!Messages.text("launcher.connect").equals(expected)) {
                throw new IllegalStateException("Wrong texts for " + locale);
            }
        }
        System.out.println("Resources found.");
    }
}
