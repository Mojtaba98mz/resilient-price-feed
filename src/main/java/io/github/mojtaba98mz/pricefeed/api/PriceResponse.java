package io.github.mojtaba98mz.pricefeed.api;

import java.math.BigDecimal;
import java.time.Instant;

import io.github.mojtaba98mz.pricefeed.price.Metal;
import io.github.mojtaba98mz.pricefeed.price.PriceResult;

public record PriceResponse(
        Metal metal,
        BigDecimal pricePerOunce,
        String currency,
        String provider,
        Instant observedAt,
        boolean stale) {

    static PriceResponse from(PriceResult result) {
        return new PriceResponse(
                result.quote().metal(),
                result.quote().pricePerOunce(),
                result.quote().currency(),
                result.quote().provider(),
                result.quote().observedAt(),
                result.stale());
    }
}
