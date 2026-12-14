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

package freerails.client.render.asset;

import org.tinylog.Logger;

import javax.imageio.ImageIO;
import java.awt.Taskbar;
import java.io.IOException;
import java.net.URL;
import java.util.Locale;

/**
 * The icon of the application in the Dock of macOS, which only AWT can set.
 */
public final class DockIcon {

    private DockIcon() {}

    /**
     * Sets the icon on macOS and does nothing on other systems. Call it once JavaFX has started, as
     * AWT must not start first on macOS.
     *
     * @param icon the location of the image
     */
    public static void set(URL icon) {
        if (!System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("mac")) {
            return;
        }
        try {
            if (Taskbar.isTaskbarSupported() && Taskbar.getTaskbar().isSupported(Taskbar.Feature.ICON_IMAGE)) {
                Taskbar.getTaskbar().setIconImage(ImageIO.read(icon));
            }
        } catch (IOException | RuntimeException e) {
            // The application works without it.
            Logger.tag("DockIcon").warn(e, "Could not set the Dock icon.");
        }
    }
}
