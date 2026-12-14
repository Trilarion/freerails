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

package freerails.client.viewmodel.report;

import freerails.client.concurrent.UiExecutor;
import freerails.client.service.game.GameActions;
import freerails.client.service.game.GameQueries;
import freerails.client.viewmodel.UiResults;
import freerails.model.economy.EconomyConstants;
import freerails.model.player.Player;
import freerails.move.MoveStatus;
import freerails.client.service.game.BrokerSnapshot;

import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * The broker tab: the figures of the player's railroad and of a target railroad, and trading bonds
 * and the target's shares. The figures are only read while the tab is shown, because they are
 * calculated from all transactions. Confined to the user interface thread.
 */
public final class BrokerViewModel {

    private final GameActions actions;
    private final GameQueries queries;
    private final UiExecutor ui;
    private final Consumer<String> errors;
    private final ReadOnlyObjectWrapper<RailroadFigures> own = new ReadOnlyObjectWrapper<>(this, "own");
    private final ReadOnlyObjectWrapper<RailroadFigures> targetFigures =
            new ReadOnlyObjectWrapper<>(this, "targetFigures");
    private final ObservableList<Player> players = FXCollections.observableArrayList();
    private final ObjectProperty<Player> target = new SimpleObjectProperty<>(this, "target");
    private final ReadOnlyBooleanWrapper canBuy = new ReadOnlyBooleanWrapper(this, "canBuy");
    private final ReadOnlyBooleanWrapper canSell = new ReadOnlyBooleanWrapper(this, "canSell");
    private final ReadOnlyBooleanWrapper canIssueBond = new ReadOnlyBooleanWrapper(this, "canIssueBond");
    private final ReadOnlyBooleanWrapper canRepayBond = new ReadOnlyBooleanWrapper(this, "canRepayBond");
    private boolean shown;

    /**
     * Creates the view model.
     *
     * @param actions trades
     * @param queries reads the broker's figures
     * @param ui the user interface thread
     * @param errors shows an error to the player
     */
    public BrokerViewModel(GameActions actions, GameQueries queries, UiExecutor ui, Consumer<String> errors) {
        this.actions = Objects.requireNonNull(actions, "actions");
        this.queries = Objects.requireNonNull(queries, "queries");
        this.ui = Objects.requireNonNull(ui, "ui");
        this.errors = Objects.requireNonNull(errors, "errors");
        target.addListener((observable, oldValue, newValue) -> refresh());
    }

    /**
     * Returns the figures of the player's own railroad.
     *
     * @return the property, {@code null} until the figures are read
     */
    public ReadOnlyObjectProperty<RailroadFigures> ownProperty() {
        return own.getReadOnlyProperty();
    }

    /**
     * Returns the figures of the target railroad.
     *
     * @return the property, {@code null} until the figures are read
     */
    public ReadOnlyObjectProperty<RailroadFigures> targetFiguresProperty() {
        return targetFigures.getReadOnlyProperty();
    }

    /**
     * Returns the railroads.
     *
     * @return the players
     */
    public ObservableList<Player> players() {
        return players;
    }

    /**
     * Returns the railroad whose shares are traded.
     *
     * @return the property
     */
    public ObjectProperty<Player> targetProperty() {
        return target;
    }

    /**
     * Returns whether the player may buy a bundle of the target's shares.
     *
     * @return the property
     */
    public ReadOnlyBooleanProperty canBuyProperty() {
        return canBuy.getReadOnlyProperty();
    }

    /**
     * Returns whether the player may sell a bundle of the target's shares.
     *
     * @return the property
     */
    public ReadOnlyBooleanProperty canSellProperty() {
        return canSell.getReadOnlyProperty();
    }

    /**
     * Returns whether the player may issue a bond.
     *
     * @return the property
     */
    public ReadOnlyBooleanProperty canIssueBondProperty() {
        return canIssueBond.getReadOnlyProperty();
    }

    /**
     * Returns whether the player may repay a bond.
     *
     * @return the property
     */
    public ReadOnlyBooleanProperty canRepayBondProperty() {
        return canRepayBond.getReadOnlyProperty();
    }

