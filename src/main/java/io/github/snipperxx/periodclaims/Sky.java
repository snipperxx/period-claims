package io.github.snipperxx.periodclaims;

/** Geometry on the celestial sphere. All angles are in degrees unless the name says arcsec. */
public final class Sky {

    private Sky() {
    }

    /** Angular distance in arcseconds. The haversine form stays exact for very small angles. */
    public static double separationArcsec(double ra1, double dec1, double ra2, double dec2) {
        double halfDec = Math.toRadians(dec2 - dec1) / 2;
        double halfRa = Math.toRadians(ra2 - ra1) / 2;
        double h = Math.pow(Math.sin(halfDec), 2)
                + Math.cos(Math.toRadians(dec1)) * Math.cos(Math.toRadians(dec2)) * Math.pow(Math.sin(halfRa), 2);
        return Math.toDegrees(2 * Math.asin(Math.min(1, Math.sqrt(h)))) * 3600;
    }

    public static void requirePosition(double ra, double dec) {
        if (!(ra >= 0 && ra < 360 && dec >= -90 && dec <= 90)) {
            throw new IllegalArgumentException("Position outside the sky: ra=" + ra + ", dec=" + dec);
        }
    }
}
