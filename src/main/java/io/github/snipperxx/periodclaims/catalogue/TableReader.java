package io.github.snipperxx.periodclaims.catalogue;

import io.github.snipperxx.periodclaims.catalogue.SourceDefinition.Columns;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Reads the lines of one table. It translates columns and does not judge the values. */
class TableReader {

    private static final String BYTE_RANGE = "\\d+-\\d+";

    private final Columns columns;
    private final List<String> header;

    /** @param firstLine the header line; ignored for fixed-width tables */
    TableReader(Columns columns, String firstLine) {
        this.columns = columns;
        this.header = hasHeader() ? Arrays.asList(firstLine.split(",", -1)) : null;
    }

    boolean hasHeader() {
        return !columns.name().matches(BYTE_RANGE);
    }

    ParsedRow read(String line) {
        String[] values = header == null ? null : line.split(",", -1);
        if (values != null && values.length != header.size()) {
            throw new IllegalArgumentException("expected " + header.size() + " columns, found " + values.length);
        }
        Map<String, Double> periods = new LinkedHashMap<>();
        columns.periods().forEach((method, column) -> put(periods, method, number(value(line, values, column))));
        columns.frequencies()
                .forEach((method, column) -> put(periods, method, 1 / number(value(line, values, column))));
        String type = columns.type() == null ? null : value(line, values, columns.type());
        return new ParsedRow(value(line, values, columns.name()), number(value(line, values, columns.ra())),
                number(value(line, values, columns.dec())), type == null || type.isEmpty() ? null : type, periods);
    }

    /** Tables write nothing, NaN or 0 where a method gave no period. */
    private static void put(Map<String, Double> periods, String method, double period) {
        if (period > 0 && Double.isFinite(period)) {
            periods.put(method, period);
        }
    }

    private static double number(String text) {
        return text.isEmpty() ? Double.NaN : Double.parseDouble(text);
    }

    private String value(String line, String[] values, String column) {
        if (values != null) {
            int index = header.indexOf(column);
            if (index < 0) {
                throw new IllegalArgumentException("column " + column + " is missing");
            }
            return values[index].strip();
        }
        String[] range = column.split("-");
        int first = Integer.parseInt(range[0]);
        if (line.length() < first) {
            throw new IllegalArgumentException("line ends before byte " + first);
        }
        return line.substring(first - 1, Math.min(Integer.parseInt(range[1]), line.length())).strip();
    }
}