    /**
     * Sets whether the broker is shown, and reads the figures once it is.
     *
     * @param shown whether the player sees the broker
     */
    public void setShown(boolean shown) {
        this.shown = shown;
        refresh();
    }

    /** Reads the broker's figures again if the broker is shown. */
    public void refresh() {
        if (!shown) {
            return;
        }
        Player selected = target.get();
        UiResults.handle(queries.brokerSnapshot(selected == null ? null : selected.getId()), ui, snapshot -> {
            // The player may have selected another railroad in the meantime.
            if (Objects.equals(selected, target.get())) {
                show(snapshot);
            }
        }, errors);
    }

    /**
     * Shows the broker's figures.
     *
     * @param snapshot the figures
     */
    private void show(BrokerSnapshot snapshot) {
        // Players are equal by their identifier, but they may also have changed their names.
        if (!names(players).equals(names(snapshot.players()))) {
            Player selected = target.get();
            players.setAll(snapshot.players());
            int index = players.indexOf(selected);
            target.set(index < 0 ? null : players.get(index));
        }
        if (target.get() == null) {
            // The listener reads the figures again, with those of the target.
            target.set(snapshot.player());
            return;
        }
        own.set(figures(snapshot, snapshot.player()));
        targetFigures.set(snapshot.target().map(shares -> figures(snapshot, shares.player())).orElse(null));
        canIssueBond.set(snapshot.canIssueBond());
        canRepayBond.set(snapshot.canRepayBond());
        canBuy.set(snapshot.target().map(BrokerSnapshot.Target::canBuy).orElse(false));
        canSell.set(snapshot.target().map(BrokerSnapshot.Target::canSell).orElse(false));
    }

    private static List<String> names(List<Player> players) {
        return players.stream().map(Player::getName).toList();
    }

    /**
     * Returns the figures of a railroad.
     *
     * @param snapshot the broker's figures
     * @param player the railroad's player
     * @return the figures for display
     */
    private static RailroadFigures figures(BrokerSnapshot snapshot, Player player) {
        int index = snapshot.players().indexOf(player);
        return RailroadFigures.of(snapshot.players(), index, snapshot.reports().get(index), snapshot.player());
    }

    /**
     * Returns the text of the command that buys shares.
     *
     * @return the text, with the number of shares traded at once
     */
    public static String buyText() {
        return "Buy " + bundle() + " shares";
    }

    /**
     * Returns the text of the command that sells shares.
     *
     * @return the text, with the number of shares traded at once
     */
    public static String sellText() {
        return "Sell " + bundle() + " shares";
    }

    /**
     * Returns the number of shares traded at once.
     *
     * @return the number with digit grouping
     */
    private static String bundle() {
        return String.format(Locale.US, "%,d", EconomyConstants.STOCK_BUNDLE_SIZE);
    }

    /** Buys a bundle of the target's shares. */
    public void buy() {
        trade(EconomyConstants.STOCK_BUNDLE_SIZE);
    }

    /** Sells a bundle of the target's shares. */
    public void sell() {
        trade(-EconomyConstants.STOCK_BUNDLE_SIZE);
    }

    /**
     * Trades the target's shares.
     *
     * @param quantity positive to buy, negative to sell
     */
    private void trade(int quantity) {
        Player selected = target.get();
        if (selected == null) {
            errors.accept("Select a railroad before trading shares.");
            return;
        }
        report(actions.tradeShares(selected.getId(), quantity));
    }

    /** Issues a bond. */
    public void issueBond() {
        report(actions.issueBond());
    }

    /** Repays a bond. */
    public void repayBond() {
        report(actions.repayBond());
    }

    /**
     * Shows the failure of a trade and reads the figures again.
     *
     * @param result the result
     */
    private void report(CompletableFuture<MoveStatus> result) {
        UiResults.handle(result, ui, status -> {
            if (!status.isSuccess()) {
                errors.accept(status.getMessage());
            }
            refresh();
        }, errors);
    }
}
