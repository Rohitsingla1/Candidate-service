package com.rohit.candidates.web;

import com.rohit.candidates.domain.CandidateStatus;
import com.rohit.candidates.service.CandidateSearchCriteria;
import com.rohit.candidates.service.CandidateService;
import com.rohit.candidates.web.dto.CandidateRequest;
import com.rohit.candidates.web.dto.CandidateResponse;
import com.rohit.candidates.web.dto.PageResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/candidates")
public class CandidateController {

    private final CandidateService service;

    public CandidateController(CandidateService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<CandidateResponse> create(@Valid @RequestBody CandidateRequest request) {
        CandidateResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/{id}")
    public CandidateResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PutMapping("/{id}")
    public CandidateResponse update(@PathVariable UUID id, @Valid @RequestBody CandidateRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        service.delete(id);
    }

    /**
     * Search and filter. All parameters are optional and combined with AND.
     * Example: /api/v1/candidates?q=java&status=NEW,SCREENING&skills=java,spring&minExperience=2&location=Pune
     */
    @GetMapping
    public PageResponse<CandidateResponse> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) List<CandidateStatus> status,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String company,
            @RequestParam(required = false) Double minExperience,
            @RequestParam(required = false) Double maxExperience,
            @RequestParam(required = false) List<String> skills,
            @RequestParam(required = false) Integer maxNoticeDays,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {

        CandidateSearchCriteria criteria = new CandidateSearchCriteria(
                q, status, location, company, minExperience, maxExperience, skills, maxNoticeDays);
        return service.search(criteria, page, size, sortBy, direction);
    }
}
