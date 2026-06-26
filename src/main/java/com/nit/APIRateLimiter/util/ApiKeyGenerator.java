package com.nit.APIRateLimiter.util;

import java.security.SecureRandom;
import java.util.HexFormat;

public class ApiKeyGenerator {

    private static final SecureRandom secureRandom = new SecureRandom();
    private static final int KEY_LENGTH_BYTES = 32;

    public static GeneratedKey generate() {
        byte[] randomBytes = new byte[KEY_LENGTH_BYTES];
        secureRandom.nextBytes(randomBytes);
        String rawKey = "rl_" + HexFormat.of().formatHex(randomBytes);
        String prefix = rawKey.substring(0, 10);
        return new GeneratedKey(rawKey, prefix);
    }

    public record GeneratedKey(String rawKey, String prefix) {
    }
}
