package com.smartlocalservice.rating.dto;

import java.math.BigDecimal;

/** lld.md §3.5 rating response. */
public record RatingResponse(Long ratingId, Integer stars, BigDecimal providerRatingAvg) {
}
