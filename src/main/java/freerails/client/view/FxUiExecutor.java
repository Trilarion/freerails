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

package freerails.client.view;

import freerails.client.concurrent.UiExecutor;
import javafx.application.Platform;

/**
 * Runs tasks on the JavaFX application thread, in the order they were given.
 */
public final class FxUiExecutor implements UiExecutor {

    /** The executor. */
    public static final FxUiExecutor INSTANCE = new FxUiExecutor();

    private FxUiExecutor() {
    }

    /**
     * Runs a task later on the JavaFX application thread.
     *
     * @param task the task
     */
    @Override
    public void execute(Runnable task) {
        Platform.runLater(task);
    }
}
