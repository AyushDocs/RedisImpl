package util;

import static conf.constants.Constants.*;

public record GeoHashScore(long value) {
    private static final long SCORE_LIMIT = 1L << 52;

    public GeoHashScore {
        if (value < 0 || value >= SCORE_LIMIT) {
            throw new IllegalArgumentException("Invalid geohash score");
        }
    }

    public static GeoHashScore fromDouble(double score) {
        if (!Double.isFinite(score) || score != Math.rint(score)
                || score < 0 || score >= SCORE_LIMIT) {
            throw new IllegalArgumentException("Invalid geohash score");
        }
        return new GeoHashScore((long) score);
    }

    public double asDouble() {
        return value;
    }

    public Coordinate decode() {
        long gridLatitudeNumber = compactInt64ToInt32(value);
        long gridLongitudeNumber = compactInt64ToInt32(value >>> 1);

        double latitudeMin = MIN_LATITUDE + LATITUDE_RANGE
                * ((double) gridLatitudeNumber / VAL_OF_2_POWER_26);
        double latitudeMax = MIN_LATITUDE + LATITUDE_RANGE
                * ((double) (gridLatitudeNumber + 1) / VAL_OF_2_POWER_26);
        double longitudeMin = MIN_LONGITUDE + LONGITUDE_RANGE
                * ((double) gridLongitudeNumber / VAL_OF_2_POWER_26);
        double longitudeMax = MIN_LONGITUDE + LONGITUDE_RANGE
                * ((double) (gridLongitudeNumber + 1) / VAL_OF_2_POWER_26);

        return new Coordinate(
                (latitudeMin + latitudeMax) / 2,
                (longitudeMin + longitudeMax) / 2);
    }

    private static long compactInt64ToInt32(long value) {
        long compacted = value & 0x5555555555555555L;
        compacted = (compacted | (compacted >> 1)) & 0x3333333333333333L;
        compacted = (compacted | (compacted >> 2)) & 0x0F0F0F0F0F0F0F0FL;
        compacted = (compacted | (compacted >> 4)) & 0x00FF00FF00FF00FFL;
        compacted = (compacted | (compacted >> 8)) & 0x0000FFFF0000FFFFL;
        compacted = (compacted | (compacted >> 16)) & 0x00000000FFFFFFFFL;
        return compacted;
    }
}
