package com.patryk.dto;

import java.time.LocalDate;

import com.patryk.model.Rating;

public record RatingResponse(Long id, Long branchId, int score, String comment, LocalDate ratedOn) {

    public static RatingResponse from(Rating rating) {
        return new RatingResponse(rating.getId(), rating.getBranch().getId(), rating.getScore(),
                rating.getComment(), rating.getRatedOn());
    }
}
