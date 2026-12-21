package com.rohit.candidates.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rohit.candidates.repository.CandidateRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** End-to-end API tests: real Spring context, real (in-memory H2) database, real Flyway migration. */
@SpringBootTest
@AutoConfigureMockMvc
class CandidateApiIntegrationTest {

    private static final String BASE = "/api/v1/candidates";

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper mapper;
    @Autowired
    CandidateRepository repository;

    @BeforeEach
    void cleanDatabase() {
        repository.deleteAll();
    }

    // ---------- helpers ----------

    private static Map<String, Object> candidate(String first, String last, String email, double years,
                                                 String status, String location, String title, List<String> skills) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("firstName", first);
        body.put("lastName", last);
        body.put("email", email);
        body.put("yearsOfExperience", years);
        body.put("status", status);
        body.put("location", location);
        body.put("currentTitle", title);
        body.put("skills", skills);
        return body;
    }

    private String create(Map<String, Object> body) throws Exception {
        MvcResult result = mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).get("id").asText();
    }

    private void seed() throws Exception {
        create(candidate("Asha", "Rao", "asha@example.com", 5.0, "NEW", "Bengaluru", "Java Dev", List.of("java", "spring", "kafka")));
        create(candidate("Bilal", "Khan", "bilal@example.com", 2.5, "INTERVIEWING", "Pune", "Backend Dev", List.of("java", "docker")));
        create(candidate("Chen", "Wei", "chen@example.com", 8.0, "OFFERED", "Bengaluru", "Data Engineer", List.of("python", "spark")));
        create(candidate("Dina", "Shah", "dina@example.com", 1.0, "REJECTED", "Pune", "Frontend Dev", List.of("react", "typescript")));
    }

    // ---------- create / read ----------

    @Test
    void createReturns201WithLocationAndNormalisedData() throws Exception {
        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(candidate("Asha", "Rao", "Asha@Example.com", 5.0, null,
                                "Pune", "Java Dev", List.of("Java", "SPRING")))))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.email").value("asha@example.com"))
                .andExpect(jsonPath("$.status").value("NEW"))
                .andExpect(jsonPath("$.skills[0]").value("java"))
                .andExpect(jsonPath("$.skills[1]").value("spring"));
    }

    @Test
    void getReturnsTheCandidateAndUnknownIdReturns404() throws Exception {
        String id = create(candidate("Asha", "Rao", "asha@example.com", 5.0, "NEW", "Pune", "Java Dev", List.of("java")));

        mvc.perform(get(BASE + "/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Asha"));

        mvc.perform(get(BASE + "/00000000-0000-0000-0000-000000000000"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Candidate not found"));
    }

    @Test
    void malformedIdReturns400() throws Exception {
        mvc.perform(get(BASE + "/not-a-uuid")).andExpect(status().isBadRequest());
    }

    // ---------- validation and errors ----------

    @Test
    void invalidInputReturns400WithFieldErrors() throws Exception {
        Map<String, Object> bad = candidate("", "Rao", "not-an-email", -1, "NEW", "Pune", "Dev", List.of("java"));

        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(bad)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.firstName").exists())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.yearsOfExperience").exists());
    }

    @Test
    void malformedJsonAndUnknownStatusReturn400() throws Exception {
        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest());

        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(candidate("A", "B", "a@b.com", 1, "WHATEVER", "Pune", "Dev", List.of()))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void duplicateEmailIsRejectedCaseInsensitively() throws Exception {
        create(candidate("Asha", "Rao", "asha@example.com", 5.0, "NEW", "Pune", "Java Dev", List.of("java")));

        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(candidate("Other", "Person", "ASHA@example.com", 3.0, "NEW", "Pune", "Dev", List.of()))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Duplicate email"));
    }

    // ---------- update / delete ----------

    @Test
    void updateReplacesFieldsAndRejectsEmailOfAnotherCandidate() throws Exception {
        String id = create(candidate("Asha", "Rao", "asha@example.com", 5.0, "NEW", "Pune", "Java Dev", List.of("java")));
        create(candidate("Bilal", "Khan", "bilal@example.com", 2.5, "NEW", "Pune", "Dev", List.of()));

        mvc.perform(put(BASE + "/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(candidate("Asha", "Rao", "asha@example.com", 6.0, "SCREENING", "Mumbai", "Senior Dev", List.of("java", "aws")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.yearsOfExperience").value(6.0))
                .andExpect(jsonPath("$.status").value("SCREENING"))
                .andExpect(jsonPath("$.location").value("Mumbai"))
                .andExpect(jsonPath("$.skills.length()").value(2));

        mvc.perform(put(BASE + "/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(candidate("Asha", "Rao", "bilal@example.com", 6.0, "NEW", "Pune", "Dev", List.of()))))
                .andExpect(status().isConflict());
    }

    @Test
    void deleteRemovesCandidateAndSecondDeleteReturns404() throws Exception {
        String id = create(candidate("Asha", "Rao", "asha@example.com", 5.0, "NEW", "Pune", "Java Dev", List.of("java")));

        mvc.perform(delete(BASE + "/" + id)).andExpect(status().isNoContent());
        mvc.perform(get(BASE + "/" + id)).andExpect(status().isNotFound());
        mvc.perform(delete(BASE + "/" + id)).andExpect(status().isNotFound());
    }

    // ---------- search and filters ----------

    @Test
    void freeTextSearchMatchesNameEmailTitleAndCompany() throws Exception {
        seed();
        mvc.perform(get(BASE).param("q", "asha")).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get(BASE).param("q", "DEV")).andExpect(jsonPath("$.totalElements").value(3));
    }

    @Test
    void searchTreatsLikeWildcardsAsLiteralText() throws Exception {
        seed();
        mvc.perform(get(BASE).param("q", "%")).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get(BASE).param("q", "_")).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void filtersByStatusLocationAndExperience() throws Exception {
        seed();
        mvc.perform(get(BASE).param("status", "NEW,INTERVIEWING")).andExpect(jsonPath("$.totalElements").value(2));
        mvc.perform(get(BASE).param("location", "bengaluru")).andExpect(jsonPath("$.totalElements").value(2));
        mvc.perform(get(BASE).param("minExperience", "2").param("maxExperience", "6"))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void skillsFilterRequiresAllSkillsAndIsCaseInsensitive() throws Exception {
        seed();
        mvc.perform(get(BASE).param("skills", "java")).andExpect(jsonPath("$.totalElements").value(2));
        mvc.perform(get(BASE).param("skills", "java,kafka")).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].firstName").value("Asha"));
        mvc.perform(get(BASE).param("skills", "JAVA").param("skills", "Docker"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].firstName").value("Bilal"));
    }

    @Test
    void multipleCriteriaAreCombinedWithAnd() throws Exception {
        seed();
        mvc.perform(get(BASE).param("location", "Pune").param("minExperience", "2"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].firstName").value("Bilal"));
        mvc.perform(get(BASE).param("skills", "java").param("status", "REJECTED"))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void paginationAndSortingWork() throws Exception {
        seed();
        mvc.perform(get(BASE).param("size", "2").param("sortBy", "yearsOfExperience").param("direction", "asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].firstName").value("Dina"));
        mvc.perform(get(BASE).param("size", "2").param("page", "1").param("sortBy", "yearsOfExperience").param("direction", "asc"))
                .andExpect(jsonPath("$.content[1].firstName").value("Chen"));
    }

    @Test
    void invalidSearchParametersReturn400() throws Exception {
        mvc.perform(get(BASE).param("minExperience", "9").param("maxExperience", "1")).andExpect(status().isBadRequest());
        mvc.perform(get(BASE).param("size", "1000")).andExpect(status().isBadRequest());
        mvc.perform(get(BASE).param("sortBy", "password")).andExpect(status().isBadRequest());
        mvc.perform(get(BASE).param("status", "BOGUS")).andExpect(status().isBadRequest());
    }
}
