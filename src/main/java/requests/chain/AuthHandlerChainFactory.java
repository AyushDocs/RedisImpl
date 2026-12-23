package requests.chain;

import service.AuthService;

public final class AuthHandlerChainFactory {

    private AuthHandlerChainFactory() {
    }

    public static RequestHandler create(String configuredPassword) {
        if (configuredPassword == null || configuredPassword.isEmpty()) {
            return new NoPasswordAuthHandlerChain();
        }
        return new PasswordAuthHandlerChain(new AuthService(configuredPassword));
    }
}
