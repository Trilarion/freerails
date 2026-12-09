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

package freerails.client.viewmodel;

import freerails.client.concurrent.UiExecutor;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

/**
 * Hands the results of asynchronous services to the user interface thread.
 */
public final class UiResults {

    private UiResults() {
    }

    /**
     * Runs one of two handlers on the user interface thread once a future completes.
     *
     * @param future the future
     * @param ui the user interface thread
     * @param success receives the result
     * @param failure receives the message of the failure
     * @param <T> the result type
     */
    public static <T> void handle(CompletableFuture<T> future, UiExecutor ui, Consumer<? super T> success,
                                  Consumer<String> failure) {
        Objects.requireNonNull(success, "success");
        Objects.requireNonNull(failure, "failure");
        future.whenCompleteAsync((result, error) -> {
            if (error == null) {
                success.accept(result);
            } else {
                failure.accept(message(error));
            }
        }, ui);
    }

    /**
     * Offers the player a choice once the things to choose from are known, or says why there is
     * nothing to choose.
     *
     * @param future the things to choose from
     * @param ui the user interface thread
     * @param nothing the message if there are none
     * @param choose lets the player choose
     * @param errors shows an error to the player
     * @param <T> the type of the things
     */
    public static <T> void offer(CompletableFuture<List<T>> future, UiExecutor ui, String nothing,
                                 Consumer<? super List<T>> choose, Consumer<String> errors) {
        handle(future, ui, choices -> {
            if (choices.isEmpty()) {
                errors.accept(nothing);
            } else {
                choose.accept(choices);
            }
        }, errors);
    }

    /**
     * Returns a future that completes on the user interface thread.
     *
     * @param future the future
     * @param ui the user interface thread
     * @param <T> the result type
     * @return the future that completes with the same result on the user interface thread
     */
    public static <T> CompletableFuture<T> onUi(CompletableFuture<T> future, UiExecutor ui) {
        return future.whenCompleteAsync((result, error) -> {
        }, ui);
    }

    /**
     * Returns the message of a failure, unwrapping the exceptions of futures.
     *
     * @param error the failure
     * @return its message, or its type if it has none
     */
    public static String message(Throwable error) {
        Throwable cause = error;
        while ((cause instanceof CompletionException || cause instanceof ExecutionException)
                && cause.getCause() != null) {
            cause = cause.getCause();
        }
        String message = cause.getMessage();
        return message == null || message.isBlank() ? cause.getClass().getSimpleName() : message;
    }
}
