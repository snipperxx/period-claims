package io.github.snipperxx.periodclaims.catalogue;

/** Search conditions. A null field is not used. */
public record RowFilter(String source, String type, String name, Double minPeriod, Double maxPeriod) {
}
