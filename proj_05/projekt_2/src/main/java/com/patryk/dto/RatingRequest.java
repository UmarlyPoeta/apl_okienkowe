package com.patryk.dto;

import com.patryk.model.Rating;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RatingRequest(
        @NotNull Long branchId,
        @NotNull @Min(Rating.MIN_SCORE) @Max(Rating.MAX_SCORE) Integer score,
        @Size(max = Rating.MAX_COMMENT_LENGTH) String comment
) {}
