package requests.master.geo;

import javax.validation.constraints.NotEmpty;

import javax.validation.constraints.NotNull;

import repository.RepositoryManager;
import repository.Storage;
import requests.AbstractRequest;
import requests.model.Command;
import requests.model.Response;
import util.Coordinate;
import util.GeoHashScore;
import util.GeoHashUtil;
import util.RespSerializer;

import java.util.ArrayList;
import java.util.List;

public class GeoPosMasterRequest extends AbstractRequest {
    @NotNull
    private final String geoKey;
    @NotEmpty
    private final List<String> members;

    public GeoPosMasterRequest(String geoKey, List<String> members) {
        super(Command.of("GEOPOS"));
        this.geoKey = geoKey;
        this.members = members;
    }

    @Override
    public Response doExecute() {
        Storage<String, String> storage = RepositoryManager.getInstance();
        List<List<String>> coordinatesList = new ArrayList<>(members.size());

        for (String member : members) {
            Double score = storage.zScore(geoKey, member);
            Coordinate coordinates = GeoHashScore.fromDouble(score).decode();
            coordinatesList.add(List.of(
                    String.valueOf(coordinates.latitude()),
                    String.valueOf(coordinates.longitude())));
        }

        return new Response(RespSerializer.asArrayOfArrays(coordinatesList));
    }
}
