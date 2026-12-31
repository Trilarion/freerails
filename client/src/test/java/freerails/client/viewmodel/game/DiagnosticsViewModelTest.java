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

import freerails.client.render.frame.FrameLoad;
import freerails.client.runtime.ClientLoad;
import freerails.client.session.SessionLoad;
import freerails.client.viewmodel.map.GameOptions;
import freerails.util.concurrent.TimingWindow.Summary;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the diagnostics in the status bar.
 */
public class DiagnosticsViewModelTest {

    private final GameOptions options = new GameOptions();
    private final List<CompletableFuture<ClientLoad>> measurements = new ArrayList<>();
    private final List<String> errors = new ArrayList<>();
    private final DiagnosticsViewModel diagnostics = new DiagnosticsViewModel(() -> {
        measurements.add(new CompletableFuture<>());
        return measurements.getLast();
    }, options.showDiagnosticsProperty(), Runnable::run, errors::add);

    /** Tests that nothing is measured or shown while the option is off, as it is at first. */
    @Test
    public void testOffByDefault() {
        assertFalse(options.showDiagnosticsProperty().get());
        diagnostics.refresh();

        assertTrue(measurements.isEmpty());
        assertEquals("", diagnostics.textProperty().get());
    }

    /** Tests the line and the further figures. */
    @Test
    public void testShowsTheLoad() {
        options.showDiagnosticsProperty().set(true);
        assertEquals(1, measurements.size(), "Switching it on measures at once.");
        diagnostics.refresh();
        assertEquals(1, measurements.size(), "Only one measurement runs at a time.");

        measurements.getFirst().complete(new ClientLoad(
                new SessionLoad(new Summary(100, 15.2, 48, 20), new Summary(200, 20, 66, 40), OptionalDouble.of(40.4)),
                new FrameLoad(new Summary(1, 18, 18, 0.2), new Summary(3, 2, 3, 39.8))));

        assertEquals("Lag 15 ms (max 48) · Ping 40 ms · Frame " + String.format("%.1f", 6.0) + " ms (max 18) · 40 fps",
                diagnostics.textProperty().get());
        String details = diagnostics.detailsProperty().get();
        assertTrue(details.contains("20 on average, 66 at most"), details);
        assertTrue(details.contains("new background: " + String.format("%.1f", 18.0) + " ms (max 18)"), details);
        diagnostics.refresh();
        assertEquals(2, measurements.size());
    }

    /** Tests that figures that are not known are dashes. */
    @Test
    public void testUnknownFigures() {
        options.showDiagnosticsProperty().set(true);
        measurements.getFirst().complete(ClientLoad.NONE);

        assertEquals("Lag — · Ping — · Frame — · 0 fps", diagnostics.textProperty().get());
    }

    /** Tests that switching the option off clears the line, also for a result that arrives later. */
    @Test
    public void testSwitchingOffClears() {
        options.showDiagnosticsProperty().set(true);
        measurements.getFirst().complete(ClientLoad.NONE);
        diagnostics.refresh();
        options.showDiagnosticsProperty().set(false);
        measurements.getLast().complete(ClientLoad.NONE);

        assertEquals("", diagnostics.textProperty().get());
        assertEquals("", diagnostics.detailsProperty().get());
        assertEquals(List.of(), errors);
    }

    /** Tests that a failure is shown and the next measurement still runs. */
    @Test
    public void testFailure() {
        options.showDiagnosticsProperty().set(true);
        measurements.getFirst().completeExceptionally(new IllegalStateException("broken"));
        assertEquals(List.of("broken"), errors);

        diagnostics.refresh();
        assertEquals(2, measurements.size());
    }
}
