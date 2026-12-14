package io.github.snipperxx.periodclaims.catalogue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** Runs the importer on small tables written by the tests. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:importer")
class CatalogueImporterTest {

    @TempDir
    static Path data;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) throws IOException {
        Files.writeString(data.resolve("sources.json"), "[]");
        registry.add("claims.data-directory", data::toString);
    }

    @Autowired
    CatalogueImporter importer;
    @Autowired
    CatalogueStore store;

    @BeforeEach
    void oneSource() throws IOException {
        Files.writeString(data.resolve("sources.json"), """
                [{"id": "a", "title": "A", "label": "S", "citation": "C", "url": "U", "license": "L", "file": "a.csv",
                  "columns": {"name": "id", "ra": "ra", "dec": "dec", "periods": {"p": "period"},
                              "frequencies": {"f": "frequency"}}}]
                """);
    }

    @Test
    void readsPeriodsAndFrequenciesAndKeepsTheLine() throws IOException {
        table("star,10.5,-3.25,0.5,4");
        importer.importAll();

        CatalogueRow row = store.find(store.search(all(), 0, 1).getFirst().id()).orElseThrow();
        assertThat(row.periods()).containsEntry("p", 0.5).containsEntry("f", 0.25);
        assertThat(row.type()).isNull();
        assertThat(row.lineNumber()).isEqualTo(2);
        assertThat(row.raw()).isEqualTo("star,10.5,-3.25,0.5,4");
    }

    @Test
    void missingPeriodsAreNotClaims() throws IOException {
        table("empty,1,1,,", "zero,2,1,0,0", "nan,3,1,NaN,NaN");
        importer.importAll();
        assertThat(store.search(all(), 0, 10)).hasSize(3).allSatisfy(row -> assertThat(row.periods()).isEmpty());
    }

    @Test
    void changedFileReplacesTheRowsAndUnchangedFileKeepsThem() throws IOException {
        table("old,1,1,1,");
        importer.importAll();
        long id = store.search(all(), 0, 1).getFirst().id();
        importer.importAll();
        assertThat(store.find(id)).isPresent();

        table("new,1,1,2,");
        importer.importAll();
        assertThat(store.search(all(), 0, 10)).singleElement()
                .satisfies(row -> assertThat(row.objectName()).isEqualTo("new"));
    }

    @Test
    void sourceThatIsNoLongerListedDisappears() throws IOException {
        table("star,1,1,1,");
        importer.importAll();
        Files.writeString(data.resolve("sources.json"), "[]");
        importer.importAll();
        assertThat(store.sources()).isEmpty();
        assertThat(store.count(all())).isZero();
    }

    @Test
    void badLineIsReportedAndChangesNothing() throws IOException {
        table("good,1,1,1,");
        importer.importAll();
        table("good,1,1,1,", "bad,400,1,1,");
        assertThatThrownBy(importer::importAll).hasMessageContaining("a.csv line 3");
        assertThat(store.count(all())).isEqualTo(1);
    }

    private static RowFilter all() {
        return new RowFilter(null, null, null, null, null);
    }

    private static void table(String... lines) throws IOException {
        Files.writeString(data.resolve("a.csv"), "id,ra,dec,period,frequency\n" + String.join("\n", lines) + "\n");
    }
}
