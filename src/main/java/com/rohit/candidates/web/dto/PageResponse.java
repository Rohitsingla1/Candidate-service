package com.rohit.candidates.web.dto;

import org.springframework.data.domain.Page;

import java.util.List;

/** Stable, framework-independent paging envelope (we do not expose Spring's Page JSON directly). */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }
}
