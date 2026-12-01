package io.github.mojtaba98mz.pricefeed.provider;

import io.github.mojtaba98mz.pricefeed.price.Metal;
import io.github.mojtaba98mz.pricefeed.price.Quote;

/** One upstream source of spot prices. Implementations do no retrying or fallback of their own. */
public interface PriceProvider {

    String name();

    Quote fetch(Metal metal);
}
