package com.rohit.candidates.service;

import com.rohit.candidates.domain.Candidate;
import com.rohit.candidates.domain.CandidateStatus;
import com.rohit.candidates.repository.CandidateRepository;
import com.rohit.candidates.web.dto.CandidateRequest;
import com.rohit.candidates.web.dto.CandidateResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Pure unit tests: business rules only, no Spring context and no database. */
@ExtendWith(MockitoExtension.class)
class CandidateServiceTest {

    @Mock
    CandidateRepository repository;

    @InjectMocks
    CandidateService service;

    private static CandidateRequest request(String email, String... skills) {
        return new CandidateRequest("  Asha ", "Rao", email, null, "Java Developer", "Acme", "Pune",
                5.0, 30, null, Set.of(skills));
    }

    @Test
    void createNormalisesEmailSkillsAndDefaultsStatusToNew() {
        when(repository.existsByEmail("asha@example.com")).thenReturn(false);
        when(repository.saveAndFlush(any(Candidate.class))).thenAnswer(inv -> inv.getArgument(0));

        CandidateResponse response = service.create(request("  Asha@Example.COM ", " Java ", "SPRING"));

        ArgumentCaptor<Candidate> saved = ArgumentCaptor.forClass(Candidate.class);
        verify(repository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("asha@example.com");
        assertThat(saved.getValue().getFirstName()).isEqualTo("Asha");
        assertThat(saved.getValue().getSkills()).containsExactlyInAnyOrder("java", "spring");
        assertThat(response.status()).isEqualTo(CandidateStatus.NEW);
    }

    @Test
    void createRejectsDuplicateEmailWithoutSaving() {
        when(repository.existsByEmail("asha@example.com")).thenReturn(true);

        assertThatThrownBy(() -> service.create(request("asha@example.com")))
                .isInstanceOf(DuplicateEmailException.class);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void createMapsUniqueConstraintRaceToDuplicateEmail() {
        when(repository.existsByEmail("asha@example.com")).thenReturn(false);
        when(repository.saveAndFlush(any(Candidate.class))).thenThrow(new DataIntegrityViolationException("unique"));

        assertThatThrownBy(() -> service.create(request("asha@example.com")))
                .isInstanceOf(DuplicateEmailException.class);
    }

    @Test
    void getThrowsWhenCandidateDoesNotExist() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id)).isInstanceOf(CandidateNotFoundException.class);
    }

    @Test
    void updateRejectsEmailUsedByAnotherCandidate() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.of(new Candidate()));
        when(repository.existsByEmailAndIdNot("taken@example.com", id)).thenReturn(true);

        assertThatThrownBy(() -> service.update(id, request("taken@example.com")))
                .isInstanceOf(DuplicateEmailException.class);
    }

    @Test
    void searchRejectsInvalidParameters() {
        CandidateSearchCriteria none = new CandidateSearchCriteria(null, null, null, null, null, null, null, null);
        CandidateSearchCriteria badRange = new CandidateSearchCriteria(null, null, null, null, 9.0, 1.0, null, null);

        assertThatThrownBy(() -> service.search(none, -1, 20, "createdAt", "desc")).isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> service.search(none, 0, 101, "createdAt", "desc")).isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> service.search(none, 0, 20, "password", "desc")).isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> service.search(none, 0, 20, "createdAt", "sideways")).isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> service.search(badRange, 0, 20, "createdAt", "desc")).isInstanceOf(InvalidRequestException.class);
    }
}
