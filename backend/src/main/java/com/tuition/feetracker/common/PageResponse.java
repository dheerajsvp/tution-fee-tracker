package com.tuition.feetracker.common;

import java.util.List;
import java.util.function.Function;

import org.springframework.data.domain.Page;

/** Our own stable JSON shape for paginated lists (Spring's PageImpl JSON is not meant as a public format). */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

    public static <E, T> PageResponse<T> from(Page<E> page, Function<E, T> mapper) {
        return new PageResponse<>(page.getContent().stream().map(mapper).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }
}
