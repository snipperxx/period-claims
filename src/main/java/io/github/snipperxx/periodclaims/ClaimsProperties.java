package io.github.snipperxx.periodclaims;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param dataDirectory folder with sources.json, the catalogue files and the light curves */
@ConfigurationProperties("claims")
public record ClaimsProperties(Path dataDirectory) {
}
