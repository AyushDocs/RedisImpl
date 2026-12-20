package requests.chain;

import lombok.extern.slf4j.Slf4j;
import requests.AuthRequest;
import requests.Request;
import requests.RequestDecorator;
import requests.model.Client;
import requests.model.Command;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Enforces an optional shared-password authentication policy.
 */
@Slf4j
public class AuthHandler extends AbstractRequestHandler {
    private static final String NO_PASSWORD_ERROR =
            "-ERR AUTH called without any password configured\r\n";
    private static final String WRONG_PASSWORD_ERROR =
            "-WRONGPASS invalid username-password pair\r\n";
    private static final String NOAUTH_ERROR =
            "-NOAUTH Authentication required.\r\n";

    private final String configuredPassword;
    private final RateLimitHandler rateLimitHandler;

    public AuthHandler() {
        this(System.getenv("REDIS_PASSWORD"), new RateLimitHandler());
    }

    public AuthHandler(String configuredPassword, RateLimitHandler rateLimitHandler) {
        this.configuredPassword = configuredPassword == null || configuredPassword.isEmpty()
                ? null : configuredPassword;
        this.rateLimitHandler = rateLimitHandler;
    }

    @Override
    public boolean handle(Request request, Client client) throws IOException {
        log.debug("Auth check for command: {}", request.getCommand());

        AuthRequest authRequest = getAuthRequest(request);
        if (authRequest != null) {
            if (configuredPassword == null) {
                if (!rateLimitHandler.admit(client)) {
                    client.write(RateLimitHandler.RATE_LIMIT_ERROR.getBytes(StandardCharsets.UTF_8));
                    return true;
                }
                client.write(NO_PASSWORD_ERROR.getBytes(StandardCharsets.UTF_8));
                return true;
            }
            byte[] expected = configuredPassword.getBytes(StandardCharsets.UTF_8);
            byte[] supplied = authRequest.getPassword().getBytes(StandardCharsets.UTF_8);
            if (!MessageDigest.isEqual(expected, supplied)) {
                if (!rateLimitHandler.admit(client)) {
                    client.write(RateLimitHandler.RATE_LIMIT_ERROR.getBytes(StandardCharsets.UTF_8));
                    return true;
                }
                client.write(WRONG_PASSWORD_ERROR.getBytes(StandardCharsets.UTF_8));
                return true;
            }
            client.authenticate();
            return passToNext(request, client);
        }

        // Connection-setup commands are allowed before AUTH (as in Redis).
        if (request.getCommand() == Command.HELLO
                || request.getCommand() == Command.CLIENT
                || request.getCommand() == Command.QUIT) {
            return passToNext(request, client);
        }

        if (configuredPassword != null && !client.isAuthenticated()) {
            if (!rateLimitHandler.admit(client)) {
                client.write(RateLimitHandler.RATE_LIMIT_ERROR.getBytes(StandardCharsets.UTF_8));
            } else {
                client.write(NOAUTH_ERROR.getBytes(StandardCharsets.UTF_8));
            }
            return true;
        }
        return passToNext(request, client);
    }

    private AuthRequest getAuthRequest(Request request) {
        while (request instanceof RequestDecorator decorator) {
            request = decorator.getDelegate();
        }
        return request instanceof AuthRequest authRequest ? authRequest : null;
    }
}
