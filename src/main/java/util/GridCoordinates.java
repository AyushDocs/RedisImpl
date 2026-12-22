package util;

record GridCoordinates(int latitude, int longitude) {
    GridCoordinates {
        validate(latitude);
        validate(longitude);
    }

    GeoHashScore toGeoHashScore() {
        long spreadLatitude = spreadInt32ToInt64(latitude);
        long spreadLongitude = spreadInt32ToInt64(longitude);
        return new GeoHashScore(spreadLatitude | (spreadLongitude << 1));
    }

    private static long spreadInt32ToInt64(int value) {
        long spread = value & 0xFFFFFFFFL;
        spread = (spread | (spread << 16)) & 0x0000FFFF0000FFFFL;
        spread = (spread | (spread << 8)) & 0x00FF00FF00FF00FFL;
        spread = (spread | (spread << 4)) & 0x0F0F0F0F0F0F0F0FL;
        spread = (spread | (spread << 2)) & 0x3333333333333333L;
        spread = (spread | (spread << 1)) & 0x5555555555555555L;
        return spread;
    }

    private static void validate(int coordinate) {
        if (coordinate < 0 || coordinate >= (1 << 26)) {
            throw new IllegalArgumentException("Invalid normalized coordinate");
        }
    }
}
