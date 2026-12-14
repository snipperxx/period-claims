package io.github.snipperxx.periodclaims.catalogue;

import io.github.snipperxx.periodclaims.Sky;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class CatalogueStore {

    private static final int BATCH = 1000;
    private static final String ROW_COLUMNS =
            "SELECT r.id, r.source_id, r.line_number, r.object_name, r.ra, r.decl, r.type_label FROM catalogue_row r ";
    private static final String FILTER = """
            WHERE (:source IS NULL OR r.source_id = :source)
              AND (:type IS NULL OR r.type_label = :type)
              AND (:name IS NULL OR LOCATE(LOWER(:name), LOWER(r.object_name)) > 0)
              AND (:anyPeriod OR EXISTS (SELECT 1 FROM period_claim p WHERE p.row_id = r.id
                   AND p.period_days >= :minPeriod AND p.period_days <= :maxPeriod))
            """;

    private final NamedParameterJdbcTemplate named;
    private final JdbcTemplate jdbc;

    CatalogueStore(NamedParameterJdbcTemplate named) {
        this.named = named;
        this.jdbc = named.getJdbcTemplate();
    }

    public List<Source> sources() {
        return jdbc.query("""
                SELECT s.*, (SELECT COUNT(*) FROM catalogue_row r WHERE r.source_id = s.id) AS row_total
                FROM source s ORDER BY s.id""",
                (rs, i) -> new Source(rs.getString("id"), rs.getString("title"), rs.getString("label"),
                        rs.getString("citation"), rs.getString("url"), rs.getString("license"),
                        rs.getString("file_name"), rs.getString("sha256"), rs.getLong("row_total")));
    }

    /** Replaces everything known from this source. Readers see the old rows until the new ones are complete. */
    @Transactional
    public void replace(SourceDefinition source, String sha256, List<NewRow> rows) {
        delete(source.id());
        jdbc.update("INSERT INTO source VALUES (?, ?, ?, ?, ?, ?, ?, ?)", source.id(), source.title(), source.label(),
                source.citation(), source.url(), source.license(), source.file(), sha256);
        for (int from = 0; from < rows.size(); from += BATCH) {
            List<NewRow> part = rows.subList(from, Math.min(from + BATCH, rows.size()));
            jdbc.execute((ConnectionCallback<Void>) connection -> {
                insert(connection, source.id(), part);
                return null;
            });
        }
    }

    @Transactional
    public void delete(String sourceId) {
        jdbc.update("DELETE FROM source WHERE id = ?", sourceId);
    }

    /** A table line that is not stored yet. */
    public record NewRow(int lineNumber, ParsedRow values, String raw) {
    }

    private static void insert(java.sql.Connection connection, String sourceId, List<NewRow> rows) throws SQLException {
        try (PreparedStatement row = connection.prepareStatement("""
                INSERT INTO catalogue_row (source_id, line_number, object_name, ra, decl, type_label, raw)
                VALUES (?, ?, ?, ?, ?, ?, ?)""", Statement.RETURN_GENERATED_KEYS);
                PreparedStatement claim = connection.prepareStatement("INSERT INTO period_claim VALUES (?, ?, ?)")) {
            for (NewRow r : rows) {
                row.setString(1, sourceId);
                row.setInt(2, r.lineNumber());
                row.setString(3, r.values().objectName());
                row.setDouble(4, r.values().ra());
                row.setDouble(5, r.values().dec());
                row.setString(6, r.values().type());
                row.setString(7, r.raw());
                row.addBatch();
            }
            row.executeBatch();
            try (ResultSet keys = row.getGeneratedKeys()) {
                for (NewRow r : rows) {
                    keys.next();
                    for (Map.Entry<String, Double> period : r.values().periods().entrySet()) {
                        claim.setLong(1, keys.getLong(1));
                        claim.setString(2, period.getKey());
                        claim.setDouble(3, period.getValue());
                        claim.addBatch();
                    }
                }
            }
            claim.executeBatch();
        }
    }

    public List<CatalogueRow> search(RowFilter filter, int offset, int limit) {
        MapSqlParameterSource values = parameters(filter).addValue("offset", offset).addValue("limit", limit);
        return withPeriods(named.query(ROW_COLUMNS + FILTER + "ORDER BY r.ra, r.id LIMIT :limit OFFSET :offset",
                values, (rs, i) -> row(rs, null)));
    }

    public long count(RowFilter filter) {
        return named.queryForObject("SELECT COUNT(*) FROM catalogue_row r " + FILTER, parameters(filter), Long.class);
    }

    public List<String> types() {
        return jdbc.queryForList(
                "SELECT DISTINCT type_label FROM catalogue_row WHERE type_label IS NOT NULL ORDER BY 1", String.class);
    }

    public Optional<CatalogueRow> find(long id) {
        List<CatalogueRow> found = named.query(
                ROW_COLUMNS.replace(" FROM", ", r.raw FROM") + "WHERE r.id = :id", Map.of("id", id),
                (rs, i) -> row(rs, rs.getString("raw")));
        return withPeriods(found).stream().findFirst();
    }

    /** Rows of all sources around a position, nearest first. Being close does not mean being the same star. */
    public List<Neighbour> cone(double ra, double dec, double radiusArcsec) {
        Sky.requirePosition(ra, dec);
        double band = radiusArcsec / 3600;
        List<CatalogueRow> rows = named.query(ROW_COLUMNS + "WHERE r.decl BETWEEN :low AND :high",
                Map.of("low", dec - band, "high", dec + band), (rs, i) -> row(rs, null));
        List<CatalogueRow> inside = rows.stream()
                .filter(r -> Sky.separationArcsec(ra, dec, r.ra(), r.dec()) <= radiusArcsec).toList();
        return withPeriods(inside).stream()
                .map(r -> new Neighbour(Sky.separationArcsec(ra, dec, r.ra(), r.dec()), r))
                .sorted(Comparator.comparingDouble(Neighbour::distanceArcsec)).toList();
    }

    /** A row and its distance from the centre of a search. */
    public record Neighbour(double distanceArcsec, CatalogueRow row) {
    }

    private static MapSqlParameterSource parameters(RowFilter f) {
        return new MapSqlParameterSource().addValue("source", f.source(), java.sql.Types.VARCHAR)
                .addValue("type", f.type(), java.sql.Types.VARCHAR).addValue("name", f.name(), java.sql.Types.VARCHAR)
                .addValue("anyPeriod", f.minPeriod() == null && f.maxPeriod() == null)
                .addValue("minPeriod", f.minPeriod() == null ? 0 : f.minPeriod())
                .addValue("maxPeriod", f.maxPeriod() == null ? Double.MAX_VALUE : f.maxPeriod());
    }

    private static CatalogueRow row(ResultSet rs, String raw) throws SQLException {
        return new CatalogueRow(rs.getLong("id"), rs.getString("source_id"), rs.getInt("line_number"),
                rs.getString("object_name"), rs.getDouble("ra"), rs.getDouble("decl"), rs.getString("type_label"),
                Map.of(), raw);
    }

    private List<CatalogueRow> withPeriods(List<CatalogueRow> rows) {
        if (rows.isEmpty()) {
            return rows;
        }
        Map<Long, Map<String, Double>> periods = new HashMap<>();
        List<Long> ids = rows.stream().map(CatalogueRow::id).toList();
        named.query("SELECT * FROM period_claim WHERE row_id IN (:ids) ORDER BY row_id, method", Map.of("ids", ids),
                rs -> {
                    periods.computeIfAbsent(rs.getLong("row_id"), id -> new LinkedHashMap<>())
                            .put(rs.getString("method"), rs.getDouble("period_days"));
                });
        List<CatalogueRow> result = new ArrayList<>();
        for (CatalogueRow r : rows) {
            result.add(new CatalogueRow(r.id(), r.sourceId(), r.lineNumber(), r.objectName(), r.ra(), r.dec(), r.type(),
                    periods.getOrDefault(r.id(), Map.of()), r.raw()));
        }
        return result;
    }
}
