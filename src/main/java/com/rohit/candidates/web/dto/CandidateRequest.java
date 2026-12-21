package com.rohit.candidates.web.dto;

import com.rohit.candidates.domain.CandidateStatus;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Set;

/** Used for both create and update (PUT replaces the whole resource). */
public record CandidateRequest(
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @NotBlank @Email @Size(max = 254) String email,
        @Pattern(regexp = "^\\+?[0-9 ()-]{7,20}$", message = "must be a valid phone number") String phone,
        @Size(max = 150) String currentTitle,
        @Size(max = 150) String currentCompany,
        @Size(max = 150) String location,
        @NotNull @DecimalMin("0.0") @DecimalMax("60.0") Double yearsOfExperience,
        @Min(0) @Max(365) Integer noticePeriodDays,
        CandidateStatus status,
        @Size(max = 30) Set<@NotBlank @Size(max = 60) String> skills) {
}
