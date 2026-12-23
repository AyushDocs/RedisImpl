package requests.model;

import java.nio.charset.StandardCharsets;

public class Response {
    private String response;

    public Response() {
        this("");
    }

    public Response(String response) {
        this.response = response == null ? "" : response;
    }

    public void setResponse(String response) {
        this.response = response == null ? "" : response;
    }

    public boolean isEmpty() {
        return response == null || response.isEmpty();
    }

    public String getResponseAsStr() {
        return response;
    }

    public byte[] getResponse() {
        return response.getBytes(StandardCharsets.UTF_8);
    }
}
