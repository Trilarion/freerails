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

import freerails.model.finance.reporting.BrokerReport;
import freerails.model.player.Player;
import freerails.model.world.UnmodifiableWorld;
import freerails.util.text.Templates;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Fills the broker HTML template with the railroads' {@link BrokerReport}s.
 */
public final class BrokerReportTemplate {

    private static final String TEMPLATE = "Broker_Screen.html";

    private BrokerReportTemplate() {
    }

    /**
     * Renders the broker reports of all railroads as one HTML document.
     *
     * @param world the game world
     * @return the broker reports, one after the other
     * @throws IllegalStateException if the template cannot be read or a token has no value
     */
    public static String html(UnmodifiableWorld world) {
        List<Player> players = List.copyOf(world.getPlayers());
        List<BrokerReport> reports = new ArrayList<>();
        for (Player player : players) {
            reports.add(BrokerReport.create(world, player));
        }
        return html(players, reports);
    }

    /**
     * Renders the broker reports of all railroads as one HTML document.
     *
     * @param players the players, in the order of the world's player indices
     * @param reports the broker report of each player, in the same order
     * @return the broker reports, one after the other
     * @throws IllegalArgumentException if there is not one report per player
     * @throws IllegalStateException if the template cannot be read or a token has no value
     */
    public static String html(List<Player> players, List<BrokerReport> reports) {
        if (players.size() != reports.size()) {
            throw new IllegalArgumentException("Expected one broker report per player.");
        }
        StringBuilder html = new StringBuilder("<html>");
        for (int index = 0; index < players.size(); index++) {
            html.append(Templates.fillResource(BrokerReportTemplate.class, TEMPLATE,
                    values(players, index, reports.get(index))));
        }
        return html.append("</html>").toString();
    }

    /**
     * Renders the broker report of one railroad.
     *
     * @param world the game world
     * @param player the player whose railroad is shown
     * @return the filled template
     * @throws IllegalStateException if the template cannot be read or a token has no value
     */
    static String html(UnmodifiableWorld world, Player player) {
        return Templates.fillResource(BrokerReportTemplate.class, TEMPLATE, values(world, player));
    }

    /**
     * Returns the template values of a railroad's broker report.
     *
     * @param world the game world
     * @param player the player whose railroad is shown
     * @return the values by token name
     */
    static Map<String, String> values(UnmodifiableWorld world, Player player) {
        return values(List.copyOf(world.getPlayers()), world.getPlayerIndex(player.getId()),
                BrokerReport.create(world, player));
    }

    /**
     * Returns the template values of a railroad's broker report.
     *
     * @param players the players, in the order of the world's player indices
     * @param playerIndex the index of the player whose railroad is shown
     * @param report the player's broker report
     * @return the values by token name
     */
    static Map<String, String> values(List<Player> players, int playerIndex, BrokerReport report) {
        DecimalFormat count = new DecimalFormat("#,###");
        Player player = players.get(playerIndex);

        StringBuilder otherRRsStakes = new StringBuilder();
        List<Integer> stockInThisRRs = report.stockHeldInThisRailroad();
        for (int i = 0; i < stockInThisRRs.size(); i++) {
            if (i != playerIndex && stockInThisRRs.get(i) > 0) {
                otherRRsStakes.append("<tr> ");
                otherRRsStakes.append("<td> </td>");
                otherRRsStakes.append("<td> </td>");
                otherRRsStakes.append("<td>").append(players.get(i).getName()).append("</td>");
                otherRRsStakes.append("<td>").append(count.format(stockInThisRRs.get(i))).append("</td>");
                otherRRsStakes.append("</tr>");
            }
        }

        return Map.of(
                "playername", player.getName(),
                "netWorth", report.netWorth().toString(),
                "pricePerShare", report.pricePerShare().toString(),
                "cash", report.cash().toString(),
                "publicShares", count.format(report.publicShares()),
                "loansTotal", report.loansTotal().toString(),
                "treasuryStock", count.format(report.treasuryStock()),
                "othersRRsStockRows", otherRRsStakes.toString());
    }
}
