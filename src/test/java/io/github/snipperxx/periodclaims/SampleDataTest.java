package io.github.snipperxx.periodclaims;

import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** The whole application with the tables in data/. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:sample")
@AutoConfigureMockMvc
class SampleDataTest {

    @Autowired
    MockMvc mvc;

    @Test
    void everySourceIsImportedWithItsLicence() throws Exception {
        mvc.perform(get("/api/sources")).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == 'ztf-periodic')].rows").value(2147))
                .andExpect(jsonPath("$[?(@.id == 'atlas-var')].rows").value(1213))
                .andExpect(jsonPath("$[?(@.id == 'gaia-dr4')].license").value("CC BY-NC 3.0 IGO"));
    }

    @Test
    void fixedWidthColumnsAreReadAtTheRightPlace() throws Exception {
        mvc.perform(get("/api/rows").param("name", "ZTFJ164220.71+413310.9"))
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.rows[0].type").value("RR"))
                .andExpect(jsonPath("$.rows[0].ra").value(closeTo(250.5863, 1e-3)))
                .andExpect(jsonPath("$.rows[0].periods.adopted").value(0.5727697));
    }

    @Test
    void searchCombinesSourceTypeAndPeriod() throws Exception {
        mvc.perform(get("/api/rows").param("source", "ztf-periodic").param("type", "EW").param("maxPeriod", "0.25"))
                .andExpect(jsonPath("$.total").value(greaterThan(10)))
                .andExpect(jsonPath("$.rows[?(@.type != 'EW')]").isEmpty());
    }

    @Test
    void coneFindsTheStarInSeveralSourcesAndItsLightCurve() throws Exception {
        mvc.perform(get("/api/cone").param("ra", "250.5863").param("dec", "41.5530"))
                .andExpect(jsonPath("$.rows[*].row.sourceId", hasItem("ztf-periodic")))
                .andExpect(jsonPath("$.rows[*].row.sourceId", hasItem("gaia-dr4")))
                .andExpect(jsonPath("$.lightCurves.length()").value(2));
        mvc.perform(get("/api/light-curves/723211200008125"))
                .andExpect(jsonPath("$.band").value("r")).andExpect(jsonPath("$.points.length()").value(1813));
    }

    @Test
    void wrongRequestsGetAnExplanation() throws Exception {
        mvc.perform(get("/api/cone").param("ra", "400").param("dec", "0")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("ra must be")));
        mvc.perform(get("/api/cone").param("ra", "1").param("dec", "0").param("radius", "99999"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/rows/0")).andExpect(status().isNotFound());
        mvc.perform(get("/api/light-curves/..%2Findex")).andExpect(status().is4xxClientError());
    }
}
