package io.github.snipperxx.periodclaims.lightcurve;

import java.util.List;

/** Brightness measurements of one object in one filter. @param points null in lists */
public record LightCurve(String id, String band, double ra, double dec, List<Point> points) {

    /** @param hmjd time in days, heliocentric modified Julian date */
    public record Point(double hmjd, double mag, double err) {
    }
}
