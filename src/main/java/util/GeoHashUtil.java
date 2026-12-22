package util;

import java.util.Objects;

public class GeoHashUtil {
    public static final double EARTH_RADIUS_IN_METERS = 6372797.560856; // In metres

    public static double calculateHaversineDistance(Coordinate point1, Coordinate point2) {
        Objects.requireNonNull(point1, "point1");
        Objects.requireNonNull(point2, "point2");

        double lon1r = Math.toRadians(point1.longitude());
        double lon2r = Math.toRadians(point2.longitude());
        double v = Math.sin((lon2r - lon1r) / 2);

        double lat1r = Math.toRadians(point1.latitude());
        double lat2r = Math.toRadians(point2.latitude());
        double u = Math.sin((lat2r - lat1r) / 2);
        double a = u * u + Math.cos(lat1r) * Math.cos(lat2r) * v * v;
        a = Math.clamp(a, 0, 1);
        return 2.0 * EARTH_RADIUS_IN_METERS * Math.asin(Math.sqrt(a));
    }

}
