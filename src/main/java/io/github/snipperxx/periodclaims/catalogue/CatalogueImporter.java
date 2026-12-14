package io.github.snipperxx.periodclaims.catalogue;

import io.github.snipperxx.periodclaims.ClaimsProperties;
import io.github.snipperxx.periodclaims.catalogue.CatalogueStore.NewRow;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Brings the database in line with sources.json at the start, before the web server accepts requests. */
@Component
public class CatalogueImporter implements SmartInitializingSingleton {

    private static final Logger log = LoggerFactory.getLogger(CatalogueImporter.class);

    private final CatalogueStore store;
    private final JsonMapper json;
    private final Path directory;

    CatalogueImporter(CatalogueStore store, JsonMapper json, ClaimsProperties properties) {
        this.store = store;
        this.json = json;
        this.directory = properties.dataDirectory();
    }

    @Override
    public void afterSingletonsInstantiated() {
        try {
            importAll();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Imports new and changed sources, removes those that are gone, and leaves the others alone. */
    public void importAll() throws IOException {
        Path manifest = directory.resolve("sources.json");
        List<SourceDefinition> wanted =
                List.of(json.readValue(Files.readString(manifest), SourceDefinition[].class));
        Map<String, Source> stored =
                store.sources().stream().collect(Collectors.toMap(Source::id, Function.identity()));
        for (SourceDefinition source : wanted) {
            Source old = stored.remove(source.id());
            Path file = directory.resolve(source.file());
            if (!Files.exists(file)) {
                log.warn("{}: {} is missing, skipped", source.id(), file);
                if (old != null) {
                    store.delete(source.id());
                }
                continue;
            }
            byte[] content = Files.readAllBytes(file);
            String checksum = checksum(content, json.writeValueAsBytes(source));
            if (old != null && old.sha256().equals(checksum)) {
                continue;
            }
            List<NewRow> rows = read(source, new String(content, StandardCharsets.UTF_8));
            store.replace(source, checksum, rows);
            log.info("{}: {} rows imported", source.id(), rows.size());
        }
        stored.keySet().forEach(store::delete);
    }

    private static List<NewRow> read(SourceDefinition source, String content) {
        List<String> lines = content.lines().toList();
        if (lines.isEmpty()) {
            throw new IllegalArgumentException(source.file() + " is empty");
        }
        TableReader reader = new TableReader(source.columns(), lines.getFirst());
        List<NewRow> rows = new ArrayList<>();
        for (int i = reader.hasHeader() ? 1 : 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.isBlank()) {
                continue;
            }
            try {
                rows.add(new NewRow(i + 1, reader.read(line), line));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException(source.file() + " line " + (i + 1) + ": " + e.getMessage(), e);
            }
        }
        return rows;
    }

    private static String checksum(byte[]... parts) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            for (byte[] part : parts) {
                digest.update(part);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
