package service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public class AuthService {
    private final String configuredPassword;

    public AuthService(String configuredPassword) {
        if (configuredPassword == null || configuredPassword.isEmpty()) {
            throw new IllegalArgumentException("Password must be configured for password authentication");
        }
        this.configuredPassword = configuredPassword;
    }

    public boolean authenticate(String suppliedPassword) {
        if (suppliedPassword == null) {
            return false;
        }
        byte[] expected = configuredPassword.getBytes(StandardCharsets.UTF_8);
        byte[] supplied = suppliedPassword.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, supplied);
    }
}
