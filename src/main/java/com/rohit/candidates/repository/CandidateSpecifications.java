package com.rohit.candidates.repository;

import com.rohit.candidates.domain.Candidate;
import com.rohit.candidates.service.CandidateSearchCriteria;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Builds the WHERE clause for the search endpoint. Every criterion is optional and criteria are
 * AND-ed together. All values are bound as parameters (no string concatenation into queries).
 */
public final class CandidateSpecifications {

    private CandidateSpecifications() {
    }

    public static Specification<Candidate> from(CandidateSearchCriteria c) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (c.q() != null && !c.q().isBlank()) {
                String pattern = "%" + escapeLike(c.q().trim().toLowerCase(Locale.ROOT)) + "%";
                predicates.add(cb.or(
                        like(cb.lower(root.get("firstName")), pattern, cb),
                        like(cb.lower(root.get("lastName")), pattern, cb),
                        like(cb.lower(root.get("email")), pattern, cb),
                        like(cb.lower(root.get("currentTitle")), pattern, cb),
                        like(cb.lower(root.get("currentCompany")), pattern, cb)));
            }

            if (c.statuses() != null && !c.statuses().isEmpty()) {
                predicates.add(root.get("status").in(c.statuses()));
            }

            if (c.location() != null && !c.location().isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("location")), c.location().trim().toLowerCase(Locale.ROOT)));
            }

            if (c.company() != null && !c.company().isBlank()) {
                String pattern = "%" + escapeLike(c.company().trim().toLowerCase(Locale.ROOT)) + "%";
                predicates.add(like(cb.lower(root.get("currentCompany")), pattern, cb));
            }

            if (c.minExperience() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.<Double>get("yearsOfExperience"), c.minExperience()));
            }
            if (c.maxExperience() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.<Double>get("yearsOfExperience"), c.maxExperience()));
            }

            if (c.maxNoticeDays() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.<Integer>get("noticePeriodDays"), c.maxNoticeDays()));
            }

            // "Has ALL of these skills": one EXISTS sub-query per skill keeps the main query free of joins,
            // so pagination and counts stay correct without DISTINCT.
            if (c.skills() != null) {
                for (String skill : c.skills()) {
                    Subquery<Integer> sub = query.subquery(Integer.class);
                    Root<Candidate> subRoot = sub.from(Candidate.class);
                    Join<Candidate, String> skillJoin = subRoot.join("skills");
                    sub.select(cb.literal(1)).where(
                            cb.equal(subRoot.get("id"), root.get("id")),
                            cb.equal(skillJoin, skill.trim().toLowerCase(Locale.ROOT)));
                    predicates.add(cb.exists(sub));
                }
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private static Predicate like(Expression<String> expression, String pattern, jakarta.persistence.criteria.CriteriaBuilder cb) {
        return cb.like(expression, pattern, '\\');
    }

    /** Escapes LIKE wildcards so user input such as "%" or "_" is matched literally. */
    static String escapeLike(String input) {
        return input.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
