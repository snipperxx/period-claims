package io.github.snipperxx.periodclaims.catalogue;

import java.util.Map;

/** A stored table line. @param raw the line as published, or null in lists */
public record CatalogueRow(long id, String sourceId, int lineNumber, String objectName, double ra, double dec,
        String type, Map<String, Double> periods, String raw) {
}
