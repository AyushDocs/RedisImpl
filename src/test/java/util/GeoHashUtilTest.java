package util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GeoHashUtilTest {

    @Test
    void coordinatesRejectInvalidValues() {
        assertThrows(IllegalArgumentException.class,
                () -> new Coordinate(90.0, 0.0));
        assertThrows(IllegalArgumentException.class,
                () -> new Coordinate(0.0, 181.0));
        assertThrows(IllegalArgumentException.class,
                () -> new Coordinate(Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class,
                () -> new Coordinate(Double.POSITIVE_INFINITY, 0.0));
        assertThrows(IllegalArgumentException.class,
                () -> new Coordinate(0.0, Double.NaN));
    }

    @Test
    void geohashScoreValidatesIntegerAndStoredScoreRanges() {
        assertThrows(IllegalArgumentException.class, () -> new GeoHashScore(-1));
        assertThrows(IllegalArgumentException.class, () -> new GeoHashScore(1L << 52));
        assertThrows(IllegalArgumentException.class, () -> GeoHashScore.fromDouble(1.5));
        assertThrows(IllegalArgumentException.class,
                () -> GeoHashScore.fromDouble(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> GeoHashScore.fromDouble(1L << 52));
    }

    @Test
    void encodesTheMinimumAndMaximumCoordinatesAtHashBoundaries() {
        assertEquals(new GeoHashScore(0), new Coordinate(
                conf.constants.Constants.MIN_LATITUDE,
                conf.constants.Constants.MIN_LONGITUDE).toGeoHashScore());
        assertEquals(new GeoHashScore((1L << 52) - 1), new Coordinate(
                conf.constants.Constants.MAX_LATITUDE,
                conf.constants.Constants.MAX_LONGITUDE).toGeoHashScore());
    }

    @Test
    void clampsMaximumCoordinatesAndReturnsTheirGridCenters() {
        GeoHashScore latitudeMaximum = new Coordinate(
                conf.constants.Constants.MAX_LATITUDE,
                0.0).toGeoHashScore();
        GeoHashScore longitudeMaximum = new Coordinate(
                0.0,
                conf.constants.Constants.MAX_LONGITUDE).toGeoHashScore();

        assertTrue(latitudeMaximum.value() >= 0);
        assertTrue(longitudeMaximum.value() >= 0);
        assertEquals(85.050457, latitudeMaximum.decode().latitude(), 0.001);
        assertEquals(179.999191, longitudeMaximum.decode().longitude(), 0.001);
    }

    @Test
    void roundsCoordinatesThroughTheContainingGridCell() {
        double latitude = 28.6139;
        double longitude = 77.2090;
        GeoHashScore hash = new Coordinate(latitude, longitude).toGeoHashScore();

        Coordinate decoded = hash.decode();

        double latitudeWidth = 180.0 / (1L << 26);
        double longitudeWidth = 360.0 / (1L << 26);
        assertTrue(Math.abs(decoded.latitude() - latitude) <= latitudeWidth);
        assertTrue(Math.abs(decoded.longitude() - longitude) <= longitudeWidth);
    }

    @Test
    void roundTripsEveryValidHashThroughItsCellCenter() {
        GeoHashScore[] hashes = {
                new GeoHashScore(0),
                new GeoHashScore(1),
                new GeoHashScore((1L << 26) - 1),
                new GeoHashScore(1L << 26),
                new GeoHashScore((1L << 52) - 1)
        };

        for (GeoHashScore hash : hashes) {
            Coordinate center = hash.decode();
            assertEquals(hash, center.toGeoHashScore());
        }
    }

    @Test
    void decodesBoundaryHashesToFirstAndLastCellCenters() {
        double latitudeCellWidth = conf.constants.Constants.LATITUDE_RANGE / (1L << 26);
        double longitudeCellWidth = conf.constants.Constants.LONGITUDE_RANGE / (1L << 26);

        Coordinate firstCell = new GeoHashScore(0).decode();
        Coordinate lastCell = new GeoHashScore((1L << 52) - 1).decode();

        assertEquals(conf.constants.Constants.MIN_LATITUDE + latitudeCellWidth / 2,
                firstCell.latitude(), 1e-12);
        assertEquals(conf.constants.Constants.MIN_LONGITUDE + longitudeCellWidth / 2,
                firstCell.longitude(), 1e-12);
        assertEquals(conf.constants.Constants.MAX_LATITUDE - latitudeCellWidth / 2,
                lastCell.latitude(), 1e-12);
        assertEquals(conf.constants.Constants.MAX_LONGITUDE - longitudeCellWidth / 2,
                lastCell.longitude(), 1e-12);
    }

    @Test
    void calculatesZeroAndAntipodalDistances() {
        Coordinate origin = new Coordinate(0.0, 0.0);
        Coordinate antipode = new Coordinate(0.0, 180.0);

        assertEquals(0.0, GeoHashUtil.calculateHaversineDistance(origin, origin), 0.0);
        assertEquals(Math.PI * GeoHashUtil.EARTH_RADIUS_IN_METERS,
                GeoHashUtil.calculateHaversineDistance(origin, antipode),
                1e-6);
    }
}
