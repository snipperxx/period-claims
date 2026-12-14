package io.github.snipperxx.periodclaims.lightcurve;

import io.github.snipperxx.periodclaims.ClaimsProperties;
import io.github.snipperxx.periodclaims.Sky;
import io.github.snipperxx.periodclaims.lightcurve.LightCurve.Point;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Light curves in the data directory: index.csv lists them, each has a file of its own. */
@Component
public class LightCurveFiles {

    private final Path directory;
    private final List<LightCurve> index;

    LightCurveFiles(ClaimsProperties properties) {
        directory = properties.dataDirectory().resolve("light-curves");
        Path file = directory.resolve("index.csv");
        index = Files.exists(file) ? lines(file).stream().map(LightCurveFiles::entry).toList() : List.of();
    }

    public List<LightCurve> near(double ra, double dec, double radiusArcsec) {
        return index.stream().filter(c -> Sky.separationArcsec(ra, dec, c.ra(), c.dec()) <= radiusArcsec).toList();
    }

    public Optional<LightCurve> find(String id) {
        return index.stream().filter(c -> c.id().equals(id)).findFirst()
                .map(c -> new LightCurve(c.id(), c.band(), c.ra(), c.dec(),
                        lines(directory.resolve(c.id() + ".csv")).stream().map(LightCurveFiles::point).toList()));
    }

    private static LightCurve entry(String line) {
        String[] v = line.split(",");
        return new LightCurve(v[0], v[1], Double.parseDouble(v[2]), Double.parseDouble(v[3]), null);
    }

    private static Point point(String line) {
        String[] v = line.split(",");
        return new Point(Double.parseDouble(v[0]), Double.parseDouble(v[1]), Double.parseDouble(v[2]));
    }

    /** The lines below the header. */
    private static List<String> lines(Path file) {
        try {
            List<String> lines = Files.readAllLines(file);
            return lines.subList(1, lines.size());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
