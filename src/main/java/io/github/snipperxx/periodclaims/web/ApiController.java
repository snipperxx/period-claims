package io.github.snipperxx.periodclaims.web;

import io.github.snipperxx.periodclaims.catalogue.CatalogueRow;
import io.github.snipperxx.periodclaims.catalogue.CatalogueStore;
import io.github.snipperxx.periodclaims.catalogue.CatalogueStore.Neighbour;
import io.github.snipperxx.periodclaims.catalogue.RowFilter;
import io.github.snipperxx.periodclaims.catalogue.Source;
import io.github.snipperxx.periodclaims.lightcurve.LightCurve;
import io.github.snipperxx.periodclaims.lightcurve.LightCurveFiles;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
class ApiController {

    private static final int PAGE_SIZE = 50;
    private static final double MAX_RADIUS_ARCSEC = 3600;

    private final CatalogueStore store;
    private final LightCurveFiles lightCurves;

    ApiController(CatalogueStore store, LightCurveFiles lightCurves) {
        this.store = store;
        this.lightCurves = lightCurves;
    }

    record RowPage(long total, int page, int pageSize, List<CatalogueRow> rows) {
    }

    record Surroundings(List<Neighbour> rows, List<LightCurve> lightCurves) {
    }

    @GetMapping("/sources")
    List<Source> sources() {
        return store.sources();
    }

    @GetMapping("/types")
    List<String> types() {
        return store.types();
    }

    /** Catalogue lines ordered by right ascension; every condition can be left out. */
    @GetMapping("/rows")
    RowPage rows(@RequestParam(required = false) String source, @RequestParam(required = false) String type,
            @RequestParam(required = false) String name, @RequestParam(required = false) Double minPeriod,
            @RequestParam(required = false) Double maxPeriod, @RequestParam(defaultValue = "0") int page) {
        if (page < 0 || page > Integer.MAX_VALUE / PAGE_SIZE) {
            throw badRequest("page is out of range");
        }
        RowFilter filter = new RowFilter(blankToNull(source), blankToNull(type), blankToNull(name), minPeriod,
                maxPeriod);
        return new RowPage(store.count(filter), page, PAGE_SIZE, store.search(filter, page * PAGE_SIZE, PAGE_SIZE));
    }

    /** One catalogue line, with the line as published. */
    @GetMapping("/rows/{id}")
    CatalogueRow row(@PathVariable long id) {
        return store.find(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    /** Everything within a radius in arcseconds, nearest first. */
    @GetMapping("/cone")
    Surroundings cone(@RequestParam double ra, @RequestParam double dec,
            @RequestParam(defaultValue = "3") double radius) {
        if (!(radius > 0 && radius <= MAX_RADIUS_ARCSEC)) {
            throw badRequest("radius must be above 0 and at most " + (int) MAX_RADIUS_ARCSEC + " arcsec");
        }
        if (!(ra >= 0 && ra < 360 && dec >= -90 && dec <= 90)) {
            throw badRequest("ra must be from 0 to below 360, dec from -90 to 90");
        }
        return new Surroundings(store.cone(ra, dec, radius), lightCurves.near(ra, dec, radius));
    }

    @GetMapping("/light-curves/{id}")
    LightCurve lightCurve(@PathVariable String id) {
        return lightCurves.find(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private static ResponseStatusException badRequest(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }
}
