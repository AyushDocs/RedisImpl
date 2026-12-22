package util;

import static conf.constants.Constants.*;

public record Coordinate(double latitude, double longitude) {
    public Coordinate {
        if (!Double.isFinite(latitude) || !Double.isFinite(longitude)
                || latitude < MIN_LATITUDE || latitude > MAX_LATITUDE
                || longitude < MIN_LONGITUDE || longitude > MAX_LONGITUDE) {
            throw new IllegalArgumentException("Invalid coordinates");
        }
    }

    GridCoordinates normalize() {
        int normalizedLatitude = (int) (VAL_OF_2_POWER_26
                * (latitude - MIN_LATITUDE) / LATITUDE_RANGE);
        int normalizedLongitude = (int) (VAL_OF_2_POWER_26
                * (longitude - MIN_LONGITUDE) / LONGITUDE_RANGE);

        return new GridCoordinates(
                Math.min(normalizedLatitude, (1 << 26) - 1),
                Math.min(normalizedLongitude, (1 << 26) - 1));
    }

    public GeoHashScore toGeoHashScore() {
        return normalize().toGeoHashScore();
    }

}
