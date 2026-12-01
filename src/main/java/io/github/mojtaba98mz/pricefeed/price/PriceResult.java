package io.github.mojtaba98mz.pricefeed.price;

/**
 * @param stale {@code true} when every provider failed and the last known price was served instead
 */
public record PriceResult(Quote quote, boolean stale) {

    static PriceResult fresh(Quote quote) {
        return new PriceResult(quote, false);
    }

    static PriceResult stale(Quote quote) {
        return new PriceResult(quote, true);
    }
}
