package com.rohit.candidates.service;

import com.rohit.candidates.domain.CandidateStatus;

import java.util.List;

/** All filters are optional; the ones supplied are combined with AND. */
public record CandidateSearchCriteria(
        String q,
        List<CandidateStatus> statuses,
        String location,
        String company,
        Double minExperience,
        Double maxExperience,
        List<String> skills,
        Integer maxNoticeDays) {
}
