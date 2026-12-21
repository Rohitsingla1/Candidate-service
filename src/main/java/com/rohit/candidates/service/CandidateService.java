package com.rohit.candidates.service;

import com.rohit.candidates.domain.Candidate;
import com.rohit.candidates.domain.CandidateStatus;
import com.rohit.candidates.repository.CandidateRepository;
import com.rohit.candidates.repository.CandidateSpecifications;
import com.rohit.candidates.web.dto.CandidateRequest;
import com.rohit.candidates.web.dto.CandidateResponse;
import com.rohit.candidates.web.dto.PageResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class CandidateService {

    private static final Logger log = LoggerFactory.getLogger(CandidateService.class);

    static final int MAX_PAGE_SIZE = 100;

    /** Whitelist of API sort keys to entity properties, so clients cannot sort by arbitrary fields. */
    private static final Map<String, String> SORT_FIELDS = Map.of(
            "createdAt", "createdAt",
            "firstName", "firstName",
            "lastName", "lastName",
            "yearsOfExperience", "yearsOfExperience",
            "status", "status");

    private final CandidateRepository repository;

    public CandidateService(CandidateRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public CandidateResponse create(CandidateRequest request) {
        Candidate candidate = new Candidate();
        apply(candidate, request);

        if (repository.existsByEmail(candidate.getEmail())) {
            throw new DuplicateEmailException();
        }
        Candidate saved = saveAndFlush(candidate);
        // PII (name, email, phone) is deliberately not logged; only the id.
        log.info("Candidate created id={}", saved.getId());
        return CandidateResponse.from(saved);
    }

    public CandidateResponse get(UUID id) {
        return CandidateResponse.from(find(id));
    }

    @Transactional
    public CandidateResponse update(UUID id, CandidateRequest request) {
        Candidate candidate = find(id);
        apply(candidate, request);

        if (repository.existsByEmailAndIdNot(candidate.getEmail(), id)) {
            throw new DuplicateEmailException();
        }
        Candidate saved = saveAndFlush(candidate);
        log.info("Candidate updated id={}", id);
        return CandidateResponse.from(saved);
    }

    @Transactional
    public void delete(UUID id) {
        Candidate candidate = find(id);
        repository.delete(candidate);
        log.info("Candidate deleted id={}", id);
    }

    public PageResponse<CandidateResponse> search(CandidateSearchCriteria criteria, int page, int size,
                                                  String sortBy, String direction) {
        validate(criteria, page, size);
        Sort.Direction dir = parseDirection(direction);
        String property = SORT_FIELDS.get(sortBy);
        if (property == null) {
            throw new InvalidRequestException("sortBy must be one of " + SORT_FIELDS.keySet());
        }
        // Secondary sort on id keeps page boundaries stable when the primary key has ties.
        Sort sort = Sort.by(dir, property).and(Sort.by(Sort.Direction.ASC, "id"));

        Page<CandidateResponse> result = repository
                .findAll(CandidateSpecifications.from(criteria), PageRequest.of(page, size, sort))
                .map(CandidateResponse::from);
        return PageResponse.from(result);
    }

    // ---- helpers ----

    private Candidate find(UUID id) {
        return repository.findById(id).orElseThrow(() -> new CandidateNotFoundException(id));
    }

    private Candidate saveAndFlush(Candidate candidate) {
        try {
            return repository.saveAndFlush(candidate);
        } catch (DataIntegrityViolationException e) {
            // Two requests can pass the existence check at the same time; the unique constraint is the real guard.
            throw new DuplicateEmailException();
        }
    }

    /** Copies request fields onto the entity, normalising email and skills. */
    private void apply(Candidate candidate, CandidateRequest r) {
        candidate.setFirstName(r.firstName().trim());
        candidate.setLastName(r.lastName().trim());
        candidate.setEmail(r.email().trim().toLowerCase(Locale.ROOT));
        candidate.setPhone(blankToNull(r.phone()));
        candidate.setCurrentTitle(blankToNull(r.currentTitle()));
        candidate.setCurrentCompany(blankToNull(r.currentCompany()));
        candidate.setLocation(blankToNull(r.location()));
        candidate.setYearsOfExperience(r.yearsOfExperience());
        candidate.setNoticePeriodDays(r.noticePeriodDays());
        candidate.setStatus(r.status() != null ? r.status() : CandidateStatus.NEW);
        candidate.getSkills().clear();
        candidate.getSkills().addAll(normaliseSkills(r.skills()));
    }

    private static Set<String> normaliseSkills(Set<String> skills) {
        if (skills == null) {
            return Set.of();
        }
        return skills.stream()
                .map(s -> s.trim().toLowerCase(Locale.ROOT))
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toSet());
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static void validate(CandidateSearchCriteria c, int page, int size) {
        if (page < 0) {
            throw new InvalidRequestException("page must be 0 or greater");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidRequestException("size must be between 1 and " + MAX_PAGE_SIZE);
        }
        if (c.minExperience() != null && c.maxExperience() != null && c.minExperience() > c.maxExperience()) {
            throw new InvalidRequestException("minExperience must not be greater than maxExperience");
        }
        if (c.maxNoticeDays() != null && c.maxNoticeDays() < 0) {
            throw new InvalidRequestException("maxNoticeDays must be 0 or greater");
        }
    }

    private static Sort.Direction parseDirection(String direction) {
        if ("asc".equalsIgnoreCase(direction)) {
            return Sort.Direction.ASC;
        }
        if ("desc".equalsIgnoreCase(direction)) {
            return Sort.Direction.DESC;
        }
        throw new InvalidRequestException("direction must be 'asc' or 'desc'");
    }
}
