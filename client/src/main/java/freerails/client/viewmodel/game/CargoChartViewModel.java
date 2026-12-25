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
import freerails.client.service.game.GameQueries;
import freerails.client.viewmodel.UiResults;
import freerails.model.cargo.Cargo;
import freerails.model.cargo.WagonLoad;
import freerails.model.operations.CargoChart;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * The cargo chart: where each cargo type is supplied and demanded. Confined to the user interface
 * thread.
 */
public final class CargoChartViewModel {

    private final GameQueries queries;
    private final UiExecutor ui;
    private final Consumer<String> errors;

    /**
     * A cargo type.
     *
     * @param cargoId the cargo type
     * @param name its name
     * @param sources where it is supplied, at least one row
     * @param demands where it is demanded, at least one row
     */
    public record CargoBlock(int cargoId, String name, List<SourceRow> sources, List<DemandRow> demands) {
    }

    /**
     * A source of a cargo type.
     *
     * @param rawMaterials the raw materials, or empty
     * @param place the place, or that there is none
     * @param rate the supply of one tile in cars per year, or empty
     */
    public record SourceRow(String rawMaterials, String place, String rate) {
    }

    /**
     * A demand for a cargo type.
     *
     * @param place the place, or that there is none
     * @param tiles the number of tiles needed, or empty
     * @param products what is made of the cargo, or empty
     */
    public record DemandRow(String place, String tiles, String products) {
    }

    /**
     * Creates the view model.
     *
     * @param queries reads the chart
     * @param ui the user interface thread
     * @param errors shows an error to the player
     */
    public CargoChartViewModel(GameQueries queries, UiExecutor ui, Consumer<String> errors) {
        this.queries = Objects.requireNonNull(queries, "queries");
        this.ui = Objects.requireNonNull(ui, "ui");
        this.errors = Objects.requireNonNull(errors, "errors");
    }

    /**
     * Reads the chart.
     *
     * @param show shows the cargo types
     */
    public void open(Consumer<List<CargoBlock>> show) {
        UiResults.handle(queries.cargoChart(), ui,
                chart -> show.accept(chart.entries().stream().map(CargoChartViewModel::block).toList()), errors);
    }

    /**
     * Lays out a cargo type.
     *
     * @param entry the cargo type
     * @return the block
     */
    static CargoBlock block(CargoChart.Entry entry) {
        List<SourceRow> sources = entry.sources().stream().map(source -> new SourceRow(
                alternatives(source.rawMaterials()), placeName(source.terrain().getName()),
                source.rawMaterials().isEmpty() ? carLoads(source.unitsPerYear()) : "as delivered")).toList();
        List<DemandRow> demands = entry.demands().stream().map(demand -> new DemandRow(
                placeName(demand.terrain().getName()), Integer.toString(demand.tilesNeeded()),
                names(demand.products()))).toList();
        return new CargoBlock(entry.cargo().getId(), entry.cargo().getName(),
                sources.isEmpty() ? List.of(new SourceRow("", "not supplied", "")) : sources,
                demands.isEmpty() ? List.of(new DemandRow("not demanded", "", "")) : demands);
    }

    /**
     * Lists cargo types.
     *
     * @param cargos the cargo types
     * @return the names, for example "Wood, Sugar"
     */
    private static String names(List<Cargo> cargos) {
        return cargos.stream().map(Cargo::getName).collect(Collectors.joining(", "));
    }

    /**
     * Lists cargo types of which one is enough.
     *
     * @param cargos the cargo types
     * @return the names, for example "Coffee, Wood or Sugar"
     */
    private static String alternatives(List<Cargo> cargos) {
        if (cargos.size() < 2) {
            return names(cargos);
        }
        return names(cargos.subList(0, cargos.size() - 1)) + " or " + cargos.getLast().getName();
    }

    /**
     * Makes the name of a terrain type readable.
     *
     * @param name the name in the scenario, for example "Sugar_Plant."
     * @return the name with spaces and without a period at the end
     */
    private static String placeName(String name) {
        String readable = name.replace('_', ' ');
        return readable.endsWith(".") ? readable.substring(0, readable.length() - 1) : readable;
    }

    /**
     * Converts cargo units to cars.
     *
     * @param units the cargo units
     * @return the cars with at most two decimals, for example "0.25"
     */
    private static String carLoads(double units) {
        return new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.getDefault()))
                .format(units / WagonLoad.UNITS_OF_CARGO_PER_WAGON);
    }
}
