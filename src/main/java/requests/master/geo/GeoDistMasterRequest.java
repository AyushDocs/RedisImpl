package requests.master.geo;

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

import static util.RespConstants.NULL_BULK_STRING;

public class GeoDistMasterRequest extends AbstractRequest {
    @NotNull
    private final String geoKey;
    @NotNull
    private final String member1;
    @NotNull
    private final String member2;

    public GeoDistMasterRequest(String geoKey, String member1, String member2) {
        super(Command.of("GEODIST"));
        this.geoKey = geoKey;
        this.member1 = member1;
        this.member2 = member2;
    }

    @Override
    public Response doExecute() {
        Storage<String, String> storage = RepositoryManager.getInstance();
        if (storage.zCard(geoKey) == 0) {
            return new Response(NULL_BULK_STRING);
        }

        Double score1 = storage.zScore(geoKey, member1);
        Double score2 = storage.zScore(geoKey, member2);

        if (score1 == null || score2 == null) {
            return new Response(NULL_BULK_STRING);
        }

        Coordinate coordinates1 = GeoHashScore.fromDouble(score1).decode();
        Coordinate coordinates2 = GeoHashScore.fromDouble(score2).decode();

        double haversineDistance =
                GeoHashUtil.calculateHaversineDistance(coordinates1, coordinates2);

        return new Response(RespSerializer.asBulkString(String.valueOf(haversineDistance)));
    }
}
