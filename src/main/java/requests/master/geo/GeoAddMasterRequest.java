package requests.master.geo;

import javax.validation.constraints.NotNull;

import ds.Location;
import repository.RepositoryManager;
import repository.Storage;
import requests.AbstractRequest;
import requests.model.Command;
import requests.model.Response;
import util.Coordinate;
import util.GeoHashScore;
import util.GeoHashUtil;
import util.RespSerializer;

import static conf.constants.Constants.*;
import static conf.constants.ErrorConstants.ERROR_INVALID_COORDINATES;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class GeoAddMasterRequest extends AbstractRequest {
    private Location invalidLocation;

    @NotNull
    private final String geoKey;
    private final Map<String, Location> locations;

    public GeoAddMasterRequest(String geoKey, List<String> args) {
        super(Command.of("GEOADD"));
        this.geoKey = geoKey;
        this.locations = getLocations(args);
    }

    private Map<String, Location> getLocations(List<String> args) {
        Map<String, Location> locations = new LinkedHashMap<>();

        for (int i = 0; i < args.size(); i+=3) {
            double latitude = Double.parseDouble(args.get(i));
            double longitude = Double.parseDouble(args.get(i + 1));
            String name = args.get(i+2);

            if (!validateCoordinates(latitude, longitude)) {
                invalidLocation = new Location(name, latitude, longitude);
                locations.clear();
                break;
            }

            Location loc = new Location(name, latitude, longitude);
            locations.put(geoKey, loc);
        }

        return locations;
    }

    @Override
    public Response doExecute() {
        if (invalidLocation != null) {
            return new Response(String.format(ERROR_INVALID_COORDINATES, invalidLocation.getLatitude(), invalidLocation.getLongitude()));
        }

        Storage<String, String> storage = RepositoryManager.getInstance();
        int count = 0;

        for (Map.Entry<String, Location> entry : locations.entrySet()) {
            Location loc = entry.getValue();
            GeoHashScore score =
                    new Coordinate(loc.getLatitude(), loc.getLongitude()).toGeoHashScore();

            if (storage.zAdd(entry.getKey(), loc.getName(), score.asDouble())) {
                count++;
            }
        }

        return new Response(RespSerializer.asInteger(count));
    }

    private boolean validateCoordinates(double latitude, double longitude) {
        return (latitude >= MIN_LATITUDE && latitude <= MAX_LATITUDE)
                && (longitude >= MIN_LONGITUDE && longitude <= MAX_LONGITUDE);
    }
}
