package requests.chain;

import requests.Request;
import requests.model.Client;

import java.io.IOException;

public interface RequestHandler {

    boolean handle(Request request, Client client) throws IOException;

    RequestHandler setNext(RequestHandler next);
}
