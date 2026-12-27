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
import freerails.client.i18n.Messages;
import freerails.client.service.game.GameActions;
import freerails.client.service.game.GameQueries;
import freerails.client.viewmodel.UiResults;
import freerails.client.format.RailroadLabel;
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

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * The broker tab: the figures of the player's railroad and of another one, the target, and trading
 * bonds and the shares of both. The figures are only read while the tab is shown, because they are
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
    private final ObservableList<RailroadChoice> railroads = FXCollections.observableArrayList();
    private final ObjectProperty<RailroadChoice> target = new SimpleObjectProperty<>(this, "target");
    private final ReadOnlyBooleanWrapper noOthers = new ReadOnlyBooleanWrapper(this, "noOthers");
    private final ReadOnlyBooleanWrapper canBuyOwn = new ReadOnlyBooleanWrapper(this, "canBuyOwn");
    private final ReadOnlyBooleanWrapper canSellOwn = new ReadOnlyBooleanWrapper(this, "canSellOwn");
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
     * Returns the other railroads.
     *
     * @return the railroads without the player's own, in the order of the players
     */
    public ObservableList<RailroadChoice> railroads() {
        return railroads;
    }

    /**
     * Returns the other railroad that is shown and whose shares are traded.
     *
     * @return the property
     */
    public ObjectProperty<RailroadChoice> targetProperty() {
        return target;
    }

    /**
     * Returns whether there are no other railroads.
     *
     * @return the property, false until the figures are read
     */
    public ReadOnlyBooleanProperty noOthersProperty() {
        return noOthers.getReadOnlyProperty();
    }

    /**
     * Returns whether the player may buy a bundle of the own railroad's shares.
     *
     * @return the property
     */
    public ReadOnlyBooleanProperty canBuyOwnProperty() {
        return canBuyOwn.getReadOnlyProperty();
    }

    /**
     * Returns whether the player may sell a bundle of the own railroad's shares.
     *
     * @return the property
     */
    public ReadOnlyBooleanProperty canSellOwnProperty() {
        return canSellOwn.getReadOnlyProperty();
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
        RailroadChoice selected = target.get();
        UiResults.handle(queries.brokerSnapshot(selected == null ? null : selected.player().getId()), ui, snapshot -> {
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
        List<RailroadChoice> current = new ArrayList<>(choices(snapshot));
        current.removeIf(choice -> choice.player().equals(snapshot.own().player()));
        if (!railroads.equals(current)) {
            // There are new railroads, or some have new names.
            RailroadChoice selected = target.get();
            railroads.setAll(current);
            target.set(selected == null ? null : choiceOf(selected.player()));
        }
        if (target.get() == null && !railroads.isEmpty()) {
            // The listener reads the figures again, with those of the target.
            target.set(railroads.getFirst());
            return;
        }
        noOthers.set(railroads.isEmpty());
        own.set(figures(snapshot, snapshot.own().player()));
        targetFigures.set(snapshot.target().map(shares -> figures(snapshot, shares.player())).orElse(null));
        canIssueBond.set(snapshot.canIssueBond());
        canRepayBond.set(snapshot.canRepayBond());
        canBuyOwn.set(snapshot.own().canBuy());
        canSellOwn.set(snapshot.own().canSell());
        canBuy.set(snapshot.target().map(BrokerSnapshot.Shares::canBuy).orElse(false));
        canSell.set(snapshot.target().map(BrokerSnapshot.Shares::canSell).orElse(false));
    }

    private RailroadChoice choiceOf(Player player) {
        return railroads.stream().filter(choice -> choice.player().equals(player)).findFirst().orElse(null);
    }

    private static List<RailroadChoice> choices(BrokerSnapshot snapshot) {
        List<RailroadChoice> choices = new ArrayList<>();
        for (int i = 0; i < snapshot.players().size(); i++) {
            Player player = snapshot.players().get(i);
            choices.add(new RailroadChoice(player, RailroadLabel.of(snapshot.railroadNames().get(i), player.getName())));
        }
        return choices;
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
        return RailroadFigures.of(choices(snapshot), index, snapshot.reports().get(index), snapshot.own().player());
    }

    /**
     * Returns the text of the command that buys shares.
     *
     * @return the text, with the number of shares traded at once
     */
    public static String buyText() {
        return Messages.text("broker.buy.hint", bundle());
    }

    /**
     * Returns the text of the command that sells shares.
     *
     * @return the text, with the number of shares traded at once
     */
    public static String sellText() {
        return Messages.text("broker.sell.hint", bundle());
    }

    /**
     * Returns the heading of the shareholders.
     *
     * @return the text, with the number of shares traded at once
     */
    public static String sharesHeading() {
        return Messages.text("broker.shares", bundle());
    }

    /**
     * Returns the number of shares traded at once.
     *
     * @return the number with digit grouping
     */
    private static String bundle() {
        return NumberFormat.getIntegerInstance().format(EconomyConstants.STOCK_BUNDLE_SIZE);
    }

    /** Buys a bundle of the own railroad's shares from the public. */
    public void buyOwn() {
        tradeOwn(EconomyConstants.STOCK_BUNDLE_SIZE);
    }

    /** Sells a bundle of the own railroad's shares to the public. */
    public void sellOwn() {
        tradeOwn(-EconomyConstants.STOCK_BUNDLE_SIZE);
    }

    /**
     * Trades the own railroad's shares, once its figures are read.
     *
     * @param quantity positive to buy, negative to sell
     */
    private void tradeOwn(int quantity) {
        RailroadFigures figures = own.get();
        if (figures != null) {
            report(actions.tradeShares(figures.president().playerId(), quantity));
        }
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
        RailroadChoice selected = target.get();
        if (selected == null) {
            errors.accept(Messages.text("broker.no_target"));
            return;
        }
        report(actions.tradeShares(selected.player().getId(), quantity));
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
