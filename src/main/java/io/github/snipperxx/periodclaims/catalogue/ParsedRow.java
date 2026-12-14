package io.github.snipperxx.periodclaims.catalogue;

import io.github.snipperxx.periodclaims.Sky;
import java.util.Map;

/**
 * One table line after reading.
 *
 * @param type    the label the source uses, unchanged, or null if it gives none
 * @param periods period in days per method, in the order of the source
 */
public record ParsedRow(String objectName, double ra, double dec, String type, Map<String, Double> periods) {

    public ParsedRow {
        Sky.requirePosition(ra, dec);
    }
}
