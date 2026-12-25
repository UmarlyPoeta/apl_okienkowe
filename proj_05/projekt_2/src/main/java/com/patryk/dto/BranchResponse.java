package com.patryk.dto;

/** Oddział z wartościami wyliczonymi w bazie; averageRating jest nullem, gdy brak ocen. */
public record BranchResponse(
        Long id,
        String name,
        Integer capacity,
        Long laptopCount,
        Double averageRating
) {}
