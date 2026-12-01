package io.github.mojtaba98mz.pricefeed.price;

import java.time.Duration;
import java.util.Optional;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.mojtaba98mz.pricefeed.config.PriceFeedProperties;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Last successfully fetched quote per metal, shared by every instance of the service.
 * This is what lets the service degrade to "slightly old" instead of "down" when all providers fail.
 */
@Component
public class LastKnownPriceCache {

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final Duration retention;

    public LastKnownPriceCache(StringRedisTemplate redis, ObjectMapper objectMapper, PriceFeedProperties properties) {
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.retention = properties.cacheRetention();
    }

    public void store(Quote quote) {
        try {
            redis.opsForValue().set(key(quote.metal()), objectMapper.writeValueAsString(quote), retention);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not serialize " + quote, e);
        }
    }

    public Optional<Quote> load(Metal metal) {
        String json = redis.opsForValue().get(key(metal));
        if (json == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(json, Quote.class));
        } catch (JsonProcessingException e) {
            return Optional.empty();
        }
    }

    static String key(Metal metal) {
        return "price:last:" + metal;
    }
}
