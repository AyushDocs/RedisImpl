package requests.commands;

import requests.CommandContext;
import requests.MasterCommandComponent;
import requests.Command;
import requests.Request;
import requests.RequestCreator;
import requests.master.geo.GeoAddMasterRequest;
import requests.master.geo.GeoDistMasterRequest;
import requests.master.geo.GeoPosMasterRequest;

import java.util.List;

@MasterCommandComponent
public final class MasterGeoCommandServices {

    private MasterGeoCommandServices() {
    }

    @Command("GEOADD")
    static final class GeoAddService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new GeoAddMasterRequest(items.get(1), items.subList(2, items.size()));
        }
    }

    @Command("GEOPOS")
    static final class GeoPosService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new GeoPosMasterRequest(items.get(1), items.subList(2, items.size()));
        }
    }

    @Command("GEODIST")
    static final class GeoDistService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new GeoDistMasterRequest(items.get(1), items.get(2), items.get(3));
        }
    }
}
