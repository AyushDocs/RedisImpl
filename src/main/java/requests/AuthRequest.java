package requests;

import javax.validation.constraints.NotNull;

import requests.model.Client;
import requests.model.Command;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

public class AuthRequest implements Request {

    private Client client;

    @Override
    public Client getClient() {
        return client;
    }

    @Override
    public void setClient(Client client) {
        this.client = client;
    }

    @NotNull
    private final String password;

    public AuthRequest(String password) {
        this.password = password;
    }

    public String getPassword() {
        return password;
    }

    @Override
    public Command getCommand() {
        return Command.of("AUTH");
    }

    @Override
    public void execute(Client client) throws IOException {
        client.write("+OK\r\n".getBytes(StandardCharsets.UTF_8));
    }
}
