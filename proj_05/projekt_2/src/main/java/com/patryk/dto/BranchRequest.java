package com.patryk.dto;

import com.patryk.model.Branch;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record BranchRequest(
        @NotBlank @Size(max = Branch.MAX_NAME_LENGTH) String name,
        @NotNull @Positive Integer capacity
) {}
