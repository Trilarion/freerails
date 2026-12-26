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

import freerails.client.concurrent.UiExecutor;
import freerails.client.render.frame.FrameLoad;
import freerails.client.runtime.ClientLoad;
import freerails.client.session.SessionLoad;
import freerails.client.viewmodel.UiResults;
import freerails.util.concurrent.TimingWindow.Summary;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.value.ObservableBooleanValue;

import java.util.Objects;
import java.util.OptionalDouble;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The diagnostics in the status bar: how far the client lags behind the server and how long it
 * takes to draw the map. It measures nothing while they are not shown. Confined to the user
 * interface thread.
 */
public final class DiagnosticsViewModel {

    private static final String UNKNOWN = "—";

    private final Supplier<CompletableFuture<ClientLoad>> source;
    private final ObservableBooleanValue shown;
    private final UiExecutor ui;
    private final Consumer<String> errors;
    private final ReadOnlyStringWrapper text = new ReadOnlyStringWrapper(this, "text", "");
    private final ReadOnlyStringWrapper details = new ReadOnlyStringWrapper(this, "details", "");
    private boolean waiting;

    /**
     * Creates the view model.
     *
     * @param source measures the load of the client
     * @param shown whether the diagnostics are shown
     * @param ui the user interface thread
     * @param errors shows an error to the player
     */
    public DiagnosticsViewModel(Supplier<CompletableFuture<ClientLoad>> source, ObservableBooleanValue shown,
                                UiExecutor ui, Consumer<String> errors) {
        this.source = Objects.requireNonNull(source, "source");
        this.shown = Objects.requireNonNull(shown, "shown");
        this.ui = Objects.requireNonNull(ui, "ui");
        this.errors = Objects.requireNonNull(errors, "errors");
        shown.addListener((observable, oldValue, newValue) -> {
            if (newValue) {
                refresh();
            } else {
                text.set("");
                details.set("");
            }
        });
    }

    /**
     * Returns the diagnostics in one line.
     *
     * @return the property; empty while they are not shown
     */
    public ReadOnlyStringProperty textProperty() {
        return text.getReadOnlyProperty();
    }

    /**
     * Returns the explanation of the line with further figures.
     *
     * @return the property; empty while the diagnostics are not shown
     */
    public ReadOnlyStringProperty detailsProperty() {
        return details.getReadOnlyProperty();
    }

    /** Measures again if the diagnostics are shown. The view calls this once per second. */
    public void refresh() {
        if (!shown.get() || waiting) {
            return;
        }
        waiting = true;
        UiResults.handle(source.get(), ui, load -> {
            waiting = false;
            if (shown.get()) {
                text.set(line(load));
                details.set(explanation(load));
            }
        }, message -> {
            waiting = false;
            errors.accept(message);
        });
    }

    /**
     * Describes the load in one line.
     *
     * @param load the load
     * @return the line
     */
    private static String line(ClientLoad load) {
        Summary lag = load.session().lagMillis();
        Summary frames = load.frames().all();
        return "Lag " + (lag.count() == 0 ? UNKNOWN : String.format("%.0f ms (max %.0f)", lag.average(), lag.maximum()))
                + " · Ping " + millis(load.session().roundTripMillis())
                + " · Frame " + frameTime(frames)
                + String.format(" · %.0f fps", frames.perSecond());
    }

    /**
     * Explains the figures of the line and adds further ones.
     *
     * @param load the load
     * @return the text, of several lines
     */
    private static String explanation(ClientLoad load) {
        SessionLoad session = load.session();
        FrameLoad frames = load.frames();
        return String.format("""
                The last 5 seconds:
                Lag: how long changes from the server waited here before they were applied
                Waiting changes: %.0f on average, %.0f at most
                Ping: the way to the server and back, with the wait for its next update
                Frame: the time to draw the map
                Frames with a new background: %s
                Other frames: %s""", session.waitingMessages().average(), session.waitingMessages().maximum(),
                frameTime(frames.withBackground()), frameTime(frames.withoutBackground()));
    }

    /**
     * Describes how long frames took.
     *
     * @param frames the times
     * @return the average and the maximum, or a dash without frames
     */
    private static String frameTime(Summary frames) {
        return frames.count() == 0 ? UNKNOWN
                : String.format("%.1f ms (max %.0f)", frames.average(), frames.maximum());
    }

    /**
     * Describes a time that may not be known yet.
     *
     * @param value the time in milliseconds
     * @return the text
     */
    private static String millis(OptionalDouble value) {
        return value.isEmpty() ? UNKNOWN : String.format("%.0f ms", value.getAsDouble());
    }
}
