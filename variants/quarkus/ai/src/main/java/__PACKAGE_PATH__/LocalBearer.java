package __PACKAGE_NAME__;

import io.quarkus.runtime.Startup;
import jakarta.inject.Singleton;
import jakarta.ws.rs.NotAuthorizedException;
import jakarta.ws.rs.core.HttpHeaders;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/** Local fixture only. Require both caller credentials even when inference is disabled. */
@Startup
@Singleton
class LocalBearer {
    private final byte[] callerA;
    private final byte[] callerB;

    LocalBearer(@ConfigProperty(name = "pilot.caller-a-token") String tokenA,
                @ConfigProperty(name = "pilot.caller-b-token") String tokenB) {
        callerA = credential(tokenA);
        callerB = credential(tokenB);
        if (MessageDigest.isEqual(callerA, callerB)) {
            throw new IllegalStateException("Pilot Bearer tokens must be distinct");
        }
    }

    String owner(HttpHeaders headers) {
        var values = headers.getRequestHeader(HttpHeaders.AUTHORIZATION);
        if (values == null || values.size() != 1 || !values.getFirst().regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw new NotAuthorizedException("Bearer");
        }
        byte[] candidate = digest(values.getFirst().substring(7));
        boolean isA = MessageDigest.isEqual(candidate, callerA);
        boolean isB = MessageDigest.isEqual(candidate, callerB);
        if (!isA && !isB) throw new NotAuthorizedException("Bearer");
        return isA ? "caller-a" : "caller-b";
    }

    private static byte[] credential(String token) {
        if (token == null || token.length() < 32 || token.chars().anyMatch(Character::isWhitespace)) {
            throw new IllegalStateException("Each pilot Bearer token must contain at least 32 non-whitespace characters");
        }
        return digest(token);
    }

    private static byte[] digest(String token) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
