package requests.chain;

import requests.Request;
import requests.model.Response;

import java.io.IOException;

public interface RequestHandler {

    boolean doFilter(Request request, Response response, Next next) throws IOException;

    @FunctionalInterface
    interface Next {
        boolean doFilter(Request request, Response response) throws IOException;
    }
}
