package io.github.snipperxx.periodclaims.catalogue;

import java.util.Map;

/** One entry of sources.json: where a table comes from and how to read it. */
public record SourceDefinition(String id, String title, String label, String citation, String url, String license,
        String file, Columns columns) {

    /**
     * A column is a name for CSV files with a header line, or a byte range such as "31-39" (counted from 1) for
     * fixed-width files without one.
     *
     * @param type        column with the label of the source, or null
     * @param periods     columns with a period in days, by method
     * @param frequencies columns with a frequency per day, by method
     */
    public record Columns(String name, String ra, String dec, String type, Map<String, String> periods,
            Map<String, String> frequencies) {

        public Columns {
            periods = periods == null ? Map.of() : periods;
            frequencies = frequencies == null ? Map.of() : frequencies;
        }
    }
}
