
package cd.immo.api.security;

import cd.immo.api.config.AppProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.OptionalLong;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Component
public class RateLimiter {

    private static final int MAX_KEYS = 50_000;

    private final ConcurrentMap<String, Window> windows =
            new ConcurrentHashMap<>();

    private final int maxAttempts;
    private final long windowMillis;
    private final Clock clock;

    @Autowired
    public RateLimiter(AppProperties props) {
        this(
                props.rateLimitOrDefault().maxAttempts(),
                props.rateLimitOrDefault().windowSeconds() * 1000L,
                Clock.systemUTC()
        );
    }

    // Constructeur indépendant pour les tests ou autres limiteurs.
    public static RateLimiter of(int maxAttempts, long windowMillis) {
        return new RateLimiter(
                maxAttempts,
                windowMillis,
                Clock.systemUTC()
        );
    }

    private RateLimiter(
            int maxAttempts,
            long windowMillis,
            Clock clock) {

        if (maxAttempts <= 0 || windowMillis <= 0) {
            throw new IllegalArgumentException(
                    "maxAttempts et windowMillis doivent être positifs"
            );
        }

        this.maxAttempts = maxAttempts;
        this.windowMillis = windowMillis;
        this.clock = clock;
    }

    public OptionalLong tryAcquire(String key) {
        long now = clock.millis();

        if (windows.size() > MAX_KEYS) {
            windows.entrySet().removeIf(
                    entry -> entry.getValue().isOver(now, windowMillis)
            );
        }

        Window window = windows.compute(
                key,
                (k, w) -> w == null || w.isOver(now, windowMillis)
                        ? new Window(now, 1)
                        : w.increment()
        );

        if (window.count() <= maxAttempts) {
            return OptionalLong.empty();
        }

        long retryAfterMs =
                window.start() + windowMillis - now;

        return OptionalLong.of(
                Math.max(1, (retryAfterMs + 999) / 1000)
        );
    }

    public OptionalLong check(String key) {
        long now = clock.millis();

        Window window = windows.get(key);

        if (window == null
                || window.isOver(now, windowMillis)
                || window.count() < maxAttempts) {
            return OptionalLong.empty();
        }

        return OptionalLong.of(
                Math.max(
                        1,
                        (window.start() + windowMillis - now + 999) / 1000
                )
        );
    }

    public void reset(String key) {
        windows.remove(key);
    }

    private record Window(long start, int count) {

        boolean isOver(long now, long windowMillis) {
            return now - start >= windowMillis;
        }

        Window increment() {
            return new Window(start, count + 1);
        }
    }
}
