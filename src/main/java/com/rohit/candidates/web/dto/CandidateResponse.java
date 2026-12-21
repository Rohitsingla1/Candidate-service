package com.rohit.candidates.web.dto;

import com.rohit.candidates.domain.Candidate;
import com.rohit.candidates.domain.CandidateStatus;

import java.time.Instant;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

public record CandidateResponse(
        UUID id,
        String firstName,
        String lastName,
        String email,
        String phone,
        String currentTitle,
        String currentCompany,
        String location,
        double yearsOfExperience,
        Integer noticePeriodDays,
        CandidateStatus status,
        Set<String> skills,
        Long version,
        Instant createdAt,
        Instant updatedAt) {

    public static CandidateResponse from(Candidate c) {
        return new CandidateResponse(
                c.getId(), c.getFirstName(), c.getLastName(), c.getEmail(), c.getPhone(),
                c.getCurrentTitle(), c.getCurrentCompany(), c.getLocation(),
                c.getYearsOfExperience(), c.getNoticePeriodDays(), c.getStatus(),
                new TreeSet<>(c.getSkills()), c.getVersion(), c.getCreatedAt(), c.getUpdatedAt());
    }
}
